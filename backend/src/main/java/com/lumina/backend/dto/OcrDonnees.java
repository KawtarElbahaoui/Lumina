package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Informations lues sur un document. Meme forme pour la lecture automatique et pour la correction de la patiente
 * (corps de POST /ocr/{id}/confirmation). Aucune prescription n'en est deduite.
 */
@JsonbNillable
public class OcrDonnees {
    /** AAAA-MM-JJ ou vide. */
    @Pattern(regexp = "|\\d{4}-\\d{2}-\\d{2}", message = "date : format AAAA-MM-JJ attendu")
    public String date;

    @Size(max = 200)
    public String professionnel;

    @Size(max = 20000)
    public String texte;
}
