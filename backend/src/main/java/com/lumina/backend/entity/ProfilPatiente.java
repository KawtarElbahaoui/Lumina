package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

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

    @Column(name = "date_naissance")
    public LocalDate dateNaissance;

    @Column(length = 30)
    public String telephone;

    @Column(length = 100)
    public String ville;

    @Column(length = 100)
    public String region;

    public BigDecimal latitude;

    public BigDecimal longitude;

    @Column(nullable = false, length = 5)
    public String langue;

    @Column(name = "fuseau_horaire", nullable = false, length = 50)
    public String fuseauHoraire;
}
