package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import java.util.List;

/** Reponse de GET /api/dashboard : tout ce qu'il faut pour l'ecran "Vue d'ensemble". */
@JsonbNillable
public class DashboardDto {
    public Identite patiente;
    public List<RdvDto> prochainsRendezVous;
    public List<SymptomeDto> derniersSymptomes;
    public EvenementDto prochainEvenement;
    public EvenementDto dernierEvenement;
    public ResumeSymptomes symptomes7Jours;
    public int notificationsNonLues;
    public String messageMotivation;

    @JsonbNillable
    public static class Identite {
        public String prenom;
        public String nom;
        public String langue;
    }

    @JsonbNillable
    public static class ResumeSymptomes {
        public long nombre;
        /** null s'il n'y a aucun symptome avec une intensite sur la periode. */
        public Double intensiteMoyenne;
    }
}
