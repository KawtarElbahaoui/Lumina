package com.lumina.backend.service;

import com.lumina.backend.dto.SuiviAnalyseDto;
import com.lumina.backend.dto.SuiviAnalyseDto.Carte;
import com.lumina.backend.dto.SuiviAnalyseDto.Part;
import com.lumina.backend.dto.SuiviAnalyseDto.Stats;
import com.lumina.backend.dto.ZoneDto;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.AnalyseStatistique;
import com.lumina.backend.util.ExtractionSymptomes;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * "Analyse intelligente" du suivi : un calcul en arriere-plan, pas un chatbot.
 * Uniquement les declarations de la patiente connectee. Rien de medical : on compte, on compare, on decrit.
 * Aucun diagnostic, aucune prediction, aucune interpretation d'une variation, aucun conseil de traitement.
 */
@ApplicationScoped
public class SuiviService {
    private static final int SEUIL_DONNEES = 3;      // en dessous : message "completez votre suivi"
    private static final int SEUIL_RECURRENT = 3;    // un symptome est "recurrent" s'il est declare sur au moins 3 jours differents
    private static final int JOURS_MAX = 366;

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    @Inject
    SymptomeService symptomes;

    @Transactional
    public SuiviAnalyseDto analyser(Long pid, String du, String au) {
        LocalDate fin = Outils.date(au, "au");
        LocalDate debut = Outils.date(du, "du");
        ZoneId zone = profils.zoneDe(pid);
        if (fin == null) {
            fin = LocalDate.now(zone);
        }
        if (debut == null) {
            debut = fin.minusDays(6);
        }
        if (debut.isAfter(fin)) {
            throw new ApiException(400, "du doit etre avant ou egal a au");
        }
        long jours = ChronoUnit.DAYS.between(debut, fin) + 1;
        if (jours > JOURS_MAX) {
            throw new ApiException(400, "La periode ne peut pas depasser " + JOURS_MAX + " jours");
        }
        List<Symptome> actuels = charger(pid, debut, fin, zone);
        List<Symptome> precedents = charger(pid, debut.minusDays(jours), debut.minusDays(1), zone);

        SuiviAnalyseDto r = new SuiviAnalyseDto();
        r.du = debut.toString();
        r.au = fin.toString();
        r.jours = (int) jours;

        // ---------- chiffres
        Stats s = new Stats();
        s.total = actuels.size();
        Map<String, List<Symptome>> parCle = actuels.stream().collect(Collectors.groupingBy(SuiviService::cle, LinkedHashMap::new, Collectors.toList()));
        s.typesDistincts = parCle.size();
        s.intensiteMoyenne = moyenne(actuels);
        Map<String, Set<LocalDate>> joursParCle = new HashMap<>();
        Set<LocalDate> joursAvecEntree = new HashSet<>();
        for (Symptome x : actuels) {
            LocalDate j = x.dateObservation.atZoneSameInstant(zone).toLocalDate();
            joursAvecEntree.add(j);
            joursParCle.computeIfAbsent(cle(x), k -> new HashSet<>()).add(j);
        }
        List<String> recurrents = joursParCle.entrySet().stream().filter(e -> e.getValue().size() >= SEUIL_RECURRENT)
                .map(Map.Entry::getKey).sorted().toList();
        s.recurrents = recurrents.size();
        s.enCours = actuels.stream().filter(x -> x.enCours).count();
        s.joursAvecEntree = joursAvecEntree.size();
        s.totalPrecedent = precedents.size();
        s.intensiteMoyennePrecedente = moyenne(precedents);
        r.stats = s;

        // ---------- repartition par type (le type "autre" regroupe les libelles saisis)
        Map<String, Long> parType = actuels.stream().collect(Collectors.groupingBy(x -> x.typeSymptome, Collectors.counting()));
        r.repartition = parType.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(e -> {
                    Part p = new Part();
                    p.type = e.getKey();
                    p.nombre = e.getValue();
                    p.pourcentage = Math.round(1000.0 * e.getValue() / s.total) / 10.0;
                    return p;
                }).toList();

        // ---------- cartes descriptives
        List<Carte> cartes = new ArrayList<>();
        boolean assez = s.total >= SEUIL_DONNEES;
        long manquantes = actuels.stream().filter(x -> x.intensite == null || x.zoneCorporelleId == null).count();

        // A. tendance generale
        if (!assez) {
            cartes.add(carte("tendance", "insuffisant", "total", s.total, "seuil", SEUIL_DONNEES));
        } else if (s.intensiteMoyenne == null) {
            cartes.add(carte("tendance", "sans_intensite", "total", s.total));
        } else if (s.intensiteMoyennePrecedente == null) {
            cartes.add(carte("tendance", "moyenne_seule", "total", s.total, "moyenne", arrondi(s.intensiteMoyenne)));
        } else {
            double diff = s.intensiteMoyenne - s.intensiteMoyennePrecedente;
            String cle = Math.abs(diff) < 0.5 ? "stable" : diff > 0 ? "hausse" : "baisse";
            cartes.add(carte("tendance", "compare_" + cle, "moyenne", arrondi(s.intensiteMoyenne),
                    "precedente", arrondi(s.intensiteMoyennePrecedente), "total", s.total, "totalPrecedent", s.totalPrecedent));
        }

        // C. regularite et recurrence
        if (!assez) {
            cartes.add(carte("regularite", "insuffisant", "total", s.total, "seuil", SEUIL_DONNEES));
        } else {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("joursAvecEntree", s.joursAvecEntree);
            p.put("jours", jours);
            List<Map<String, Object>> rec = new ArrayList<>();
            for (String k : recurrents) {
                Symptome premier = parCle.get(k).get(0);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("type", premier.typeSymptome);
                m.put("libelle", "autre".equals(premier.typeSymptome) ? premier.typeAutre : null);
                m.put("jours", joursParCle.get(k).size());
                rec.add(m);
            }
            p.put("recurrents", rec);
            cartes.add(carte("regularite", rec.isEmpty() ? "sans_recurrence" : "avec_recurrence", p));
        }

        // C2. observations detaillees (descriptives : on compte et on compare, sans interpreter)
        if (assez) {
            cartes.addAll(cartesDetaillees(actuels, precedents, zone));
            cartes.addAll(cartesStatistiques(pid, actuels, debut, fin, jours, zone));
        }

        // E. action recommandee
        Carte action = carte("action", s.total == 0 ? "commencer" : manquantes > 0 ? "completer" : "preparer");
        action.actions = new ArrayList<>();
        if (manquantes > 0) {
            action.params = new LinkedHashMap<>();
            action.params.put("manquantes", manquantes);
            action.actions.add("completer");
        }
        if (s.total > 0) {
            action.actions.add("questions");
            action.actions.add("resume");
            action.actions.add("declarations");
        }
        cartes.add(action);
        r.cartes = cartes;
        r.synthese = synthese(actuels, precedents, debut, fin, zone);
        return r;
    }

