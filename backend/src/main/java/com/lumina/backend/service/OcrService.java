package com.lumina.backend.service;

import com.lumina.backend.dto.OcrDonnees;
import com.lumina.backend.dto.OcrDto;
import com.lumina.backend.entity.Document;
import com.lumina.backend.entity.ExtractionOcr;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonString;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lecture OCR d'un document. Regles du cahier :
 *  - consentement "ocr" obligatoire (403 sinon) ;
 *  - le resultat est TOUJOURS "a_verifier" : seule la patiente le confirme, apres correction ;
 *  - l'OCR ne cree jamais de prescription, de rappel de medicament ni de dose : il ne propose que
 *    une date, un professionnel et le texte lu, que la patiente corrige ;
 *  - le texte lu n'est jamais ecrit dans les journaux ni dans journal_audit.
 *
 * Le service externe est appele HORS transaction (voir OcrDocumentResource) : preparer -> lire -> enregistrer.
 */
@ApplicationScoped
public class OcrService {
    private static final Pattern DATE_JMA = Pattern.compile("\\b(\\d{1,2})[/.\\-](\\d{1,2})[/.\\-](\\d{4})\\b");
    private static final Pattern DATE_ISO = Pattern.compile("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b");
    private static final Pattern PROFESSIONNEL = Pattern.compile(
            "(?i)\\b(?:dr|docteur|pr|professeur)\\.?\\s+\\p{L}[\\p{L}'\\-]*(?:\\s+\\p{L}[\\p{L}'\\-]*){0,2}");
    private static final String USUELS = ".,;:!?'’\"()-/%+°€@&*#_[]";
    private static final double SEUIL_SUSPECT = 0.15;

    /** Ce qu'il faut pour lire le document sans garder de transaction ouverte. */
    public record Source(Long documentId, byte[] contenu, String nomFichier, String typeMime) {
    }

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    DocumentService documents;

    @Inject
    ConsentementService consentements;

    @Inject
    StockageService stockage;

    @Inject
    AuditService audit;

    // ------------------------------------------------------------------ 1. preparer

    @Transactional
    public Source preparer(Long pid, Long documentId) {
        if (!consentements.accorde(pid, "ocr")) {
            throw new ApiException(403, "Consentement ocr requis avant de lire un document");
        }
        Document d = documents.trouver(pid, documentId);
        Number confirmees = (Number) em.createNativeQuery(
                        "SELECT count(*) FROM extraction_ocr WHERE document_id = ?1 AND patiente_id = ?2 AND statut = 'confirmee'")
                .setParameter(1, documentId).setParameter(2, pid).getSingleResult();
        if (confirmees.intValue() > 0) {
            throw new ApiException(409, "Une lecture confirmee existe deja pour ce document");
        }
        return new Source(d.id, stockage.lire(d.cheminStockage), d.nomFichier, d.typeMime);
    }

    // ------------------------------------------------------------------ 2. enregistrer le resultat

    /** texte == null : le service d'OCR n'a pas repondu, la patiente saisit elle-meme les informations. */
    @Transactional
    public OcrDto enregistrer(Long pid, Long documentId, String texte) {
        documents.trouver(pid, documentId);
        // une nouvelle lecture remplace les lectures non confirmees (a_verifier ou rejetee)
        em.createNativeQuery("DELETE FROM extraction_ocr WHERE document_id = ?1 AND patiente_id = ?2 AND statut <> 'confirmee'")
                .setParameter(1, documentId).setParameter(2, pid).executeUpdate();

        String lu = Outils.nettoyer(texte);
        List<String> incertains = new ArrayList<>();
        OcrDonnees extraites = analyser(lu, incertains);

        ExtractionOcr e = new ExtractionOcr();
        e.patienteId = pid;
        e.documentId = documentId;
        e.texteBrut = lu;
        e.statut = "a_verifier";
        em.persist(e);
        em.flush();
        em.createNativeQuery("UPDATE extraction_ocr SET donnees_extraites = CAST(?1 AS jsonb), "
                        + "champs_incertains = CAST(?2 AS jsonb) WHERE id = ?3 AND patiente_id = ?4")
                .setParameter(1, versJson(extraites)).setParameter(2, listeEnJson(incertains))
                .setParameter(3, e.id).setParameter(4, pid).executeUpdate();
        em.refresh(e);
        audit.noter(pid, "OCR_LECTURE", "extraction_ocr", e.id);

        OcrDto dto = OcrDto.de(e, extraites, incertains, null);
        if (lu == null) {
            dto.avertissement = texte == null
                    ? "La lecture automatique est indisponible : saisissez les informations vous-même."
                    : "Aucun texte reconnu : saisissez les informations vous-même.";
        }
        return dto;
    }

