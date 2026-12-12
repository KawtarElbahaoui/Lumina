package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import java.time.OffsetDateTime;

/** Une zone de la carte corporelle avec ce que la patiente y a ressenti (nombre = 0 si rien). */
@JsonbNillable
public class ZoneResumeDto {
    public Short zoneId;
    public String code;
    public String libelleFr;
    public String libelleAr;
    public long nombre;
    public Double intensiteMoyenne;
    public Short intensiteMax;
    public OffsetDateTime dernierRessenti;
}
