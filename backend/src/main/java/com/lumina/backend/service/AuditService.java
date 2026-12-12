package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

/** Ecrit dans journal_audit. Ne jamais y mettre de texte medical : seulement l'action et l'identifiant. */
@ApplicationScoped
public class AuditService {

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Transactional
    public void noter(Long patienteId, String action, String entite, Long entiteId) {
        if (entiteId == null) {
            em.createNativeQuery("INSERT INTO journal_audit (patiente_id, action, entite) VALUES (?1, ?2, ?3)")
                    .setParameter(1, patienteId).setParameter(2, action).setParameter(3, entite).executeUpdate();
        } else {
            em.createNativeQuery("INSERT INTO journal_audit (patiente_id, action, entite, entite_id) VALUES (?1, ?2, ?3, ?4)")
                    .setParameter(1, patienteId).setParameter(2, action).setParameter(3, entite)
                    .setParameter(4, entiteId).executeUpdate();
        }
    }
}
