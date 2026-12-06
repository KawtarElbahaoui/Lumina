package com.lumina.backend.entity;

import jakarta.persistence.*;

/** Table de reference (12 zones de la carte corporelle), en lecture seule. */
@Entity
@Table(name = "zone_corporelle")
public class ZoneCorporelle {
    @Id
    public Short id;

    @Column(nullable = false, length = 30)
    public String code;

    @Column(name = "libelle_fr", nullable = false, length = 80)
    public String libelleFr;

    @Column(name = "libelle_ar", length = 80)
    public String libelleAr;
}
