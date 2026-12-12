package com.lumina.backend.dto;

import com.lumina.backend.entity.ExtractionOcr;
import jakarta.json.bind.annotation.JsonbNillable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@JsonbNillable
public class OcrDto {
    public Long id;
    public Long documentId;
    /** a_verifier, confirmee ou rejetee. Seule la patiente peut confirmer. */
    public String statut;
    public BigDecimal scoreConfiance;
    public String texteBrut;
    public OcrDonnees donneesExtraites;
    /** Noms des champs a relire en priorite : date, professionnel, texte. */
    public List<String> champsIncertains;
    /** Presente apres confirmation seulement : ce que la patiente a valide. */
    public OcrDonnees donneesCorrigees;
    public OffsetDateTime dateConfirmation;
    public OffsetDateTime createdAt;
    /** Present quand la lecture automatique n'a pas fonctionne : la patiente saisit les informations elle-meme. */
    public String avertissement;

    public static OcrDto de(ExtractionOcr e, OcrDonnees extraites, List<String> incertains, OcrDonnees corrigees) {
        OcrDto d = new OcrDto();
        d.id = e.id;
        d.documentId = e.documentId;
        d.statut = e.statut;
        d.scoreConfiance = e.scoreConfiance;
        d.texteBrut = e.texteBrut;
        d.donneesExtraites = extraites;
        d.champsIncertains = incertains;
        d.donneesCorrigees = corrigees;
        d.dateConfirmation = e.dateConfirmation;
        d.createdAt = e.createdAt;
        return d;
    }
}