    // ------------------------------------------------------------------ consultation

    @Transactional
    public OcrDto derniere(Long pid, Long documentId) {
        documents.trouver(pid, documentId);
        List<ExtractionOcr> l = em.createQuery("SELECT e FROM ExtractionOcr e WHERE e.documentId = :d AND e.patienteId = :p "
                        + "ORDER BY e.createdAt DESC, e.id DESC", ExtractionOcr.class)
                .setParameter("d", documentId).setParameter("p", pid).setMaxResults(1).getResultList();
        if (l.isEmpty()) {
            throw new ApiException(404, "Aucune lecture pour ce document");
        }
        return charger(l.get(0));
    }

    @Transactional
    public OcrDto lire(Long pid, Long id) {
        return charger(trouver(pid, id));
    }

    // ------------------------------------------------------------------ confirmation par la patiente

    /** Seule etape qui rend la lecture definitive. Ce que la patiente envoie ici est ce qui est conserve. */
    @Transactional
    public OcrDto confirmer(Long pid, Long id, OcrDonnees r) {
        ExtractionOcr e = trouver(pid, id);
        if (!"a_verifier".equals(e.statut)) {
            throw new ApiException(409, "Cette lecture n'est plus en attente de verification");
        }
        OcrDonnees corrigees = nettoyer(r);
        if (corrigees.date != null) {
            try {
                LocalDate.parse(corrigees.date);
            } catch (DateTimeException ex) {
                throw new ApiException(400, "date : cette date n'existe pas");
            }
        }
        // un seul UPDATE : donnees_corrigees et date_confirmation arrivent avec le statut (contrainte ck_ocr_confirmation)
        int n = em.createNativeQuery("UPDATE extraction_ocr SET donnees_corrigees = CAST(?1 AS jsonb), "
                        + "statut = 'confirmee', date_confirmation = now() "
                        + "WHERE id = ?2 AND patiente_id = ?3 AND statut = 'a_verifier'")
                .setParameter(1, versJson(corrigees)).setParameter(2, id).setParameter(3, pid).executeUpdate();
        if (n == 0) {
            throw new ApiException(409, "Cette lecture n'est plus en attente de verification");
        }
        em.refresh(e);
        audit.noter(pid, "OCR_CONFIRMEE", "extraction_ocr", id);
        return charger(e);
    }

    @Transactional
    public OcrDto rejeter(Long pid, Long id) {
        ExtractionOcr e = trouver(pid, id);
        if (!"a_verifier".equals(e.statut)) {
            throw new ApiException(409, "Seule une lecture en attente peut etre rejetee");
        }
        e.statut = "rejetee";
        em.flush();
        audit.noter(pid, "OCR_REJETEE", "extraction_ocr", id);
        return charger(e);
    }

    // ------------------------------------------------------------------ interne

    /** Une lecture d'une autre patiente repond 404, comme si elle n'existait pas. */
    private ExtractionOcr trouver(Long pid, Long id) {
        ExtractionOcr e = em.find(ExtractionOcr.class, id);
        if (e == null || !e.patienteId.equals(pid)) {
            throw new ApiException(404, "Lecture introuvable");
        }
        return e;
    }

    private OcrDto charger(ExtractionOcr e) {
        Object[] l = (Object[]) em.createNativeQuery("SELECT CAST(donnees_extraites AS text), CAST(champs_incertains AS text), "
                        + "CAST(donnees_corrigees AS text) FROM extraction_ocr WHERE id = ?1 AND patiente_id = ?2")
                .setParameter(1, e.id).setParameter(2, e.patienteId).getSingleResult();
        return OcrDto.de(e, depuisJson((String) l[0]), incertainsDepuisJson((String) l[1]), depuisJson((String) l[2]));
    }

