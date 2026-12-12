package com.lumina.backend.util;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Propose des entrees de suivi a partir d'un texte dicte (francais, arabe, darija ecrite).
 * C'est une simple recherche de mots et de chiffres, SANS interpretation medicale : les propositions ne sont
 * jamais enregistrees ici, la patiente les relit, les corrige et les valide elle-meme.
 */
public final class ExtractionSymptomes {
    private ExtractionSymptomes() {
    }

    public record Zone(int id, String libelleFr, String libelleAr) {
    }

    public static final class Proposition {
        public String typeSymptome;
        public Integer intensite;
        public Integer dureeMinutes;
        public boolean enCours;
        public Integer zoneCorporelleId;
        /** Date ISO locale (yyyy-MM-ddTHH:mm) seulement si le texte dit "hier" / "avant-hier" ; sinon null. */
        public String dateObservation;
        /** Phrase d'ou vient la proposition, pour que la patiente verifie. */
        public String extrait;
    }

    private static final Map<String, List<String>> MOTS = new LinkedHashMap<>();
    static {
        MOTS.put("fatigue", List.of("fatigu", "epuise", "epuisement", "creve", "a bout de force", "sans energie", "lassitude", "abattu", "vide de", "plus de force", "plus d'energie", "tres fatigu", "تعب", "ارهاق", "اعياء", "عياء", "كسل"));
        MOTS.put("douleur", List.of("douleur", "mal a la", "mal a l'", "mal a ma", "mal a mon", "mal a mes", "mal au", "mal aux", "mal de", "brulure", "elancement", "piqure", "ca fait mal", "courbature", "raideur", "tiraillement", "crampe", "migraine", "mal partout", "serrement", "ألم", "الم", "وجع", "حرقه"));
        MOTS.put("nausee", List.of("naus", "vomi", "envie de rendre", "mal au coeur", "haut-le-coeur", "degout", "estomac", "غثيان", "قيء", "استفراغ", "تقيؤ"));
        MOTS.put("sommeil", List.of("sommeil", "dormi", "insomni", "reveill", "endormi", "nuit blanche", "cauchemar", "mal dormi", "pas dormi", "نوم", "ارق", "نعاس", "الأرق"));
    }

    private static final Pattern INTENSITE = Pattern.compile(
            "(\\d{1,2})\\s*(?:/|sur|على)\\s*10|intensite\\s*(?:de|:)?\\s*(\\d{1,2})|niveau\\s*(?:de|:)?\\s*(\\d{1,2})|شده\\s*(\\d{1,2})");
    private static final Pattern DUREE = Pattern.compile(
            "(?:depuis|pendant|منذ|مند|لمدة)\\s*(?:environ\\s*)?(\\d{1,3})\\s*(minutes?|min|heures?|h|jours?|semaines?|دقيق\\w*|ساع\\w*|يوم|ايام|اسبوع\\w*)");
    private static final Pattern DUREE_MOT = Pattern.compile("(?:depuis|منذ|مند)\\s*(?:hier|ce matin|اليوم|البارح\\w*|امس)");

    /** Texte sans accents ni diacritiques arabes, en minuscules : sert uniquement a chercher des mots. */
    static String normaliser(String s) {
        String t = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
                .replace('’', '\'');
        return t.replaceAll("[\\u064B-\\u065F\\u0670\\u0640]", "");
    }

    public static List<Proposition> analyser(String texte, List<Zone> zones, LocalDate aujourdhui) {
        List<Proposition> sortie = new ArrayList<>();
        if (texte == null || texte.isBlank()) {
            return sortie;
        }
        List<Proposition> precedentes = new ArrayList<>();
        for (String phrase : texte.split("[.;!?\\n؟]+")) {
            if (phrase.isBlank()) {
                continue;
            }
            String n = normaliser(phrase);
            String sansCoeur = n.replace("mal au coeur", " "); // "mal au coeur" = nausee, pas douleur
            Integer intensite = intensite(n);
            Integer[] duree = duree(n);
            String date = date(n, aujourdhui);
            List<Proposition> cetteFois = new ArrayList<>();
            for (Map.Entry<String, List<String>> e : MOTS.entrySet()) {
                String base = "douleur".equals(e.getKey()) ? sansCoeur : n;
                if (e.getValue().stream().anyMatch(m -> base.contains(normaliser(m)))) {
                    Proposition p = new Proposition();
                    p.typeSymptome = e.getKey();
                    p.intensite = intensite;
                    p.dureeMinutes = duree[0];
                    p.enCours = duree[1] != null || DUREE_MOT.matcher(n).find();
                    p.zoneCorporelleId = zone(n, zones);
                    p.dateObservation = date;
                    p.extrait = phrase.trim();
                    cetteFois.add(p);
                }
            }
            if (cetteFois.isEmpty() && !precedentes.isEmpty()) {
                // phrase de precision ("Intensite 6. Depuis deux jours...") : complete la phrase d'avant, sans rien ecraser
                for (Proposition p : precedentes) {
                    if (p.intensite == null) p.intensite = intensite;
                    if (p.dureeMinutes == null) p.dureeMinutes = duree[0];
                    if (duree[1] != null || DUREE_MOT.matcher(n).find()) p.enCours = true;
                    if (p.dateObservation == null) p.dateObservation = date;
                }
            }
            for (Proposition p : cetteFois) {
                boolean doublon = sortie.stream().anyMatch(q -> q.typeSymptome.equals(p.typeSymptome)
                        && java.util.Objects.equals(q.zoneCorporelleId, p.zoneCorporelleId));
                if (!doublon) {
                    sortie.add(p);
                }
            }
            if (!cetteFois.isEmpty()) {
                precedentes = cetteFois;
            }
        }
        return sortie;
    }

