package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Appel au modele de langage par un service externe compatible avec l'API "chat/completions" (OpenAI, Groq...).
 * Appels faits depuis le backend UNIQUEMENT : la cle ne va jamais dans React ni sur GitHub.
 *   ASSISTANT_API_KEY   cle du service (sans elle, l'assistant est indisponible)
 *   ASSISTANT_API_URL   defaut https://api.openai.com/v1/chat/completions
 *   ASSISTANT_MODEL     defaut gpt-4o-mini
 * Les messages et le contexte de la patiente ne sont JAMAIS ecrits dans les journaux.
 */
@ApplicationScoped
public class AssistantClient {
    private static final Logger LOG = Logger.getLogger(AssistantClient.class.getName());

    /** Consigne systeme : c'est elle qui interdit diagnostic, pronostic, traitement et modification de prescription. */
    static final String CONSIGNE = """
            Tu es l'assistant de Lumina, une application d'organisation pour une patiente suivie pour un cancer.
            Tu l'aides a : reformuler ses notes, preparer les questions a poser a son equipe soignante, organiser ses \
            rendez-vous et son parcours, et resumer les informations qu'elle a choisi de partager.
            REGLES ABSOLUES :
            - Tu ne poses AUCUN diagnostic et tu ne donnes AUCUN pronostic.
            - Tu ne recommandes, ne changes et ne commentes AUCUN traitement, medicament, dose ou prescription.
            - Tu n'interpretes aucun resultat d'examen et tu ne dis jamais qu'un ressenti est normal ou anormal.
            - Si elle te demande l'une de ces choses, refuse poliment en une phrase et propose de preparer une question \
            a poser a son equipe soignante.
            - En cas de symptome inquietant ou d'urgence, invite-la a contacter son equipe soignante ou le numero d'urgence local.
            - Utilise uniquement les donnees ci-dessous, que la patiente a choisi de partager. N'invente rien.
            Reponds dans la langue de la patiente (francais, arabe ou darija), simplement et chaleureusement, en moins de 150 mots.
            """;

    /** Message deja echange : role "patiente" ou "assistant". */
    public record Tour(String role, String contenu) {
    }

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public boolean disponible() {
        String cle = System.getenv("ASSISTANT_API_KEY");
        return cle != null && !cle.isBlank();
    }

    /** Renvoie null si le service est indisponible ou en erreur. */
    public String repondre(String contexte, List<Tour> historique) {
        if (!disponible()) {
            return null;
        }
        try {
            String systeme = CONSIGNE + (contexte == null || contexte.isBlank()
                    ? "\nLa patiente n'a partage aucune donnee pour ce message.\n"
                    : "\nDONNEES PARTAGEES PAR LA PATIENTE :\n" + contexte);
            JsonArrayBuilder messages = Json.createArrayBuilder()
                    .add(Json.createObjectBuilder().add("role", "system").add("content", systeme));
            for (Tour t : historique) {
                messages.add(Json.createObjectBuilder()
                        .add("role", "assistant".equals(t.role()) ? "assistant" : "user")
                        .add("content", t.contenu()));
            }
            String corps = Json.createObjectBuilder()
                    .add("model", env("ASSISTANT_MODEL", "gpt-4o-mini"))
                    .add("temperature", 0.3)
                    .add("max_tokens", 600)
                    .add("messages", messages)
                    .build().toString();

            HttpRequest requete = HttpRequest.newBuilder(URI.create(env("ASSISTANT_API_URL",
                            "https://api.openai.com/v1/chat/completions")))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + System.getenv("ASSISTANT_API_KEY").trim())
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(corps, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (reponse.statusCode() != 200) {
                LOG.warning("Assistant refuse par le service, code " + reponse.statusCode());
                return null;
            }
            JsonObject json = Json.createReader(new StringReader(reponse.body())).readObject();
            JsonArray choix = json.getJsonArray("choices");
            if (choix == null || choix.isEmpty()) {
                return null;
            }
            String texte = choix.getJsonObject(0).getJsonObject("message").getString("content", "").trim();
            return texte.isEmpty() ? null : texte;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Assistant impossible (reseau)", e);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Reponse de l'assistant illisible", e);
            return null;
        }
    }

    private static String env(String nom, String defaut) {
        String v = System.getenv(nom);
        return v == null || v.isBlank() ? defaut : v.trim();
    }
}
