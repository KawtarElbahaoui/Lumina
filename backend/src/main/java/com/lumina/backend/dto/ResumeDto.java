package com.lumina.backend.dto;

import com.lumina.backend.entity.ResumePersonnel;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@JsonbNillable
public class ResumeDto {
    public Long id;
    public LocalDate periodeDebut;
    public LocalDate periodeFin;
    public List<String> rubriques;
    public String versionModele;
    public String statut;
    public OffsetDateTime generatedAt;
    public OffsetDateTime dateValidation;
    /** Renseigne apres validation : le PDF est alors dans Mes documents. */
    public Long documentId;

    public static ResumeDto de(ResumePersonnel r, List<String> rubriques) {
        ResumeDto d = new ResumeDto();
        d.id = r.id;
        d.periodeDebut = r.periodeDebut;
        d.periodeFin = r.periodeFin;
        d.rubriques = rubriques;
        d.versionModele = r.versionModele;
        d.statut = r.statut;
        d.generatedAt = r.generatedAt;
        d.dateValidation = r.dateValidation;
        d.documentId = r.documentId;
        return d;
    }
}
