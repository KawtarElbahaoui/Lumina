package com.lumina.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "question_consultation")
public class QuestionConsultation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "preparation_id", nullable = false)
    public Long preparationId;

    @Column(nullable = false)
    public String texte;

    @Column(nullable = false)
    public short ordre;

    @Column(nullable = false, length = 20)
    public String origine = "patiente";

    @Column(nullable = false)
    public boolean abordee;
}
