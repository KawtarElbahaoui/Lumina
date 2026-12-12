package com.lumina.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Rappel de medicament saisi par la patiente. VOLONTAIREMENT aucune dose :
 * l'application ne fixe, ne calcule et ne suggere aucun traitement.
 */
public class RappelRequest {
    @NotBlank @Size(max = 200)
    public String nomMedicament;

    /** 1 = lundi ... 7 = dimanche. Absent = tous les jours. */
    public List<Integer> joursSemaine;

    /** Heures au format HH:mm (au moins une, 12 au plus). */
    public List<String> horaires;

    /** AAAA-MM-JJ, facultatif. */
    public String dateDebut;
    public String dateFin;

    @Pattern(regexp = "actif|suspendu", message = "statut : actif ou suspendu")
    public String statut;

    /** Facultatif : une ordonnance de la meme patiente. */
    public Long documentId;
}
