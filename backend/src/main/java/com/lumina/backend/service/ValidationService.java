package com.lumina.backend.service;

import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Validator;
import java.util.stream.Collectors;

/** Applique les regles de validation (@NotBlank, @Size...) d'un DTO et renvoie une erreur 400 lisible. */
@ApplicationScoped
public class ValidationService {

    @Inject
    Validator validator;

    public <T> void valider(T objet) {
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
