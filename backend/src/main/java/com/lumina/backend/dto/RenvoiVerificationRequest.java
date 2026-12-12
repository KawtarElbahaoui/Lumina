package com.lumina.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RenvoiVerificationRequest {
    @NotBlank @Email @Size(max = 255)
    public String email;
}
