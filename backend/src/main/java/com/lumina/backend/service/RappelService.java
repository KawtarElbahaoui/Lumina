package com.lumina.backend.service;

import com.lumina.backend.dto.RappelDto;
import com.lumina.backend.dto.RappelRequest;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Rappels de medicaments saisis par la patiente. Aucune dose n'est stockee ni deduite :
 * l'application ne prescrit rien, elle rappelle seulement ce que la patiente a saisi.
 */
@ApplicationScoped
public class RappelService {
    private static final String COLONNES = "r.id, r.nom_medicament, array_to_string(r.jours_semaine, ','), "
            + "array_to_string(r.horaires, ','), CAST(r.date_debut AS text), CAST(r.date_fin AS text), r.statut, r.document_id";
    private static final int MAX_RAPPELS = 50;

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    AuditService audit;

    @Transactional
    @SuppressWarnings("unchecked")
    public List<RappelDto> lister(Long pid) {
        List<Object[]> l = em.createNativeQuery("SELECT " + COLONNES + " FROM rappel_medicament r WHERE r.patiente_id = ?1 "
                + "ORDER BY (r.statut = 'actif') DESC, lower(r.nom_medicament), r.id").setParameter(1, pid).getResultList();
        return l.stream().map(RappelDto::de).collect(Collectors.toList());
    }

    @Transactional
    public RappelDto lire(Long pid, Long id) {
        return charger(pid, id);
    }

    @Transactional
    public RappelDto creer(Long pid, RappelRequest r) {
        Valeurs v = verifier(pid, r);
        int nb = ((Number) em.createNativeQuery("SELECT count(*) FROM rappel_medicament WHERE patiente_id = ?1")
                .setParameter(1, pid).getSingleResult()).intValue();
        if (nb >= MAX_RAPPELS) {
            throw new ApiException(400, "Nombre maximal de rappels atteint (" + MAX_RAPPELS + ")");
        }
        em.createNativeQuery("INSERT INTO rappel_medicament (patiente_id, nom_medicament, jours_semaine, horaires, date_debut, date_fin, statut, document_id) "
                + "VALUES (?1, ?2, CAST(?3 AS smallint[]), CAST(?4 AS time[]), CAST(NULLIF(?5, '') AS date), CAST(NULLIF(?6, '') AS date), ?7, NULLIF(?8, 0))")
                .setParameter(1, pid).setParameter(2, v.nom).setParameter(3, v.jours).setParameter(4, v.horaires)
                .setParameter(5, v.debut).setParameter(6, v.fin).setParameter(7, v.statut).setParameter(8, v.documentId)
                .executeUpdate();
        Long id = ((Number) em.createNativeQuery("SELECT currval(pg_get_serial_sequence('rappel_medicament', 'id'))")
                .getSingleResult()).longValue();
        audit.noter(pid, "RAPPEL_MEDICAMENT_CREE", "rappel_medicament", id);
        confirmer(pid, id, v);
        return charger(pid, id);
    }

    @Transactional
    public RappelDto modifier(Long pid, Long id, RappelRequest r) {
        Valeurs v = verifier(pid, r);
        int n = em.createNativeQuery("UPDATE rappel_medicament SET nom_medicament = ?3, jours_semaine = CAST(?4 AS smallint[]), "
                + "horaires = CAST(?5 AS time[]), date_debut = CAST(NULLIF(?6, '') AS date), date_fin = CAST(NULLIF(?7, '') AS date), "
                + "statut = ?8, document_id = NULLIF(?9, 0) WHERE id = ?1 AND patiente_id = ?2")
                .setParameter(1, id).setParameter(2, pid).setParameter(3, v.nom).setParameter(4, v.jours).setParameter(5, v.horaires)
                .setParameter(6, v.debut).setParameter(7, v.fin).setParameter(8, v.statut).setParameter(9, v.documentId)
                .executeUpdate();
        if (n == 0) {
            throw new ApiException(404, "Rappel introuvable");
        }
        // Les echeances deja planifiees avec d'anciens horaires n'ont plus de sens : la tache les recree.
        em.createNativeQuery("UPDATE notification SET statut = 'annulee' WHERE rappel_medicament_id = ?1 AND patiente_id = ?2 AND statut = 'planifiee'")
                .setParameter(1, id).setParameter(2, pid).executeUpdate();
        audit.noter(pid, "RAPPEL_MEDICAMENT_MODIFIE", "rappel_medicament", id);
        return charger(pid, id);
    }

    @Transactional
    public void supprimer(Long pid, Long id) {
        int n = em.createNativeQuery("DELETE FROM rappel_medicament WHERE id = ?1 AND patiente_id = ?2")
                .setParameter(1, id).setParameter(2, pid).executeUpdate();
        if (n == 0) {
            throw new ApiException(404, "Rappel introuvable");
        }
        audit.noter(pid, "RAPPEL_MEDICAMENT_SUPPRIME", "rappel_medicament", id);
    }

