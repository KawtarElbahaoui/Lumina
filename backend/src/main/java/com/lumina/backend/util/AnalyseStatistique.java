package com.lumina.backend.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;

/**
 * Calculs statistiques du suivi. Fonctions pures (aucun acces base) : elles decrivent le passe des declarations,
 * elles ne predisent rien et ne posent aucun diagnostic.
 */
public final class AnalyseStatistique {
    private AnalyseStatistique() {
    }

    // ---------------------------------------------------------------- tendance : Mann-Kendall + pente de Theil-Sen

    /** Resultat d'une recherche de tendance monotone. pente = variation par jour (Theil-Sen), p = probabilite bilaterale (Mann-Kendall). */
    public record Tendance(int n, double pente, double p) {
        /** "hausse" ou "baisse" si la tendance est nette (p &lt; 0,10), sinon "stable". */
        public String sens() {
            return p < 0.10 ? (pente > 0 ? "hausse" : "baisse") : "stable";
        }
    }

    /** x : numero de jour (peut avoir des trous), y : valeur du jour. Au moins 6 points sinon null. */
    public static Tendance tendance(double[] x, double[] y) {
        int n = y.length;
        if (n < 6) {
            return null;
        }
        long s = 0;
        List<Double> pentes = new ArrayList<>();
        for (int i = 0; i < n - 1; i++) {
            for (int j = i + 1; j < n; j++) {
                s += Double.compare(y[j], y[i]);
                if (x[j] != x[i]) {
                    pentes.add((y[j] - y[i]) / (x[j] - x[i]));
                }
            }
        }
        // variance de S avec correction des ex aequo
        double var = n * (n - 1.0) * (2.0 * n + 5.0);
        double[] tri = y.clone();
        Arrays.sort(tri);
        int run = 1;
        for (int i = 1; i <= n; i++) {
            if (i < n && tri[i] == tri[i - 1]) {
                run++;
            } else {
                if (run > 1) {
                    var -= run * (run - 1.0) * (2.0 * run + 5.0);
                }
                run = 1;
            }
        }
        var /= 18.0;
        double z = var <= 0 ? 0 : s > 0 ? (s - 1) / Math.sqrt(var) : s < 0 ? (s + 1) / Math.sqrt(var) : 0;
        double p = 2 * (1 - loiNormale(Math.abs(z)));
        return new Tendance(n, mediane(pentes.stream().mapToDouble(Double::doubleValue).toArray()), p);
    }

    /** Fonction de repartition de la loi normale centree reduite (approximation d'Abramowitz-Stegun, erreur &lt; 1e-7). */
    static double loiNormale(double z) {
        double t = 1.0 / (1.0 + 0.2316419 * Math.abs(z));
        double d = 0.3989423 * Math.exp(-z * z / 2);
        double p = d * t * (0.3193815 + t * (-0.3565638 + t * (1.781478 + t * (-1.821256 + t * 1.330274))));
        return z >= 0 ? 1 - p : p;
    }

    // ---------------------------------------------------------------- jours inhabituels : score z robuste (mediane / MAD)

    /** Indices des valeurs inhabituellement hautes : score z modifie &gt;= 3,5 (Iglewicz et Hoaglin). Au moins 7 valeurs. */
    public static List<Integer> valeursInhabituelles(double[] v) {
        List<Integer> r = new ArrayList<>();
        if (v.length < 7) {
            return r;
        }
        double med = mediane(v);
        double[] ecarts = Arrays.stream(v).map(a -> Math.abs(a - med)).toArray();
        double mad = mediane(ecarts);
        double echelle;
        if (mad > 0) {
            echelle = mad / 0.6745;
        } else {
            double moy = Arrays.stream(ecarts).average().orElse(0);
            if (moy <= 0) {
                return r;
            }
            echelle = moy * 1.2533; // repli quand plus de la moitie des valeurs sont identiques
        }
        for (int i = 0; i < v.length; i++) {
            if ((v[i] - med) / echelle >= 3.5) {
                r.add(i);
            }
        }
        return r;
    }

    public static double mediane(double[] v) {
        if (v.length == 0) {
            return 0;
        }
        double[] t = v.clone();
        Arrays.sort(t);
        return t.length % 2 == 1 ? t[t.length / 2] : (t[t.length / 2 - 1] + t[t.length / 2]) / 2.0;
    }

    // ---------------------------------------------------------------- rythme de la semaine

    /** jourSemaine (1 = lundi ... 7 = dimanche), moyenne de ce jour, moyenne generale. */
    public record JourSemaine(int jour, double moyenne, double general, int nbJours) {
    }

