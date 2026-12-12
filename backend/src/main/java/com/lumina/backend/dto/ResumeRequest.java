package com.lumina.backend.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public class ResumeRequest {
    /** Format AAAA-MM-JJ. */
    @NotNull
    public LocalDate periodeDebut;

    @NotNull
    public LocalDate periodeFin;

    /** Parmi : parcours, symptomes, consultation. Absent : parcours + symptomes (+ consultation si rendezVousId). */
    public List<String> rubriques;

    /** Obligatoire avec la rubrique \"consultation\". */
    public Long rendezVousId;
}
