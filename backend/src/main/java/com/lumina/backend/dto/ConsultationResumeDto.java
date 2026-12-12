package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;

@JsonbNillable
public class ConsultationResumeDto {
    public RdvDto rendezVous;
    public long nbQuestions;
    public boolean notesPresentes;
}
