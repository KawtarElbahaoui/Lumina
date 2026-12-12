package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "symptome")
public class Symptome {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "date_observation", nullable = false)
    public OffsetDateTime dateObservation;

    @Column(name = "type_symptome", nullable = false, length = 20)
    public String typeSymptome;

    @Column(name = "type_autre", length = 100)
    public String typeAutre;

    public Short intensite;

    @Column(name = "duree_minutes")
    public Integer dureeMinutes;

    public String commentaire;

    @Column(name = "zone_corporelle_id")
    public Short zoneCorporelleId;

    @Column(name = "en_cours", nullable = false)
    public boolean enCours;

    @Column(name = "note_vocale_id")
    public Long noteVocaleId;

    @Column(name = "source_saisie", nullable = false, length = 20)
    public String sourceSaisie = "manuel";
}
