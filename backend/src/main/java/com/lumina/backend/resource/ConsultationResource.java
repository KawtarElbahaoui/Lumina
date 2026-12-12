package com.lumina.backend.resource;

import com.lumina.backend.dto.ConsultationDto;
import com.lumina.backend.dto.ConsultationResumeDto;
import com.lumina.backend.dto.NotesConsultationRequest;
import com.lumina.backend.dto.QuestionDto;
import com.lumina.backend.dto.QuestionRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.ConsultationService;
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

/** Preparation des consultations : notes et questions rattachees a un rendez-vous. */
@Path("/consultations")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ConsultationResource {

    @Inject
    ConsultationService service;

    @Inject
    ValidationService validation;

    @GET
    public List<ConsultationResumeDto> lister(@Context SecurityContext security,
                                              @QueryParam("limit") @DefaultValue("50") int limit,
                                              @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), limit, offset);
    }

    @GET
    @Path("/{rdvId}")
    public ConsultationDto lire(@Context SecurityContext security, @PathParam("rdvId") Long rdvId) {
        return service.lire(Outils.patienteId(security), rdvId);
    }

    @PUT
    @Path("/{rdvId}/notes")
    public ConsultationDto notes(@Context SecurityContext security, @PathParam("rdvId") Long rdvId, NotesConsultationRequest r) {
        validation.valider(r);
        return service.enregistrerNotes(Outils.patienteId(security), rdvId, r.notesPersonnelles);
    }

    @POST
    @Path("/{rdvId}/questions")
    public Response ajouter(@Context SecurityContext security, @PathParam("rdvId") Long rdvId, QuestionRequest r) {
        validation.valider(r);
        QuestionDto q = service.ajouterQuestion(Outils.patienteId(security), rdvId, r);
        return Response.status(201).entity(q).build();
    }

    @PUT
    @Path("/{rdvId}/questions/{questionId}")
    public QuestionDto modifier(@Context SecurityContext security, @PathParam("rdvId") Long rdvId,
                                @PathParam("questionId") Long questionId, QuestionRequest r) {
        validation.valider(r);
        return service.modifierQuestion(Outils.patienteId(security), rdvId, questionId, r);
    }

    @DELETE
    @Path("/{rdvId}/questions/{questionId}")
    public Response supprimer(@Context SecurityContext security, @PathParam("rdvId") Long rdvId,
                              @PathParam("questionId") Long questionId) {
        service.supprimerQuestion(Outils.patienteId(security), rdvId, questionId);
        return Response.noContent().build();
    }
}
