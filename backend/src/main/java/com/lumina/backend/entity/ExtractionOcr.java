package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Resultat d'une lecture OCR, a verifier par la patiente (contrainte ck_ocr_confirmation en base).
 * Les trois colonnes jsonb (donnees_extraites, champs_incertains, donnees_corrigees) ne sont PAS mappees ici :
 * OcrService les lit et les ecrit en SQL natif avec CAST(... AS jsonb), comme ResumeService.
 */
@Entity
@Table(name = "extraction_ocr")
public class ExtractionOcr {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "document_id", nullable = false)
    public Long documentId;

    @Column(name = "texte_brut")
    public String texteBrut;

    @Column(name = "score_confiance", precision = 4, scale = 3)
    public BigDecimal scoreConfiance;

    @Column(nullable = false, length = 30)
    public String statut = "a_verifier";

    @Column(name = "date_confirmation")
    public OffsetDateTime dateConfirmation;

    @Column(name = "created_at", insertable = false, updatable = false)
    public OffsetDateTime createdAt;
}
