package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lecture du texte d'un document par un service d'OCR externe (format de l'API OCR.space).
 * Reglages par variables d'environnement, jamais dans le code ni sur GitHub :
 *   OCR_API_KEY       cle du service (sans elle, la patiente saisit les informations elle-meme)
 *   OCR_API_URL       defaut https://api.ocr.space/parse/image
 *   OCR_LANGUAGE      defaut fre  (ara pour l'arabe, eng pour l'anglais)
 * Le texte lu n'est JAMAIS ecrit dans les journaux.
 */
@ApplicationScoped
public class OcrClient {
    private static final Logger LOG = Logger.getLogger(OcrClient.class.getName());

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public boolean disponible() {
        String cle = System.getenv("OCR_API_KEY");
        return cle != null && !cle.isBlank();
    }

    /** Renvoie null si le service est indisponible ou en erreur : l'appelant prevoit alors la saisie manuelle. */
    public String lire(byte[] fichier, String nomFichier, String typeMime) {
        if (!disponible()) {
            return null;
        }
        try {
            String boundary = "lumina" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream corps = new ByteArrayOutputStream();
            champ(corps, boundary, "language", env("OCR_LANGUAGE", "fre"));
            champ(corps, boundary, "OCREngine", "2");
            champ(corps, boundary, "scale", "true");
            ecrire(corps, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + nomFichier
                    + "\"\r\nContent-Type: " + typeMime + "\r\n\r\n");
            corps.write(fichier);
            ecrire(corps, "\r\n--" + boundary + "--\r\n");

            HttpRequest requete = HttpRequest.newBuilder(URI.create(env("OCR_API_URL", "https://api.ocr.space/parse/image")))
                    .timeout(Duration.ofSeconds(60))
                    .header("apikey", System.getenv("OCR_API_KEY").trim())
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corps.toByteArray()))
                    .build();
            HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (reponse.statusCode() != 200) {
                LOG.warning("OCR refuse par le service, code " + reponse.statusCode());
                return null;
            }
            JsonObject json = Json.createReader(new StringReader(reponse.body())).readObject();
            if (json.getBoolean("IsErroredOnProcessing", false)) {
                LOG.warning("Le service d'OCR signale une erreur de traitement");
                return null;
            }
            JsonArray resultats = json.getJsonArray("ParsedResults");
            if (resultats == null) {
                return null;
            }
            StringBuilder texte = new StringBuilder();
            for (int i = 0; i < resultats.size(); i++) {
                texte.append(resultats.getJsonObject(i).getString("ParsedText", "")).append('\n');
            }
            return texte.toString().trim();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "OCR impossible (reseau)", e);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Reponse d'OCR illisible", e);
            return null;
        }
    }

    private static String env(String nom, String defaut) {
        String v = System.getenv(nom);
        return v == null || v.isBlank() ? defaut : v.trim();
    }

    private static void champ(ByteArrayOutputStream out, String boundary, String nom, String valeur) throws IOException {
        ecrire(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + nom + "\"\r\n\r\n" + valeur + "\r\n");
    }

    private static void ecrire(ByteArrayOutputStream out, String texte) throws IOException {
        out.write(texte.getBytes(StandardCharsets.UTF_8));
    }
}
