package com.lumina.backend.service;

import com.lumina.backend.push.PushClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Travail des taches planifiees. Volontairement SANS transaction globale : chaque etape de base de donnees est une
 * transaction courte (services transactionnels) et les appels reseau vers le service push se font hors transaction.
 */
@ApplicationScoped
public class NotificationJobs {
    private static final Logger LOG = Logger.getLogger(NotificationJobs.class.getName());

    @Inject
    NotificationService notifications;

    @Inject
    AbonnementPushService abonnements;

    @Inject
    ConsentementService consentements;

    @Inject
    PushClient push;

    /** Diffuse les notifications arrivees a echeance : visibles dans l'application, et en push si la patiente l'a autorise. */
    public int diffuser() {
        List<Object[]> echeances = notifications.reclamerEcheances();
        for (Object[] e : echeances) {
            try {
                pousser(((Number) e[0]).longValue(), ((Number) e[1]).longValue(), (String) e[2], (String) e[3], (String) e[4], (String) e[5]);
            } catch (RuntimeException ex) {
                // Un probleme de push ne doit jamais faire perdre la notification : elle reste dans l'application.
                LOG.log(Level.WARNING, "Push impossible pour la notification " + e[0], ex);
                notifications.marquerEchec(((Number) e[0]).longValue());
            }
        }
        return echeances.size();
    }

    /**
     * Rappel des notifications non lues depuis N jours : un push neutre (si autorise), la notification d'origine
     * reste intacte dans l'application. Les compteurs sont deja mis a jour par la base (voir rappelerNonLues).
     */
    public int rappeler() {
        List<Object[]> l = notifications.rappelerNonLues();
        for (Object[] r : l) {
            long pid = ((Number) r[1]).longValue();
            try {
                if (!push.actif() || !consentements.accorde(pid, "notifications_push")) {
                    continue;
                }
                List<Object[]> subs = abonnements.actifs(pid);
                boolean fr = "fr".equals(r[3]);
                String json = Json.createObjectBuilder().add("id", ((Number) r[0]).intValue()).add("titre", "Lumina")
                        .add("corps", fr ? "Rappel : vous avez une notification non lue." : "تذكير: لديك إشعار لم تقرئيه.")
                        .add("url", "/notifications").build().toString();
                for (Object[] s : subs) {
                    long subId = ((Number) s[0]).longValue();
                    try {
                        int code = push.envoyer((String) s[1], (String) s[2], (String) s[3], json);
                        if (code == 404 || code == 410) {
                            abonnements.desactiver(subId);
                        }
                    } catch (Exception ex) {
                        LOG.log(Level.WARNING, "Echec du push de rappel (abonnement " + subId + ")", ex);
                    }
                }
            } catch (RuntimeException ex) {
                LOG.log(Level.WARNING, "Rappel impossible pour la notification " + r[0], ex);
            }
        }
        return l.size();
    }

    private void pousser(long notifId, long pid, String categorie, String titre, String corps, String langue) {
        if (!push.actif() || !consentements.accorde(pid, "notifications_push")) {
            return; // pas de push : la notification reste simplement consultable dans l'application
        }
        List<Object[]> subs = abonnements.actifs(pid);
        if (subs.isEmpty()) {
            return;
        }
        // Ecran verrouille : aucun nom de medicament ni objet de rendez-vous dans la charge utile du push.
        String t = "Lumina";
        String c = corps;
        boolean fr = "fr".equals(langue);
        if ("rappel_medicament".equals(categorie)) {
            c = fr ? "Rappel : c'est l'heure de votre médicament." : "تذكير: حان وقت دوائك.";
        } else if ("rappel_rdv".equals(categorie)) {
            c = fr ? "Rappel : vous avez un rendez-vous bientôt." : "تذكير: لديك موعد قريبًا.";
        } else {
            t = titre;
        }
        String json = Json.createObjectBuilder().add("id", (int) notifId).add("titre", t).add("corps", c)
                .add("url", "/notifications").build().toString();
        boolean unSucces = false;
        for (Object[] s : subs) {
            long subId = ((Number) s[0]).longValue();
            try {
                int code = push.envoyer((String) s[1], (String) s[2], (String) s[3], json);
                if (code >= 200 && code < 300) {
                    unSucces = true;
                } else if (code == 404 || code == 410) {
                    abonnements.desactiver(subId); // abonnement expire cote navigateur
                }
            } catch (Exception ex) {
                LOG.log(Level.WARNING, "Echec d'envoi push (abonnement " + subId + ")", ex);
            }
        }
        if (!unSucces) {
            notifications.marquerEchec(notifId);
        }
    }
}
