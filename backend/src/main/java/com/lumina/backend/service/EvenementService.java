package com.lumina.backend.service;

import com.lumina.backend.dto.EvenementDto;
import com.lumina.backend.dto.EvenementRequest;
import com.lumina.backend.entity.EvenementParcours;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class EvenementService {
    private static final Set<String> TYPES =
            Set.of("examen", "consultation", "seance_traitement", "hospitalisation", "suivi", "autre");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    /** Ordre chronologique : le plus ancien d'abord. statut = passe | a_venir (facultatif). */
    @Transactional
    public List<EvenementDto> lister(Long pid, String du, String au, String type, String statut, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        LocalDate debut = Outils.date(du, "du");
        LocalDate fin = Outils.date(au, "au");
        boolean filtreType = type != null && !type.isBlank();
        boolean filtreStatut = statut != null && !statut.isBlank();
        if (filtreType && !TYPES.contains(type)) {
            throw new ApiException(400, "type inconnu");
        }
        if (filtreStatut && !statut.equals("passe") && !statut.equals("a_venir")) {
            throw new ApiException(400, "statut : passe ou a_venir");
        }
        LocalDate aujourdhui = LocalDate.now(profils.zoneDe(pid));

        StringBuilder jpql = new StringBuilder("SELECT e FROM EvenementParcours e WHERE e.patienteId = :pid");
        if (debut != null) {
            jpql.append(" AND e.dateEvenement >= :debut");
        }
        if (fin != null) {
            jpql.append(" AND e.dateEvenement <= :fin");
        }
        if (filtreType) {
            jpql.append(" AND e.type = :type");
        }
        if (filtreStatut) {
            jpql.append(statut.equals("passe") ? " AND e.dateEvenement < :aujourdhui" : " AND e.dateEvenement >= :aujourdhui");
        }
        jpql.append(" ORDER BY e.dateEvenement ASC, e.id ASC");

        TypedQuery<EvenementParcours> q = em.createQuery(jpql.toString(), EvenementParcours.class).setParameter("pid", pid);
        if (debut != null) {
            q.setParameter("debut", debut);
        }
        if (fin != null) {
            q.setParameter("fin", fin);
        }
        if (filtreType) {
            q.setParameter("type", type);
        }
        if (filtreStatut) {
            q.setParameter("aujourdhui", aujourdhui);
        }
        return q.setFirstResult(offset).setMaxResults(limit).getResultList()
                .stream().map(e -> EvenementDto.de(e, aujourdhui)).toList();
    }

    @Transactional
    public EvenementDto lire(Long pid, Long id) {
        return EvenementDto.de(trouver(pid, id), LocalDate.now(profils.zoneDe(pid)));
    }

    @Transactional
    public EvenementDto creer(Long pid, EvenementRequest r) {
        EvenementParcours e = new EvenementParcours();
        e.patienteId = pid;
        appliquer(e, r);
        em.persist(e);
        em.flush();
        return EvenementDto.de(e, LocalDate.now(profils.zoneDe(pid)));
    }

    @Transactional
    public EvenementDto modifier(Long pid, Long id, EvenementRequest r) {
        EvenementParcours e = trouver(pid, id);
        appliquer(e, r);
        return EvenementDto.de(e, LocalDate.now(profils.zoneDe(pid)));
    }

    /** Les rendez-vous et documents lies gardent leur ligne : la base remet simplement evenement_id a vide. */
    @Transactional
    public void supprimer(Long pid, Long id) {
        em.remove(trouver(pid, id));
    }

    private EvenementParcours trouver(Long pid, Long id) {
        EvenementParcours e = em.find(EvenementParcours.class, id);
        if (e == null || !e.patienteId.equals(pid)) {
            throw new ApiException(404, "Evenement introuvable");
        }
        return e;
    }

    private void appliquer(EvenementParcours e, EvenementRequest r) {
        e.type = r.type;
        e.dateEvenement = r.dateEvenement;
        e.titre = r.titre.trim();
        e.description = Outils.nettoyer(r.description);
    }
}
