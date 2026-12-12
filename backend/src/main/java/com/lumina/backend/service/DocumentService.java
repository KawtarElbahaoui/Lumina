package com.lumina.backend.service;

import com.lumina.backend.dto.DocumentDto;
import com.lumina.backend.dto.DocumentRequest;
import com.lumina.backend.entity.Document;
import com.lumina.backend.entity.EvenementParcours;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * Coffre-fort (Mes documents). Regles :
 *  - une patiente ne voit, ne telecharge et ne supprime que SES documents (sinon 404) ;
 *  - le type du fichier est reconnu par ses premiers octets (pdf, jpg, png), pas par son nom ;
 *  - le fichier est range hors du dossier public, sous un nom genere (voir StockageService) ;
 *  - chaque telechargement et chaque suppression est inscrit dans journal_audit.
 */
@ApplicationScoped
public class DocumentService {
    public static final int TAILLE_MAX = 8 * 1024 * 1024; // 8 Mo (WildFly refuse deja au-dela de 10 Mo)
    private static final Set<String> ORIGINES = Set.of("import", "photo");
    private static final String RESUME = "resume_personnel";

    /** Fichier a renvoyer au navigateur. */
    public record Fichier(String nom, String typeMime, byte[] contenu) {
    }

    /** Format reconnu : extension de stockage + type MIME. */
    public record Format(String extension, String typeMime) {
    }

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    StockageService stockage;

    @Inject
    AuditService audit;

    @Inject
    NotificationService notifications;

    // ------------------------------------------------------------------ envoi

    @Transactional
    public DocumentDto envoyer(Long pid, byte[] contenu, DocumentRequest r, String origine) {
        Format format = format(contenu);
        if (format == null) {
            throw new ApiException(400, "Format non accepte : envoyez un PDF, une photo JPEG ou PNG");
        }
        String org = origine == null ? "import" : origine;
        if (!ORIGINES.contains(org)) {
            throw new ApiException(400, "origine : import ou photo");
        }
        verifierEvenement(pid, r.evenementId);

        String chemin = stockage.enregistrer("documents", pid, format.extension(), contenu);
        try {
            Document d = new Document();
            d.patienteId = pid;
            d.nom = r.nom.trim();
            d.typeDocument = r.typeDocument;
            d.categorie = Outils.nettoyer(r.categorie);
            d.description = Outils.nettoyer(r.description);
            d.dateDocument = r.dateDocument;
            d.evenementId = r.evenementId;
            d.nomFichier = nomFichierSur(d.nom, format.extension());
            d.typeMime = format.typeMime();
            d.tailleOctets = contenu.length;
            d.cheminStockage = chemin;
            d.origine = org;
            em.persist(d);
            em.flush();
            em.createNativeQuery("UPDATE document SET empreinte_sha256 = ?1 WHERE id = ?2 AND patiente_id = ?3")
                    .setParameter(1, sha256(contenu)).setParameter(2, d.id).setParameter(3, pid).executeUpdate();
            em.refresh(d);
            audit.noter(pid, "DOC_UPLOAD", "document", d.id);
            notifications.creer(pid, "document", "Nouveau document ajouté", "تمت إضافة مستند جديد",
                    "Votre document a bien été enregistré dans votre coffre-fort.", "تم حفظ مستندك في خزنتك.", "/documents/" + d.id);
            return DocumentDto.de(d);
        } catch (RuntimeException e) {
            stockage.supprimer(chemin); // pas de fichier orphelin si la base refuse
            throw e;
        }
    }

    // ------------------------------------------------------------------ lecture

