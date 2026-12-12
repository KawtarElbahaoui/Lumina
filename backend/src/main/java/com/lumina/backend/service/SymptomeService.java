package com.lumina.backend.service;

import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.dto.SymptomeRequest;
import com.lumina.backend.dto.ZoneDto;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.entity.ZoneCorporelle;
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

@ApplicationScoped
public class SymptomeService {
    private static final Set<String> TYPES = Set.of("fatigue", "douleur", "nausee", "sommeil", "autre");

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    @Transactional
    public List<SymptomeDto> lister(Long pid, String du, String au, String type, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        LocalDate debut = Outils.date(du, "du");
        LocalDate fin = Outils.date(au, "au");
        if (type != null && !type.isBlank() && !TYPES.contains(type)) {
            throw new ApiException(400, "type inconnu : fatigue, douleur, nausee, sommeil ou autre");
        }
        ZoneId zone = profils.zoneDe(pid);

        StringBuilder jpql = new StringBuilder("SELECT s FROM Symptome s WHERE s.patienteId = :pid");
        if (debut != null) {
            jpql.append(" AND s.dateObservation >= :debut");
        }
        if (fin != null) {
            jpql.append(" AND s.dateObservation < :finExclue");
        }
        if (type != null && !type.isBlank()) {
            jpql.append(" AND s.typeSymptome = :type");
        }
        jpql.append(" ORDER BY s.dateObservation DESC, s.id DESC");

        TypedQuery<Symptome> q = em.createQuery(jpql.toString(), Symptome.class).setParameter("pid", pid);
        if (debut != null) {
            q.setParameter("debut", debut.atStartOfDay(zone).toOffsetDateTime());
        }
        if (fin != null) {
            q.setParameter("finExclue", fin.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
        }
        if (type != null && !type.isBlank()) {
            q.setParameter("type", type);
        }
        return q.setFirstResult(offset).setMaxResults(limit).getResultList()
                .stream().map(SymptomeDto::de).toList();
    }

    @Transactional
    public SymptomeDto lire(Long pid, Long id) {
        return SymptomeDto.de(trouver(pid, id));
    }

    @Transactional
    public SymptomeDto creer(Long pid, SymptomeRequest r) {
        Symptome s = new Symptome();
        s.patienteId = pid;
        appliquer(s, r);
        em.persist(s);
        em.flush();
        return SymptomeDto.de(s);
    }

    @Transactional
    public SymptomeDto modifier(Long pid, Long id, SymptomeRequest r) {
        Symptome s = trouver(pid, id);
        appliquer(s, r);
        return SymptomeDto.de(s);
    }

    @Transactional
    public void supprimer(Long pid, Long id) {
        em.remove(trouver(pid, id));
    }

    @Transactional
    public List<ZoneDto> zones() {
        return em.createQuery("SELECT z FROM ZoneCorporelle z ORDER BY z.id", ZoneCorporelle.class)
                .getResultList().stream().map(ZoneDto::de).toList();
    }

    /** Une patiente ne voit que ses symptomes : un symptome d'une autre repond 404, comme s'il n'existait pas. */
    private Symptome trouver(Long pid, Long id) {
        Symptome s = em.find(Symptome.class, id);
        if (s == null || !s.patienteId.equals(pid)) {
            throw new ApiException(404, "Symptome introuvable");
        }
        return s;
    }

    private void appliquer(Symptome s, SymptomeRequest r) {
        OffsetDateTime date = r.dateObservation != null ? r.dateObservation : OffsetDateTime.now();
        if (date.isAfter(OffsetDateTime.now().plusMinutes(5))) {
            throw new ApiException(400, "dateObservation ne peut pas etre dans le futur");
        }
        String autre = Outils.nettoyer(r.typeAutre);
        if ("autre".equals(r.typeSymptome)) {
            if (autre == null) {
                throw new ApiException(400, "typeAutre est obligatoire quand typeSymptome vaut autre");
            }
        } else {
            autre = null;
        }
        Short zone = null;
        if (r.zoneCorporelleId != null) {
            zone = r.zoneCorporelleId.shortValue();
            if (em.find(ZoneCorporelle.class, zone) == null) {
                throw new ApiException(400, "Zone corporelle inconnue");
            }
        }
        s.dateObservation = date;
        s.typeSymptome = r.typeSymptome;
        s.typeAutre = autre;
        s.intensite = r.intensite == null ? null : r.intensite.shortValue();
        s.dureeMinutes = r.dureeMinutes;
        s.commentaire = Outils.nettoyer(r.commentaire);
        s.zoneCorporelleId = zone;
        s.sourceSaisie = r.sourceSaisie != null ? r.sourceSaisie : "manuel";
        s.enCours = Boolean.TRUE.equals(r.enCours);
    }
}
