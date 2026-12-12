package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Les colonnes jsonb (rubriques, donnees_snapshot) ne sont volontairement PAS mappees ici :
 * ResumeService les lit et les ecrit avec du SQL natif (CAST ... AS jsonb), ce qui evite les
 * differences de comportement entre versions d'Hibernate pour le type jsonb.
 */
@Entity
@Table(name = "resume_personnel")
public class ResumePersonnel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "document_id")
    public Long documentId;

    @Column(name = "periode_debut", nullable = false)
    public LocalDate periodeDebut;

    @Column(name = "periode_fin", nullable = false)
    public LocalDate periodeFin;

    @Column(name = "version_modele", nullable = false, length = 30)
    public String versionModele = "1.0";

    @Column(nullable = false, length = 20)
    public String statut = "apercu";

    @Column(name = "generated_at", insertable = false, updatable = false)
    public OffsetDateTime generatedAt;

    @Column(name = "date_validation")
    public OffsetDateTime dateValidation;
}
