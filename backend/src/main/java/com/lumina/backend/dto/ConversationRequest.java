package com.lumina.backend.dto;

import jakarta.validation.constraints.Size;

public class ConversationRequest {
    @Size(max = 200)
    public String titre;
}
