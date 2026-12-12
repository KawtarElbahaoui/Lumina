package com.lumina.backend.service;

import com.lumina.backend.dto.NotificationDto;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import com.lumina.backend.util.Sql;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Notifications de la patiente. Une notification "planifiee" n'est pas encore visible ; elle le devient
 * quand la tache planifiee l'a diffusee ("envoyee"), ou "echec" si le push a echoue : dans les deux cas
 * elle reste consultable dans l'application.
 */
@ApplicationScoped
public class NotificationService {
    static final String COLONNES = "n.id, n.categorie, n.titre, n.corps, n.contenu_externe_id, n.rendez_vous_id, "
            + "n.rappel_medicament_id, " + Sql.iso("n.date_planifiee") + ", " + Sql.iso("n.date_envoi") + ", n.statut, n.lue, "
            + "n.lien, n.nombre_rappels, " + Sql.iso("n.date_dernier_rappel");
    private static final String VISIBLES = "n.statut IN ('envoyee','echec')";

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    // ------------------------------------------------------------------ cote patiente

    @Transactional
    @SuppressWarnings("unchecked")
    public List<NotificationDto> lister(Long pid, boolean nonLuesSeulement, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        List<Object[]> lignes = em.createNativeQuery(
                "SELECT " + COLONNES + " FROM notification n WHERE n.patiente_id = ?1 AND " + VISIBLES
                        + (nonLuesSeulement ? " AND NOT n.lue" : "")
                        + " ORDER BY n.date_planifiee DESC, n.id DESC")
                .setParameter(1, pid).setFirstResult(offset).setMaxResults(limit).getResultList();
        return lignes.stream().map(NotificationDto::de).collect(Collectors.toList());
    }

