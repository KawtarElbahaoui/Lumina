package com.lumina.backend.resource;

import com.lumina.backend.dto.OcrDonnees;
import com.lumina.backend.dto.OcrDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.OcrService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/** Verification d'une lecture OCR : la patiente corrige puis confirme, ou rejette. L'OCR ne cree jamais de prescription. */
@Path("/ocr")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class OcrResource {

    @Inject
    OcrService service;

    @Inject
    ValidationService validation;

    @GET
    @Path("/{id}")
    public OcrDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    /** Le corps contient les informations relues et corrigees par la patiente : c'est ce qui est conserve. */
    @POST
    @Path("/{id}/confirmation")
    @Consumes(MediaType.APPLICATION_JSON)
    public OcrDto confirmer(@Context SecurityContext security, @PathParam("id") Long id, OcrDonnees r) {
        validation.valider(r);
        return service.confirmer(Outils.patienteId(security), id, r);
    }

    @POST
    @Path("/{id}/rejet")
    public OcrDto rejeter(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.rejeter(Outils.patienteId(security), id);
    }
}
