package com.lumina.backend.resource;

import com.lumina.backend.dto.ConversationDto;
import com.lumina.backend.dto.ConversationRequest;
import com.lumina.backend.dto.EchangeDto;
import com.lumina.backend.dto.MessageDto;
import com.lumina.backend.dto.MessageRequest;
import com.lumina.backend.dto.MessageValidationRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.AssistantClient;
import com.lumina.backend.service.AssistantLocal;
import com.lumina.backend.service.AssistantService;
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

/**
 * Assistant intelligent : conversations, messages et validation des syntheses.
 * Aucun diagnostic, pronostic, traitement ni modification de prescription (voir AssistantService).
 */
@Path("/assistant")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class AssistantResource {

    @Inject
    AssistantService service;

    @Inject
    AssistantClient client;

    @Inject
    AssistantLocal local;

    @Inject
    ValidationService validation;

    @POST
    @Path("/conversations")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response creer(@Context SecurityContext security, ConversationRequest r) {
        if (r != null) {
            validation.valider(r);
        }
        return Response.status(201).entity(service.creer(Outils.patienteId(security), r == null ? null : r.titre)).build();
    }

    @GET
    @Path("/conversations")
    public List<ConversationDto> lister(@Context SecurityContext security,
                                        @QueryParam("limit") @DefaultValue("30") int limit,
                                        @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), limit, offset);
    }

    @GET
    @Path("/conversations/{id}")
    public ConversationDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    @DELETE
    @Path("/conversations/{id}")
    public Response supprimer(@Context SecurityContext security, @PathParam("id") Long id) {
        service.supprimer(Outils.patienteId(security), id);
        return Response.noContent().build();
    }

    @POST
    @Path("/conversations/{id}/messages")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response envoyer(@Context SecurityContext security, @PathParam("id") Long id, MessageRequest r) {
        validation.valider(r);
        Long pid = Outils.patienteId(security);
        AssistantService.Preparation prep = service.preparer(pid, id, r);
        if (prep.refus() != null) {
            return Response.status(201).entity(EchangeDto.de(prep.question(), prep.refus(), true)).build();
        }
        // Appel au service externe HORS transaction : la base n'est pas bloquee pendant l'attente
        String texte = client.repondre(prep.contexte(), prep.historique());
        if (texte == null || texte.isBlank()) {
            // Service externe absent ou en erreur : reponse de secours par regles, la conversation est quand meme enregistree.
            texte = local.repondre(prep.question().contenu, prep.contexte());
        }
        return Response.status(201).entity(service.terminer(pid, id, prep.question(), texte)).build();
    }

    /** La patiente valide (valide=true) ou refuse (valide=false) une synthese de l'assistant. */
    @POST
    @Path("/messages/{id}/validation")
    @Consumes(MediaType.APPLICATION_JSON)
    public MessageDto valider(@Context SecurityContext security, @PathParam("id") Long id, MessageValidationRequest r) {
        validation.valider(r);
        return service.valider(Outils.patienteId(security), id, r.valide);
    }
}
