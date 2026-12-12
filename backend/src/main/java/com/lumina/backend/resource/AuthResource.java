package com.lumina.backend.resource;

import com.lumina.backend.dto.LoginRequest;
import com.lumina.backend.dto.RefreshRequest;
import com.lumina.backend.dto.RegisterRequest;
import com.lumina.backend.dto.RenvoiVerificationRequest;
import com.lumina.backend.dto.VerifierEmailRequest;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.service.AuthService;
import com.lumina.backend.service.CourrielService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.validation.Validator;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import java.util.stream.Collectors;

@Path("/auth")
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    AuthService service;

    @Inject
    CourrielService courriel;

    @Inject
    Validator validator;

    @POST
    @Path("/register")
    public Response register(RegisterRequest r) {
        valider(r);
        Map<String, Object> profil = service.inscrire(r);
        // Envoi hors transaction : un serveur de courriel lent ne bloque jamais la base. Un echec n'annule pas l'inscription.
        boolean envoye = false;
        if (Boolean.TRUE.equals(profil.get("verificationRequise"))) {
            String jeton = service.nouveauJetonVerification((Long) profil.get("id"));
            envoye = courriel.envoyerVerification((String) profil.get("email"), (String) profil.get("prenom"), jeton);
        }
        Map<String, Object> reponse = new java.util.LinkedHashMap<>(profil);
        reponse.put("verificationEnvoyee", envoye);
        return Response.status(201).entity(reponse).build();
    }

    @POST
    @Path("/verify-email")
    public Response verifierEmail(VerifierEmailRequest r) {
        valider(r);
        service.verifierEmail(r.token);
        return Response.noContent().build();
    }

    /** Renvoie toujours 204 : on ne revele pas si une adresse a un compte. */
    @POST
    @Path("/resend-verification")
    public Response renvoyer(RenvoiVerificationRequest r) {
        valider(r);
        String[] a = service.preparerRenvoi(r.email);
        if (a != null) {
            courriel.envoyerVerification(a[0], a[1], a[2]);
        }
        return Response.noContent().build();
    }

    @POST
    @Path("/login")
    public Map<String, Object> login(LoginRequest r) {
        valider(r);
        return service.connecter(r);
    }

    @POST
    @Path("/refresh")
    public Map<String, Object> refresh(RefreshRequest r) {
        valider(r);
        return service.rafraichir(r.refreshToken);
    }

    @POST
    @Path("/logout")
    public Response logout(RefreshRequest r) {
        valider(r);
        service.deconnecter(r.refreshToken);
        return Response.noContent().build();
    }

    private <T> void valider(T objet) {
        if (objet == null) {
            throw new ApiException(400, "Corps JSON manquant");
        }
        String erreurs = validator.validate(objet).stream()
                .map(v -> v.getPropertyPath() + " : " + v.getMessage())
                .sorted()
                .collect(Collectors.joining(" ; "));
        if (!erreurs.isEmpty()) {
            throw new ApiException(400, erreurs);
        }
    }
}
