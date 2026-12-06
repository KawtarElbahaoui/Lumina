package com.lumina.backend.dto;

import com.lumina.backend.entity.EvenementParcours;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.LocalDate;

@JsonbNillable
public class EvenementDto {
    public Long id;
    public String type;
    public LocalDate dateEvenement;
    public String titre;
    public String description;
    /** "passe" ou "a_venir", calcule a chaque lecture (comme la vue v_evenement_parcours). */
    public String statut;

    public static EvenementDto de(EvenementParcours e, LocalDate aujourdhui) {
        EvenementDto d = new EvenementDto();
        d.id = e.id;
        d.type = e.type;
        d.dateEvenement = e.dateEvenement;
        d.titre = e.titre;
        d.description = e.description;
        d.statut = e.dateEvenement.isBefore(aujourdhui) ? "passe" : "a_venir";
        return d;
    }
}
