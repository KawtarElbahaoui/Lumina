package com.lumina.backend.dto;

import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;

public class SymptomeRequest {
    /** Facultatif : par defaut, maintenant. Format ISO, ex. 2026-12-05T10:30:00Z */
    public OffsetDateTime dateObservation;

    @NotBlank
    @Pattern(regexp = "fatigue|douleur|nausee|sommeil|autre", message = "type : fatigue, douleur, nausee, sommeil ou autre")
    public String typeSymptome;

    @Size(max = 100)
    public String typeAutre;

    @Min(0) @Max(10)
    public Integer intensite;

    @Min(0) @Max(100000)
    public Integer dureeMinutes;

    @Size(max = 5000)
    public String commentaire;

    @Min(1) @Max(12)
    public Integer zoneCorporelleId;

    /** Facultatif : true si le symptome dure encore (defaut : false = termine). */
    public Boolean enCours;

    @Pattern(regexp = "manuel|carte_corporelle", message = "sourceSaisie : manuel ou carte_corporelle")
    public String sourceSaisie;
}
