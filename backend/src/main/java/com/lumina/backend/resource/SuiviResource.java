package com.lumina.backend.resource;

import com.lumina.backend.dto.SuiviAnalyseDto;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.SuiviService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonObject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;

@Path("/suivi")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class SuiviResource {

    @Inject
    SuiviService service;

    /** GET /api/suivi/analyse?du=2026-12-01&au=2026-12-07 (par defaut : les 7 derniers jours). */
    @GET
    @Path("/analyse")
    public SuiviAnalyseDto analyse(@Context SecurityContext security, @QueryParam("du") String du, @QueryParam("au") String au) {
        return service.analyser(Outils.patienteId(security), du, au);
    }

    /** POST /api/suivi/extraction {"texte": "..."} : propose des entrees, n'enregistre rien. */
    @POST
    @Path("/extraction")
    public List<SuiviAnalyseDto.Proposition> extraction(@Context SecurityContext security, JsonObject corps) {
        String texte = corps == null ? null : corps.getString("texte", null);
        if (texte == null || texte.isBlank()) {
            throw new ApiException(400, "texte est obligatoire");
        }
        if (texte.length() > 5000) {
            throw new ApiException(400, "texte : 5000 caracteres maximum");
        }
        return service.extraire(Outils.patienteId(security), texte);
    }
}
