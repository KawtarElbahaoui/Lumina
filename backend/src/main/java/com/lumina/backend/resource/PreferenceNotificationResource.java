package com.lumina.backend.resource;

import com.lumina.backend.dto.PreferenceDto;
import com.lumina.backend.dto.PreferenceRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.PreferenceService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;

@Path("/preferences-notification")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PreferenceNotificationResource {

    @Inject
    PreferenceService service;

    @Inject
    ValidationService validation;

    @GET
    public List<PreferenceDto> lister(@Context SecurityContext security) {
        return service.lister(Outils.patienteId(security));
    }

    @PUT
    @Path("/{categorie}")
    public PreferenceDto modifier(@Context SecurityContext security, @PathParam("categorie") String categorie, PreferenceRequest r) {
        validation.valider(r);
        return service.modifier(Outils.patienteId(security), categorie, r);
    }
}
