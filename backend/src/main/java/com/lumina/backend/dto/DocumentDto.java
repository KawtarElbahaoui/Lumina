package com.lumina.backend.dto;

import com.lumina.backend.entity.Document;
import jakarta.json.bind.annotation.JsonbNillable;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Jamais de chemin de stockage dans la reponse : le fichier se telecharge par /documents/{id}/fichier. */
@JsonbNillable
public class DocumentDto {
    public Long id;
    public String nom;
    public String typeDocument;
    public String categorie;
    public String description;
    public LocalDate dateDocument;
    public String nomFichier;
    public String typeMime;
    public long tailleOctets;
    public String origine;
    public Long evenementId;
    public OffsetDateTime createdAt;

    public static DocumentDto de(Document d) {
        DocumentDto r = new DocumentDto();
        r.id = d.id;
        r.nom = d.nom;
        r.typeDocument = d.typeDocument;
        r.categorie = d.categorie;
        r.description = d.description;
        r.dateDocument = d.dateDocument;
        r.nomFichier = d.nomFichier;
        r.typeMime = d.typeMime;
        r.tailleOctets = d.tailleOctets;
        r.origine = d.origine;
        r.evenementId = d.evenementId;
        r.createdAt = d.createdAt;
        return r;
    }
}
