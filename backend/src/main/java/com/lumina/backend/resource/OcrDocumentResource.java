package com.lumina.backend.resource;

import com.lumina.backend.dto.OcrDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.OcrClient;
import com.lumina.backend.service.OcrService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

/** Lecture OCR d'un document du coffre-fort : POST lance la lecture, GET renvoie la derniere. */
@Path("/documents/{id}/ocr")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class OcrDocumentResource {

    @Inject
    OcrService service;

    @Inject
    OcrClient client;

    @POST
    public Response lancer(@Context SecurityContext security, @PathParam("id") Long documentId) {
        Long pid = Outils.patienteId(security);
        OcrService.Source source = service.preparer(pid, documentId);
        // Appel au service externe HORS transaction : la base n'est pas bloquee pendant l'attente
        String texte = client.lire(source.contenu(), source.nomFichier(), source.typeMime());
        return Response.status(201).entity(service.enregistrer(pid, documentId, texte)).build();
    }

    @GET
    public OcrDto derniere(@Context SecurityContext security, @PathParam("id") Long documentId) {
        return service.derniere(Outils.patienteId(security), documentId);
    }
}
