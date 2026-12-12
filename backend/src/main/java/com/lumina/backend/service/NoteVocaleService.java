package com.lumina.backend.service;

import com.lumina.backend.dto.NoteValidationRequest;
import com.lumina.backend.dto.NoteVocaleDto;
import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.dto.SymptomeRequest;
import com.lumina.backend.entity.NoteVocale;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

/**
 * Journal vocal. Regle du cahier : la transcription n'est JAMAIS definitive sans validation.
 * Le texte automatique reste dans transcription_brute ; le texte relu par la patiente va dans
 * transcription_corrigee au moment de la validation.
 */
@ApplicationScoped
public class NoteVocaleService {
    public static final int TAILLE_MAX = 8 * 1024 * 1024; // 8 Mo (WildFly refuse deja au-dela de 10 Mo)
    private static final Set<String> STATUTS = Set.of("en_attente", "validee", "annulee");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    StockageService stockage;

    @Inject
    ConsentementService consentements;

    @Inject
    SymptomeService symptomes;

    @Inject
    AuditService audit;

    /** Etape 1 : controle, stockage prive de l'audio, note \"en_attente\". */
    @Transactional
    public NoteVocaleDto demarrer(Long pid, byte[] audio, String extension, String langue, Integer duree) {
        if (!consentements.accorde(pid, "transcription_vocale")) {
            throw new ApiException(403, "Consentement transcription_vocale requis avant d'envoyer un enregistrement");
        }
        if (langue != null && !Set.of("fr", "ar", "ary").contains(langue)) {
            throw new ApiException(400, "langue : fr, ar ou ary");
        }
        if (duree != null && (duree < 0 || duree > 3600)) {
            throw new ApiException(400, "dureeSecondes invalide");
        }
        NoteVocale n = new NoteVocale();
        n.patienteId = pid;
        n.cheminAudio = stockage.enregistrer("audio", pid, extension, audio);
        n.dureeSecondes = duree;
        n.langueDetectee = langue;
        em.persist(n);
        em.flush();
        em.refresh(n);
        audit.noter(pid, "NOTE_VOCALE_ENVOYEE", "note_vocale", n.id);
        return NoteVocaleDto.de(n);
    }

    /** Etape 2 : enregistre le texte automatique (ou l'avertissement si le service n'a pas repondu). */
    @Transactional
    public NoteVocaleDto terminer(Long pid, Long id, String texte, String langue, String avertissement) {
        NoteVocale n = trouver(pid, id);
        n.transcriptionBrute = Outils.nettoyer(texte);
        if (langue != null) {
            n.langueDetectee = langue;
        }
        NoteVocaleDto d = NoteVocaleDto.de(n);
        d.avertissement = avertissement;
        return d;
    }

    @Transactional
    public List<NoteVocaleDto> lister(Long pid, String statut, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        boolean filtre = statut != null && !statut.isBlank();
        if (filtre && !STATUTS.contains(statut)) {
            throw new ApiException(400, "statut : en_attente, validee ou annulee");
        }
        String jpql = "SELECT n FROM NoteVocale n WHERE n.patienteId = :pid"
                + (filtre ? " AND n.statut = :statut" : "") + " ORDER BY n.createdAt DESC, n.id DESC";
        TypedQuery<NoteVocale> q = em.createQuery(jpql, NoteVocale.class).setParameter("pid", pid);
        if (filtre) {
            q.setParameter("statut", statut);
        }
        return q.setFirstResult(offset).setMaxResults(limit).getResultList().stream().map(NoteVocaleDto::de).toList();
    }

    @Transactional
    public NoteVocaleDto lire(Long pid, Long id) {
        return NoteVocaleDto.de(trouver(pid, id));
    }

    /** Validation explicite par la patiente : seule etape qui rend la note definitive. */
    @Transactional
    public NoteVocaleDto valider(Long pid, Long id, NoteValidationRequest r) {
        NoteVocale n = trouver(pid, id);
        if (!"en_attente".equals(n.statut)) {
            throw new ApiException(409, "Cette note n'est plus en attente de validation");
        }
        String texte = Outils.nettoyer(r.transcription);
        if (texte == null) {
            throw new ApiException(400, "Le texte valide ne peut pas etre vide");
        }
        n.transcriptionCorrigee = texte;
        if (r.langue != null) {
            n.langueDetectee = r.langue;
        }
        n.statut = "validee";
        n.dateValidation = OffsetDateTime.now();
        String audio = n.cheminAudio;
        n.cheminAudio = null; // minimisation : on ne garde pas la voix une fois le texte valide

        Long symptomeId = null;
        java.util.List<SymptomeRequest> a = new java.util.ArrayList<>();
        if (r.symptome != null) {
            a.add(r.symptome);
        }
        if (r.symptomes != null) {
            a.addAll(r.symptomes);
        }
        for (SymptomeRequest s : a) {
            s.sourceSaisie = "vocal";
            if (Outils.nettoyer(s.commentaire) == null) {
                s.commentaire = texte;
            }
            SymptomeDto cree = symptomes.creer(pid, s);
            Symptome entite = em.find(Symptome.class, cree.id);
            entite.noteVocaleId = n.id;
            if (symptomeId == null) {
                symptomeId = cree.id;
            }
        }
        em.flush();
        audit.noter(pid, "NOTE_VOCALE_VALIDEE", "note_vocale", n.id);
        stockage.supprimer(audio);
        NoteVocaleDto d = NoteVocaleDto.de(n);
        d.symptomeId = symptomeId;
        return d;
    }

    @Transactional
    public NoteVocaleDto annuler(Long pid, Long id) {
        NoteVocale n = trouver(pid, id);
        if (!"en_attente".equals(n.statut)) {
            throw new ApiException(409, "Seule une note en attente peut etre annulee");
        }
        String audio = n.cheminAudio;
        n.statut = "annulee";
        n.cheminAudio = null;
        em.flush();
        audit.noter(pid, "NOTE_VOCALE_ANNULEE", "note_vocale", n.id);
        stockage.supprimer(audio);
        return NoteVocaleDto.de(n);
    }

    /** Une note d'une autre patiente repond 404, comme si elle n'existait pas. */
    private NoteVocale trouver(Long pid, Long id) {
        NoteVocale n = em.find(NoteVocale.class, id);
        if (n == null || !n.patienteId.equals(pid)) {
            throw new ApiException(404, "Note vocale introuvable");
        }
        return n;
    }

    /** Reconnait le format par les premiers octets (le type MIME envoye par le navigateur n'est pas fiable). */
    public static String extensionAudio(byte[] b) {
        if (b == null || b.length < 12) {
            return null;
        }
        if ((b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45 && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) {
            return "webm";
        }
        if (b[0] == 'O' && b[1] == 'g' && b[2] == 'g' && b[3] == 'S') {
            return "ogg";
        }
        if (b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') {
            return "m4a";
        }
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'A' && b[10] == 'V' && b[11] == 'E') {
            return "wav";
        }
        if (b[0] == 'I' && b[1] == 'D' && b[2] == '3') {
            return "mp3";
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xE0) == 0xE0) {
            return "mp3";
        }
        return null;
    }

    public static String typeMime(String extension) {
        return switch (extension) {
            case "webm" -> "audio/webm";
            case "ogg" -> "audio/ogg";
            case "m4a" -> "audio/mp4";
            case "wav" -> "audio/wav";
            default -> "audio/mpeg";
        };
    }
}
