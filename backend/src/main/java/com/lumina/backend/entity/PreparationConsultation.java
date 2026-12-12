package com.lumina.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "preparation_consultation")
public class PreparationConsultation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "rendez_vous_id", nullable = false)
    public Long rendezVousId;

    @Column(name = "notes_personnelles")
    public String notesPersonnelles;
}
