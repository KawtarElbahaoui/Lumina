package com.lumina.backend.resource;

import com.lumina.backend.dto.EvenementDto;
import com.lumina.backend.dto.EvenementRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.EvenementService;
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

/** Mon parcours : evenements en ordre chronologique. */
@Path("/evenements")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class EvenementResource {

    @Inject
    EvenementService service;

    @Inject
    ValidationService validation;

    /** Filtres facultatifs : ?du=&au=&type=examen&statut=passe|a_venir&limit=&offset= */
    @GET
    public List<EvenementDto> lister(@Context SecurityContext security,
                                     @QueryParam("du") String du,
                                     @QueryParam("au") String au,
                                     @QueryParam("type") String type,
                                     @QueryParam("statut") String statut,
                                     @QueryParam("limit") @DefaultValue("50") int limit,
                                     @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), du, au, type, statut, limit, offset);
    }

    @GET
    @Path("/{id}")
    public EvenementDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    @POST
    public Response creer(@Context SecurityContext security, EvenementRequest r) {
        validation.valider(r);
        return Response.status(201).entity(service.creer(Outils.patienteId(security), r)).build();
    }

    @PUT
    @Path("/{id}")
    public EvenementDto modifier(@Context SecurityContext security, @PathParam("id") Long id, EvenementRequest r) {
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
