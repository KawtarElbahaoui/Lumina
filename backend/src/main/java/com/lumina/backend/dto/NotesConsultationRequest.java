package com.lumina.backend.dto;

import jakarta.validation.constraints.Size;

public class NotesConsultationRequest {
    @Size(max = 10000)
    public String notesPersonnelles;
}
