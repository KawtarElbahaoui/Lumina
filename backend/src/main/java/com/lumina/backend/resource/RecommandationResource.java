package com.lumina.backend.resource;

import com.lumina.backend.dto.RecommandationDto;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.RechercheWebService;
import com.lumina.backend.service.RecommandationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;
import java.util.Map;

/** Mes recommandations : contenu verifie + evenements du web, classes selon la zone du profil de la patiente. */
@Path("/recommandations")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class RecommandationResource {

    @Inject
    RecommandationService service;

    @Inject
    RechercheWebService web;

    /** ?categorie=&q=&limit=&offset= . La zone n'est pas un parametre : elle vient du profil (aucun filtre, seulement un classement). */
    @GET
    public List<RecommandationDto> lister(@Context SecurityContext security,
                                          @QueryParam("categorie") String categorie,
                                          @QueryParam("q") String q,
                                          @QueryParam("limit") @DefaultValue("100") int limit,
                                          @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), categorie, q, limit, offset);
    }

    /**
     * POST /api/recommandations/actualiser : cherche de nouveaux evenements sur le web pour la zone du profil
     * (au plus une recherche par requete et par jour). etat : ok | deja_a_jour | non_configure | erreur.
     */
    @POST
    @Path("/actualiser")
    public Map<String, Object> actualiser(@Context SecurityContext security) {
        RechercheWebService.Etat e = web.actualiser(Outils.patienteId(security));
        return Map.of("etat", e.etat(), "ajoutes", e.ajoutes());
    }
}