    /**
     * Vue d'ensemble de la periode, uniquement a partir des declarations de la patiente : serie par jour, detail par symptome,
     * nouveautes par rapport a la periode precedente et points qu'elle peut evoquer en consultation. Descriptif : aucun diagnostic.
     */
    private SuiviAnalyseDto.Synthese synthese(List<Symptome> actuels, List<Symptome> precedents, LocalDate debut, LocalDate fin, ZoneId zone) {
        SuiviAnalyseDto.Synthese sy = new SuiviAnalyseDto.Synthese();

        // serie : un point par jour de la periode (y compris les jours sans declaration)
        Map<LocalDate, List<Symptome>> parJour = actuels.stream().collect(Collectors.groupingBy(
                x -> x.dateObservation.atZoneSameInstant(zone).toLocalDate()));
        sy.serie = new ArrayList<>();
        for (LocalDate j = debut; !j.isAfter(fin); j = j.plusDays(1)) {
            SuiviAnalyseDto.Jour d = new SuiviAnalyseDto.Jour();
            d.date = j.toString();
            List<Symptome> l = parJour.getOrDefault(j, List.of());
            d.nombre = l.size();
            d.intensiteMax = l.stream().filter(x -> x.intensite != null).map(x -> x.intensite.doubleValue()).max(Double::compare).orElse(null);
            sy.serie.add(d);
        }

        // detail par symptome
        Map<String, List<Symptome>> parCle = actuels.stream().collect(Collectors.groupingBy(SuiviService::cle, LinkedHashMap::new, Collectors.toList()));
        Map<String, List<Symptome>> avant = precedents.stream().collect(Collectors.groupingBy(SuiviService::cle, LinkedHashMap::new, Collectors.toList()));
        sy.symptomes = new ArrayList<>();
        for (Map.Entry<String, List<Symptome>> e : parCle.entrySet()) {
            Symptome premier = e.getValue().get(0);
            SuiviAnalyseDto.SymptomeStat st = new SuiviAnalyseDto.SymptomeStat();
            st.type = premier.typeSymptome;
            st.libelle = "autre".equals(premier.typeSymptome) ? premier.typeAutre : null;
            st.nombre = e.getValue().size();
            st.jours = e.getValue().stream().map(x -> x.dateObservation.atZoneSameInstant(zone).toLocalDate()).distinct().count();
            Double m1 = moyenne(e.getValue());
            st.intensiteMoyenne = arrondiNullable(m1);
            st.intensiteMax = e.getValue().stream().filter(x -> x.intensite != null).map(x -> (int) x.intensite).max(Integer::compare).orElse(null);
            st.enCours = e.getValue().stream().anyMatch(x -> x.enCours);
            if (!precedents.isEmpty()) {
                if (!avant.containsKey(e.getKey())) {
                    st.etat = "nouveau";
                } else {
                    Double m0 = moyenne(avant.get(e.getKey()));
                    st.precedente = arrondiNullable(m0);
                    if (m1 != null && m0 != null) {
                        st.etat = Math.abs(m1 - m0) < 0.5 ? "stable" : m1 > m0 ? "hausse" : "baisse";
                    }
                }
            }
            sy.symptomes.add(st);
        }
        sy.symptomes.sort((a, b) -> Long.compare(b.nombre, a.nombre));
        if (sy.symptomes.size() > 8) {
            sy.symptomes = new ArrayList<>(sy.symptomes.subList(0, 8));
        }

        // nouveautes / symptomes plus declares
        sy.nouveaux = new ArrayList<>();
        sy.disparus = new ArrayList<>();
        if (!precedents.isEmpty() && !actuels.isEmpty()) {
            parCle.forEach((k, l) -> { if (!avant.containsKey(k) && sy.nouveaux.size() < 4) { sy.nouveaux.add(elt(l.get(0))); } });
            avant.forEach((k, l) -> { if (!parCle.containsKey(k) && sy.disparus.size() < 4) { sy.disparus.add(elt(l.get(0))); } });
        }

        // completude des declarations
        SuiviAnalyseDto.Completude c = new SuiviAnalyseDto.Completude();
        c.total = actuels.size();
        c.avecIntensite = actuels.stream().filter(x -> x.intensite != null).count();
        c.avecZone = actuels.stream().filter(x -> x.zoneCorporelleId != null).count();
        c.avecDuree = actuels.stream().filter(x -> x.dureeMinutes != null || x.enCours).count();
        sy.completude = c;

        // points a aborder en consultation (ce que la patiente a declare, sans interpretation)
        List<Carte> ab = new ArrayList<>();
        for (SuiviAnalyseDto.SymptomeStat st : sy.symptomes) {
            if (st.enCours && ab.size() < 2) {
                ab.add(carte("en_cours", "x", symptomeParams(st)));
            }
        }
        for (Map<String, Object> n : sy.nouveaux) {
            if (ab.size() < 4) {
                ab.add(carte("nouveau", "x", new LinkedHashMap<>(n)));
            }
        }
        for (SuiviAnalyseDto.SymptomeStat st : sy.symptomes) {
            if ("hausse".equals(st.etat) && ab.size() < 5) {
                Map<String, Object> p = symptomeParams(st);
                p.put("moyenne", st.intensiteMoyenne);
                p.put("precedente", st.precedente);
                ab.add(carte("hausse", "x", p));
            }
        }
        for (SuiviAnalyseDto.SymptomeStat st : sy.symptomes) {
            if (st.jours >= SEUIL_RECURRENT && ab.size() < 6) {
                Map<String, Object> p = symptomeParams(st);
                p.put("jours", st.jours);
                ab.add(carte("recurrent", "x", p));
            }
        }
        Symptome pic = null;
        for (Symptome x : actuels) {
            if (x.intensite != null && (pic == null || x.intensite >= pic.intensite)) {
                pic = x;
            }
        }
        if (pic != null && ab.size() < 7) {
            Map<String, Object> p = elt(pic);
            p.put("intensite", pic.intensite);
            p.put("date", pic.dateObservation.atZoneSameInstant(zone).toLocalDate().toString());
            ab.add(carte("pic", "x", p));
        }
        sy.aborder = ab;
        sy.conseils = conseils(sy.symptomes);
        return sy;
    }

