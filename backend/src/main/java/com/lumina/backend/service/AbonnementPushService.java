package com.lumina.backend.service;

import com.lumina.backend.dto.AbonnementRequest;
import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;

/** Abonnements Web Push. Il faut l'autorisation explicite (consentement notifications_push) ; sans elle, rien n'est enregistre. */
@ApplicationScoped
public class AbonnementPushService {

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ConsentementService consentements;

    @Inject
    AuditService audit;

    @Transactional
    public void abonner(Long pid, AbonnementRequest r, String userAgent) {
        if (!consentements.accorde(pid, "notifications_push")) {
            throw new ApiException(403, "Autorisez d'abord les notifications dans vos parametres");
        }
        if (!r.endpoint.startsWith("https://")) {
            throw new ApiException(400, "endpoint invalide");
        }
        String ua = userAgent == null ? "" : userAgent.substring(0, Math.min(255, userAgent.length()));
        // Un meme navigateur ne peut appartenir qu'a une patiente : l'abonnement est reattribue a la derniere connectee.
        em.createNativeQuery("INSERT INTO abonnement_push (patiente_id, endpoint, cle_p256dh, cle_auth, user_agent, actif) "
                + "VALUES (?1, ?2, ?3, ?4, NULLIF(?5, ''), TRUE) "
                + "ON CONFLICT (endpoint) DO UPDATE SET patiente_id = EXCLUDED.patiente_id, cle_p256dh = EXCLUDED.cle_p256dh, "
                + "cle_auth = EXCLUDED.cle_auth, user_agent = EXCLUDED.user_agent, actif = TRUE")
                .setParameter(1, pid).setParameter(2, r.endpoint).setParameter(3, r.p256dh).setParameter(4, r.auth)
                .setParameter(5, ua).executeUpdate();
        audit.noter(pid, "PUSH_ABONNEMENT", "abonnement_push", null);
    }

    @Transactional
    public void retirer(Long pid, String endpoint) {
        em.createNativeQuery("DELETE FROM abonnement_push WHERE patiente_id = ?1 AND endpoint = ?2")
                .setParameter(1, pid).setParameter(2, endpoint).executeUpdate();
        audit.noter(pid, "PUSH_DESABONNEMENT", "abonnement_push", null);
    }

    /** Appele quand la patiente retire son autorisation. */
    @Transactional
    public void desactiverTout(Long pid) {
        em.createNativeQuery("UPDATE abonnement_push SET actif = FALSE WHERE patiente_id = ?1")
                .setParameter(1, pid).executeUpdate();
    }

    @Transactional
    public boolean aUnAbonnementActif(Long pid) {
        return ((Number) em.createNativeQuery("SELECT count(*) FROM abonnement_push WHERE patiente_id = ?1 AND actif")
                .setParameter(1, pid).getSingleResult()).intValue() > 0;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public List<Object[]> actifs(Long pid) {
        return em.createNativeQuery("SELECT id, endpoint, cle_p256dh, cle_auth FROM abonnement_push WHERE patiente_id = ?1 AND actif")
                .setParameter(1, pid).getResultList();
    }

    @Transactional
    public void desactiver(Long abonnementId) {
        em.createNativeQuery("UPDATE abonnement_push SET actif = FALSE WHERE id = ?1").setParameter(1, abonnementId).executeUpdate();
    }
}
