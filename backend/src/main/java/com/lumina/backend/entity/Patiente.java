package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "patiente")
public class Patiente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public String email;

    @Column(name = "mot_de_passe_hash", nullable = false)
    public String motDePasseHash;

    @Column(nullable = false, length = 20)
    public String statut = "actif";

    @Column(name = "email_verifie", nullable = false)
    public boolean emailVerifie;

    @Column(name = "tentatives_echec", nullable = false)
    public short tentativesEchec;

    @Column(name = "derniere_connexion")
    public OffsetDateTime derniereConnexion;
}
