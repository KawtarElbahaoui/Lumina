package com.lumina.backend.dto;

import jakarta.validation.constraints.*;

public class QuestionRequest {
    /** Obligatoire a la creation ; facultatif a la modification. */
    @Size(max = 1000)
    public String texte;

    public Boolean abordee;

    @Min(0) @Max(1000)
    public Integer ordre;
}
