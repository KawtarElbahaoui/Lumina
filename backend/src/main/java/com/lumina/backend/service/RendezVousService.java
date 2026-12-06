package com.lumina.backend.service;

import com.lumina.backend.dto.RdvDto;
import com.lumina.backend.dto.RdvRequest;
import com.lumina.backend.entity.EvenementParcours;
import com.lumina.backend.entity.RendezVous;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

/**
 * Le rappel de rendez-vous (table notification) est cree par la base elle-meme (trigger
 * trg_rdv_rappel) a chaque creation ou modification : le backend n'a rien a faire.
 */
@ApplicationScoped
public class RendezVousService {
    private static final Set<String> STATUTS = Set.of("prevu", "effectue", "annule");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    /** Ordre chronologique. aVenir=true : rendez-vous "prevu" a partir de maintenant. */
    @Transactional
    public List<RdvDto> lister(Long pid, String du, String au, String statut, boolean aVenir, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        LocalDate debut = Outils.date(du, "du");
        LocalDate fin = Outils.date(au, "au");
        boolean filtreStatut = statut != null && !statut.isBlank();
        if (filtreStatut && !STATUTS.contains(statut)) {
            throw new ApiException(400, "statut : prevu, effectue ou annule");
        }
        ZoneId zone = profils.zoneDe(pid);

        StringBuilder jpql = new StringBuilder("SELECT r FROM RendezVous r WHERE r.patienteId = :pid");
        if (debut != null) {
            jpql.append(" AND r.dateHeure >= :debut");
        }
        if (fin != null) {
            jpql.append(" AND r.dateHeure < :finExclue");
        }
        if (filtreStatut) {
            jpql.append(" AND r.statut = :statut");
        }
        if (aVenir) {
            jpql.append(" AND r.statut = 'prevu' AND r.dateHeure >= :maintenant");
        }
        jpql.append(" ORDER BY r.dateHeure ASC, r.id ASC");

        TypedQuery<RendezVous> q = em.createQuery(jpql.toString(), RendezVous.class).setParameter("pid", pid);
        if (debut != null) {
            q.setParameter("debut", debut.atStartOfDay(zone).toOffsetDateTime());
        }
        if (fin != null) {
            q.setParameter("finExclue", fin.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
        }
        if (filtreStatut) {
            q.setParameter("statut", statut);
        }
        if (aVenir) {
            q.setParameter("maintenant", OffsetDateTime.now());
        }
        return q.setFirstResult(offset).setMaxResults(limit).getResultList()
                .stream().map(RdvDto::de).toList();
    }

    @Transactional
    public RdvDto lire(Long pid, Long id) {
        return RdvDto.de(trouver(pid, id));
    }

    @Transactional
    public RdvDto creer(Long pid, RdvRequest r) {
        RendezVous rdv = new RendezVous();
        rdv.patienteId = pid;
        appliquer(rdv, pid, r);
        em.persist(rdv);
        em.flush();
        return RdvDto.de(rdv);
    }

    @Transactional
    public RdvDto modifier(Long pid, Long id, RdvRequest r) {
        RendezVous rdv = trouver(pid, id);
        appliquer(rdv, pid, r);
        em.flush();
        return RdvDto.de(rdv);
    }

    @Transactional
    public void supprimer(Long pid, Long id) {
        em.remove(trouver(pid, id));
    }

    private RendezVous trouver(Long pid, Long id) {
        RendezVous rdv = em.find(RendezVous.class, id);
        if (rdv == null || !rdv.patienteId.equals(pid)) {
            throw new ApiException(404, "Rendez-vous introuvable");
        }
        return rdv;
    }

    private void appliquer(RendezVous rdv, Long pid, RdvRequest r) {
        if (r.evenementId != null) {
            EvenementParcours e = em.find(EvenementParcours.class, r.evenementId);
            if (e == null || !e.patienteId.equals(pid)) {
                throw new ApiException(400, "evenementId inconnu");
            }
        }
        rdv.evenementId = r.evenementId;
        rdv.titre = r.titre.trim();
        rdv.dateHeure = r.dateHeure;
        rdv.lieu = Outils.nettoyer(r.lieu);
        rdv.professionnel = Outils.nettoyer(r.professionnel);
        rdv.specialite = Outils.nettoyer(r.specialite);
        rdv.notes = Outils.nettoyer(r.notes);
        rdv.statut = r.statut != null ? r.statut : "prevu";
        rdv.rappelActif = r.rappelActif == null || r.rappelActif;
    }
}