    /** Jour de la semaine dont la charge moyenne depasse d'au moins 40 % (et d'1 point) la moyenne generale. null sinon. */
    public static JourSemaine jourLePlusCharge(NavigableMap<LocalDate, Double> chargeParJour) {
        if (chargeParJour.size() < 10 || chargeParJour.lastKey().toEpochDay() - chargeParJour.firstKey().toEpochDay() < 13) {
            return null;
        }
        double[] somme = new double[8];
        int[] nb = new int[8];
        double total = 0;
        for (Map.Entry<LocalDate, Double> e : chargeParJour.entrySet()) {
            int d = e.getKey().getDayOfWeek().getValue();
            somme[d] += e.getValue();
            nb[d]++;
            total += e.getValue();
        }
        double general = total / chargeParJour.size();
        JourSemaine best = null;
        for (int d = 1; d <= 7; d++) {
            if (nb[d] < 2) {
                continue;
            }
            double m = somme[d] / nb[d];
            if (m >= general * 1.4 && m - general >= 1.0 && (best == null || m > best.moyenne())) {
                best = new JourSemaine(d, m, general, nb[d]);
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- symptomes declares ensemble : coefficient phi

    public record Lien(String a, String b, int joursEnsemble, double phi, int jours) {
    }

    /** Meilleur couple de symptomes presents ensemble : phi &gt;= 0,5 et au moins 3 jours communs. nbJours = jours de la periode. */
    public static Lien meilleurLien(Map<String, Set<LocalDate>> joursParSymptome, int nbJours) {
        if (nbJours < 7) {
            return null;
        }
        List<String> cles = new ArrayList<>(joursParSymptome.keySet());
        java.util.Collections.sort(cles);
        Lien best = null;
        for (int i = 0; i < cles.size(); i++) {
            for (int j = i + 1; j < cles.size(); j++) {
                Set<LocalDate> a = joursParSymptome.get(cles.get(i));
                Set<LocalDate> b = joursParSymptome.get(cles.get(j));
                int n11 = 0;
                for (LocalDate d : a) {
                    if (b.contains(d)) {
                        n11++;
                    }
                }
                double den = Math.sqrt((double) a.size() * (nbJours - a.size()) * b.size() * (nbJours - b.size()));
                if (n11 < 3 || den == 0) {
                    continue;
                }
                double phi = ((double) n11 * nbJours - (double) a.size() * b.size()) / den;
                if (phi >= 0.5 && (best == null || phi > best.phi() || (phi == best.phi() && n11 > best.joursEnsemble()))) {
                    best = new Lien(cles.get(i), cles.get(j), n11, phi, nbJours);
                }
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- jours qui suivent un evenement du parcours

    public record ApresEvenement(int joursApres, int joursAutres, double moyenneApres, double moyenneAutres, int evenements) {
        public String sens() {
            return moyenneApres >= moyenneAutres * 1.3 && moyenneApres - moyenneAutres >= 1.0 ? "plus"
                    : moyenneAutres >= moyenneApres * 1.3 && moyenneAutres - moyenneApres >= 1.0 ? "moins" : "proche";
        }
    }

    /**
     * Compare la charge declaree les 3 jours qui suivent un evenement (le jour meme inclus) a celle des autres jours de la periode.
     * Les jours sans declaration comptent pour 0. Au moins 2 jours "apres" et 3 "autres", sinon null. Simple comparaison : aucune cause n'est suggeree.
     */
    public static ApresEvenement apresEvenements(LocalDate debut, LocalDate fin, Map<LocalDate, Double> chargeParJour, List<LocalDate> evenements) {
        double sa = 0;
        double so = 0;
        int na = 0;
        int no = 0;
        int nbEv = 0;
        for (LocalDate ev : evenements) {
            if (!ev.isAfter(fin) && !ev.plusDays(3).isBefore(debut)) {
                nbEv++;
            }
        }
        for (LocalDate d = debut; !d.isAfter(fin); d = d.plusDays(1)) {
            double c = chargeParJour.getOrDefault(d, 0.0);
            boolean apres = false;
            for (LocalDate ev : evenements) {
                long k = d.toEpochDay() - ev.toEpochDay();
                if (k >= 0 && k <= 3) {
                    apres = true;
                    break;
                }
            }
            if (apres) {
                sa += c;
                na++;
            } else {
                so += c;
                no++;
            }
        }
        if (na < 2 || no < 3 || nbEv == 0) {
            return null;
        }
        return new ApresEvenement(na, no, sa / na, so / no, nbEv);
    }

    // ---------------------------------------------------------------- changement de niveau (rupture unique)

    /** indice = premier jour du nouveau niveau, moyennes avant et apres. */
    public record Changement(int indice, double avant, double apres) {
    }

    /**
     * Cherche le jour ou le niveau moyen change le plus (rupture unique qui minimise l'erreur quadratique, 3 points minimum de chaque cote).
     * Retenu seulement si l'ecart des moyennes depasse 1,5 point et si le t de Welch est au moins 2. Au moins 8 points.
     */
    public static Changement changementDeNiveau(double[] y) {
        int n = y.length;
        if (n < 8) {
            return null;
        }
        int meilleur = -1;
        double sseMin = Double.MAX_VALUE;
        for (int k = 3; k <= n - 3; k++) {
            double sse = sse(y, 0, k) + sse(y, k, n);
            if (sse < sseMin) {
                sseMin = sse;
                meilleur = k;
            }
        }
        double m1 = Arrays.stream(y, 0, meilleur).average().orElse(0);
        double m2 = Arrays.stream(y, meilleur, n).average().orElse(0);
        double v1 = sse(y, 0, meilleur) / (meilleur - 1);
        double v2 = sse(y, meilleur, n) / (n - meilleur - 1);
        double se = Math.sqrt(v1 / meilleur + v2 / (n - meilleur));
        double t = se == 0 ? (m1 == m2 ? 0 : 99) : Math.abs(m1 - m2) / se;
        return Math.abs(m1 - m2) >= 1.5 && t >= 2.0 ? new Changement(meilleur, m1, m2) : null;
    }

    private static double sse(double[] y, int a, int b) {
        double m = Arrays.stream(y, a, b).average().orElse(0);
        double s = 0;
        for (int i = a; i < b; i++) {
            s += (y[i] - m) * (y[i] - m);
        }
        return s;
    }

    // ---------------------------------------------------------------- enchainement : symptome A un jour, symptome B le lendemain

    public record Lendemain(String a, String b, int cas, int sur, double taux, double base) {
    }

    /** A un jour puis B le lendemain : au moins 4 jours A, 3 enchainements, taux &gt;= 60 % et au moins 1,5 fois le taux habituel de B. */
    public static Lendemain meilleurLendemain(Map<String, Set<LocalDate>> joursParSymptome, LocalDate fin, int nbJours) {
        Lendemain best = null;
        for (String a : joursParSymptome.keySet()) {
            List<LocalDate> jA = joursParSymptome.get(a).stream().filter(d -> d.isBefore(fin)).toList();
            if (jA.size() < 4) {
                continue;
            }
            for (String b : joursParSymptome.keySet()) {
                if (a.equals(b)) {
                    continue;
                }
                Set<LocalDate> jB = joursParSymptome.get(b);
                int k = 0;
                for (LocalDate d : jA) {
                    if (jB.contains(d.plusDays(1))) {
                        k++;
                    }
                }
                double taux = (double) k / jA.size();
                double base = (double) jB.size() / nbJours;
                if (k >= 3 && taux >= 0.6 && taux >= 1.5 * base
                        && (best == null || taux > best.taux() || (taux == best.taux() && k > best.cas()))) {
                    best = new Lendemain(a, b, k, jA.size(), taux, base);
                }
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- episode le plus long

    public record Episode(String symptome, int jours, LocalDate debut) {
    }

    /** Plus longue suite de jours consecutifs avec le meme symptome (3 jours au moins). */
    public static Episode episodeLePlusLong(Map<String, Set<LocalDate>> joursParSymptome) {
        Episode best = null;
        for (Map.Entry<String, Set<LocalDate>> e : joursParSymptome.entrySet()) {
            for (LocalDate d : e.getValue()) {
                if (e.getValue().contains(d.minusDays(1))) {
                    continue;
                }
                int n = 0;
                while (e.getValue().contains(d.plusDays(n))) {
                    n++;
                }
                if (n >= 3 && (best == null || n > best.jours() || (n == best.jours() && e.getKey().compareTo(best.symptome()) < 0))) {
                    best = new Episode(e.getKey(), n, d);
                }
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- series de jours consecutifs

    /** Plus longue suite de jours consecutifs ayant au moins une declaration. */
    public static int plusLongueSerie(Set<LocalDate> jours) {
        int best = 0;
        for (LocalDate d : jours) {
            if (jours.contains(d.minusDays(1))) {
                continue;
            }
            int n = 0;
            while (jours.contains(d.plusDays(n))) {
                n++;
            }
            best = Math.max(best, n);
        }
        return best;
    }

    public static boolean estWeekEnd(LocalDate d) {
        return d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}
