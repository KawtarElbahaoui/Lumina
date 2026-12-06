package com.lumina.backend.dto;

import com.lumina.backend.entity.RendezVous;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.OffsetDateTime;

@JsonbNillable
public class RdvDto {
    public Long id;
    public Long evenementId;
    public String titre;
    public OffsetDateTime dateHeure;
    public String lieu;
    public String professionnel;
    public String specialite;
    public String notes;
    public String statut;
    public boolean rappelActif;

    public static RdvDto de(RendezVous r) {
        RdvDto d = new RdvDto();
        d.id = r.id;
        d.evenementId = r.evenementId;
        d.titre = r.titre;
        d.dateHeure = r.dateHeure;
        d.lieu = r.lieu;
        d.professionnel = r.professionnel;
        d.specialite = r.specialite;
        d.notes = r.notes;
        d.statut = r.statut;
        d.rappelActif = r.rappelActif;
        return d;
    }
}
