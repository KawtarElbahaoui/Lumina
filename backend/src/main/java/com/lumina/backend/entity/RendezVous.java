package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "rendez_vous")
public class RendezVous {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "evenement_id")
    public Long evenementId;

    @Column(nullable = false, length = 200)
    public String titre;

    @Column(name = "date_heure", nullable = false)
    public OffsetDateTime dateHeure;

    @Column(length = 255)
    public String lieu;

    @Column(length = 150)
    public String professionnel;

    @Column(length = 100)
    public String specialite;

    public String notes;

    @Column(nullable = false, length = 20)
    public String statut = "prevu";

    @Column(name = "rappel_actif", nullable = false)
    public boolean rappelActif = true;
}