    private static final java.util.Set<String> TYPES_AVEC_CONSEILS = java.util.Set.of("fatigue", "douleur", "nausee", "sommeil");

    /**
     * Quels conseils de confort afficher, et faut-il inviter la patiente a en parler a son equipe ?
     * Les textes sont ecrits a l'avance (adaptes de documents d'information pour patientes) : rien n'est genere.
     * Les seuils ne portent que sur ce que la patiente a declare : intensite 8/10 ou plus, hausse moyenne d'au moins 2 points,
     * symptome note comme en cours sur 5 jours ou plus. Aucun diagnostic, aucun medicament, aucune dose.
     */
    static List<SuiviAnalyseDto.Conseil> conseils(List<SuiviAnalyseDto.SymptomeStat> symptomes) {
        List<SuiviAnalyseDto.Conseil> sortie = new ArrayList<>();
        for (SuiviAnalyseDto.SymptomeStat st : symptomes) {
            if (!TYPES_AVEC_CONSEILS.contains(st.type)) {
                continue;
            }
            SuiviAnalyseDto.Conseil c = new SuiviAnalyseDto.Conseil();
            c.type = st.type;
            c.alertes = new ArrayList<>();
            if (st.intensiteMax != null && st.intensiteMax >= 8) {
                c.alertes.add("intense");
            }
            if ("hausse".equals(st.etat) && st.intensiteMoyenne != null && st.precedente != null && st.intensiteMoyenne - st.precedente >= 2) {
                c.alertes.add("hausse");
            }
            if (st.enCours && st.jours >= 5) {
                c.alertes.add("longue");
            }
            sortie.add(c);
        }
        // les symptomes avec une raison de contact d'abord, puis l'ordre de frequence ; 3 au plus
        sortie.sort((a, b) -> Integer.compare(b.alertes.size(), a.alertes.size()));
        return sortie.size() > 3 ? new ArrayList<>(sortie.subList(0, 3)) : sortie;
    }

