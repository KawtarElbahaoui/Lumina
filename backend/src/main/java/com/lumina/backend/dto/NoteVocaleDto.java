package com.lumina.backend.dto;

import com.lumina.backend.entity.NoteVocale;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.OffsetDateTime;

@JsonbNillable
public class NoteVocaleDto {
    public Long id;
    public String statut;
    public Integer dureeSecondes;
    public String langueDetectee;
    public String transcriptionBrute;
    public String transcriptionCorrigee;
    public OffsetDateTime dateValidation;
    public OffsetDateTime createdAt;
    /** Present quand la transcription automatique n'a pas fonctionne : la patiente saisit le texte elle-meme. */
    public String avertissement;
    /** Renseigne seulement apres validation si une entree de suivi a ete creee. */
    public Long symptomeId;

    public static NoteVocaleDto de(NoteVocale n) {
        NoteVocaleDto d = new NoteVocaleDto();
        d.id = n.id;
        d.statut = n.statut;
        d.dureeSecondes = n.dureeSecondes;
        d.langueDetectee = n.langueDetectee;
        d.transcriptionBrute = n.transcriptionBrute;
        d.transcriptionCorrigee = n.transcriptionCorrigee;
        d.dateValidation = n.dateValidation;
        d.createdAt = n.createdAt;
        return d;
    }
}
