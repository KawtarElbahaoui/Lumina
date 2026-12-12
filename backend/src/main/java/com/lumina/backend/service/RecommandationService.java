package com.lumina.backend.service;

import com.lumina.backend.dto.RecommandationDto;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import com.lumina.backend.util.Sql;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.stream.Collectors;

/**
 * "Mes recommandations" : une seule liste, qui melange
 *  - le contenu verifie (vue v_recommandations : source fiable, non expire, hors offres commerciales) et
 *  - les evenements trouves sur le web (table evenement_web, non verifies, toujours etiquetes "web").
 * Rien n'est filtre par zone : la ville et la region du PROFIL de la patiente servent uniquement au classement
 * (meme ville, puis meme region, puis le reste). Les evenements deja passes sont places en fin de liste.
 */
@ApplicationScoped
public class RecommandationService {
    public static final List<String> CATEGORIES = List.of("medecin_specialiste", "association", "table_ronde",
            "evenement", "conference", "atelier", "journee_sensibilisation");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    RechercheWebStockage zones;

    @Transactional
    @SuppressWarnings("unchecked")
    public List<RecommandationDto> lister(long patienteId, String categorie, String q, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        String cat = Outils.nettoyer(categorie);
        if (cat != null && !CATEGORIES.contains(cat)) {
            throw new ApiException(400, "Categorie inconnue");
        }
        String[] zone = zones.zoneDe(patienteId);
        String v = zone[0].trim(), r = zone[1].trim(), t = nz(q);
        String rang = "CASE WHEN ?1 <> '' AND lower(x.ville) = lower(?1) THEN 0 "
                + "WHEN ?2 <> '' AND lower(x.region) = lower(?2) THEN 1 ELSE 2 END";
        List<Object[]> l = em.createNativeQuery(
                "SELECT x.id, x.categorie, x.titre, x.contenu, x.specialite, x.conditions, x.lien, x.coordonnees, x.adresse, "
                        + "x.ville, x.region, " + Sql.iso("x.dd") + ", " + Sql.iso("x.df") + ", " + Sql.iso("x.dm") + ", x.source, x.origine, "
                        + rang + " AS zone, x.image FROM ("
                        + " SELECT c.id, c.categorie, c.titre, c.contenu, c.specialite, c.conditions, "
                        + "  CASE WHEN c.lien_officiel ~* '^https?://' THEN c.lien_officiel END AS lien, "
                        + "  c.coordonnees, c.adresse, c.ville, c.region, c.date_debut AS dd, c.date_fin AS df, "
                        + "  c.date_mise_a_jour AS dm, s.nom AS source, 'verifie' AS origine, CAST(NULL AS varchar) AS image "
                        + " FROM v_recommandations c JOIN source_externe s ON s.id = c.source_id "
                        + " WHERE (?3 = '' OR c.categorie = ?3) "
                        + "  AND (?4 = '' OR c.titre ILIKE '%' || ?4 || '%' OR c.contenu ILIKE '%' || ?4 || '%' OR c.specialite ILIKE '%' || ?4 || '%') "
                        + " UNION ALL "
                        + " SELECT w.id, w.categorie, w.titre, w.extrait, NULL, NULL, w.lien, NULL, NULL, w.ville, w.region, "
                        + "  CAST(w.date_evenement AS timestamptz), NULL, w.date_trouve, w.domaine, 'web', w.image_url "
                        + " FROM evenement_web w "
                        + " WHERE (?3 = '' OR w.categorie = ?3) "
                        + "  AND (?4 = '' OR w.titre ILIKE '%' || ?4 || '%' OR w.extrait ILIKE '%' || ?4 || '%') "
                        + ") x "
                        + "ORDER BY CASE WHEN x.origine = 'web' AND x.dd IS NOT NULL AND x.dd < now() THEN 1 ELSE 0 END, "
                        + rang + ", "
                        + "CASE WHEN x.dd IS NULL THEN 1 ELSE 0 END, x.dd ASC, x.dm DESC, x.id DESC")
                .setParameter(1, v).setParameter(2, r).setParameter(3, cat == null ? "" : cat).setParameter(4, t)
                .setFirstResult(offset).setMaxResults(limit).getResultList();
        return l.stream().map(RecommandationDto::de).collect(Collectors.toList());
    }

    private static String nz(String s) {
        String n = Outils.nettoyer(s);
        return n == null ? "" : n;
    }
}
