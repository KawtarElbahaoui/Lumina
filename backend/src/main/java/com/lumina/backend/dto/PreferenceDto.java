package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;

@JsonbNillable
public class PreferenceDto {
    public String categorie;
    public boolean active;
    public String frequence;
    public int delaiRappelHeures;

    public static PreferenceDto de(String categorie, boolean active, String frequence, int delai) {
        PreferenceDto d = new PreferenceDto();
        d.categorie = categorie;
        d.active = active;
        d.frequence = frequence;
        d.delaiRappelHeures = delai;
        return d;
    }
}