    private static Map<String, Object> symptomeParams(SuiviAnalyseDto.SymptomeStat st) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", st.type);
        m.put("libelle", st.libelle);
        return m;
    }

    private static Map<String, Object> elt(Symptome x) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", x.typeSymptome);
        m.put("libelle", "autre".equals(x.typeSymptome) ? x.typeAutre : null);
        return m;
    }

    /** Pic d'intensite, moment de la journee, symptomes declares le meme jour, zone la plus citee, evolution par symptome. */
    private List<Carte> cartesDetaillees(List<Symptome> actuels, List<Symptome> precedents, ZoneId zone) {
        List<Carte> sortie = new ArrayList<>();

        // Pic : la declaration la plus intense de la periode (la plus recente en cas d'egalite)
        Symptome pic = null;
        for (Symptome x : actuels) {
            if (x.intensite != null && (pic == null || x.intensite >= pic.intensite)) {
                pic = x;
            }
        }
        if (pic != null) {
            Map<String, Object> p = elt(pic);
            p.put("date", pic.dateObservation.atZoneSameInstant(zone).toLocalDate().toString());
            p.put("intensite", pic.intensite);
            sortie.add(carte("pic", "jour", p));
        }

        // Moment de la journee ou les declarations sont les plus nombreuses
        long[] parMoment = new long[4]; // nuit, matin, apres-midi, soir
        for (Symptome x : actuels) {
            int h = x.dateObservation.atZoneSameInstant(zone).getHour();
            parMoment[h < 6 ? 0 : h < 12 ? 1 : h < 18 ? 2 : 3]++;
        }
        int meilleur = 0;
        for (int i = 1; i < 4; i++) {
            if (parMoment[i] > parMoment[meilleur]) {
                meilleur = i;
            }
        }
        if (parMoment[meilleur] >= 2) {
            sortie.add(carte("moment", new String[] {"nuit", "matin", "apres_midi", "soir"}[meilleur],
                    "nombre", parMoment[meilleur], "total", (long) actuels.size()));
        }

        // Zone du corps la plus citee
        Map<Short, Long> zones = actuels.stream().filter(x -> x.zoneCorporelleId != null)
                .collect(Collectors.groupingBy(x -> x.zoneCorporelleId, Collectors.counting()));
        Map.Entry<Short, Long> topZone = zones.entrySet().stream()
                .max(Map.Entry.<Short, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey())).orElse(null);
        if (topZone != null && topZone.getValue() >= 2) {
            for (ZoneDto z : symptomes.zones()) {
                if (z.id != null && z.id.intValue() == topZone.getKey().intValue()) {
                    sortie.add(carte("zone", "plus_citee", "libelleFr", z.libelleFr, "libelleAr", z.libelleAr, "nombre", topZone.getValue()));
                    break;
                }
            }
        }

        // Evolution de l'intensite moyenne de chaque symptome par rapport a la periode precedente
        Map<String, List<Symptome>> avant = precedents.stream().collect(Collectors.groupingBy(SuiviService::cle, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> evo = new ArrayList<>();
        for (Map.Entry<String, List<Symptome>> e : actuels.stream().collect(Collectors.groupingBy(SuiviService::cle, LinkedHashMap::new, Collectors.toList())).entrySet()) {
            Double m1 = moyenne(e.getValue());
            Double m0 = avant.containsKey(e.getKey()) ? moyenne(avant.get(e.getKey())) : null;
            if (m1 == null || m0 == null) {
                continue;
            }
            Map<String, Object> m = elt(e.getValue().get(0));
            m.put("etat", Math.abs(m1 - m0) < 0.5 ? "stable" : m1 > m0 ? "hausse" : "baisse");
            m.put("moyenne", arrondi(m1));
            m.put("precedente", arrondi(m0));
            evo.add(m);
        }
        if (!evo.isEmpty()) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("liste", evo.size() > 4 ? evo.subList(0, 4) : evo);
            sortie.add(carte("evolution", "liste", p));
        }
        return sortie;
    }

    /**
     * Calculs statistiques sur les declarations de la periode (voir AnalyseStatistique). Tout est descriptif :
     * on mesure ce qui a ete declare, sans cause, sans prediction, sans diagnostic.
     */
    private List<Carte> cartesStatistiques(Long pid, List<Symptome> actuels, LocalDate debut, LocalDate fin, long jours, ZoneId zone) {
        List<Carte> sortie = new ArrayList<>();
        java.util.TreeMap<LocalDate, Double> charge = new java.util.TreeMap<>();     // somme des intensites du jour (1 si non renseignee)
        java.util.TreeMap<LocalDate, double[]> intensite = new java.util.TreeMap<>(); // {somme, nombre} des intensites renseignees
        Map<String, Set<LocalDate>> joursParCle = new HashMap<>();
        Map<String, Symptome> exemple = new HashMap<>();
        for (Symptome x : actuels) {
            LocalDate j = x.dateObservation.atZoneSameInstant(zone).toLocalDate();
            charge.merge(j, x.intensite == null ? 1.0 : x.intensite.doubleValue(), Double::sum);
            if (x.intensite != null) {
                double[] t = intensite.computeIfAbsent(j, k -> new double[2]);
                t[0] += x.intensite;
                t[1]++;
            }
            joursParCle.computeIfAbsent(cle(x), k -> new HashSet<>()).add(j);
            exemple.putIfAbsent(cle(x), x);
        }

        // 1. tendance de l'intensite quotidienne (Mann-Kendall + pente de Theil-Sen)
        double[] xs = intensite.keySet().stream().mapToDouble(d -> d.toEpochDay()).toArray();
        double[] ys = intensite.values().stream().mapToDouble(t -> t[0] / t[1]).toArray();
        AnalyseStatistique.Tendance tend = AnalyseStatistique.tendance(xs, ys);
        if (tend != null) {
            sortie.add(carte("pente", tend.sens(), "parSemaine", arrondi(Math.abs(tend.pente()) * 7), "jours", tend.n()));
        }

        // 2. jours inhabituels (score z robuste sur la charge quotidienne)
        List<LocalDate> datesCharge = new ArrayList<>(charge.keySet());
        double[] valeurs = charge.values().stream().mapToDouble(Double::doubleValue).toArray();
        List<Integer> inhab = AnalyseStatistique.valeursInhabituelles(valeurs);
        if (!inhab.isEmpty()) {
            List<Map<String, Object>> liste = new ArrayList<>();
            inhab.stream().sorted((i, k) -> Double.compare(valeurs[k], valeurs[i])).limit(3).forEach(i -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("date", datesCharge.get(i).toString());
                m.put("charge", arrondi(valeurs[i]));
                liste.add(m);
            });
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("liste", liste);
            p.put("habituel", arrondi(AnalyseStatistique.mediane(valeurs)));
            sortie.add(carte("inhabituels", "liste", p));
        }

        // 3. jour de la semaine le plus charge
        AnalyseStatistique.JourSemaine js = AnalyseStatistique.jourLePlusCharge(charge);
        if (js != null) {
            sortie.add(carte("semaine", "jour_charge", "jour", js.jour(), "moyenne", arrondi(js.moyenne()), "general", arrondi(js.general())));
        }

        // 4. symptomes qui reviennent les memes jours (coefficient phi)
        AnalyseStatistique.Lien lien = AnalyseStatistique.meilleurLien(joursParCle, (int) jours);
        if (lien != null) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("a", elt(exemple.get(lien.a())));
            p.put("b", elt(exemple.get(lien.b())));
            p.put("jours", lien.joursEnsemble());
            p.put("sur", lien.jours());
            p.put("lien", Math.round(lien.phi() * 100));
            sortie.add(carte("ensemble", "paire", p));
        }

        // 5. jours qui suivent un evenement du parcours (seance, operation...) : simple comparaison
        List<LocalDate> evenements = em.createQuery("SELECT e.dateEvenement FROM EvenementParcours e WHERE e.patienteId = :pid "
                + "AND e.dateEvenement >= :a AND e.dateEvenement <= :b", LocalDate.class)
                .setParameter("pid", pid).setParameter("a", debut.minusDays(3)).setParameter("b", fin).getResultList();
        AnalyseStatistique.ApresEvenement ae = AnalyseStatistique.apresEvenements(debut, fin, charge, evenements);
        if (ae != null) {
            sortie.add(carte("apres_evenement", ae.sens(), "evenements", ae.evenements(), "joursApres", ae.joursApres(),
                    "moyenneApres", arrondi(ae.moyenneApres()), "moyenneAutres", arrondi(ae.moyenneAutres())));
        }

        // 7. changement de niveau : le jour ou l'intensite quotidienne moyenne change le plus nettement
        AnalyseStatistique.Changement ch = AnalyseStatistique.changementDeNiveau(ys);
        if (ch != null) {
            LocalDate jour = LocalDate.ofEpochDay((long) xs[ch.indice()]);
            sortie.add(carte("changement", ch.apres() > ch.avant() ? "hausse" : "baisse", "date", jour.toString(),
                    "avant", arrondi(ch.avant()), "apres", arrondi(ch.apres())));
        }

        // 8. enchainement : un symptome un jour, un autre le lendemain
        AnalyseStatistique.Lendemain ld = AnalyseStatistique.meilleurLendemain(joursParCle, fin, (int) jours);
        if (ld != null) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("a", elt(exemple.get(ld.a())));
            p.put("b", elt(exemple.get(ld.b())));
            p.put("cas", ld.cas());
            p.put("sur", ld.sur());
            sortie.add(carte("lendemain", "paire", p));
        }

        // 9. episode le plus long (meme symptome, jours consecutifs)
        AnalyseStatistique.Episode ep = AnalyseStatistique.episodeLePlusLong(joursParCle);
        if (ep != null) {
            Map<String, Object> p = elt(exemple.get(ep.symptome()));
            p.put("jours", ep.jours());
            p.put("date", ep.debut().toString());
            sortie.add(carte("episode", "jours", p));
        }

        // 6. plus longue serie de jours de suivi consecutifs
        int serie = AnalyseStatistique.plusLongueSerie(charge.keySet());
        if (serie >= 2) {
            sortie.add(carte("serie", "jours", "serie", serie));
        }
        return sortie;
    }

    /** Propositions a partir d'un texte dicte. Rien n'est enregistre : la patiente relit, corrige et valide. */
    @Transactional
    public List<SuiviAnalyseDto.Proposition> extraire(Long pid, String texte) {
        List<ExtractionSymptomes.Zone> zones = symptomes.zones().stream()
                .map((ZoneDto z) -> new ExtractionSymptomes.Zone(z.id, z.libelleFr, z.libelleAr)).toList();
        ZoneId fuseau = profils.zoneDe(pid);
        return ExtractionSymptomes.analyser(texte, zones, LocalDate.now(fuseau)).stream().map(p -> {
            SuiviAnalyseDto.Proposition d = new SuiviAnalyseDto.Proposition();
            d.typeSymptome = p.typeSymptome;
            d.intensite = p.intensite;
            d.dureeMinutes = p.dureeMinutes;
            d.enCours = p.enCours;
            d.zoneCorporelleId = p.zoneCorporelleId;
            d.dateObservation = p.dateObservation;
            d.extrait = p.extrait;
            return d;
        }).toList();
    }

    // ------------------------------------------------------------------

    private List<Symptome> charger(Long pid, LocalDate debut, LocalDate fin, ZoneId zone) {
        OffsetDateTime a = debut.atStartOfDay(zone).toOffsetDateTime();
        OffsetDateTime b = fin.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        // Les entrees "Humeur" du bilan du jour restent dans l'historique mais ne sont pas des symptomes : on ne les analyse pas.
        return em.createQuery("SELECT s FROM Symptome s WHERE s.patienteId = :pid AND s.dateObservation >= :a AND s.dateObservation < :b "
                + "ORDER BY s.dateObservation, s.id", Symptome.class)
                .setParameter("pid", pid).setParameter("a", a).setParameter("b", b).getResultList()
                .stream().filter(x -> !estHumeur(x)).collect(Collectors.toList());
    }

    /** Cle de regroupement : le type, ou le libelle saisi pour "autre". */
    private static String cle(Symptome s) {
        return "autre".equals(s.typeSymptome) ? "autre:" + (s.typeAutre == null ? "" : s.typeAutre.trim().toLowerCase(Locale.ROOT)) : s.typeSymptome;
    }

    private static Double moyenne(List<Symptome> l) {
        var st = l.stream().filter(x -> x.intensite != null).mapToInt(x -> x.intensite).summaryStatistics();
        return st.getCount() == 0 ? null : st.getAverage();
    }

    private static boolean estHumeur(Symptome s) {
        return "autre".equals(s.typeSymptome) && "humeur".equalsIgnoreCase(s.typeAutre == null ? "" : s.typeAutre.trim());
    }

    private static double arrondi(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static Double arrondiNullable(Double v) {
        return v == null ? null : arrondi(v);
    }

    private static Carte carte(String id, String cle, Object... paires) {
        Map<String, Object> p = new LinkedHashMap<>();
        for (int i = 0; i + 1 < paires.length; i += 2) {
            p.put((String) paires[i], paires[i + 1]);
        }
        return carte(id, cle, p);
    }

    private static Carte carte(String id, String cle, Map<String, Object> params) {
        Carte c = new Carte();
        c.id = id;
        c.cle = cle;
        c.params = params;
        return c;
    }
}
