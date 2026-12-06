package com.lumina.backend.resource;

import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.dto.SymptomeRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.SymptomeService;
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

@Path("/symptomes")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class SymptomeResource {

    @Inject
    SymptomeService service;

    @Inject
    ValidationService validation;

    /** Filtres facultatifs : ?du=2026-12-01&au=2026-12-31&type=douleur&limit=50&offset=0 */
    @GET
    public List<SymptomeDto> lister(@Context SecurityContext security,
                                    @QueryParam("du") String du,
                                    @QueryParam("au") String au,
                                    @QueryParam("type") String type,
                                    @QueryParam("limit") @DefaultValue("50") int limit,
                                    @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), du, au, type, limit, offset);
    }

    @GET
    @Path("/{id}")
    public SymptomeDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    @POST
    public Response creer(@Context SecurityContext security, SymptomeRequest r) {
        validation.valider(r);
        return Response.status(201).entity(service.creer(Outils.patienteId(security), r)).build();
    }

    @PUT
    @Path("/{id}")
    public SymptomeDto modifier(@Context SecurityContext security, @PathParam("id") Long id, SymptomeRequest r) {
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
