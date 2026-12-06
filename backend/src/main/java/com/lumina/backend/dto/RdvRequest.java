package com.lumina.backend.dto;

import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;

public class RdvRequest {
    @NotBlank @Size(max = 200)
    public String titre;

    /** Format ISO, ex. 2026-12-20T09:30:00Z ou 2026-12-20T10:30:00+01:00 */
    @NotNull
    public OffsetDateTime dateHeure;

    @Size(max = 255)
    public String lieu;

    @Size(max = 150)
    public String professionnel;

    @Size(max = 100)
    public String specialite;

    @Size(max = 5000)
    public String notes;

    /** Facultatif : par defaut "prevu". */
    @Pattern(regexp = "prevu|effectue|annule", message = "statut : prevu, effectue ou annule")
    public String statut;

    /** Facultatif : par defaut true. */
    public Boolean rappelActif;

    /** Facultatif : un evenement du parcours de la meme patiente. */
    public Long evenementId;
}
