package com.lumina.backend.service;

import com.lumina.backend.service.RechercheWebStockage.Trouve;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recherche d'evenements sur le web (API Serper) autour du theme de Lumina.
 * Configuration par variables d'environnement : SEARCH_API_KEY (obligatoire pour activer), SEARCH_API_URL (facultatif).
 * Garde-fous : une recherche par requete et par jour, resultats filtres par theme (cancer du sein), texte jamais journalise.
 * Cette classe n'ouvre aucune transaction : l'appel reseau ne bloque donc jamais une connexion a la base.
 * Seuls la ville et la region de la patiente servent a construire la requete : jamais son nom ni ses donnees de sante.
 * Les resultats sont des informations NON verifiees : l'application les etiquette comme telles.
 */
@ApplicationScoped
public class RechercheWebService {
    private static final Logger LOG = Logger.getLogger(RechercheWebService.class.getName());
    private static final String REQUETE_NATIONALE = "octobre rose cancer du sein événement sensibilisation Maroc";

    /** Resultat d'une demande d'actualisation (l'etat est affiche tel quel a la patiente). */
    public record Etat(String etat, int ajoutes) {
    }

    private static final Pattern THEME = Pattern.compile(
            "cancer du sein|cancer de sein|cancers du sein|octobre rose|mammograph|breast cancer|"
                    + "سرطان الثدي|الثدي|أكتوبر الوردي", Pattern.CASE_INSENSITIVE);
    private static final Pattern MEDECIN = Pattern.compile(
            "oncolog|senolog|gynecolog|radiotherap|chirurgien|chirurgie|medecin|docteur|\\bdr\\b|clinique|centre hospitalier|institut|cabinet");
    private static final Pattern ASSOCIATION = Pattern.compile(
            "association|fondation|ligue|\\bong\\b|collectif|groupe de parole|soutien aux (femmes|patientes)|jamiya");
    private static final String[] MOIS = {"janvier", "fevrier", "mars", "avril", "mai", "juin", "juillet",
            "aout", "septembre", "octobre", "novembre", "decembre"};
    private static final Pattern DATE_FR = Pattern.compile(
            "\\b(\\d{1,2})(?:er)?\\s+(janvier|fevrier|mars|avril|mai|juin|juillet|aout|septembre|octobre|novembre|decembre)\\s+(20\\d{2})\\b");

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    /** Lecture des pages sources (pour leur image) : redirections suivies a la main, une adresse privee est toujours refusee. */
    private final HttpClient pages = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private static final int MAX_PAGES_PAR_RECHERCHE = 12;

    @Inject
    RechercheWebStockage stockage;

    public boolean disponible() {
        String cle = System.getenv("SEARCH_API_KEY");
        return cle != null && !cle.isBlank();
    }

    /** Lance (au plus une fois par jour et par requete) la recherche pour la zone de la patiente. */
    public Etat actualiser(long patienteId) {
        if (!disponible()) {
            return new Etat("non_configure", 0);
        }
        String[] zone = stockage.zoneDe(patienteId);
        String ville = zone[0].trim(), region = zone[1].trim();
        List<String[]> requetes = new ArrayList<>(); // {requete, categorie}
        for (String lieu : new String[] {ville, region.equalsIgnoreCase(ville) ? "" : region}) {
            if (lieu.isEmpty()) {
                continue;
            }
            requetes.add(new String[] {"cancer du sein événement atelier sensibilisation " + lieu, "evenement"});
            requetes.add(new String[] {"association cancer du sein soutien patientes " + lieu, "association"});
            requetes.add(new String[] {"oncologue sénologue cancer du sein " + lieu, "medecin_specialiste"});
        }
        requetes.add(new String[] {REQUETE_NATIONALE, "evenement"});
        requetes.add(new String[] {"association cancer du sein soutien patientes Maroc", "association"});
        requetes.add(new String[] {"centre oncologie cancer du sein Maroc", "medecin_specialiste"});

        int ajoutes = 0;
        boolean lancee = false;
        for (String[] rc : requetes) {
            String requete = rc[0];
            if (!stockage.reserver(requete)) {
                continue;
            }
            lancee = true;
            try {
                List<Trouve> trouves = chercher(requete, rc[1], ville, region);
                ajoutes += stockage.enregistrer(ajouterImages(trouves));
            } catch (IOException | RuntimeException e) {
                LOG.log(Level.WARNING, "Recherche web impossible : " + e.getClass().getSimpleName());
                stockage.liberer(requete);
                return new Etat("erreur", ajoutes);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stockage.liberer(requete);
                return new Etat("erreur", ajoutes);
            }
        }
        return new Etat(lancee ? "ok" : "deja_a_jour", ajoutes);
    }

