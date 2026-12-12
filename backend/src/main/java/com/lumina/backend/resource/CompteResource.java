package com.lumina.backend.resource;

import com.lumina.backend.dto.MotDePasseRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.CompteService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.util.Map;

@Path("/compte")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class CompteResource {

    @Inject
    CompteService service;

    @Inject
    ValidationService validation;

    /** Ferme aussi toutes les sessions : l'application renvoie vers la connexion. */
    @POST
    @Path("/mot-de-passe")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response motDePasse(@Context SecurityContext security, MotDePasseRequest r) {
        validation.valider(r);
        service.changerMotDePasse(Outils.patienteId(security), r.ancien, r.nouveau);
        return Response.noContent().build();
    }

    /** Telechargement de toutes mes donnees (JSON). */
    @GET
    @Path("/export")
    public Response export(@Context SecurityContext security) {
        Map<String, Object> donnees = service.exporter(Outils.patienteId(security));
        return Response.ok(donnees).header("Content-Disposition", "attachment; filename=\"mes-donnees-lumina.json\"").build();
    }
}
