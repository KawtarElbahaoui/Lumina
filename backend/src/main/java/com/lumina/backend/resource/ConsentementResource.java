package com.lumina.backend.resource;

import com.lumina.backend.dto.ConsentementRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.AbonnementPushService;
import com.lumina.backend.service.AuditService;
import com.lumina.backend.service.ConsentementService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.LinkedHashMap;
import java.util.Map;

/** Consentements de la patiente (transcription vocale, OCR, assistant IA...). Chaque changement est trace. */
@Path("/consentements")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ConsentementResource {

    @Inject
    ConsentementService service;

    @Inject
    ValidationService validation;

    @Inject
    AuditService audit;

    @Inject
    AbonnementPushService abonnementsPush;

    @GET
    public Map<String, Boolean> etat(@Context SecurityContext security) {
        return service.etat(Outils.patienteId(security));
    }

    @PUT
    @Path("/{type}")
    public Map<String, Object> modifier(@Context SecurityContext security, @PathParam("type") String type, ConsentementRequest r) {
        validation.valider(r);
        Long pid = Outils.patienteId(security);
        boolean accorde = service.enregistrer(pid, type, r.accorde);
        if (!accorde && "notifications_push".equals(type)) {
            abonnementsPush.desactiverTout(pid); // plus aucun push sans autorisation
        }
        audit.noter(pid, accorde ? "CONSENTEMENT_ACCORDE" : "CONSENTEMENT_RETIRE", type, null);
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("type", type);
        dto.put("accorde", accorde);
        return dto;
    }
}