    private List<Trouve> chercher(String requete, String categorie, String ville, String region) throws IOException, InterruptedException {
        String url = System.getenv("SEARCH_API_URL");
        String corps = Json.createObjectBuilder().add("q", requete).add("gl", "ma").add("hl", "fr").add("num", 10).build().toString();
        HttpRequest r = HttpRequest.newBuilder(URI.create(url == null || url.isBlank() ? "https://google.serper.dev/search" : url.trim()))
                .timeout(Duration.ofSeconds(15))
                .header("X-API-KEY", System.getenv("SEARCH_API_KEY").trim())
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(corps, StandardCharsets.UTF_8)).build();
        HttpResponse<String> rep = client.send(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (rep.statusCode() != 200) {
            throw new IOException("code " + rep.statusCode());
        }
        JsonObject json = Json.createReader(new StringReader(rep.body())).readObject();
        JsonArray organiques = json.containsKey("organic") && json.get("organic").getValueType() == JsonValue.ValueType.ARRAY
                ? json.getJsonArray("organic") : Json.createArrayBuilder().build();
        List<Trouve> sortie = new ArrayList<>();
        for (JsonValue v : organiques) {
            JsonObject o = v.asJsonObject();
            Trouve t = depuisResultat(o.getString("title", ""), o.getString("snippet", ""), o.getString("link", ""), ville, region, LocalDate.now(), categorie);
            if (t != null) {
                sortie.add(t.avecImage(imageValide(o.getString("imageUrl", ""), null)));
            }
        }
        return sortie;
    }

    /** Nettoie et filtre un resultat. Renvoie null s'il ne correspond pas au theme, est sans lien valide ou trop ancien. */
    static Trouve depuisResultat(String titre, String extrait, String lien, String ville, String region, LocalDate aujourdhui, String categorie) {
        titre = nettoyer(titre);
        extrait = nettoyer(extrait);
        lien = lien == null ? "" : lien.trim();
        if (titre.isEmpty() || !lien.matches("(?i)^https?://[^\\s]+$") || lien.length() > 1000) {
            return null;
        }
        String texte = sansAccent(titre + " " + extrait);
        if (!THEME.matcher(texte).find() && !THEME.matcher(titre + " " + extrait).find()) {
            return null;
        }
        // Chaque categorie exige un mot qui la caracterise, pour ne pas melanger medecins, associations et evenements.
        Pattern attendu = "medecin_specialiste".equals(categorie) ? MEDECIN : "association".equals(categorie) ? ASSOCIATION : null;
        if (attendu != null && !attendu.matcher(texte).find()) {
            return null;
        }
        LocalDate date = dateDe(texte);
        if (date != null && date.getYear() < aujourdhui.getYear() - 1) {
            return null; // page trop ancienne
        }
        String zoneVille = !ville.isEmpty() && texte.contains(sansAccent(ville)) ? ville : null;
        String zoneRegion = !region.isEmpty() && texte.contains(sansAccent(region)) ? region : null;
        if (zoneVille != null && zoneRegion == null && !region.isEmpty()) {
            zoneRegion = region; // une ville de la region : la region est connue aussi
        }
        String domaine = URI.create(lien.replace(" ", "%20")).getHost();
        if (domaine == null) {
            return null;
        }
        domaine = domaine.replaceFirst("^www\\.", "");
        return new Trouve(coupe(titre, 300), coupe(extrait.isEmpty() ? titre : extrait, 1500), lien, coupe(domaine, 200), zoneVille, zoneRegion, date, categorie, null);
    }

