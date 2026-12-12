package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;

/** Contenu verifie, issu d'une source fiable et non expire (vue v_recommandations). */
@JsonbNillable
public class RecommandationDto {
    public Long id;
    public String categorie;
    public String titre;
    public String contenu;
    public String specialite;
    public String conditions;
    public String lienOfficiel;
    public String coordonnees;
    public String adresse;
    public String ville;
    public String region;
    public String dateDebut;
    public String dateFin;
    public String dateMiseAJour;
    public String sourceNom;
    /** "verifie" (contenu valide par l'equipe) ou "web" (trouve sur le web, non verifie). */
    public String origine;
    /** 0 = meme ville que la patiente, 1 = meme region, 2 = ailleurs ou national. */
    public Integer zone;
    /** Image de la page source (resultats web seulement) ; absente pour le contenu verifie. */
    public String imageUrl;

    public static RecommandationDto de(Object[] l) {
        RecommandationDto d = new RecommandationDto();
        d.id = ((Number) l[0]).longValue();
        d.categorie = (String) l[1];
        d.titre = (String) l[2];
        d.contenu = (String) l[3];
        d.specialite = (String) l[4];
        d.conditions = (String) l[5];
        d.lienOfficiel = (String) l[6];
        d.coordonnees = (String) l[7];
        d.adresse = (String) l[8];
        d.ville = (String) l[9];
        d.region = (String) l[10];
        d.dateDebut = (String) l[11];
        d.dateFin = (String) l[12];
        d.dateMiseAJour = (String) l[13];
        d.sourceNom = (String) l[14];
        d.origine = (String) l[15];
        d.zone = ((Number) l[16]).intValue();
        d.imageUrl = l.length > 17 ? (String) l[17] : null;
        return d;
    }
}
