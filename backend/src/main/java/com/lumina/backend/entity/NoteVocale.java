package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Note dictee : jamais definitive sans validation explicite (contrainte ck_note_validation en base). */
@Entity
@Table(name = "note_vocale")
public class NoteVocale {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "chemin_audio", length = 500)
    public String cheminAudio;

    @Column(name = "duree_secondes")
    public Integer dureeSecondes;

    @Column(name = "langue_detectee", length = 5)
    public String langueDetectee;

    @Column(name = "transcription_brute")
    public String transcriptionBrute;

    @Column(name = "transcription_corrigee")
    public String transcriptionCorrigee;

    @Column(nullable = false, length = 20)
    public String statut = "en_attente";

    @Column(name = "date_validation")
    public OffsetDateTime dateValidation;

    @Column(name = "created_at", insertable = false, updatable = false)
    public OffsetDateTime createdAt;
}
