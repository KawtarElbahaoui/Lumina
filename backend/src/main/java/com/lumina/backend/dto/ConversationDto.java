package com.lumina.backend.dto;

import com.lumina.backend.entity.ConversationAssistant;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.OffsetDateTime;
import java.util.List;

@JsonbNillable
public class ConversationDto {
    public Long id;
    public String titre;
    public OffsetDateTime createdAt;
    /** Renseigne seulement quand on lit une conversation, pas dans la liste. */
    public List<MessageDto> messages;

    public static ConversationDto de(ConversationAssistant c, List<MessageDto> messages) {
        ConversationDto d = new ConversationDto();
        d.id = c.id;
        d.titre = c.titre;
        d.createdAt = c.createdAt;
        d.messages = messages;
        return d;
    }
}
