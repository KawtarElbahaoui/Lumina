package com.lumina.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class VerifierEmailRequest {
    @NotBlank @Size(max = 200)
    public String token;
}
