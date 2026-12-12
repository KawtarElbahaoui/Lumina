package com.lumina.backend.resource;

import com.lumina.backend.service.ImageRecommandationService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Response;

/**
 * GET /api/images-reco/{origine}/{id} : image d'une recommandation (une balise img ne peut pas envoyer de jeton).
 * Ne contient aucune donnee de patiente : seulement l'image publique de la page source d'un evenement.
 */
@Path("/images-reco")
@RequestScoped
public class ImageRecommandationResource {

    @Inject
    ImageRecommandationService service;

    @GET
    @Path("/{origine}/{id}")
    @Produces("*/*")
    public Response image(@PathParam("origine") String origine, @PathParam("id") long id) {
        ImageRecommandationService.Image img = service.servir(origine, id);
        if (img == null) {
            return Response.status(404).header("Cache-Control", "no-store").build();
        }
        return Response.ok(img.octets(), img.mime())
                .header("Cache-Control", "public, max-age=604800")
                .header("X-Content-Type-Options", "nosniff").build();
    }
}
