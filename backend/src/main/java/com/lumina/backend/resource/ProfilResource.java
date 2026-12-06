package com.lumina.backend.resource;

import com.lumina.backend.dto.ProfilDto;
import com.lumina.backend.dto.ProfilRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.ProfilService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

@Path("/profil")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ProfilResource {

    @Inject
    ProfilService service;

    @Inject
    ValidationService validation;

    @GET
    public ProfilDto lire(@Context SecurityContext security) {
        // l'identifiant vient toujours du jeton, jamais de la requete
        return service.lire(Outils.patienteId(security));
    }

    @PUT
    public ProfilDto modifier(@Context SecurityContext security, ProfilRequest r) {
        validation.valider(r);
        return service.modifier(Outils.patienteId(security), r);
    }
}
