package com.lumina.backend.dto;

import com.lumina.backend.entity.QuestionConsultation;
import jakarta.json.bind.annotation.JsonbNillable;

@JsonbNillable
public class QuestionDto {
    public Long id;
    public String texte;
    public int ordre;
    public boolean abordee;

    public static QuestionDto de(QuestionConsultation q) {
        QuestionDto d = new QuestionDto();
        d.id = q.id;
        d.texte = q.texte;
        d.ordre = q.ordre;
        d.abordee = q.abordee;
        return d;
    }
}
