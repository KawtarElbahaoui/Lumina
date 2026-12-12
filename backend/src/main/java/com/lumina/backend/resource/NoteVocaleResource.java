package com.lumina.backend.resource;

import com.lumina.backend.dto.NoteValidationRequest;
import com.lumina.backend.dto.NoteVocaleDto;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.security.Secured;
import com.lumina.backend.service.NoteVocaleService;
import com.lumina.backend.service.TranscriptionService;
import com.lumina.backend.service.ValidationService;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.EntityPart;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Journal vocal : envoi de l'audio, transcription proposee, puis validation explicite par la patiente. */
@Path("/notes-vocales")
@Secured
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class NoteVocaleResource {

    @Inject
    NoteVocaleService service;

    @Inject
    TranscriptionService transcription;

    @Inject
    ValidationService validation;

    /** multipart/form-data : audio (fichier), langue (fr|ar|ary, facultatif), dureeSecondes (facultatif). */
    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response creer(@Context SecurityContext security, List<EntityPart> parts) {
        Long pid = Outils.patienteId(security);
        byte[] audio = null;
        String langue = null;
        Integer duree = null;
        for (EntityPart p : parts) {
            String nom = p.getName();
            if ("audio".equals(nom)) {
                audio = octets(p);
            } else if ("langue".equals(nom)) {
                langue = Outils.nettoyer(new String(octets(p), StandardCharsets.UTF_8));
            } else if ("dureeSecondes".equals(nom)) {
                try {
                    duree = Integer.valueOf(new String(octets(p), StandardCharsets.UTF_8).trim());
                } catch (NumberFormatException e) {
                    throw new ApiException(400, "dureeSecondes doit etre un nombre entier");
                }
            }
        }
        if (audio == null || audio.length == 0) {
            throw new ApiException(400, "Champ audio manquant ou vide");
        }
        String extension = NoteVocaleService.extensionAudio(audio);
        if (extension == null) {
            throw new ApiException(400, "Format audio non reconnu (webm, ogg, m4a, wav ou mp3)");
        }

        NoteVocaleDto note = service.demarrer(pid, audio, extension, langue, duree);

        // Appel au service externe HORS transaction : la base n'est pas bloquee pendant l'attente
        TranscriptionService.Resultat res = transcription.transcrire(audio, extension, NoteVocaleService.typeMime(extension), langue);
        String texte = null;
        String langueTexte = null;
        String avertissement = null;
        if (res == null) {
            avertissement = "La transcription automatique est indisponible : saisissez le texte vous-m\u00eame.";
        } else if (res.texte().isBlank()) {
            avertissement = "Aucune parole d\u00e9tect\u00e9e : saisissez le texte vous-m\u00eame ou r\u00e9essayez.";
        } else {
            texte = res.texte();
            langueTexte = res.langue();
        }
        return Response.status(201).entity(service.terminer(pid, note.id, texte, langueTexte, avertissement)).build();
    }

    @GET
    public List<NoteVocaleDto> lister(@Context SecurityContext security,
                                      @QueryParam("statut") String statut,
                                      @QueryParam("limit") @DefaultValue("20") int limit,
                                      @QueryParam("offset") @DefaultValue("0") int offset) {
        return service.lister(Outils.patienteId(security), statut, limit, offset);
    }

    @GET
    @Path("/{id}")
    public NoteVocaleDto lire(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.lire(Outils.patienteId(security), id);
    }

    /** Le texte envoye ici (relu et corrige par la patiente) devient la note definitive. */
    @POST
    @Path("/{id}/validation")
    @Consumes(MediaType.APPLICATION_JSON)
    public NoteVocaleDto valider(@Context SecurityContext security, @PathParam("id") Long id, NoteValidationRequest r) {
        validation.valider(r);
        return service.valider(Outils.patienteId(security), id, r);
    }

    @POST
    @Path("/{id}/annulation")
    public NoteVocaleDto annuler(@Context SecurityContext security, @PathParam("id") Long id) {
        return service.annuler(Outils.patienteId(security), id);
    }

    private static byte[] octets(EntityPart part) {
        try (InputStream in = part.getContent()) {
            byte[] b = in.readNBytes(NoteVocaleService.TAILLE_MAX + 1);
            if (b.length > NoteVocaleService.TAILLE_MAX) {
                throw new ApiException(413, "Enregistrement trop volumineux (8 Mo maximum)");
            }
            return b;
        } catch (IOException e) {
            throw new ApiException(400, "Lecture du fichier impossible");
        }
    }
}
