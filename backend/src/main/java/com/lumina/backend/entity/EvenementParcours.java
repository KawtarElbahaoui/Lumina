package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "evenement_parcours")
public class EvenementParcours {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(nullable = false, length = 30)
    public String type;

    @Column(name = "date_evenement", nullable = false)
    public LocalDate dateEvenement;

    @Column(nullable = false, length = 200)
    public String titre;

    public String description;
}
