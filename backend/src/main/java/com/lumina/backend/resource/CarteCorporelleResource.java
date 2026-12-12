package com.lumina.backend.resource;

import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.dto.ZoneResumeDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.CarteService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;

/**
 * Carte corporelle. Pour AJOUTER un ressenti sur une zone, on utilise POST /api/symptomes
 * avec zoneCorporelleId et sourceSaisie = "carte_corporelle" (deja fait en phase 3).
 */
@Path("/carte-corporelle")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class CarteCorporelleResource {

    @Inject
    CarteService service;

    /** ?du=2026-11-01&au=2026-12-06 (facultatifs). Renvoie toujours les 12 zones. */
    @GET
    @Path("/resume")
    public List<ZoneResumeDto> resume(@Context SecurityContext security, @QueryParam("du") String du, @QueryParam("au") String au) {
        return service.resume(Outils.patienteId(security), du, au);
    }

    @GET
    @Path("/zones/{zoneId}/symptomes")
    public List<SymptomeDto> ressentis(@Context SecurityContext security, @PathParam("zoneId") int zoneId,
                                       @QueryParam("limit") @DefaultValue("10") int limit) {
        return service.ressentisDeZone(Outils.patienteId(security), zoneId, limit);
    }
}
