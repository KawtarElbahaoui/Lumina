package com.lumina.backend.resource;

import com.lumina.backend.dto.RappelDto;
import com.lumina.backend.dto.RappelRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.RappelService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;

/** Rappels de medicaments (nom + jours + heures). Aucune dose n'est acceptee ni enregistree. */
@Path("/rappels-medicaments")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class RappelMedicamentResource {

    @Inject
    RappelService service;

    @Inject
    ValidationService validation;

    @GET
    public List<RappelDto> lister(@Context SecurityContext security) {
        return service.lister(Outils.patienteId(security));
    }

    @GET
    @Path("/{id}")
    public RappelDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    @POST
    public Response creer(@Context SecurityContext security, RappelRequest r) {
        validation.valider(r);
        return Response.status(201).entity(service.creer(Outils.patienteId(security), r)).build();
    }

    @PUT
    @Path("/{id}")
    public RappelDto modifier(@Context SecurityContext security, @PathParam("id") Long id, RappelRequest r) {
        validation.valider(r);
        return service.modifier(Outils.patienteId(security), id, r);
    }

    @DELETE
    @Path("/{id}")
    public Response supprimer(@Context SecurityContext security, @PathParam("id") Long id) {
        service.supprimer(Outils.patienteId(security), id);
        return Response.noContent().build();
    }
}
