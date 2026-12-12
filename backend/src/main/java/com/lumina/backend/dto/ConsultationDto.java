package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import java.util.List;

/** Tout ce qu'il faut pour preparer un rendez-vous : le rendez-vous, les notes, les questions, les symptomes recents. */
@JsonbNillable
public class ConsultationDto {
    public RdvDto rendezVous;
    public String notesPersonnelles;
    public List<QuestionDto> questions;
    public List<SymptomeDto> symptomesRecents;
    public int joursSymptomes;
}
