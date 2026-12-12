package com.lumina.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Message d'une conversation : role "patiente" ou "assistant". valide_patiente concerne les syntheses de l'assistant. */
@Entity
@Table(name = "message_assistant")
public class MessageAssistant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "patiente_id", nullable = false)
    public Long patienteId;

    @Column(name = "conversation_id", nullable = false)
    public Long conversationId;

    @Column(nullable = false, length = 10)
    public String role;

    @Column(nullable = false)
    public String contenu;

    @Column(name = "valide_patiente")
    public Boolean validePatiente;

    @Column(name = "created_at", insertable = false, updatable = false)
    public OffsetDateTime createdAt;
}
