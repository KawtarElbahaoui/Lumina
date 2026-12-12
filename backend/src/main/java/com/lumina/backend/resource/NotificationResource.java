package com.lumina.backend.resource;

import com.lumina.backend.dto.NotificationDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.NotificationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Path("/notifications")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class NotificationResource {

    @Inject
    NotificationService service;

    /** ?nonLues=true&limit=&offset= */
    @GET
    public List<NotificationDto> lister(@Context SecurityContext security,
                                        @QueryParam("nonLues") @DefaultValue("false") boolean nonLues,
                                        @QueryParam("limit") @DefaultValue("50") int limit,
                                        @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), nonLues, limit, offset);
    }

    @GET
    @Path("/compteur")
    public Map<String, Integer> compteur(@Context SecurityContext security) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("nonLues", service.compterNonLues(Outils.patienteId(security)));
        return m;
    }

    /** Delai (jours) avant rappel d'une notification non lue, et nombre maximal de rappels. */
    @GET
    @Path("/reglage")
    public Map<String, Integer> reglage(@Context SecurityContext security) {
        Object[] r = service.reglage(Outils.patienteId(security));
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("delaiJours", ((Number) r[0]).intValue());
        m.put("maxRappels", ((Number) r[1]).intValue());
        return m;
    }

    @PUT
    @Path("/reglage")
    @Consumes(MediaType.APPLICATION_JSON)
    public Map<String, Integer> changerReglage(@Context SecurityContext security, Map<String, Integer> corps) {
        if (corps == null || corps.get("delaiJours") == null || corps.get("maxRappels") == null) {
            throw new com.lumina.backend.exception.ApiException(400, "delaiJours et maxRappels sont obligatoires");
        }
        service.changerReglage(Outils.patienteId(security), corps.get("delaiJours"), corps.get("maxRappels"));
        return reglage(security);
    }

    @POST
    @Path("/{id}/lecture")
    public NotificationDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.marquerLue(Outils.patienteId(security), id);
    }

    @POST
    @Path("/lecture")
    public Map<String, Integer> toutLire(@Context SecurityContext security) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("marquees", service.toutMarquerLu(Outils.patienteId(security)));
        return m;
    }
}
