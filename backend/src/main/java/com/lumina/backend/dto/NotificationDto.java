package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;

/** Une notification de la patiente. Les dates sont des textes ISO-8601 en UTC (calcules par la base). */
@JsonbNillable
public class NotificationDto {
    public Long id;
    public String categorie;
    public String titre;
    public String corps;
    public Long contenuExterneId;
    public Long rendezVousId;
    public Long rappelMedicamentId;
    public String datePlanifiee;
    public String dateEnvoi;
    public String statut;
    public boolean lue;
    /** Chemin interne de l'application (ex. /documents/12), ou null. */
    public String lien;
    public int nombreRappels;
    public String dateDernierRappel;

    /** Ordre des colonnes : voir NotificationService.COLONNES. */
    public static NotificationDto de(Object[] l) {
        NotificationDto d = new NotificationDto();
        d.id = ((Number) l[0]).longValue();
        d.categorie = (String) l[1];
        d.titre = (String) l[2];
        d.corps = (String) l[3];
        d.contenuExterneId = l[4] == null ? null : ((Number) l[4]).longValue();
        d.rendezVousId = l[5] == null ? null : ((Number) l[5]).longValue();
        d.rappelMedicamentId = l[6] == null ? null : ((Number) l[6]).longValue();
        d.datePlanifiee = (String) l[7];
        d.dateEnvoi = (String) l[8];
        d.statut = (String) l[9];
        d.lue = (Boolean) l[10];
        d.lien = (String) l[11];
        d.nombreRappels = ((Number) l[12]).intValue();
        d.dateDernierRappel = (String) l[13];
        return d;
    }
}