    /** Recherche : mots du nom, de la categorie et de la description (index "recherche"), ou debut du nom. */
    @Transactional
    @SuppressWarnings("unchecked")
    public List<DocumentDto> lister(Long pid, String recherche, String type, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        List<Object> valeurs = new ArrayList<>();
        valeurs.add(pid);
        StringBuilder sql = new StringBuilder("SELECT d.id, d.patiente_id, d.nom, d.type_document, d.categorie, d.description, "
                + "d.date_document, d.nom_fichier, d.type_mime, d.taille_octets, d.chemin_stockage, d.origine, "
                + "d.evenement_id, d.created_at, d.updated_at FROM document d WHERE d.patiente_id = ?1");
        String mots = Outils.nettoyer(recherche);
        if (mots != null) {
            valeurs.add(mots);
            valeurs.add("%" + mots.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
            sql.append(" AND (d.recherche @@ websearch_to_tsquery('french', ?2) OR d.nom ILIKE ?3)");
        }
        if (type != null && !type.isBlank()) {
            if (!Set.of("ordonnance", "compte_rendu", "resultat_examen", "convocation", RESUME, "autre").contains(type)) {
                throw new ApiException(400, "type de document inconnu");
            }
            valeurs.add(type);
            sql.append(" AND d.type_document = ?").append(valeurs.size());
        }
        sql.append(" ORDER BY d.created_at DESC, d.id DESC");
        Query q = em.createNativeQuery(sql.toString(), Document.class);
        for (int i = 0; i < valeurs.size(); i++) {
            q.setParameter(i + 1, valeurs.get(i));
        }
        List<Document> lignes = q.setFirstResult(offset).setMaxResults(limit).getResultList();
        return lignes.stream().map(DocumentDto::de).toList();
    }

    @Transactional
    public DocumentDto lire(Long pid, Long id) {
        return DocumentDto.de(trouver(pid, id));
    }

    @Transactional
    public Fichier telecharger(Long pid, Long id) {
        Document d = trouver(pid, id);
        byte[] contenu = stockage.lire(d.cheminStockage);
        audit.noter(pid, "DOC_DOWNLOAD", "document", d.id);
        return new Fichier(d.nomFichier, d.typeMime, contenu);
    }

    // ------------------------------------------------------------------ modification et suppression

    @Transactional
    public DocumentDto modifier(Long pid, Long id, DocumentRequest r) {
        Document d = trouver(pid, id);
        verifierEvenement(pid, r.evenementId);
        d.nom = r.nom.trim();
        // un resume genere par Lumina garde son type
        if (!RESUME.equals(d.typeDocument)) {
            d.typeDocument = r.typeDocument;
        }
        d.categorie = Outils.nettoyer(r.categorie);
        d.description = Outils.nettoyer(r.description);
        d.dateDocument = r.dateDocument;
        d.evenementId = r.evenementId;
        em.flush();
        em.refresh(d);
        return DocumentDto.de(d);
    }

    @Transactional
    public void supprimer(Long pid, Long id) {
        Document d = trouver(pid, id);
        String chemin = d.cheminStockage;
        if (RESUME.equals(d.typeDocument)) {
            // sans cette ligne, le resume resterait "valide" sans fichier
            em.createNativeQuery("DELETE FROM resume_personnel WHERE document_id = ?1 AND patiente_id = ?2")
                    .setParameter(1, id).setParameter(2, pid).executeUpdate();
        }
        em.remove(d); // l'extraction OCR liee est supprimee par la base (ON DELETE CASCADE)
        em.flush();
        audit.noter(pid, "DOC_DELETE", "document", id);
        stockage.supprimer(chemin);
    }

    // ------------------------------------------------------------------ aides (utilisees aussi par OcrService)

    /** Un document d'une autre patiente repond 404, comme s'il n'existait pas. */
    @Transactional
    public Document trouver(Long pid, Long id) {
        Document d = em.find(Document.class, id);
        if (d == null || !d.patienteId.equals(pid)) {
            throw new ApiException(404, "Document introuvable");
        }
        return d;
    }

    private void verifierEvenement(Long pid, Long evenementId) {
        if (evenementId == null) {
            return;
        }
        EvenementParcours e = em.find(EvenementParcours.class, evenementId);
        if (e == null || !e.patienteId.equals(pid)) {
            throw new ApiException(400, "evenementId inconnu");
        }
    }

    /** Reconnait le format par les premiers octets (le nom et le type envoyes par le navigateur ne sont pas fiables). */
    public static Format format(byte[] b) {
        if (b == null || b.length < 12) {
            return null;
        }
        if (b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return new Format("pdf", "application/pdf");
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new Format("jpg", "image/jpeg");
        }
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return new Format("png", "image/png");
        }
        return null;
    }

    /** Nom de fichier propose au telechargement : lettres, chiffres, point, tiret, souligne seulement. */
    static String nomFichierSur(String nom, String extension) {
        String ascii = Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String propre = ascii.replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^[._]+|[._]+$", "");
        if (propre.length() > 100) {
            propre = propre.substring(0, 100);
        }
        if (propre.isEmpty()) {
            propre = "document";
        }
        return propre + "." + extension;
    }

    static String sha256(byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
