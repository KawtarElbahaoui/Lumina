package com.lumina.backend.dto;

import jakarta.validation.constraints.Pattern;

/** Tous les champs sont facultatifs : seuls ceux envoyes sont modifies. */
public class PreferenceRequest {
    public Boolean active;

    @Pattern(regexp = "faible|normale|quotidienne|hebdomadaire", message = "frequence : faible, normale, quotidienne ou hebdomadaire")
    public String frequence;

    /** 0 a 168 heures (verifie aussi par le service). */
    public Integer delaiRappelHeures;
}