    /** Notification immediate "rappel enregistre" : la patiente voit tout de suite que son rappel est pris en compte (aucune dose). */
    private void confirmer(Long pid, Long id, Valeurs v) {
        String heures = v.horaires.replace("{", "").replace("}", "").replace(",", ", ");
        em.createNativeQuery("INSERT INTO notification (patiente_id, categorie, titre, corps, rappel_medicament_id, lien, date_planifiee, date_envoi, statut) "
                + "SELECT p.id, 'rappel_medicament', "
                + "  CASE WHEN COALESCE(pp.langue,'fr') = 'fr' THEN 'Rappel enregistré' ELSE 'تم حفظ التذكير' END, "
                + "  CASE WHEN COALESCE(pp.langue,'fr') = 'fr' THEN CAST(?3 AS text) || ' : rappel à ' || CAST(?4 AS text) || '.' "
                + "       ELSE CAST(?3 AS text) || ' : تذكير في ' || CAST(?4 AS text) || '.' END, "
                + "  ?2, '/rappels', now(), now(), 'envoyee' "
                + "FROM patiente p LEFT JOIN profil_patiente pp ON pp.patiente_id = p.id "
                + "WHERE p.id = ?1 AND NOT EXISTS (SELECT 1 FROM preference_notification pn WHERE pn.patiente_id = p.id "
                + "  AND pn.categorie = 'rappel_medicament' AND NOT pn.active)")
                .setParameter(1, pid).setParameter(2, id).setParameter(3, v.nom).setParameter(4, heures).executeUpdate();
    }

    @SuppressWarnings("unchecked")
    private RappelDto charger(Long pid, Long id) {
        List<Object[]> l = em.createNativeQuery("SELECT " + COLONNES + " FROM rappel_medicament r WHERE r.id = ?1 AND r.patiente_id = ?2")
                .setParameter(1, id).setParameter(2, pid).getResultList();
        if (l.isEmpty()) {
            throw new ApiException(404, "Rappel introuvable");
        }
        return RappelDto.de(l.get(0));
    }

    private static final class Valeurs {
        String nom, jours, horaires, debut, fin, statut;
        long documentId;
    }

    private Valeurs verifier(Long pid, RappelRequest r) {
        Valeurs v = new Valeurs();
        v.nom = Outils.nettoyer(r.nomMedicament);
        if (v.nom == null) {
            throw new ApiException(400, "nomMedicament : obligatoire");
        }
        TreeSet<Integer> jours = new TreeSet<>();
        if (r.joursSemaine == null || r.joursSemaine.isEmpty()) {
            for (int i = 1; i <= 7; i++) {
                jours.add(i);
            }
        } else {
            for (Integer j : r.joursSemaine) {
                if (j == null || j < 1 || j > 7) {
                    throw new ApiException(400, "joursSemaine : valeurs de 1 (lundi) a 7 (dimanche)");
                }
                jours.add(j);
            }
        }
        v.jours = "{" + jours.stream().map(String::valueOf).collect(Collectors.joining(",")) + "}";

        if (r.horaires == null || r.horaires.isEmpty() || r.horaires.size() > 12) {
            throw new ApiException(400, "horaires : de 1 a 12 heures (format HH:mm)");
        }
        TreeSet<LocalTime> heures = new TreeSet<>();
        for (String h : r.horaires) {
            try {
                heures.add(LocalTime.parse(h == null ? "" : h.trim()));
            } catch (DateTimeParseException e) {
                throw new ApiException(400, "horaires : format HH:mm attendu");
            }
        }
        v.horaires = "{" + heures.stream().map(t -> t.toString().substring(0, 5)).collect(Collectors.joining(",")) + "}";

        LocalDate debut = Outils.date(r.dateDebut, "dateDebut");
        LocalDate fin = Outils.date(r.dateFin, "dateFin");
        if (debut != null && fin != null && fin.isBefore(debut)) {
            throw new ApiException(400, "dateFin doit etre apres dateDebut");
        }
        v.debut = debut == null ? "" : debut.toString();
        v.fin = fin == null ? "" : fin.toString();
        v.statut = r.statut == null ? "actif" : r.statut;

        v.documentId = 0L;
        if (r.documentId != null) {
            Number n = (Number) em.createNativeQuery("SELECT count(*) FROM document WHERE id = ?1 AND patiente_id = ?2")
                    .setParameter(1, r.documentId).setParameter(2, pid).getSingleResult();
            if (n.intValue() == 0) {
                throw new ApiException(404, "Document introuvable");
            }
            v.documentId = r.documentId;
        }
        return v;
    }
}
