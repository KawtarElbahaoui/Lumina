package com.lumina.backend.service;

import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.dto.ZoneResumeDto;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Carte corporelle : elle LOCALISE des ressentis saisis par la patiente. Elle ne detecte
 * aucune anomalie et n'interprete rien (regle du cahier des charges).
 */
@ApplicationScoped
public class CarteService {

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    /** Les 12 zones, avec pour chacune le nombre de ressentis et l'intensite sur la periode demandee. */
    @Transactional
    public List<ZoneResumeDto> resume(Long pid, String du, String au) {
        LocalDate debut = Outils.date(du, "du");
        LocalDate fin = Outils.date(au, "au");
        ZoneId zone = profils.zoneDe(pid);

        StringBuilder jpql = new StringBuilder("SELECT s.zoneCorporelleId, count(s), avg(s.intensite), max(s.intensite), "
                + "max(s.dateObservation) FROM Symptome s WHERE s.patienteId = :pid AND s.zoneCorporelleId IS NOT NULL");
        if (debut != null) {
            jpql.append(" AND s.dateObservation >= :debut");
        }
        if (fin != null) {
            jpql.append(" AND s.dateObservation < :finExclue");
        }
        jpql.append(" GROUP BY s.zoneCorporelleId");
        var q = em.createQuery(jpql.toString(), Object[].class).setParameter("pid", pid);
        if (debut != null) {
            q.setParameter("debut", debut.atStartOfDay(zone).toOffsetDateTime());
        }
        if (fin != null) {
            q.setParameter("finExclue", fin.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
        }
        Map<Integer, Object[]> parZone = new HashMap<>();
        for (Object[] ligne : q.getResultList()) {
            parZone.put(((Number) ligne[0]).intValue(), ligne);
        }

        return em.createQuery("SELECT z FROM ZoneCorporelle z ORDER BY z.id", ZoneCorporelle.class).getResultList()
                .stream().map(z -> {
                    ZoneResumeDto d = new ZoneResumeDto();
                    d.zoneId = z.id;
                    d.code = z.code;
                    d.libelleFr = z.libelleFr;
                    d.libelleAr = z.libelleAr;
                    Object[] l = parZone.get(z.id.intValue());
                    if (l != null) {
                        d.nombre = ((Number) l[1]).longValue();
                        d.intensiteMoyenne = l[2] == null ? null : Math.round(((Number) l[2]).doubleValue() * 10.0) / 10.0;
                        d.intensiteMax = l[3] == null ? null : ((Number) l[3]).shortValue();
                        d.dernierRessenti = enDate(l[4]);
                    }
                    return d;
                }).toList();
    }

    /** Les derniers ressentis de la patiente dans une zone (le plus recent d'abord). */
    @Transactional
    public List<SymptomeDto> ressentisDeZone(Long pid, int zoneId, int limit) {
        Outils.verifierPagination(limit, 0);
        if (em.find(ZoneCorporelle.class, (short) zoneId) == null) {
            throw new ApiException(404, "Zone corporelle inconnue");
        }
        TypedQuery<Symptome> q = em.createQuery("SELECT s FROM Symptome s WHERE s.patienteId = :pid "
                + "AND s.zoneCorporelleId = :zone ORDER BY s.dateObservation DESC, s.id DESC", Symptome.class);
        return q.setParameter("pid", pid).setParameter("zone", (short) zoneId).setMaxResults(limit)
                .getResultList().stream().map(SymptomeDto::de).toList();
    }

    private static OffsetDateTime enDate(Object o) {
        if (o instanceof OffsetDateTime d) {
            return d;
        }
        if (o instanceof Instant i) {
            return i.atOffset(ZoneOffset.UTC);
        }
        return null;
    }
}
