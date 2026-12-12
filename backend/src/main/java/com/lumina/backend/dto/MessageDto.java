package com.lumina.backend.dto;

import com.lumina.backend.entity.MessageAssistant;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.OffsetDateTime;

@JsonbNillable
public class MessageDto {
    public Long id;
    /** "patiente" ou "assistant". */
    public String role;
    public String contenu;
    /** null = pas encore relu ; true = synthese validee par la patiente ; false = refusee. */
    public Boolean validePatiente;
    public OffsetDateTime createdAt;

    public static MessageDto de(MessageAssistant m) {
        MessageDto d = new MessageDto();
        d.id = m.id;
        d.role = m.role;
        d.contenu = m.contenu;
        d.validePatiente = m.validePatiente;
        d.createdAt = m.createdAt;
        return d;
    }
}
