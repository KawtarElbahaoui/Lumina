package com.lumina.backend.resource;

import com.lumina.backend.dto.ResumeDto;
import com.lumina.backend.dto.ResumeRequest;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.ResumeService;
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

/** Resume PDF : apercu -> validation -> telechargement. Le PDF valide est aussi range dans le coffre-fort. */
@Path("/resumes")
@Secured
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ResumeResource {
    private static final String PDF = "application/pdf";

    @Inject
    ResumeService service;

    @Inject
    ValidationService validation;

    @POST
    @Path("/apercu")
    public Response apercu(@Context SecurityContext security, ResumeRequest r) {
        validation.valider(r);
        return Response.status(201).entity(service.apercu(Outils.patienteId(security), r)).build();
    }

    @GET
    public List<ResumeDto> lister(@Context SecurityContext security,
                                  @QueryParam("limit") @DefaultValue("20") int limit,
                                  @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), limit, offset);
    }

    @GET
    @Path("/{id}")
    public ResumeDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    /** PDF d'apercu avec filigrane (resume pas encore valide). */
    @GET
    @Path("/{id}/apercu")
    @Produces(PDF)
    public Response pdfApercu(@Context SecurityContext security, @PathParam("id") Long id) {
        byte[] pdf = service.pdfApercu(Outils.patienteId(security), id);
        return Response.ok(pdf).header("Cache-Control", "no-store")
                .header("Content-Disposition", "inline; filename=\"apercu-resume.pdf\"").build();
    }

    @POST
    @Path("/{id}/validation")
    public ResumeDto valider(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.valider(Outils.patienteId(security), id);
    }

    /** PDF definitif (resume valide). */
    @GET
    @Path("/{id}/pdf")
    @Produces(PDF)
    public Response pdf(@Context SecurityContext security, @PathParam("id") Long id) {
        ResumeService.Fichier f = service.pdfValide(Outils.patienteId(security), id);
        return Response.ok(f.contenu()).header("Cache-Control", "no-store")
                .header("Content-Disposition", "attachment; filename=\"" + f.nom() + "\"").build();
    }

    @DELETE
    @Path("/{id}")
    public Response supprimer(@Context SecurityContext security, @PathParam("id") Long id) {
        service.supprimer(Outils.patienteId(security), id);
        return Response.noContent().build();
    }
}
