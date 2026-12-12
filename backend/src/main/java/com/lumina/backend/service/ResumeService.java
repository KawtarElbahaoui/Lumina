package com.lumina.backend.service;

import com.lumina.backend.dto.ResumeDto;
import com.lumina.backend.dto.ResumeRequest;
import com.lumina.backend.entity.Document;
import com.lumina.backend.entity.EvenementParcours;
import com.lumina.backend.entity.PreparationConsultation;
import com.lumina.backend.entity.ProfilPatiente;
import com.lumina.backend.entity.QuestionConsultation;
import com.lumina.backend.entity.RendezVous;
import com.lumina.backend.entity.ResumePersonnel;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.entity.ZoneCorporelle;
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
import jakarta.json.JsonValue;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resume PDF : apercu (rien n'est range) -> validation -> enregistrement dans le coffre-fort (table document).
 * Le "snapshot" garde les donnees exactement utilisees, pour que le PDF valide soit identique a l'apercu.
 */
@ApplicationScoped
public class ResumeService {
    private static final Set<String> RUBRIQUES = Set.of("parcours", "symptomes", "consultation");
    private static final int JOURS_MAX = 366;
    private static final int EVENEMENTS_MAX = 200;
    private static final int SYMPTOMES_MAX = 500;

    /** Un PDF pret a etre envoye. */
    public record Fichier(String nom, byte[] contenu) {
    }

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    @Inject
    PdfResumeService pdf;

    @Inject
    StockageService stockage;

    @Inject
    AuditService audit;

    @Transactional
    public ResumeDto apercu(Long pid, ResumeRequest r) {
        if (r.periodeFin.isBefore(r.periodeDebut)) {
            throw new ApiException(400, "periodeFin doit etre apres periodeDebut");
        }
        if (ChronoUnit.DAYS.between(r.periodeDebut, r.periodeFin) > JOURS_MAX) {
            throw new ApiException(400, "La periode ne peut pas depasser un an");
        }
        List<String> rubriques = rubriques(r);

        ResumePersonnel resume = new ResumePersonnel();
        resume.patienteId = pid;
        resume.periodeDebut = r.periodeDebut;
        resume.periodeFin = r.periodeFin;
        resume.versionModele = PdfResumeService.VERSION_MODELE;
        em.persist(resume);
        em.flush();
        em.refresh(resume);

        JsonObject snapshot = construire(pid, r, rubriques);
        em.createNativeQuery("UPDATE resume_personnel SET rubriques = CAST(?1 AS jsonb), "
                + "donnees_snapshot = CAST(?2 AS jsonb) WHERE id = ?3 AND patiente_id = ?4")
                .setParameter(1, jsonEnTexte(Json.createArrayBuilder(rubriques).build()))
                .setParameter(2, jsonEnTexte(snapshot))
                .setParameter(3, resume.id).setParameter(4, pid).executeUpdate();
        return ResumeDto.de(resume, rubriques);
    }

    @Transactional
    public List<ResumeDto> lister(Long pid, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        return em.createQuery("SELECT r FROM ResumePersonnel r WHERE r.patienteId = :pid ORDER BY r.generatedAt DESC, r.id DESC",
                ResumePersonnel.class).setParameter("pid", pid).setFirstResult(offset).setMaxResults(limit)
                .getResultList().stream().map(r -> ResumeDto.de(r, rubriquesStockees(pid, r.id))).toList();
    }

    @Transactional
    public ResumeDto lire(Long pid, Long id) {
        return ResumeDto.de(trouver(pid, id), rubriquesStockees(pid, id));
    }

    /** PDF d'apercu (filigrane), genere a la volee a partir du snapshot. */
    @Transactional
    public byte[] pdfApercu(Long pid, Long id) {
        ResumePersonnel r = trouver(pid, id);
        if (!"apercu".equals(r.statut)) {
            throw new ApiException(409, "Ce resume est deja valide : telechargez le PDF enregistre");
        }
        return pdf.generer(snapshot(pid, id), true);
    }

    /** Validation par la patiente : genere le PDF definitif, le range dans le coffre-fort, fige le resume. */
    @Transactional
    public ResumeDto valider(Long pid, Long id) {
        ResumePersonnel r = trouver(pid, id);
        if (!"apercu".equals(r.statut)) {
            throw new ApiException(409, "Ce resume est deja valide");
        }
        byte[] contenu = pdf.generer(snapshot(pid, id), false);
        String chemin = stockage.enregistrer("documents", pid, "pdf", contenu);
        try {
            String nomFichier = "resume-lumina-" + r.periodeDebut + "_" + r.periodeFin + ".pdf";
            Document d = new Document();
            d.patienteId = pid;
            d.nom = "R\u00e9sum\u00e9 personnel du " + r.periodeDebut + " au " + r.periodeFin;
            d.typeDocument = "resume_personnel";
            d.categorie = "R\u00e9sum\u00e9";
            d.dateDocument = LocalDate.now(profils.zoneDe(pid));
            d.nomFichier = nomFichier;
            d.typeMime = "application/pdf";
            d.tailleOctets = contenu.length;
            d.cheminStockage = chemin;
            d.origine = "genere";
            em.persist(d);
            em.flush();
            em.createNativeQuery("UPDATE document SET empreinte_sha256 = ?1 WHERE id = ?2 AND patiente_id = ?3")
                    .setParameter(1, sha256(contenu)).setParameter(2, d.id).setParameter(3, pid).executeUpdate();

            r.documentId = d.id;
            r.statut = "valide";
            r.dateValidation = OffsetDateTime.now();
            em.flush();
            audit.noter(pid, "RESUME_VALIDE", "resume_personnel", r.id);
        } catch (RuntimeException e) {
            stockage.supprimer(chemin); // pas de fichier orphelin si la base refuse
            throw e;
        }
        return ResumeDto.de(r, rubriquesStockees(pid, id));
    }

    /** Telechargement du PDF valide. Chaque telechargement est inscrit dans le journal d'audit. */
    @Transactional
    public Fichier pdfValide(Long pid, Long id) {
        ResumePersonnel r = trouver(pid, id);
        Document d = r.documentId == null ? null : em.find(Document.class, r.documentId);
        if (!"valide".equals(r.statut) || d == null || !d.patienteId.equals(pid)) {
            throw new ApiException(409, "Le resume n'est pas encore valide");
        }
        byte[] contenu = stockage.lire(d.cheminStockage);
        audit.noter(pid, "RESUME_EXPORT", "resume_personnel", r.id);
        return new Fichier(d.nomFichier, contenu);
    }

    @Transactional
    public void supprimer(Long pid, Long id) {
        ResumePersonnel r = trouver(pid, id);
        if (!"apercu".equals(r.statut)) {
            throw new ApiException(409, "Un resume valide se supprime depuis Mes documents");
        }
        em.remove(r);
    }

    private ResumePersonnel trouver(Long pid, Long id) {
        ResumePersonnel r = em.find(ResumePersonnel.class, id);
        if (r == null || !r.patienteId.equals(pid)) {
            throw new ApiException(404, "Resume introuvable");
        }
        return r;
    }

    private List<String> rubriques(ResumeRequest r) {
        Set<String> choisies = new LinkedHashSet<>();
        if (r.rubriques == null || r.rubriques.isEmpty()) {
            choisies.add("parcours");
            choisies.add("symptomes");
            if (r.rendezVousId != null) {
                choisies.add("consultation");
            }
        } else {
            for (String s : r.rubriques) {
                if (s == null || !RUBRIQUES.contains(s)) {
                    throw new ApiException(400, "rubriques : parcours, symptomes ou consultation");
                }
                choisies.add(s);
            }
        }
        if (choisies.contains("consultation") && r.rendezVousId == null) {
            throw new ApiException(400, "rendezVousId est obligatoire avec la rubrique consultation");
        }
        return new ArrayList<>(choisies);
    }

    // ------------------------------------------------------------------ snapshot

    private JsonObject construire(Long pid, ResumeRequest r, List<String> rubriques) {
        ZoneId zone = profils.zoneDe(pid);
        ProfilPatiente profil = em.find(ProfilPatiente.class, pid);
        JsonObjectBuilder b = Json.createObjectBuilder();
        b.add("modele", PdfResumeService.VERSION_MODELE);
        b.add("genereLe", LocalDateTime.now(zone).withNano(0).toString());
        JsonObjectBuilder qui = Json.createObjectBuilder();
        put(qui, "prenom", profil == null ? null : profil.prenom);
        put(qui, "nom", profil == null ? null : profil.nom);
        b.add("patiente", qui);
        b.add("periode", Json.createObjectBuilder().add("debut", r.periodeDebut.toString()).add("fin", r.periodeFin.toString()));
        b.add("rubriques", Json.createArrayBuilder(rubriques));

        if (rubriques.contains("parcours")) {
            b.add("parcours", parcours(pid, r));
        }
        if (rubriques.contains("symptomes")) {
            b.add("symptomes", symptomes(pid, r, zone));
        }
        if (rubriques.contains("consultation")) {
            b.add("consultation", consultation(pid, r.rendezVousId, zone));
        }
        return b.build();
    }

    private JsonArrayBuilder parcours(Long pid, ResumeRequest r) {
        JsonArrayBuilder a = Json.createArrayBuilder();
        List<EvenementParcours> liste = em.createQuery("SELECT e FROM EvenementParcours e WHERE e.patienteId = :pid "
                + "AND e.dateEvenement >= :debut AND e.dateEvenement <= :fin ORDER BY e.dateEvenement ASC, e.id ASC",
                EvenementParcours.class).setParameter("pid", pid).setParameter("debut", r.periodeDebut)
                .setParameter("fin", r.periodeFin).setMaxResults(EVENEMENTS_MAX).getResultList();
        for (EvenementParcours e : liste) {
            JsonObjectBuilder o = Json.createObjectBuilder();
            o.add("date", e.dateEvenement.toString());
            o.add("type", e.type);
            o.add("titre", e.titre);
            put(o, "description", e.description);
            a.add(o);
        }
        return a;
    }

    private JsonObject symptomes(Long pid, ResumeRequest r, ZoneId zone) {
        List<Symptome> liste = em.createQuery("SELECT s FROM Symptome s WHERE s.patienteId = :pid "
                + "AND s.dateObservation >= :debut AND s.dateObservation < :fin ORDER BY s.dateObservation ASC, s.id ASC",
                Symptome.class).setParameter("pid", pid)
                .setParameter("debut", r.periodeDebut.atStartOfDay(zone).toOffsetDateTime())
                .setParameter("fin", r.periodeFin.plusDays(1).atStartOfDay(zone).toOffsetDateTime())
                .setMaxResults(SYMPTOMES_MAX + 1).getResultList();
        boolean tronque = liste.size() > SYMPTOMES_MAX;
        if (tronque) {
            liste = liste.subList(0, SYMPTOMES_MAX);
        }
        Map<Short, String> zones = new HashMap<>();
        for (ZoneCorporelle z : em.createQuery("SELECT z FROM ZoneCorporelle z", ZoneCorporelle.class).getResultList()) {
            zones.put(z.id, z.libelleFr);
        }
        Map<String, double[]> stats = new LinkedHashMap<>(); // nombre, somme, nbAvecIntensite, max
        JsonArrayBuilder entrees = Json.createArrayBuilder();
        for (Symptome s : liste) {
            String etiquette = "autre".equals(s.typeSymptome) && s.typeAutre != null ? s.typeAutre : libelleType(s.typeSymptome);
            JsonObjectBuilder o = Json.createObjectBuilder();
            o.add("date", s.dateObservation.atZoneSameInstant(zone).toLocalDateTime().withNano(0).toString());
            o.add("type", etiquette);
            if (s.intensite != null) {
                o.add("intensite", s.intensite.intValue());
            }
            if (s.dureeMinutes != null) {
                o.add("dureeMinutes", s.dureeMinutes.intValue());
            }
            if (s.zoneCorporelleId != null && zones.containsKey(s.zoneCorporelleId)) {
                o.add("zone", zones.get(s.zoneCorporelleId));
            }
            put(o, "commentaire", s.commentaire);
            entrees.add(o);

            double[] st = stats.computeIfAbsent(etiquette, k -> new double[4]);
            st[0]++;
            if (s.intensite != null) {
                st[1] += s.intensite;
                st[2]++;
                st[3] = Math.max(st[3], s.intensite);
            }
        }
        JsonArrayBuilder resume = Json.createArrayBuilder();
        for (Map.Entry<String, double[]> e : stats.entrySet()) {
            double[] st = e.getValue();
            JsonObjectBuilder o = Json.createObjectBuilder().add("type", e.getKey()).add("nombre", (int) st[0]);
            if (st[2] > 0) {
                o.add("intensiteMoyenne", BigDecimal.valueOf(st[1] / st[2]).setScale(1, RoundingMode.HALF_UP));
                o.add("intensiteMax", (int) st[3]);
            }
            resume.add(o);
        }
        return Json.createObjectBuilder().add("entrees", entrees).add("statistiques", resume).add("tronque", tronque).build();
    }

    private JsonObject consultation(Long pid, Long rdvId, ZoneId zone) {
        RendezVous rdv = em.find(RendezVous.class, rdvId);
        if (rdv == null || !rdv.patienteId.equals(pid)) {
            throw new ApiException(404, "Rendez-vous introuvable");
        }
        JsonObjectBuilder rv = Json.createObjectBuilder();
        rv.add("titre", rdv.titre);
        rv.add("dateHeure", rdv.dateHeure.atZoneSameInstant(zone).toLocalDateTime().withNano(0).toString());
        put(rv, "lieu", rdv.lieu);
        put(rv, "professionnel", rdv.professionnel);
        put(rv, "specialite", rdv.specialite);

        JsonObjectBuilder c = Json.createObjectBuilder().add("rendezVous", rv);
        JsonArrayBuilder questions = Json.createArrayBuilder();
        PreparationConsultation p = em.createQuery("SELECT p FROM PreparationConsultation p WHERE p.patienteId = :pid "
                + "AND p.rendezVousId = :rdv", PreparationConsultation.class)
                .setParameter("pid", pid).setParameter("rdv", rdvId).getResultStream().findFirst().orElse(null);
        if (p != null) {
            put(c, "notesPersonnelles", p.notesPersonnelles);
            for (QuestionConsultation q : em.createQuery("SELECT q FROM QuestionConsultation q WHERE q.patienteId = :pid "
                    + "AND q.preparationId = :prep ORDER BY q.ordre ASC, q.id ASC", QuestionConsultation.class)
                    .setParameter("pid", pid).setParameter("prep", p.id).getResultList()) {
                questions.add(Json.createObjectBuilder().add("texte", q.texte).add("abordee", q.abordee));
            }
        }
        return c.add("questions", questions).build();
    }

    private static String libelleType(String type) {
        return switch (type) {
            case "fatigue" -> "Fatigue";
            case "douleur" -> "Douleur";
            case "nausee" -> "Naus\u00e9e";
            case "sommeil" -> "Sommeil";
            default -> "Autre";
        };
    }

    // ------------------------------------------------------------------ JSON et divers

    private JsonObject snapshot(Long pid, Long id) {
        String texte = (String) em.createNativeQuery("SELECT CAST(donnees_snapshot AS text) FROM resume_personnel "
                + "WHERE id = ?1 AND patiente_id = ?2").setParameter(1, id).setParameter(2, pid).getSingleResult();
        return Json.createReader(new StringReader(texte)).readObject();
    }

    private List<String> rubriquesStockees(Long pid, Long id) {
        String texte = (String) em.createNativeQuery("SELECT CAST(rubriques AS text) FROM resume_personnel "
                + "WHERE id = ?1 AND patiente_id = ?2").setParameter(1, id).setParameter(2, pid).getSingleResult();
        JsonArray a = Json.createReader(new StringReader(texte)).readArray();
        List<String> res = new ArrayList<>();
        for (JsonValue v : a) {
            if (v instanceof JsonString s) {
                res.add(s.getString());
            }
        }
        return res;
    }

    private static String jsonEnTexte(jakarta.json.JsonStructure j) {
        StringWriter w = new StringWriter();
        try (jakarta.json.JsonWriter jw = Json.createWriter(w)) {
            jw.write(j);
        }
        return w.toString();
    }

    private static void put(JsonObjectBuilder b, String cle, String valeur) {
        if (valeur != null && !valeur.isBlank()) {
            b.add(cle, valeur);
        }
    }

    private static String sha256(byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
