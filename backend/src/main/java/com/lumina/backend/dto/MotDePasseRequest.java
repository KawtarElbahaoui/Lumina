package com.lumina.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class MotDePasseRequest {
    @NotBlank @Size(max = 72)
    public String ancien;

    @NotBlank @Size(min = 8, max = 72, message = "le nouveau mot de passe doit faire entre 8 et 72 caracteres")
    public String nouveau;
}
