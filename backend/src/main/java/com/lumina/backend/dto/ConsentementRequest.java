package com.lumina.backend.dto;

import jakarta.validation.constraints.NotNull;

public class ConsentementRequest {
    @NotNull
    public Boolean accorde;
}
