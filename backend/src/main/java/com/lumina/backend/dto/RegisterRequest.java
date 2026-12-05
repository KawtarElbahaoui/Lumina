package com.lumina.backend.dto;

import jakarta.validation.constraints.*;

public class RegisterRequest {
    @NotBlank @Email @Size(max = 255)
    public String email;

    @NotBlank @Size(min = 8, max = 72)
    public String motDePasse;

    @Size(max = 100)
    public String prenom;

    @Size(max = 100)
    public String nom;

    @AssertTrue(message = "vous devez accepter les conditions d'utilisation")
    public boolean accepteCgu;

    @AssertTrue(message = "le consentement aux donnees de sante est obligatoire")
    public boolean accepteDonneesSante;
}
