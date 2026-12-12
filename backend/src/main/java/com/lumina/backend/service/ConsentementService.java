package com.lumina.backend.service;

import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Le dernier choix de la patiente pour un type de consentement fait foi. */
@ApplicationScoped
public class ConsentementService {
    /** cgu et donnees_sante sont donnes a l'inscription et ne se modifient pas ici. */
    public static final List<String> MODIFIABLES =
            List.of("transcription_vocale", "ocr", "assistant_ia", "notifications_push", "geolocalisation");
    private static final List<String> TOUS =
            List.of("cgu", "donnees_sante", "transcription_vocale", "ocr", "assistant_ia", "notifications_push", "geolocalisation");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Transactional
    public boolean accorde(Long pid, String type) {
        Number n = (Number) em.createNativeQuery(
                "SELECT count(*) FROM (SELECT accorde, date_revocation FROM consentement "
                        + "WHERE patiente_id = ?1 AND type = ?2 ORDER BY date_decision DESC, id DESC LIMIT 1) d "
                        + "WHERE d.accorde AND d.date_revocation IS NULL")
                .setParameter(1, pid).setParameter(2, type).getSingleResult();
        return n.intValue() > 0;
    }

    @Transactional
    public Map<String, Boolean> etat(Long pid) {
        Map<String, Boolean> m = new LinkedHashMap<>();
        for (String type : TOUS) {
            m.put(type, accorde(pid, type));
        }
        return m;
    }

    @Transactional
    public boolean enregistrer(Long pid, String type, boolean accorde) {
        if (!MODIFIABLES.contains(type)) {
            throw new ApiException(400, "Consentement inconnu ou non modifiable : " + type);
        }
        boolean actuel = accorde(pid, type);
        if (actuel == accorde) {
            return accorde;
        }
        if (!accorde) {
            em.createNativeQuery("UPDATE consentement SET date_revocation = now() "
                    + "WHERE patiente_id = ?1 AND type = ?2 AND accorde AND date_revocation IS NULL")
                    .setParameter(1, pid).setParameter(2, type).executeUpdate();
        }
        em.createNativeQuery("INSERT INTO consentement (patiente_id, type, accorde, version_texte) VALUES (?1, ?2, ?3, 'v1')")
                .setParameter(1, pid).setParameter(2, type).setParameter(3, accorde).executeUpdate();
        return accorde;
    }
}
