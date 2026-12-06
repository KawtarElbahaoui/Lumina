package com.lumina.backend.dto;

import com.lumina.backend.entity.ZoneCorporelle;
import jakarta.json.bind.annotation.JsonbNillable;

@JsonbNillable
public class ZoneDto {
    public Short id;
    public String code;
    public String libelleFr;
    public String libelleAr;

    public static ZoneDto de(ZoneCorporelle z) {
        ZoneDto d = new ZoneDto();
        d.id = z.id;
        d.code = z.code;
        d.libelleFr = z.libelleFr;
        d.libelleAr = z.libelleAr;
        return d;
    }
}