    @Transactional
    public int compterNonLues(Long pid) {
        return ((Number) em.createNativeQuery(
                "SELECT count(*) FROM notification n WHERE n.patiente_id = ?1 AND NOT n.lue AND " + VISIBLES)
                .setParameter(1, pid).getSingleResult()).intValue();
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public NotificationDto marquerLue(Long pid, Long id) {
        int n = em.createNativeQuery(
                "UPDATE notification n SET lue = TRUE, date_lecture = COALESCE(n.date_lecture, now()) "
                        + "WHERE n.id = ?1 AND n.patiente_id = ?2 AND " + VISIBLES)
                .setParameter(1, id).setParameter(2, pid).executeUpdate();
        if (n == 0) {
            throw new ApiException(404, "Notification introuvable"); // aussi pour la notification d'une autre patiente
        }
        List<Object[]> l = em.createNativeQuery("SELECT " + COLONNES + " FROM notification n WHERE n.id = ?1 AND n.patiente_id = ?2")
                .setParameter(1, id).setParameter(2, pid).getResultList();
        return NotificationDto.de(l.get(0));
    }

    @Transactional
    public int toutMarquerLu(Long pid) {
        return em.createNativeQuery(
                "UPDATE notification n SET lue = TRUE, date_lecture = now() WHERE n.patiente_id = ?1 AND NOT n.lue AND " + VISIBLES)
                .setParameter(1, pid).executeUpdate();
    }

    // ------------------------------------------------------------------ creation et rappels des non lues

    /** Cree une notification visible tout de suite dans l'application (documents, parcours, suivi), dans la langue de la patiente. */
    @Transactional
    public void creer(Long pid, String categorie, String titreFr, String titreAr, String corpsFr, String corpsAr, String lien) {
        em.createNativeQuery(
                "INSERT INTO notification (patiente_id, categorie, titre, corps, lien, date_planifiee, date_envoi, statut) "
                        + "SELECT p.id, ?2, "
                        + "  CASE WHEN COALESCE(pp.langue, 'fr') = 'fr' THEN CAST(?3 AS text) ELSE CAST(?4 AS text) END, "
                        + "  CASE WHEN COALESCE(pp.langue, 'fr') = 'fr' THEN CAST(?5 AS text) ELSE CAST(?6 AS text) END, "
                        + "  NULLIF(CAST(?7 AS text), ''), now(), now(), 'envoyee' "
                        + "FROM patiente p LEFT JOIN profil_patiente pp ON pp.patiente_id = p.id WHERE p.id = ?1")
                .setParameter(1, pid).setParameter(2, categorie).setParameter(3, titreFr).setParameter(4, titreAr)
                .setParameter(5, corpsFr).setParameter(6, corpsAr).setParameter(7, lien == null ? "" : lien)
                .executeUpdate();
    }

    /**
     * Rappel des notifications restees non lues depuis N jours (3 par defaut, reglable par la patiente).
     * La notification d'origine est CONSERVEE : on y note seulement la date du rappel et le nombre de rappels.
     * Tout se fait dans UNE instruction qui verrouille les lignes (SKIP LOCKED) : meme si la tache tourne deux fois
     * en meme temps ou apres un redemarrage, une notification n'est jamais rappelee deux fois pour la meme echeance,
     * et jamais plus que "max_rappels" fois.
     * Seules les categories sans heure limite sont concernees (pas les rappels de rendez-vous ni de medicaments).
     */
    @Transactional
    @SuppressWarnings("unchecked")
    public List<Object[]> rappelerNonLues() {
        return em.createNativeQuery(
                "WITH cible AS ("
                        + " SELECT n.id FROM notification n "
                        + " LEFT JOIN reglage_rappel_non_lu r ON r.patiente_id = n.patiente_id "
                        + " WHERE n.statut IN ('envoyee','echec') AND NOT n.lue "
                        + "   AND n.categorie IN ('document','parcours','suivi','evenement_association') "
                        + "   AND n.nombre_rappels < COALESCE(r.max_rappels, 2) "
                        + "   AND COALESCE(n.date_dernier_rappel, n.date_envoi, n.date_planifiee) "
                        + "       <= now() - make_interval(days => COALESCE(r.delai_jours, 3)) "
                        + " ORDER BY n.id LIMIT 200 FOR UPDATE OF n SKIP LOCKED) "
                        + "UPDATE notification n SET nombre_rappels = n.nombre_rappels + 1, date_dernier_rappel = now() "
                        + "FROM cible WHERE n.id = cible.id "
                        + "RETURNING n.id, n.patiente_id, n.titre, "
                        + "  COALESCE((SELECT pp.langue FROM profil_patiente pp WHERE pp.patiente_id = n.patiente_id), 'fr')")
                .getResultList();
    }

    /** Une notification "suivi" si aucune declaration depuis 3 jours (au plus une par semaine, jamais si aucun suivi n'a jamais ete fait). */
    @Transactional
    public int genererRappelsSuivi() {
        return em.createNativeQuery(
                "INSERT INTO notification (patiente_id, categorie, titre, corps, lien, date_planifiee, date_envoi, statut) "
                        + "SELECT p.id, 'suivi', "
                        + "  CASE WHEN COALESCE(pp.langue,'fr') = 'fr' THEN 'Votre suivi vous attend' ELSE 'متابعتك في انتظارك' END, "
                        + "  CASE WHEN COALESCE(pp.langue,'fr') = 'fr' THEN 'Vous n''avez rien noté depuis quelques jours. Quand vous le souhaitez, ajoutez une entrée à Mon suivi.' "
                        + "       ELSE 'لم تسجلي أي شيء منذ بضعة أيام. عندما تريدين، أضيفي إدخالا إلى متابعتي.' END, "
                        + "  '/suivi', now(), now(), 'envoyee' "
                        + "FROM patiente p LEFT JOIN profil_patiente pp ON pp.patiente_id = p.id "
                        + "WHERE p.statut = 'actif' "
                        + "  AND EXISTS (SELECT 1 FROM symptome s WHERE s.patiente_id = p.id) "
                        + "  AND NOT EXISTS (SELECT 1 FROM symptome s WHERE s.patiente_id = p.id AND s.date_observation > now() - interval '3 days') "
                        + "  AND NOT EXISTS (SELECT 1 FROM notification n WHERE n.patiente_id = p.id AND n.categorie = 'suivi' "
                        + "                   AND n.date_planifiee > now() - interval '7 days')")
                .executeUpdate();
    }

    /** Une notification "parcours" 2 jours avant un examen, une seance, une consultation ou une hospitalisation. */
    @Transactional
    public int genererRappelsParcours() {
        return em.createNativeQuery(
                "INSERT INTO notification (patiente_id, categorie, titre, corps, lien, date_planifiee, date_envoi, statut) "
                        + "SELECT e.patiente_id, 'parcours', "
                        + "  CASE WHEN COALESCE(pp.langue,'fr') = 'fr' THEN 'Étape de votre parcours dans 2 jours' ELSE 'مرحلة من مسارك بعد يومين' END, "
                        + "  e.titre, '/parcours?evt=' || e.id, now(), now(), 'envoyee' "
                        + "FROM evenement_parcours e JOIN patiente p ON p.id = e.patiente_id AND p.statut = 'actif' "
                        + "LEFT JOIN profil_patiente pp ON pp.patiente_id = e.patiente_id "
                        + "WHERE e.type IN ('examen','consultation','seance_traitement','hospitalisation') "
                        + "  AND e.date_evenement = CAST(timezone(COALESCE(pp.fuseau_horaire, 'Africa/Casablanca'), now()) AS date) + 2 "
                        + "  AND NOT EXISTS (SELECT 1 FROM notification n WHERE n.patiente_id = e.patiente_id AND n.categorie = 'parcours' "
                        + "                   AND n.lien = '/parcours?evt=' || e.id)")
                .executeUpdate();
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Object[] reglage(Long pid) {
        List<Object[]> l = em.createNativeQuery("SELECT delai_jours, max_rappels FROM reglage_rappel_non_lu WHERE patiente_id = ?1")
                .setParameter(1, pid).getResultList();
        return l.isEmpty() ? new Object[] {3, 2} : l.get(0);
    }

    @Transactional
    public void changerReglage(Long pid, int delaiJours, int maxRappels) {
        if (delaiJours < 1 || delaiJours > 30) {
            throw new ApiException(400, "delaiJours doit etre entre 1 et 30");
        }
        if (maxRappels < 0 || maxRappels > 5) {
            throw new ApiException(400, "maxRappels doit etre entre 0 et 5");
        }
        em.createNativeQuery("INSERT INTO reglage_rappel_non_lu (patiente_id, delai_jours, max_rappels) VALUES (?1, ?2, ?3) "
                + "ON CONFLICT (patiente_id) DO UPDATE SET delai_jours = EXCLUDED.delai_jours, max_rappels = EXCLUDED.max_rappels, updated_at = now()")
                .setParameter(1, pid).setParameter(2, delaiJours).setParameter(3, maxRappels).executeUpdate();
    }

    // ------------------------------------------------------------------ taches planifiees

    /** Rappels de medicaments : cree la notification du jour pour chaque horaire saisi par la patiente (aucune dose). */
    @Transactional
    public int genererRappelsMedicaments() {
        return em.createNativeQuery(
                "INSERT INTO notification (patiente_id, categorie, titre, corps, rappel_medicament_id, date_planifiee) "
                        + "SELECT r.patiente_id, 'rappel_medicament', "
                        + "  CASE WHEN COALESCE(pp.langue, 'fr') = 'fr' THEN 'Rappel de médicament' ELSE 'تذكير بالدواء' END, "
                        + "  CASE WHEN COALESCE(pp.langue, 'fr') = 'fr' THEN 'Rappel : c''est l''heure de prendre ' || r.nom_medicament || '.' "
                        + "       ELSE 'تذكير: حان وقت تناول ' || r.nom_medicament || '.' END, "
                        + "  r.id, q.quand "
                        + "FROM rappel_medicament r "
                        + "JOIN patiente p ON p.id = r.patiente_id AND p.statut = 'actif' "
                        + "LEFT JOIN profil_patiente pp ON pp.patiente_id = r.patiente_id "
                        + "LEFT JOIN preference_notification pn ON pn.patiente_id = r.patiente_id AND pn.categorie = 'rappel_medicament' "
                        + "CROSS JOIN LATERAL (SELECT COALESCE(pp.fuseau_horaire, 'Africa/Casablanca') AS tz) z "
                        + "CROSS JOIN LATERAL (SELECT CAST(timezone(z.tz, now()) AS date) AS jour) j "
                        + "CROSS JOIN LATERAL unnest(r.horaires) AS h(heure) "
                        + "CROSS JOIN LATERAL (SELECT timezone(z.tz, j.jour + h.heure) AS quand) q "
                        + "WHERE r.statut = 'actif' AND COALESCE(pn.active, TRUE) "
                        + "  AND CAST(extract(isodow FROM j.jour) AS integer) = ANY (r.jours_semaine) "
                        + "  AND (r.date_debut IS NULL OR r.date_debut <= j.jour) "
                        + "  AND (r.date_fin IS NULL OR r.date_fin >= j.jour) "
                        + "  AND q.quand <= now() + interval '10 minutes' "
                        + "  AND q.quand >  now() - interval '30 minutes' "
                        + "  AND NOT EXISTS (SELECT 1 FROM notification n "
                        + "                   WHERE n.rappel_medicament_id = r.id AND n.date_planifiee = q.quand)")
                .executeUpdate();
    }

    /** Appelle une fonction SQL de planification (voir V1) et renvoie le nombre de lignes traitees. */
    @Transactional
    public int appelerFonction(String fonction) {
        if (!List.of("generer_notifications_externes", "generer_messages_motivation", "purger_tokens_expires").contains(fonction)) {
            throw new IllegalArgumentException("fonction inconnue");
        }
        return ((Number) em.createNativeQuery("SELECT " + fonction + "()").getSingleResult()).intValue();
    }

    /** Annule ce qui n'a plus lieu d'etre (categorie desactivee, rappel de medicament trop ancien), puis reserve les echeances. */
    @Transactional
    @SuppressWarnings("unchecked")
    public List<Object[]> reclamerEcheances() {
        em.createNativeQuery(
                "UPDATE notification n SET statut = 'annulee' WHERE n.statut = 'planifiee' AND n.date_planifiee <= now() AND ("
                        + "EXISTS (SELECT 1 FROM preference_notification pn WHERE pn.patiente_id = n.patiente_id "
                        + "        AND pn.categorie = n.categorie AND NOT pn.active) "
                        + "OR (n.categorie = 'rappel_medicament' AND n.date_planifiee < now() - interval '1 hour'))")
                .executeUpdate();
        List<Object> ids = em.createNativeQuery(
                "SELECT n.id FROM notification n WHERE n.statut = 'planifiee' AND n.date_planifiee <= now() "
                        + "ORDER BY n.date_planifiee, n.id LIMIT 200 FOR UPDATE SKIP LOCKED").getResultList();
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        String tableau = "{" + ids.stream().map(o -> String.valueOf(((Number) o).longValue())).collect(Collectors.joining(",")) + "}";
        em.createNativeQuery("UPDATE notification SET statut = 'envoyee', date_envoi = now() WHERE id = ANY (CAST(?1 AS bigint[]))")
                .setParameter(1, tableau).executeUpdate();
        return em.createNativeQuery(
                "SELECT n.id, n.patiente_id, n.categorie, n.titre, n.corps, COALESCE(pp.langue, 'fr') "
                        + "FROM notification n LEFT JOIN profil_patiente pp ON pp.patiente_id = n.patiente_id "
                        + "WHERE n.id = ANY (CAST(?1 AS bigint[]))")
                .setParameter(1, tableau).getResultList();
    }

    @Transactional
    public void marquerEchec(Long notificationId) {
        em.createNativeQuery("UPDATE notification SET statut = 'echec' WHERE id = ?1 AND statut = 'envoyee'")
                .setParameter(1, notificationId).executeUpdate();
    }
}
