package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import java.util.ArrayList;
import java.util.List;

@JsonbNillable
public class RappelDto {
    public Long id;
    public String nomMedicament;
    public List<Integer> joursSemaine;
    public List<String> horaires;
    public String dateDebut;
    public String dateFin;
    public String statut;
    public Long documentId;

    /** Colonnes : id, nom, jours (texte "1,2,3"), horaires (texte "08:00:00,20:00:00"), debut, fin, statut, document. */
    public static RappelDto de(Object[] l) {
        RappelDto d = new RappelDto();
        d.id = ((Number) l[0]).longValue();
        d.nomMedicament = (String) l[1];
        d.joursSemaine = new ArrayList<>();
        for (String j : ((String) l[2]).split(",")) {
            d.joursSemaine.add(Integer.valueOf(j.trim()));
        }
        d.horaires = new ArrayList<>();
        for (String h : ((String) l[3]).split(",")) {
            d.horaires.add(h.trim().substring(0, 5));
        }
        d.dateDebut = (String) l[4];
        d.dateFin = (String) l[5];
        d.statut = (String) l[6];
        d.documentId = l[7] == null ? null : ((Number) l[7]).longValue();
        return d;
    }
}
