package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Image de chaque recommandation, prise sur la page ou l'evenement a ete trouve (image de partage de la page).
 * Le serveur la telecharge UNE fois, la garde en base et la sert lui-meme : le navigateur n'a pas a joindre le site source
 * (pas de blocage "hotlink"). Adresses publiques seulement, 2 Mo au plus, jpeg/png/webp/gif seulement.
 */
@ApplicationScoped
public class ImageRecommandationService {
    private static final Logger LOG = Logger.getLogger(ImageRecommandationService.class.getName());

    public record Image(String mime, byte[] octets) {
    }

    private static final int MAX_OCTETS = 2_000_000;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).followRedirects(HttpClient.Redirect.NEVER).build();
    /** Au plus 4 telechargements en meme temps : une page de 100 recommandations ne sature pas le serveur. */
    private final Semaphore places = new Semaphore(4);

    @Inject
    ImageRecommandationStockage stock;

    @Inject
    RechercheWebService web;

    /** Renvoie l'image, ou null si la recommandation n'en a pas (l'ecran affiche alors son illustration). */
    public Image servir(String origine, long id) {
        if (!"web".equals(origine) && !"verifie".equals(origine)) {
            return null;
        }
        Object[] c = stock.lire(origine, id);
        if (c != null) {
            if (c[1] != null) {
                return new Image((String) c[0], (byte[]) c[1]);
            }
            if (Boolean.TRUE.equals(c[2])) {
                return null;
            }
        }
        String[] src = stock.source(origine, id);
        if (src == null) {
            return null;
        }
        try {
            if (!places.tryAcquire(20, TimeUnit.SECONDS)) {
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        try {
            Image img = null;
            String adresse = src[1] != null ? src[1] : web.imageDePage(src[0]);
            if (adresse != null) {
                img = telecharger(adresse, src[0]);
            }
            if (img == null && src[1] != null) {
                String autre = web.imageDePage(src[0]);
                if (autre != null && !autre.equals(src[1])) {
                    img = telecharger(autre, src[0]);
                }
            }
            if (img == null) {
                LOG.info("Image recommandation " + origine + "/" + id + " : aucune image utilisable (" + (adresse == null ? "pas d'image trouvee sur la page" : "telechargement refuse ou format non accepte") + ")");
            }
            if (img != null) {
                stock.enregistrer(origine, id, img.mime(), img.octets());
            } else {
                stock.echec(origine, id);
            }
            return img;
        } finally {
            places.release();
        }
    }

    private Image telecharger(String adresse, String page) {
        try {
            String courant = adresse;
            for (int saut = 0; saut < 3; saut++) {
                URI u = URI.create(courant.replace(" ", "%20"));
                if (!RechercheWebService.adressePublique(u)) {
                    return null;
                }
                HttpRequest r = HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(8))
                        .header("User-Agent", "Mozilla/5.0 (compatible; LuminaBot)").header("Accept", "image/*")
                        .header("Referer", page).GET().build();
                HttpResponse<InputStream> rep = http.send(r, HttpResponse.BodyHandlers.ofInputStream());
                int code = rep.statusCode();
                if (code >= 300 && code < 400) {
                    String suite = rep.headers().firstValue("Location").orElse(null);
                    rep.body().close();
                    if (suite == null) {
                        return null;
                    }
                    courant = u.resolve(suite.replace(" ", "%20")).toString();
                    continue;
                }
                if (code != 200) {
                    rep.body().close();
                    LOG.info("Image : le site a repondu " + code + " pour " + u.getHost());
                    return null;
                }
                byte[] octets;
                try (InputStream in = rep.body()) {
                    octets = in.readNBytes(MAX_OCTETS + 1);
                }
                if (octets.length > MAX_OCTETS) {
                    return null;
                }
                String mime = typeImage(octets);
                return mime == null ? null : new Image(mime, octets);
            }
        } catch (IOException | RuntimeException e) {
            LOG.info("Image : telechargement impossible (" + e.getClass().getSimpleName() + ")");
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return null;
    }

    /** Type reel d'apres les premiers octets (on ne se fie pas a l'en-tete) ; SVG et tout le reste sont refuses. */
    static String typeImage(byte[] b) {
        if (b.length < 12) {
            return null;
        }
        if ((b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8) {
            return "image/jpeg";
        }
        if ((b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "image/gif";
        }
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
