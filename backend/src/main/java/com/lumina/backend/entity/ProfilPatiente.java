package com.lumina.backend.entity;

import jakarta.persistence.*;

/** La ligne est creee automatiquement par la base lors de l'inscription (trigger). */
@Entity
@Table(name = "profil_patiente")
public class ProfilPatiente {
    @Id
    @Column(name = "patiente_id")
    public Long patienteId;

    @Column(length = 100)
    public String prenom;

    @Column(length = 100)
    public String nom;

    @Column(nullable = false, length = 5)
    public String langue;
}
