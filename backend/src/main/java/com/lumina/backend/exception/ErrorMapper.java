package com.lumina.backend.exception;

import jakarta.json.JsonException;
import jakarta.json.bind.JsonbException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Toutes les erreurs ont le meme format : {"status": 401, "erreur": "..."} */
@Provider
public class ErrorMapper implements ExceptionMapper<Exception> {
    private static final Logger LOG = Logger.getLogger(ErrorMapper.class.getName());

    @Override
    public Response toResponse(Exception e) {
        int status = 500;
        String message = "Erreur interne";
        if (e instanceof ApiException api) {
            status = api.getStatus();
            message = api.getMessage();
        } else if (e instanceof WebApplicationException web) {
            status = web.getResponse().getStatus();
            message = switch (status) {
                case 401 -> "Session expiree : reconnectez-vous";
                case 403 -> "Acces refuse";
                case 404 -> "Service introuvable : le serveur n'est pas a jour (redeployez le backend)";
                case 405 -> "Methode non autorisee sur ce service";
                case 415 -> "Format de donnees non pris en charge";
                default -> "Requete refusee";
            };
        } else if (jsonInvalide(e)) {
            status = 400;
            message = "JSON invalide (verifiez les noms de champs, les dates ISO et les types)";
        } else {
            LOG.log(Level.SEVERE, "Erreur non prevue", e);
        }
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("status", status, "erreur", message))
                .build();
    }

    /** Un corps JSON mal forme (date illisible, texte a la place d'un nombre...) est une erreur du client, pas du serveur. */
    private static boolean jsonInvalide(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof JsonbException || t instanceof JsonException) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }
}
