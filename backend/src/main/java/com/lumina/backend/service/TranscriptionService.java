package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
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
 * Transcription par un service externe compatible avec l'API OpenAI "audio/transcriptions"
 * (OpenAI, Groq...). Reglages par variables d'environnement, jamais dans le code ni sur GitHub :
 *   TRANSCRIPTION_API_KEY   cle du service (sans elle, la patiente saisit le texte elle-meme)
 *   TRANSCRIPTION_API_URL   defaut https://api.openai.com/v1/audio/transcriptions
 *   TRANSCRIPTION_MODEL     defaut whisper-1
 * Le texte transcrit n'est JAMAIS ecrit dans les journaux.
 */
@ApplicationScoped
public class TranscriptionService {
    private static final Logger LOG = Logger.getLogger(TranscriptionService.class.getName());

    public record Resultat(String texte, String langue) {
    }

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public boolean disponible() {
        String cle = System.getenv("TRANSCRIPTION_API_KEY");
        return cle != null && !cle.isBlank();
    }

    /** Renvoie null si le service est indisponible ou en erreur : l'appelant prevoit alors la saisie manuelle. */
    public Resultat transcrire(byte[] audio, String extension, String typeMime, String langueIndice) {
        if (!disponible()) {
            return null;
        }
        try {
            String boundary = "lumina" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream corps = new ByteArrayOutputStream();
            champ(corps, boundary, "model", env("TRANSCRIPTION_MODEL", "whisper-1"));
            champ(corps, boundary, "response_format", "verbose_json");
            champ(corps, boundary, "temperature", "0");
            // Whisper n'a pas de code pour la darija : on la traite comme de l'arabe
            if ("fr".equals(langueIndice)) {
                champ(corps, boundary, "language", "fr");
                // Amorce de vocabulaire : aide le modele a reconnaitre les mots du suivi (aucune donnee de la patiente)
                champ(corps, boundary, "prompt", "Journal de suivi : fatigue, douleur, nausée, sommeil, sein, tête, ventre, dos, "
                        + "intensité 6 sur 10, depuis hier, depuis deux jours.");
            } else if ("ar".equals(langueIndice) || "ary".equals(langueIndice)) {
                champ(corps, boundary, "language", "ar");
                champ(corps, boundary, "prompt", "يوميات المتابعة: تعب، ألم، غثيان، نوم، الثدي، الرأس، البطن، الظهر، الشدة ستة على عشرة، منذ البارحة.");
            }
            ecrire(corps, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"note." + extension
                    + "\"\r\nContent-Type: " + typeMime + "\r\n\r\n");
            corps.write(audio);
            ecrire(corps, "\r\n--" + boundary + "--\r\n");

            HttpRequest requete = HttpRequest.newBuilder(URI.create(env("TRANSCRIPTION_API_URL",
                            "https://api.openai.com/v1/audio/transcriptions")))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + System.getenv("TRANSCRIPTION_API_KEY").trim())
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corps.toByteArray()))
                    .build();
            HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (reponse.statusCode() != 200) {
                LOG.warning("Transcription refusee par le service, code " + reponse.statusCode());
                return null;
            }
            JsonObject json = Json.createReader(new StringReader(reponse.body())).readObject();
            return new Resultat(texteUtile(json), langueDe(json.getString("language", null)));
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Transcription impossible (reseau)", e);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Reponse de transcription illisible", e);
            return null;
        }
    }

    /** Phrases que Whisper invente sur un silence ou un bruit (sous-titres, fins de video...). */
    private static final String[] PHRASES_INVENTEES = {
        "merci d'avoir regard", "merci d\u2019avoir regard", "sous-titr", "abonnez-vous", "abonne-toi", "n'oubliez pas de vous abonner",
        "thanks for watching", "thank you for watching", "subtitles by", "amara.org",
        "اشتركوا في القناة", "ترجمة نانسي", "شكرا على المشاهدة", "شكرًا على المشاهدة", "لا تنسوا الاشتراك"
    };

    /**
     * Texte reellement prononce : on ecarte les segments que le modele juge sans parole (no_speech_prob eleve et faible confiance)
     * puis les phrases typiques inventees sur un silence. Peut renvoyer une chaine vide (l'appelant le signale a la patiente).
     */
    static String texteUtile(JsonObject json) {
        StringBuilder garde = new StringBuilder();
        var segments = json.containsKey("segments") && !json.isNull("segments") ? json.getJsonArray("segments") : null;
        if (segments != null && !segments.isEmpty()) {
            for (int i = 0; i < segments.size(); i++) {
                JsonObject seg = segments.getJsonObject(i);
                double sansParole = seg.containsKey("no_speech_prob") && !seg.isNull("no_speech_prob") ? seg.getJsonNumber("no_speech_prob").doubleValue() : 0;
                double confiance = seg.containsKey("avg_logprob") && !seg.isNull("avg_logprob") ? seg.getJsonNumber("avg_logprob").doubleValue() : 0;
                if (sansParole > 0.6 && confiance < -1.0) {
                    continue;
                }
                garde.append(seg.getString("text", "")).append(' ');
            }
        } else {
            garde.append(json.getString("text", ""));
        }
        return nettoyer(garde.toString());
    }

    /** Espaces normalises ; renvoie "" si le texte n'est qu'une phrase typique inventee sur un silence. */
    static String nettoyer(String brut) {
        String texte = brut.trim().replaceAll("\\s+", " ");
        String bas = texte.toLowerCase(java.util.Locale.ROOT);
        if (bas.length() <= 120) {
            for (String phrase : PHRASES_INVENTEES) {
                if (bas.contains(phrase)) {
                    return "";
                }
            }
        }
        return texte;
    }

    /** "french" ou "fr" -> fr ; "arabic" ou "ar" -> ar ; sinon on ne se prononce pas. */
    private static String langueDe(String langue) {
        if (langue == null) {
            return null;
        }
        String l = langue.toLowerCase();
        if (l.startsWith("fr")) {
            return "fr";
        }
        if (l.startsWith("ar")) {
            return "ar";
        }
        return null;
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
