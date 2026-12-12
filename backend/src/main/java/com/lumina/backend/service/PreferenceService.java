package com.lumina.backend.service;

import com.lumina.backend.dto.PreferenceDto;
import com.lumina.backend.dto.PreferenceRequest;
import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Preferences de notification : activer/desactiver chaque categorie, frequence, delai du rappel de rendez-vous. */
@ApplicationScoped
public class PreferenceService {
    public static final List<String> CATEGORIES =
            List.of("motivation", "rappel_rdv", "rappel_medicament", "evenement_association", "offre");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Transactional
    @SuppressWarnings("unchecked")
    public List<PreferenceDto> lister(Long pid) {
        completer(pid);
        List<Object[]> l = em.createNativeQuery(
                "SELECT categorie, active, frequence, delai_rappel_heures FROM preference_notification WHERE patiente_id = ?1")
                .setParameter(1, pid).getResultList();
        List<PreferenceDto> res = l.stream()
                .map(r -> PreferenceDto.de((String) r[0], (Boolean) r[1], (String) r[2], ((Number) r[3]).intValue()))
                .collect(Collectors.toCollection(ArrayList::new));
        res.sort((a, b) -> Integer.compare(CATEGORIES.indexOf(a.categorie), CATEGORIES.indexOf(b.categorie)));
        return res;
    }

    @Transactional
    public PreferenceDto modifier(Long pid, String categorie, PreferenceRequest r) {
        if (!CATEGORIES.contains(categorie)) {
            throw new ApiException(404, "Categorie inconnue");
        }
        if (r.delaiRappelHeures != null && (r.delaiRappelHeures < 0 || r.delaiRappelHeures > 168)) {
            throw new ApiException(400, "delaiRappelHeures : entre 0 et 168");
        }
        completer(pid);
        StringBuilder sql = new StringBuilder("UPDATE preference_notification SET categorie = categorie");
        List<Object> params = new ArrayList<>();
        if (r.active != null) {
            params.add(r.active);
            sql.append(", active = ?").append(params.size() + 2);
        }
        if (r.frequence != null) {
            params.add(r.frequence);
            sql.append(", frequence = ?").append(params.size() + 2);
        }
        if (r.delaiRappelHeures != null) {
            params.add(r.delaiRappelHeures.shortValue());
            sql.append(", delai_rappel_heures = ?").append(params.size() + 2);
        }
        sql.append(" WHERE patiente_id = ?1 AND categorie = ?2");
        var q = em.createNativeQuery(sql.toString()).setParameter(1, pid).setParameter(2, categorie);
        for (int i = 0; i < params.size(); i++) {
            q.setParameter(i + 3, params.get(i));
        }
        q.executeUpdate();

        if ("rappel_rdv".equals(categorie) && (r.active != null || r.delaiRappelHeures != null)) {
            // Le declencheur de la base recalcule le rappel quand "titre" figure dans le UPDATE (valeur inchangee).
            em.createNativeQuery("UPDATE rendez_vous SET titre = titre WHERE patiente_id = ?1 AND statut = 'prevu' AND date_heure > now()")
                    .setParameter(1, pid).executeUpdate();
        }
        return lister(pid).stream().filter(p -> p.categorie.equals(categorie)).findFirst().orElseThrow();
    }

    /** Cree les lignes manquantes (valeurs par defaut de la base). */
    private void completer(Long pid) {
        em.createNativeQuery("INSERT INTO preference_notification (patiente_id, categorie) "
                + "SELECT CAST(?1 AS bigint), c FROM unnest(CAST(?2 AS text[])) AS c "
                + "ON CONFLICT (patiente_id, categorie) DO NOTHING")
                .setParameter(1, pid).setParameter(2, "{" + String.join(",", CATEGORIES) + "}").executeUpdate();
    }
}
