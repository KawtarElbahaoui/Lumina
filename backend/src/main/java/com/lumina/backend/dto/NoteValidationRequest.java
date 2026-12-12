package com.lumina.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public class NoteValidationRequest {
    /** Le texte relu et corrige par la patiente : c'est lui, et lui seul, qui est enregistre. */
    @NotBlank @Size(max = 5000)
    public String transcription;

    @Pattern(regexp = "fr|ar|ary", message = "langue : fr, ar ou ary")
    public String langue;

    /** Facultatif : cree aussi une entree de suivi (source \"vocal\") avec ce texte en commentaire. */
    @Valid
    public SymptomeRequest symptome;

    /** Facultatif : plusieurs entrees de suivi verifiees par la patiente (max 10), meme regle que "symptome". */
    @Valid @Size(max = 10)
    public java.util.List<SymptomeRequest> symptomes;
}
