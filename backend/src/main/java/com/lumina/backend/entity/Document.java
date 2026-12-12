package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Ligne du coffre-fort (Mes documents).
 * - empreinte_sha256 (CHAR(64)) est ecrite en SQL natif par ResumeService et DocumentService.
 * - La colonne generee "recherche" (tsvector) n'est PAS mappee : la recherche se fait en SQL natif.
 */
@Entity
@Table(name = "document")
public class Document {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(nullable = false, length = 255)
    public String nom;

    @Column(name = "type_document", nullable = false, length = 30)
    public String typeDocument;

    @Column(length = 100)
    public String categorie;

    public String description;

    @Column(name = "date_document")
    public LocalDate dateDocument;

    @Column(name = "nom_fichier", nullable = false, length = 255)
    public String nomFichier;

    @Column(name = "type_mime", nullable = false, length = 100)
    public String typeMime;

    @Column(name = "taille_octets", nullable = false)
    public long tailleOctets;

    @Column(name = "chemin_stockage", nullable = false, length = 500)
    public String cheminStockage;

    @Column(nullable = false, length = 20)
    public String origine = "import";

    @Column(name = "evenement_id")
    public Long evenementId;

    @Column(name = "created_at", insertable = false, updatable = false)
    public OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    public OffsetDateTime updatedAt;
}
