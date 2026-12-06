package com.lumina.backend.resource;

import com.lumina.backend.dto.ZoneDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.SymptomeService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.List;

/** Liste des 12 zones de la carte corporelle (pour le formulaire de symptome). */
@Path("/zones-corporelles")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class ZoneCorporelleResource {

    @Inject
    SymptomeService service;

    @GET
    public List<ZoneDto> lister() {
        return service.zones();
    }
}
