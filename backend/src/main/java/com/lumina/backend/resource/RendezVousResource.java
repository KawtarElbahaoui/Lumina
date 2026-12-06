package com.lumina.backend.resource;

import com.lumina.backend.dto.RdvDto;
import com.lumina.backend.dto.RdvRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.RendezVousService;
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

@Path("/rendez-vous")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class RendezVousResource {

    @Inject
    RendezVousService service;

    @Inject
    ValidationService validation;

    /** Filtres facultatifs : ?aVenir=true&statut=prevu&du=&au=&limit=&offset= */
    @GET
    public List<RdvDto> lister(@Context SecurityContext security,
                               @QueryParam("du") String du,
                               @QueryParam("au") String au,
                               @QueryParam("statut") String statut,
                               @QueryParam("aVenir") @DefaultValue("false") boolean aVenir,
                               @QueryParam("limit") @DefaultValue("50") int limit,
                               @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), du, au, statut, aVenir, limit, offset);
    }

    @GET
    @Path("/{id}")
    public RdvDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    @POST
    public Response creer(@Context SecurityContext security, RdvRequest r) {
        validation.valider(r);
        return Response.status(201).entity(service.creer(Outils.patienteId(security), r)).build();
    }

    @PUT
    @Path("/{id}")
    public RdvDto modifier(@Context SecurityContext security, @PathParam("id") Long id, RdvRequest r) {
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