    private static OcrDonnees nettoyer(OcrDonnees r) {
        OcrDonnees d = new OcrDonnees();
        if (r != null) {
            d.date = Outils.nettoyer(r.date);
            d.professionnel = Outils.nettoyer(r.professionnel);
            d.texte = Outils.nettoyer(r.texte);
        }
        return d;
    }

    // ------------------------------------------------------------------ analyse du texte lu (sans decision medicale)

    /** Propose une date, un professionnel et le texte ; signale ce que la patiente doit relire en priorite. */
    static OcrDonnees analyser(String texte, List<String> incertains) {
        OcrDonnees d = new OcrDonnees();
        d.texte = texte;
        if (texte == null) {
            incertains.addAll(List.of("date", "professionnel", "texte"));
            return d;
        }
        Set<LocalDate> dates = new LinkedHashSet<>();
        Matcher m = DATE_ISO.matcher(texte);
        while (m.find()) {
            ajouter(dates, m.group(1), m.group(2), m.group(3));
        }
        m = DATE_JMA.matcher(texte);
        while (m.find()) {
            ajouter(dates, m.group(3), m.group(2), m.group(1));
        }
        if (dates.isEmpty()) {
            incertains.add("date");
        } else {
            d.date = dates.iterator().next().toString();
            if (dates.size() > 1) {
                incertains.add("date"); // plusieurs dates : la patiente choisit
            }
        }
        for (String ligne : texte.split("\\R")) {
            Matcher p = PROFESSIONNEL.matcher(ligne);
            if (p.find()) {
                d.professionnel = p.group().trim();
                break;
            }
        }
        if (d.professionnel == null) {
            incertains.add("professionnel");
        }
        if (suspect(texte)) {
            incertains.add("texte");
        }
        return d;
    }

    private static void ajouter(Set<LocalDate> dates, String annee, String mois, String jour) {
        try {
            dates.add(LocalDate.of(Integer.parseInt(annee), Integer.parseInt(mois), Integer.parseInt(jour)));
        } catch (DateTimeException | NumberFormatException e) {
            // date impossible (ex. 31/02) : ignoree
        }
    }

    /** Beaucoup de signes inhabituels = lecture probablement mauvaise (photo floue, texte manuscrit). */
    static boolean suspect(String texte) {
        int total = 0;
        int etranges = 0;
        for (int i = 0; i < texte.length(); i++) {
            char c = texte.charAt(i);
            if (Character.isWhitespace(c)) {
                continue;
            }
            total++;
            if (!Character.isLetterOrDigit(c) && USUELS.indexOf(c) < 0) {
                etranges++;
            }
        }
        return total == 0 || etranges > total * SEUIL_SUSPECT;
    }

    // ------------------------------------------------------------------ JSON (colonnes jsonb)

    private static String versJson(OcrDonnees d) {
        JsonObjectBuilder b = Json.createObjectBuilder();
        champ(b, "date", d.date);
        champ(b, "professionnel", d.professionnel);
        champ(b, "texte", d.texte);
        return texte(b.build());
    }

    private static void champ(JsonObjectBuilder b, String nom, String valeur) {
        if (valeur == null) {
            b.addNull(nom);
        } else {
            b.add(nom, valeur);
        }
    }

    private static String listeEnJson(List<String> l) {
        JsonArrayBuilder b = Json.createArrayBuilder();
        l.forEach(b::add);
        return texte(b.build());
    }

    private static String texte(JsonStructure v) {
        StringWriter w = new StringWriter();
        try (var ecrivain = Json.createWriter(w)) {
            ecrivain.write(v);
        }
        return w.toString();
    }

    private static OcrDonnees depuisJson(String json) {
        if (json == null) {
            return null;
        }
        JsonObject o = Json.createReader(new StringReader(json)).readObject();
        OcrDonnees d = new OcrDonnees();
        d.date = o.getString("date", null);
        d.professionnel = o.getString("professionnel", null);
        d.texte = o.getString("texte", null);
        return d;
    }

    private static List<String> incertainsDepuisJson(String json) {
        List<String> l = new ArrayList<>();
        if (json != null) {
            JsonArray a = Json.createReader(new StringReader(json)).readArray();
            for (JsonValue v : a) {
                if (v instanceof JsonString s) {
                    l.add(s.getString());
                }
            }
        }
        return l;
    }
}
