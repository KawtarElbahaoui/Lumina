package com.lumina.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Informations modifiables d'un document. Le fichier lui-meme ne change jamais. */
public class DocumentRequest {
    @NotBlank @Size(max = 255)
    public String nom;

    /** "resume_personnel" est reserve aux resumes PDF generes par Lumina. */
    @NotBlank
    @Pattern(regexp = "ordonnance|compte_rendu|resultat_examen|convocation|autre",
            message = "typeDocument : ordonnance, compte_rendu, resultat_examen, convocation ou autre")
    public String typeDocument;

    @Size(max = 100)
    public String categorie;

    @Size(max = 2000)
    public String description;

    public LocalDate dateDocument;

    /** Facultatif : rattache le document a un evenement du parcours de la patiente. */
    public Long evenementId;
}
