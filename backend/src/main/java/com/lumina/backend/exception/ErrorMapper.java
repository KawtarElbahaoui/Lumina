package com.lumina.backend.exception;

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
            message = "Requete refusee";
        } else {
            LOG.log(Level.SEVERE, "Erreur non prevue", e);
        }
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("status", status, "erreur", message))
                .build();
    }
}