    /**
     * Pour chaque resultat sans image deja connue, lit la page source et en extrait l'image de partage (og:image).
     * Au plus MAX_PAGES_PAR_RECHERCHE pages par recherche ; si la page n'en donne pas, on garde l'eventuelle miniature de la recherche.
     */
    private List<Trouve> ajouterImages(List<Trouve> trouves) {
        java.util.Set<String> connus = stockage.liensAvecImage(trouves.stream().map(Trouve::lien).toList());
        List<Trouve> sortie = new ArrayList<>();
        int lues = 0;
        for (Trouve t : trouves) {
            if (!connus.contains(t.lien()) && lues < MAX_PAGES_PAR_RECHERCHE) {
                lues++;
                String image = imageDePage(t.lien());
                if (image != null) {
                    t = t.avecImage(image);
                }
            }
            sortie.add(t);
        }
        return sortie;
    }

    /** Telecharge au plus 300 Ko de la page (HTML seulement, adresses publiques seulement) et renvoie son image de partage. */
    public String imageDePage(String lien) {
        try {
            String courant = lien;
            for (int saut = 0; saut < 3; saut++) {
                URI u = URI.create(courant.replace(" ", "%20"));
                if (!adressePublique(u)) {
                    return null;
                }
                HttpRequest r = HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(5))
                        .header("User-Agent", "Mozilla/5.0 (compatible; LuminaBot)").header("Accept", "text/html").GET().build();
                HttpResponse<InputStream> rep = pages.send(r, HttpResponse.BodyHandlers.ofInputStream());
                int code = rep.statusCode();
                if (code >= 300 && code < 400) {
                    String suite = rep.headers().firstValue("Location").orElse(null);
                    rep.body().close();
                    if (suite == null) {
                        return null;
                    }
                    courant = u.resolve(suite.replace(" ", "%20")).toString();
                    continue;
                }
                if (code != 200 || !rep.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT).contains("html")) {
                    rep.body().close();
                    return null;
                }
                try (InputStream in = rep.body()) {
                    return imageDepuisHtml(new String(in.readNBytes(300_000), StandardCharsets.UTF_8), courant);
                }
            }
        } catch (IOException | RuntimeException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return null;
    }

    /** Refuse tout ce qui n'est pas http(s) vers une adresse publique (pas de reseau interne, pas de localhost). */
    static boolean adressePublique(URI u) {
        String schema = u.getScheme(), hote = u.getHost();
        if (hote == null || schema == null || !(schema.equalsIgnoreCase("http") || schema.equalsIgnoreCase("https"))) {
            return false;
        }
        try {
            for (InetAddress a : InetAddress.getAllByName(hote)) {
                byte[] b = a.getAddress();
                boolean uniqueLocale = b.length == 16 && (b[0] & 0xfe) == 0xfc;
                if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress() || uniqueLocale) {
                    return false;
                }
            }
            return true;
        } catch (UnknownHostException e) {
            return false;
        }
    }

    /** Image de partage d'une page : og:image, sinon twitter:image. Renvoie une adresse http(s) absolue, ou null. */
    static String imageDepuisHtml(String html, String base) {
        Matcher m = Pattern.compile("<meta\\s[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        String og = null, tw = null;
        while (m.find()) {
            String balise = m.group();
            String nom = attribut(balise, "property");
            if (nom == null) {
                nom = attribut(balise, "name");
            }
            String contenu = attribut(balise, "content");
            if (nom == null || contenu == null) {
                continue;
            }
            nom = nom.toLowerCase(Locale.ROOT);
            if (og == null && (nom.equals("og:image") || nom.equals("og:image:secure_url"))) {
                og = contenu;
            } else if (tw == null && nom.equals("twitter:image")) {
                tw = contenu;
            }
        }
        String trouvee = imageValide(og != null ? og : tw, base);
        if (trouvee != null) {
            return trouvee;
        }
        // Pas d'image de partage : <link rel="image_src">, image du balisage JSON-LD, puis la premiere vraie image de la page
        Matcher lien = Pattern.compile("<link\\s[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        while (lien.find()) {
            String rel = attribut(lien.group(), "rel");
            if (rel != null && rel.equalsIgnoreCase("image_src") && (trouvee = imageValide(attribut(lien.group(), "href"), base)) != null) {
                return trouvee;
            }
        }
        Matcher ld = Pattern.compile("\"image\"\\s*:\\s*(?:\\[\\s*)?(?:\\{[^{}]*?\"url\"\\s*:\\s*)?\"([^\"]+)\"", Pattern.CASE_INSENSITIVE).matcher(html);
        while (ld.find()) {
            if ((trouvee = imageValide(ld.group(1).replace("\\/", "/"), base)) != null && !ECARTEE.matcher(trouvee).find()) {
                return trouvee;
            }
        }
        Matcher img = Pattern.compile("<img\\s[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        for (int vues = 0; img.find() && vues < 40; vues++) {
            String balise = img.group();
            String src = attribut(balise, "src");
            if (src == null || src.startsWith("data:")) {
                src = attribut(balise, "data-src");
            }
            String larg = attribut(balise, "width"), haut = attribut(balise, "height");
            try {
                if ((larg != null && Integer.parseInt(larg.replaceAll("\\D", "")) < 200) || (haut != null && Integer.parseInt(haut.replaceAll("\\D", "")) < 120)) {
                    continue;
                }
            } catch (NumberFormatException e) {
                // dimension non numerique (ex. "100%") : on ne s'en sert pas
            }
            String candidate = imageValide(src, base);
            if (candidate != null && !ECARTEE.matcher(candidate).find()) {
                return candidate;
            }
        }
        return null;
    }

    /** Images qui ne montrent pas l'evenement : logos, icones, pixels, sprites, SVG, GIF. */
    private static final Pattern ECARTEE = Pattern.compile("(?i)logo|icon|sprite|avatar|pixel|tracking|spacer|blank|favicon|badge|flag|emoji|\\.svg|\\.gif|/ads?/");

    /** Adresse d'image absolue en http(s), sans espace et de longueur raisonnable ; sinon null. */
    static String imageValide(String brut, String base) {
        if (brut == null || brut.isBlank()) {
            return null;
        }
        try {
            String propre = brut.trim().replace("&amp;", "&").replace(" ", "%20");
            URI u = base == null ? URI.create(propre) : URI.create(base.replace(" ", "%20")).resolve(propre);
            String s = u.toString();
            return s.matches("(?i)^https?://[^\\s]+$") && s.length() <= 1000 ? s : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String attribut(String balise, String nom) {
        Matcher a = Pattern.compile("\\b" + nom + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE).matcher(balise);
        if (!a.find()) {
            return null;
        }
        return a.group(1) != null ? a.group(1) : a.group(2);
    }

    /** Premiere date "12 decembre 2026" lisible dans le texte (deja sans accents, en minuscules). */
    static LocalDate dateDe(String texteSansAccent) {
        Matcher m = DATE_FR.matcher(texteSansAccent);
        while (m.find()) {
            for (int i = 0; i < MOIS.length; i++) {
                if (MOIS[i].equals(m.group(2))) {
                    try {
                        return LocalDate.of(Integer.parseInt(m.group(3)), i + 1, Integer.parseInt(m.group(1)));
                    } catch (RuntimeException e) {
                        break;
                    }
                }
            }
        }
        return null;
    }

    static String sansAccent(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private static String nettoyer(String s) {
        return s == null ? "" : s.replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
    }

    private static String coupe(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
