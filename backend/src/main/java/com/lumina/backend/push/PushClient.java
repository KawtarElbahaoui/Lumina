package com.lumina.backend.push;

import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.security.Security;
import java.util.logging.Logger;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

/**
 * Seule classe qui connait la bibliotheque Web Push (nl.martijndwars:web-push) et BouncyCastle.
 * Cles VAPID : variables d'environnement VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY (base64 URL, voir README-PHASE8)
 * et VAPID_SUBJECT (mailto:... ou https://...). Sans ces variables, le push est simplement desactive :
 * les notifications restent consultables dans l'application.
 *
 * ATTENTION : cette classe n'a pas pu etre compilee dans l'environnement de redaction (pas d'acces a Maven Central).
 * Elle suit l'API de web-push 5.1.x ; si une signature differe, seul ce fichier est a ajuster.
 */
@ApplicationScoped
public class PushClient {
    private static final Logger LOG = Logger.getLogger(PushClient.class.getName());

    private volatile PushService service;
    private volatile boolean essaye;

    public String clePublique() {
        String k = System.getenv("VAPID_PUBLIC_KEY");
        return k == null || k.isBlank() ? null : k.trim();
    }

    public boolean actif() {
        return service() != null;
    }

    private PushService service() {
        if (!essaye) {
            synchronized (this) {
                if (!essaye) {
                    essaye = true;
                    String pub = System.getenv("VAPID_PUBLIC_KEY");
                    String priv = System.getenv("VAPID_PRIVATE_KEY");
                    String sujet = System.getenv("VAPID_SUBJECT");
                    if (pub == null || pub.isBlank() || priv == null || priv.isBlank()) {
                        LOG.info("Web Push desactive : VAPID_PUBLIC_KEY / VAPID_PRIVATE_KEY absentes");
                    } else {
                        try {
                            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                                Security.addProvider(new BouncyCastleProvider());
                            }
                            service = new PushService(pub.trim(), priv.trim(), sujet == null || sujet.isBlank() ? "mailto:contact@lumina.local" : sujet.trim());
                        } catch (Exception e) {
                            LOG.warning("Web Push desactive : cles VAPID invalides (" + e.getClass().getSimpleName() + ")");
                        }
                    }
                }
            }
        }
        return service;
    }

    /** Envoie une charge utile JSON et renvoie le code HTTP du service push (201 = accepte, 404/410 = abonnement expire). */
    public int envoyer(String endpoint, String p256dh, String auth, String json) throws Exception {
        PushService s = service();
        if (s == null) {
            throw new IllegalStateException("Web Push inactif");
        }
        Notification n = new Notification(endpoint, p256dh, auth, json.getBytes(StandardCharsets.UTF_8));
        return s.send(n).getStatusLine().getStatusCode();
    }
}
