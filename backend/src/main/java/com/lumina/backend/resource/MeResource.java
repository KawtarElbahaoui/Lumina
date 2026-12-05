package com.lumina.backend.resource;

import com.lumina.backend.security.Secured;
import com.lumina.backend.service.AuthService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.Map;

@Path("/me")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class MeResource {

    @Inject
    AuthService service;

    @GET
    public Map<String, Object> me(@Context SecurityContext security) {
        // l'identifiant vient toujours du jeton, jamais de la requete
        return service.profil(Long.valueOf(security.getUserPrincipal().getName()));
    }
}
