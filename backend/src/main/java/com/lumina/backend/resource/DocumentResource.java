package com.lumina.backend.resource;

import com.lumina.backend.dto.DocumentDto;
import com.lumina.backend.dto.DocumentRequest;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.DocumentService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Coffre-fort : envoi, liste, recherche, modification, telechargement et suppression des documents. */
@Path("/documents")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class DocumentResource {

    @Inject
    DocumentService service;

    @Inject
    ValidationService validation;

    /**
     * multipart/form-data : fichier (obligatoire), nom, typeDocument, categorie, description,
     * dateDocument (AAAA-MM-JJ), evenementId, origine (import|photo).
     */
    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response envoyer(@Context SecurityContext security, List<EntityPart> parts) {
        Long pid = Outils.patienteId(security);
        byte[] fichier = null;
        String nomEnvoye = null;
        DocumentRequest r = new DocumentRequest();
        String origine = null;
        for (EntityPart p : parts) {
            String champ = p.getName();
            if ("fichier".equals(champ)) {
                fichier = octets(p, DocumentService.TAILLE_MAX);
                nomEnvoye = p.getFileName().orElse(null);
            } else if ("nom".equals(champ)) {
                r.nom = texte(p);
            } else if ("typeDocument".equals(champ)) {
                r.typeDocument = texte(p);
            } else if ("categorie".equals(champ)) {
                r.categorie = texte(p);
            } else if ("description".equals(champ)) {
                r.description = texte(p);
            } else if ("dateDocument".equals(champ)) {
                r.dateDocument = Outils.date(texte(p), "dateDocument");
            } else if ("evenementId".equals(champ)) {
                String v = texte(p);
                try {
                    r.evenementId = v == null ? null : Long.valueOf(v);
                } catch (NumberFormatException e) {
                    throw new ApiException(400, "evenementId doit etre un nombre entier");
                }
            } else if ("origine".equals(champ)) {
                origine = texte(p);
            }
        }
        if (fichier == null || fichier.length == 0) {
            throw new ApiException(400, "Champ fichier manquant ou vide");
        }
        // valeurs par defaut : nom du fichier sans extension, type "autre"
        if (Outils.nettoyer(r.nom) == null) {
            String base = nomEnvoye == null ? "Document" : nomEnvoye.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
            r.nom = Outils.nettoyer(base) == null ? "Document" : base;
        }
        if (Outils.nettoyer(r.typeDocument) == null) {
            r.typeDocument = "autre";
        }
        validation.valider(r);
        DocumentDto d = service.envoyer(pid, fichier, r, origine);
        return Response.status(201).entity(d).build();
    }

    @GET
    public List<DocumentDto> lister(@Context SecurityContext security,
                                    @QueryParam("q") String recherche,
                                    @QueryParam("type") String type,
                                    @QueryParam("limit") @DefaultValue("50") int limit,
                                    @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), recherche, type, limit, offset);
    }

    @GET
    @Path("/{id}")
    public DocumentDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public DocumentDto modifier(@Context SecurityContext security, @PathParam("id") Long id, DocumentRequest r) {
        validation.valider(r);
        return service.modifier(Outils.patienteId(security), id, r);
    }

    /** Telechargement : passe toujours par ici, apres verification du proprietaire. */
    @GET
    @Path("/{id}/fichier")
    @Produces({"application/pdf", "image/jpeg", "image/png", MediaType.APPLICATION_JSON})
    public Response fichier(@Context SecurityContext security, @PathParam("id") Long id,
                            @QueryParam("inline") @DefaultValue("false") boolean enLigne) {
        DocumentService.Fichier f = service.telecharger(Outils.patienteId(security), id);
        return Response.ok(f.contenu(), f.typeMime())
                .header("Cache-Control", "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", (enLigne ? "inline" : "attachment") + "; filename=\"" + f.nom() + "\"")
                .build();
    }

    @DELETE
    @Path("/{id}")
    public Response supprimer(@Context SecurityContext security, @PathParam("id") Long id) {
        service.supprimer(Outils.patienteId(security), id);
        return Response.noContent().build();
    }

    private static String texte(EntityPart part) {
        return Outils.nettoyer(new String(octets(part, 10_000), StandardCharsets.UTF_8));
    }

    private static byte[] octets(EntityPart part, int max) {
        try (InputStream in = part.getContent()) {
            byte[] b = in.readNBytes(max + 1);
            if (b.length > max) {
                throw new ApiException(413, max == DocumentService.TAILLE_MAX
                        ? "Fichier trop volumineux (8 Mo maximum)" : "Champ trop long");
            }
            return b;
        } catch (IOException e) {
            throw new ApiException(400, "Lecture du fichier impossible");
        }
    }
}
