package com.lumina.backend.resource;

import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

@Path("/health")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class HealthResource {

    @PersistenceContext(unitName = "luminaPU")
    private EntityManager em;

    @GET
    public Map<String, String> health() {
        return Map.of("status", "ok", "application", "Lumina");
    }

    @GET
    @Path("/db")
    public Response healthDb() {
        try {
            Object base = em.createNativeQuery("SELECT current_database()").getSingleResult();
            return Response.ok(Map.of("status", "ok", "database", String.valueOf(base))).build();
        } catch (Exception e) {
            return Response.status(503)
                    .entity(Map.of("status", "erreur", "message", "Connexion a la base impossible"))
                    .build();
        }
    }
}