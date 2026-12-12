package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;

/** Acces base de donnees pour les images de recommandations (le telechargement se fait hors transaction). */
@ApplicationScoped
public class ImageRecommandationStockage {

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    /** {type_mime, octets, echecRecent} ou null si on n'a encore rien essaye. */
    @Transactional
    @SuppressWarnings("unchecked")
    public Object[] lire(String origine, long id) {
        List<Object[]> l = em.createNativeQuery("SELECT type_mime, octets, (octets IS NULL AND date_maj > now() - interval '1 hour') "
                + "FROM image_recommandation WHERE origine = ?1 AND ref_id = ?2")
                .setParameter(1, origine).setParameter(2, id).getResultList();
        return l.isEmpty() ? null : l.get(0);
    }

    /** {adresse de la page, adresse d'image deja connue ou null}, ou null si la recommandation n'existe pas / n'a pas de lien. */
    @Transactional
    @SuppressWarnings("unchecked")
    public String[] source(String origine, long id) {
        String sql = "web".equals(origine)
                ? "SELECT lien, image_url FROM evenement_web WHERE id = ?1"
                : "SELECT CASE WHEN lien_officiel ~* '^https?://' THEN lien_officiel END, CAST(NULL AS varchar) FROM v_recommandations WHERE id = ?1";
        List<Object[]> l = em.createNativeQuery(sql).setParameter(1, id).getResultList();
        if (l.isEmpty() || l.get(0)[0] == null) {
            return null;
        }
        return new String[] {(String) l.get(0)[0], (String) l.get(0)[1]};
    }

    @Transactional
    public void enregistrer(String origine, long id, String mime, byte[] octets) {
        em.createNativeQuery("INSERT INTO image_recommandation (origine, ref_id, type_mime, octets, date_maj) VALUES (?1, ?2, ?3, ?4, now()) "
                + "ON CONFLICT (origine, ref_id) DO UPDATE SET type_mime = EXCLUDED.type_mime, octets = EXCLUDED.octets, date_maj = now()")
                .setParameter(1, origine).setParameter(2, id).setParameter(3, mime).setParameter(4, octets).executeUpdate();
    }

    @Transactional
    public void echec(String origine, long id) {
        em.createNativeQuery("INSERT INTO image_recommandation (origine, ref_id, date_maj) VALUES (?1, ?2, now()) "
                + "ON CONFLICT (origine, ref_id) DO UPDATE SET type_mime = NULL, octets = NULL, date_maj = now()")
                .setParameter(1, origine).setParameter(2, id).executeUpdate();
    }
}
