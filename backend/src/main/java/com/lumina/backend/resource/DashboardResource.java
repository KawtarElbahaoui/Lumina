package com.lumina.backend.resource;

import com.lumina.backend.dto.DashboardDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.DashboardService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

@Path("/dashboard")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class DashboardResource {

    @Inject
    DashboardService service;

    @GET
    public DashboardDto vueEnsemble(@Context SecurityContext security) {
        return service.construire(Outils.patienteId(security));
    }
}
