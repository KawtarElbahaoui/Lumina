package com.lumina.backend.dto;

import jakarta.validation.constraints.*;

public class LoginRequest {
    @NotBlank @Size(max = 255)
    public String email;

    @NotBlank @Size(max = 72)
    public String motDePasse;
}
