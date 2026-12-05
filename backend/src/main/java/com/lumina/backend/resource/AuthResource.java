package com.lumina.backend.resource;

import com.lumina.backend.dto.LoginRequest;
import com.lumina.backend.dto.RefreshRequest;
import com.lumina.backend.dto.RegisterRequest;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.service.AuthService;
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
    Validator validator;

    @POST
    @Path("/register")
    public Response register(RegisterRequest r) {
        valider(r);
        return Response.status(201).entity(service.inscrire(r)).build();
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
