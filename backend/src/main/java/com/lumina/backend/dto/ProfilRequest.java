package com.lumina.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** PUT /api/profil : les champs absents (null) sont vides, sauf langue et fuseauHoraire qui restent inchanges. */
public class ProfilRequest {
    @Size(max = 100)
    public String prenom;

    @Size(max = 100)
    public String nom;

    @Past
    public LocalDate dateNaissance;

    @Pattern(regexp = "^[+0-9 ()./-]{6,30}$", message = "telephone invalide")
    public String telephone;

    @Size(max = 100)
    public String ville;

    @Size(max = 100)
    public String region;

    @DecimalMin("-90.0") @DecimalMax("90.0") @Digits(integer = 3, fraction = 6)
    public BigDecimal latitude;

    @DecimalMin("-180.0") @DecimalMax("180.0") @Digits(integer = 3, fraction = 6)
    public BigDecimal longitude;

    @Pattern(regexp = "fr|ar|ary", message = "langue autorisee : fr, ar ou ary")
    public String langue;

    @Size(max = 50)
    public String fuseauHoraire;
}
