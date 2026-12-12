package com.lumina.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Meme forme que PushSubscription.toJSON() du navigateur, aplatie. */
public class AbonnementRequest {
    @NotBlank @Size(max = 2000)
    public String endpoint;
    @NotBlank @Size(max = 500)
    public String p256dh;
    @NotBlank @Size(max = 500)
    public String auth;
}
