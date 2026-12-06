package com.lumina.backend.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public class EvenementRequest {
    @NotBlank
    @Pattern(regexp = "examen|consultation|seance_traitement|hospitalisation|suivi|autre",
            message = "type : examen, consultation, seance_traitement, hospitalisation, suivi ou autre")
    public String type;

    @NotNull
    public LocalDate dateEvenement;

    @NotBlank @Size(max = 200)
    public String titre;

    @Size(max = 5000)
    public String description;
}
