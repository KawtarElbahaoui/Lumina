package com.lumina.backend.resource;

import com.lumina.backend.dto.AbonnementRequest;
import com.lumina.backend.push.PushClient;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.AbonnementPushService;
import com.lumina.backend.service.ConsentementService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.util.LinkedHashMap;
import java.util.Map;

@Path("/push")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PushResource {

    @Inject
    PushClient client;

    @Inject
    AbonnementPushService service;

    @Inject
    ConsentementService consentements;

    @Inject
    ValidationService validation;

    /** Etat du push pour la patiente : le serveur est-il configure, a-t-elle autorise, a-t-elle un appareil abonne. */
    @GET
    @Path("/etat")
    public Map<String, Object> etat(@Context SecurityContext security) {
        Long pid = Outils.patienteId(security);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("serveurConfigure", client.clePublique() != null && client.actif());
        m.put("clePublique", client.clePublique());
        m.put("autorise", consentements.accorde(pid, "notifications_push"));
        m.put("appareilAbonne", service.aUnAbonnementActif(pid));
        return m;
    }

    @POST
    @Path("/abonnements")
    public Response abonner(@Context SecurityContext security, @HeaderParam(HttpHeaders.USER_AGENT) String userAgent, AbonnementRequest r) {
        validation.valider(r);
        service.abonner(Outils.patienteId(security), r, userAgent);
        return Response.noContent().build();
    }

    @POST
    @Path("/abonnements/retrait")
    public Response retirer(@Context SecurityContext security, AbonnementRequest r) {
        validation.valider(r);
        service.retirer(Outils.patienteId(security), r.endpoint);
        return Response.noContent().build();
    }
}
