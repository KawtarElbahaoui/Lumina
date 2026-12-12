package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import java.util.List;
import java.util.Map;

/**
 * Reponse de GET /api/suivi/analyse : chiffres reels de la periode + observations purement descriptives.
 * Les observations sont des codes + parametres : c'est l'ecran qui les met en phrases (francais / arabe).
 */
@JsonbNillable
public class SuiviAnalyseDto {
    public String du;
    public String au;
    public int jours;
    public Stats stats;
    public List<Part> repartition;
    public List<Carte> cartes;
    /** Vue d'ensemble de la periode : serie par jour, detail par symptome, nouveautes, points a aborder, completude. */
    public Synthese synthese;

    @JsonbNillable
    public static class Stats {
        public long total;
        public long typesDistincts;
        /** null si aucune declaration de la periode n'a d'intensite. */
        public Double intensiteMoyenne;
        public long recurrents;
        public long enCours;
        public long joursAvecEntree;
        public long totalPrecedent;
        public Double intensiteMoyennePrecedente;
    }

    @JsonbNillable
    public static class Synthese {
        public List<Jour> serie;
        public List<SymptomeStat> symptomes;
        /** Declares cette periode mais pas la precedente / l'inverse (seulement si la periode precedente a des declarations). */
        public List<Map<String, Object>> nouveaux;
        public List<Map<String, Object>> disparus;
        /** Points que la patiente peut evoquer en consultation : codes + parametres (id = code). */
        public List<Carte> aborder;
        public Completude completude;
        /** Conseils de confort (textes ecrits a l'avance cote ecran) pour les symptomes declares, avec les raisons d'un contact conseille. */
        public List<Conseil> conseils;
    }

    @JsonbNillable
    public static class Conseil {
        /** fatigue, douleur, nausee ou sommeil */
        public String type;
        /** Raisons (codes) pour lesquelles il est conseille d'en parler a l'equipe soignante : intense, hausse, longue. */
        public List<String> alertes;
    }

    @JsonbNillable
    public static class Jour {
        public String date;
        public int nombre;
        public Double intensiteMax;
    }

    @JsonbNillable
    public static class SymptomeStat {
        public String type;
        public String libelle;
        public long nombre;
        public long jours;
        public Double intensiteMoyenne;
        public Integer intensiteMax;
        public Double precedente;
        /** hausse, baisse, stable, nouveau ou null. */
        public String etat;
        public boolean enCours;
    }

    @JsonbNillable
    public static class Completude {
        public long total;
        public long avecIntensite;
        public long avecZone;
        public long avecDuree;
    }

    @JsonbNillable
    public static class Part {
        public String type;
        /** Pour le type "autre" : le libelle saisi par la patiente. */
        public String libelle;
        public long nombre;
        public double pourcentage;
    }

    @JsonbNillable
    public static class Carte {
        /** tendance, frequents, regularite, conseil, action */
        public String id;
        /** Cle de phrase, ex. "tendance_compare", "insuffisant". */
        public String cle;
        public Map<String, Object> params;
        /** Pour la carte "action" : boutons proposes (questions, completer, resume, declarations). */
        public List<String> actions;
    }

    @JsonbNillable
    public static class Proposition {
        public String typeSymptome;
        public Integer intensite;
        public Integer dureeMinutes;
        public boolean enCours;
        public Integer zoneCorporelleId;
        public String dateObservation;
        public String extrait;
    }
}
