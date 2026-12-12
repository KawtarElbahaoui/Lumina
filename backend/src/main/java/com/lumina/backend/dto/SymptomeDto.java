package com.lumina.backend.dto;

import com.lumina.backend.entity.Symptome;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.OffsetDateTime;

@JsonbNillable
public class SymptomeDto {
    public Long id;
    public OffsetDateTime dateObservation;
    public String typeSymptome;
    public String typeAutre;
    public Short intensite;
    public Integer dureeMinutes;
    public String commentaire;
    public Short zoneCorporelleId;
    public String sourceSaisie;
    public boolean enCours;

    public static SymptomeDto de(Symptome s) {
        SymptomeDto d = new SymptomeDto();
        d.id = s.id;
        d.dateObservation = s.dateObservation;
        d.typeSymptome = s.typeSymptome;
        d.typeAutre = s.typeAutre;
        d.intensite = s.intensite;
        d.dureeMinutes = s.dureeMinutes;
        d.commentaire = s.commentaire;
        d.zoneCorporelleId = s.zoneCorporelleId;
        d.sourceSaisie = s.sourceSaisie;
        d.enCours = s.enCours;
        return d;
    }
}
