package com.lumina.backend.scheduler;

import com.lumina.backend.service.NotificationJobs;
import com.lumina.backend.service.NotificationService;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Taches planifiees (minuteries EJB, non persistantes). Une erreur est journalisee mais n'arrete jamais la minuterie.
 * Les fonctions SQL viennent du schema V1 : generer_notifications_externes, generer_messages_motivation, purger_tokens_expires.
 */
@Singleton
@Startup
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class NotificationScheduler {
    private static final Logger LOG = Logger.getLogger(NotificationScheduler.class.getName());
    private static final String TZ = "Africa/Casablanca";

    @Inject
    NotificationJobs jobs;

    @Inject
    NotificationService notifications;

    /** Chaque minute : diffusion des notifications arrivees a echeance. */
    @Schedule(hour = "*", minute = "*", second = "30", persistent = false)
    public void diffuser() {
        executer("diffusion", jobs::diffuser);
    }

    /** Toutes les 5 minutes : rappels de medicaments du jour. */
    @Schedule(hour = "*", minute = "*/5", second = "0", persistent = false)
    public void rappelsMedicaments() {
        executer("rappels de medicaments", notifications::genererRappelsMedicaments);
    }

    /** Toutes les 5 minutes : rappel des notifications restees non lues depuis N jours (3 par defaut). */
    @Schedule(hour = "*", minute = "*/5", second = "45", persistent = false)
    public void rappelsNonLues() {
        executer("rappels de notifications non lues", jobs::rappeler);
    }

    /** Chaque jour a 10 h (heure du Maroc) : rappels "suivi" et "parcours". */
    @Schedule(hour = "10", minute = "0", second = "0", timezone = TZ, persistent = false)
    public void suiviEtParcours() {
        executer("rappels suivi", notifications::genererRappelsSuivi);
        executer("rappels parcours", notifications::genererRappelsParcours);
    }

    /** Toutes les heures : evenements associatifs et offres verifies, selon region et preferences. */
    @Schedule(hour = "*", minute = "10", second = "0", persistent = false)
    public void contenusExternes() {
        executer("contenus externes", () -> notifications.appelerFonction("generer_notifications_externes"));
    }

    /** Chaque jour a 9 h (heure du Maroc) : messages de motivation, selon la frequence choisie. */
    @Schedule(hour = "9", minute = "0", second = "0", timezone = TZ, persistent = false)
    public void motivation() {
        executer("messages de motivation", () -> notifications.appelerFonction("generer_messages_motivation"));
    }

    /** Chaque nuit : purge des jetons expires. */
    @Schedule(hour = "3", minute = "30", second = "0", timezone = TZ, persistent = false)
    public void purge() {
        executer("purge des jetons", () -> notifications.appelerFonction("purger_tokens_expires"));
    }

    private void executer(String nom, java.util.function.IntSupplier travail) {
        try {
            int n = travail.getAsInt();
            if (n > 0) {
                LOG.info("Tache « " + nom + " » : " + n);
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Tache « " + nom + " » en erreur", e);
        }
    }
}
