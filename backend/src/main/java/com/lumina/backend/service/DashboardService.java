package com.lumina.backend.service;

import com.lumina.backend.dto.DashboardDto;
import com.lumina.backend.dto.EvenementDto;
import com.lumina.backend.dto.RdvDto;
import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.entity.EvenementParcours;
import com.lumina.backend.entity.ProfilPatiente;
import com.lumina.backend.entity.RendezVous;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/** Ecran "Vue d'ensemble" : lecture seule, tout est filtre sur la patiente du jeton. */
@ApplicationScoped
public class DashboardService {

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Transactional
    public DashboardDto construire(Long pid) {
        ProfilPatiente pr = em.find(ProfilPatiente.class, pid);
        if (pr == null) {
            throw new ApiException(401, "Compte indisponible");
        }
        ZoneId zone = Outils.zone(pr.fuseauHoraire);
        LocalDate aujourdhui = LocalDate.now(zone);
        OffsetDateTime maintenant = OffsetDateTime.now();

        DashboardDto d = new DashboardDto();
        d.patiente = new DashboardDto.Identite();
        d.patiente.prenom = pr.prenom;
        d.patiente.nom = pr.nom;
        d.patiente.langue = pr.langue;

        d.prochainsRendezVous = em.createQuery(
                "SELECT r FROM RendezVous r WHERE r.patienteId = :pid AND r.statut = 'prevu' "
                        + "AND r.dateHeure >= :maintenant ORDER BY r.dateHeure ASC, r.id ASC", RendezVous.class)
                .setParameter("pid", pid).setParameter("maintenant", maintenant)
                .setMaxResults(3).getResultList().stream().map(RdvDto::de).toList();

        d.derniersSymptomes = em.createQuery(
                "SELECT s FROM Symptome s WHERE s.patienteId = :pid "
                        + "ORDER BY s.dateObservation DESC, s.id DESC", Symptome.class)
                .setParameter("pid", pid).setMaxResults(5)
                .getResultList().stream().map(SymptomeDto::de).toList();

        d.prochainEvenement = unEvenement(pid, aujourdhui,
                "e.dateEvenement >= :aujourdhui ORDER BY e.dateEvenement ASC, e.id ASC");
        d.dernierEvenement = unEvenement(pid, aujourdhui,
                "e.dateEvenement < :aujourdhui ORDER BY e.dateEvenement DESC, e.id DESC");

        Object[] ligne = (Object[]) em.createQuery(
                "SELECT count(s), avg(s.intensite) FROM Symptome s "
                        + "WHERE s.patienteId = :pid AND s.dateObservation >= :depuis", Object[].class)
                .setParameter("pid", pid).setParameter("depuis", maintenant.minusDays(7))
                .getSingleResult();
        d.symptomes7Jours = new DashboardDto.ResumeSymptomes();
        d.symptomes7Jours.nombre = ((Number) ligne[0]).longValue();
        d.symptomes7Jours.intensiteMoyenne =
                ligne[1] == null ? null : Math.round(((Number) ligne[1]).doubleValue() * 10.0) / 10.0;

        d.notificationsNonLues = ((Number) em.createNativeQuery(
                "SELECT count(*) FROM notification WHERE patiente_id = ?1 AND NOT lue "
                        + "AND statut IN ('envoyee','echec')")
                .setParameter(1, pid).getSingleResult()).intValue();

        List<?> messages = em.createNativeQuery(
                "SELECT texte FROM message_motivation WHERE actif AND langue = ?1 ORDER BY random() LIMIT 1")
                .setParameter(1, pr.langue).getResultList();
        d.messageMotivation = messages.isEmpty() ? null : (String) messages.get(0);
        return d;
    }

    private EvenementDto unEvenement(Long pid, LocalDate aujourdhui, String finRequete) {
        List<EvenementParcours> liste = em.createQuery(
                "SELECT e FROM EvenementParcours e WHERE e.patienteId = :pid AND " + finRequete, EvenementParcours.class)
                .setParameter("pid", pid).setParameter("aujourdhui", aujourdhui)
                .setMaxResults(1).getResultList();
        return liste.isEmpty() ? null : EvenementDto.de(liste.get(0), aujourdhui);
    }
}