    /** Intensite approximative a partir de mots ("tres forte", "legere") quand aucun chiffre n'est dit. La patiente la corrige. */
    private static Integer intensiteMots(String n) {
        if (Pattern.compile("insupportable|atroce|terrible|horrible|extreme|عنيف|لا يطاق").matcher(n).find()) return 9;
        if (Pattern.compile("tres (forte?|intense|fatigu)|severe|violent|intense|forte?s?\\b|شديد").matcher(n).find()) return 7;
        if (Pattern.compile("moderee?|moyenn|supportable|متوسط").matcher(n).find()) return 5;
        if (Pattern.compile("legere?|petit|un peu|leger|faible|خفيف").matcher(n).find()) return 3;
        return null;
    }

    private static Integer intensite(String n) {
        Integer chiffre = intensiteChiffre(n);
        return chiffre != null ? chiffre : intensiteMots(n);
    }

    private static Integer intensiteChiffre(String n) {
        Matcher m = INTENSITE.matcher(n);
        while (m.find()) {
            for (int i = 1; i <= 4; i++) {
                if (m.group(i) != null) {
                    int v = Integer.parseInt(m.group(i));
                    if (v >= 0 && v <= 10) {
                        return v;
                    }
                }
            }
        }
        return null;
    }

    private static final String[][] NOMBRES = {{"une?", "1"}, {"deux", "2"}, {"trois", "3"}, {"quatre", "4"}, {"cinq", "5"},
            {"six", "6"}, {"sept", "7"}, {"huit", "8"}, {"neuf", "9"}, {"dix", "10"}, {"douze", "12"}, {"quinze", "15"}};

    /** Remplace "deux jours" par "2 jours" pour que la duree soit lue aussi quand elle est dite en lettres. */
    static String nombresEnChiffres(String n) {
        for (String[] c : NOMBRES) {
            n = n.replaceAll("\\b" + c[0] + "\\s+(?=(minutes?|min|heures?|jours?|semaines?)\\b)", c[1] + " ");
        }
        return n;
    }

    /** [0] = minutes (ou null), [1] = non null si "depuis ..." (le symptome dure encore). */
    private static Integer[] duree(String n) {
        n = nombresEnChiffres(n);
        Matcher m = DUREE.matcher(n);
        if (!m.find()) {
            return new Integer[] {null, null};
        }
        int v = Integer.parseInt(m.group(1));
        String u = m.group(2);
        int facteur;
        if (u.startsWith("min") || u.startsWith("دقيق")) facteur = 1;
        else if (u.startsWith("h") || u.startsWith("ساع")) facteur = 60;
        else if (u.startsWith("sem") || u.startsWith("اسبوع")) facteur = 10080;
        else facteur = 1440;
        long minutes = (long) v * facteur;
        boolean depuis = n.contains("depuis") || n.contains("منذ") || n.contains("مند");
        return new Integer[] {minutes > 100000 ? null : (int) minutes, depuis ? 1 : null};
    }

    private static String date(String n, LocalDate aujourdhui) {
        if (n.contains("avant-hier") || n.contains("avant hier")) {
            return aujourdhui.minusDays(2) + "T12:00";
        }
        if (Pattern.compile("(^|\\W)hier(\\W|$)").matcher(n).find() || n.contains("البارح") || n.contains("امس")) {
            return aujourdhui.minusDays(1) + "T12:00";
        }
        return null;
    }

    private static Integer zone(String n, List<Zone> zones) {
        for (Zone z : zones) {
            if (n.contains(normaliser(z.libelleFr())) || (z.libelleAr() != null && n.contains(normaliser(z.libelleAr())))) {
                return z.id();
            }
        }
        return null;
    }
}
