package com.lumina.backend.dto;

import com.lumina.backend.entity.Patiente;
import com.lumina.backend.entity.ProfilPatiente;
import jakarta.json.bind.annotation.JsonbNillable;
import java.math.BigDecimal;
import java.time.LocalDate;

@JsonbNillable
public class ProfilDto {
    public Long id;
    public String email;
    public String prenom;
    public String nom;
    public LocalDate dateNaissance;
    public String telephone;
    public String ville;
    public String region;
    public BigDecimal latitude;
    public BigDecimal longitude;
    public String langue;
    public String fuseauHoraire;

    public static ProfilDto de(Patiente p, ProfilPatiente pr) {
        ProfilDto d = new ProfilDto();
        d.id = p.id;
        d.email = p.email;
        d.prenom = pr.prenom;
        d.nom = pr.nom;
        d.dateNaissance = pr.dateNaissance;
        d.telephone = pr.telephone;
        d.ville = pr.ville;
        d.region = pr.region;
        d.latitude = pr.latitude;
        d.longitude = pr.longitude;
        d.langue = pr.langue;
        d.fuseauHoraire = pr.fuseauHoraire;
        return d;
    }
}
