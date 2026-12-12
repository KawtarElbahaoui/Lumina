package com.lumina.backend.service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Genere le resume PDF a partir du "snapshot" JSON (donnees reellement utilisees).
 * Modele graphique unique pour toutes les patientes (version 1.0).
 * Police DejaVu Sans integree : elle contient les lettres arabes ; un texte en arabe ou en darija
 * (ecrit par la patiente) est affiche de droite a gauche avec les lettres reliees.
 * Les textes fixes sont en francais ; les accents sont ecrits en \\uXXXX pour ne pas dependre de l'encodage.
 */
@ApplicationScoped
public class PdfResumeService {
    private static final Logger LOG = Logger.getLogger(PdfResumeService.class.getName());
    public static final String VERSION_MODELE = "1.0";

    private static final Color ROSE = new Color(0xBE, 0x18, 0x5D);
    private static final Color GRIS = new Color(0x64, 0x74, 0x8B);
    private static final Color NOIR = new Color(0x1E, 0x29, 0x3B);
    private static final Color BORD = new Color(0xE2, 0xE8, 0xF0);
    private static final Color FOND = new Color(0xFD, 0xF2, 0xF8);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Map<String, String> TYPES_EVENEMENT = Map.of(
            "examen", "Examen", "consultation", "Consultation", "seance_traitement", "S\u00e9ance de traitement",
            "hospitalisation", "Hospitalisation", "suivi", "Suivi", "autre", "Autre");

    private static BaseFont normale;
    private static BaseFont grasse;

    private static synchronized void chargerPolices() throws IOException, DocumentException {
        if (normale == null) {
            normale = BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true,
                    ressource("/fonts/DejaVuSans.ttf"), null);
            grasse = BaseFont.createFont("DejaVuSans-Bold.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true,
                    ressource("/fonts/DejaVuSans-Bold.ttf"), null);
        }
    }

    private static byte[] ressource(String chemin) throws IOException {
        try (InputStream in = PdfResumeService.class.getResourceAsStream(chemin)) {
            if (in == null) {
                throw new IOException("Police introuvable : " + chemin);
            }
            return in.readAllBytes();
        }
    }

    private static Font police(float taille, boolean gras, Color couleur) {
        return new Font(gras ? grasse : normale, taille, Font.NORMAL, couleur);
    }

    /** apercu = true : filigrane "APERCU" et mention "non valide" sur chaque page. */
    public byte[] generer(JsonObject s, boolean apercu) {
        try {
            chargerPolices();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document doc = new Document(PageSize.A4, 40, 40, 45, 55);
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPageEvent(new Decor(apercu));
            doc.addTitle("R\u00e9sum\u00e9 personnel Lumina");
            doc.addAuthor("Lumina");
            doc.open();

            entete(doc, s);
            JsonArray rubriques = s.getJsonArray("rubriques");
            if (contient(rubriques, "parcours")) {
                parcours(doc, s.getJsonArray("parcours"));
            }
            if (contient(rubriques, "symptomes")) {
                symptomes(doc, s.getJsonObject("symptomes"));
            }
            if (contient(rubriques, "consultation") && s.containsKey("consultation")) {
                consultation(doc, s.getJsonObject("consultation"));
            }
            doc.close();
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.SEVERE, "Generation du PDF impossible", e);
            throw new ApiException(500, "Generation du PDF impossible");
        }
    }

    // ------------------------------------------------------------------ sections

    private void entete(Document doc, JsonObject s) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{1f, 2f});
        t.setWidthPercentage(100);
        t.addCell(sansBord("Lumina", police(24, true, ROSE), Element.ALIGN_LEFT));
        t.addCell(sansBord("R\u00e9sum\u00e9 personnel", police(16, true, NOIR), Element.ALIGN_RIGHT));
        doc.add(t);

        JsonObject periode = s.getJsonObject("periode");
        JsonObject patiente = s.getJsonObject("patiente");
        String nom = (texte(patiente, "prenom") + " " + texte(patiente, "nom")).trim();
        PdfPTable infos = new PdfPTable(new float[]{1f, 3f});
        infos.setWidthPercentage(100);
        infos.setSpacingBefore(8);
        ligneInfo(infos, "P\u00e9riode", "du " + LocalDate.parse(texte(periode, "debut")).format(JOUR)
                + " au " + LocalDate.parse(texte(periode, "fin")).format(JOUR));
        if (!nom.isEmpty()) {
            ligneInfo(infos, "Patiente", nom);
        }
        ligneInfo(infos, "\u00c9tabli le", LocalDateTime.parse(texte(s, "genereLe")).format(HEURE));
        doc.add(infos);

        PdfPTable avert = new PdfPTable(1);
        avert.setWidthPercentage(100);
        avert.setSpacingBefore(10);
        PdfPCell c = new PdfPCell(new Phrase("Ce document reprend uniquement ce que la patiente a not\u00e9 elle-m\u00eame dans Lumina. "
                + "Il ne contient aucun diagnostic, aucun pronostic et aucune recommandation de traitement.",
                police(9, false, NOIR)));
        c.setBackgroundColor(FOND);
        c.setBorderColor(ROSE);
        c.setPadding(8);
        avert.addCell(c);
        doc.add(avert);
    }

    private void parcours(Document doc, JsonArray liste) throws DocumentException {
        titre(doc, "Mon parcours");
        if (liste == null || liste.isEmpty()) {
            vide(doc);
            return;
        }
        PdfPTable t = tableau(new float[]{2.2f, 3f, 7f}, "Date", "Type", "\u00c9v\u00e9nement");
        for (JsonValue v : liste) {
            JsonObject e = v.asJsonObject();
            t.addCell(cellule(LocalDate.parse(texte(e, "date")).format(JOUR), police(9, false, NOIR)));
            t.addCell(cellule(TYPES_EVENEMENT.getOrDefault(texte(e, "type"), texte(e, "type")), police(9, false, NOIR)));
            t.addCell(celluleDouble(texte(e, "titre"), texte(e, "description")));
        }
        doc.add(t);
    }

    private void symptomes(Document doc, JsonObject s) throws DocumentException {
        titre(doc, "Mon suivi des sympt\u00f4mes");
        JsonArray entrees = s == null ? null : s.getJsonArray("entrees");
        if (entrees == null || entrees.isEmpty()) {
            vide(doc);
            return;
        }
        PdfPTable stats = tableau(new float[]{4f, 2f, 3f, 3f}, "Type", "Nombre", "Intensit\u00e9 moyenne", "Intensit\u00e9 max");
        for (JsonValue v : s.getJsonArray("statistiques")) {
            JsonObject st = v.asJsonObject();
            stats.addCell(cellule(texte(st, "type"), police(9, false, NOIR)));
            stats.addCell(cellule(String.valueOf(st.getInt("nombre")), police(9, false, NOIR)));
            stats.addCell(cellule(st.containsKey("intensiteMoyenne") ? st.getJsonNumber("intensiteMoyenne").toString() + " / 10" : "\u2013", police(9, false, NOIR)));
            stats.addCell(cellule(st.containsKey("intensiteMax") ? st.getInt("intensiteMax") + " / 10" : "\u2013", police(9, false, NOIR)));
        }
        doc.add(stats);

        Paragraph detail = new Paragraph("D\u00e9tail des entr\u00e9es", police(10, true, NOIR));
        detail.setSpacingBefore(10);
        detail.setSpacingAfter(4);
        doc.add(detail);
        PdfPTable t = tableau(new float[]{2.6f, 2.2f, 1.6f, 1.6f, 2.4f, 5f}, "Date", "Type", "Intensit\u00e9", "Dur\u00e9e", "Zone", "Commentaire");
        for (JsonValue v : entrees) {
            JsonObject e = v.asJsonObject();
            t.addCell(cellule(LocalDateTime.parse(texte(e, "date")).format(HEURE), police(8, false, NOIR)));
            t.addCell(cellule(texte(e, "type"), police(8, false, NOIR)));
            t.addCell(cellule(e.containsKey("intensite") ? e.getInt("intensite") + "/10" : "\u2013", police(8, false, NOIR)));
            t.addCell(cellule(e.containsKey("dureeMinutes") ? duree(e.getInt("dureeMinutes")) : "\u2013", police(8, false, NOIR)));
            t.addCell(cellule(e.containsKey("zone") ? texte(e, "zone") : "\u2013", police(8, false, NOIR)));
            t.addCell(cellule(texte(e, "commentaire"), police(8, false, NOIR)));
        }
        doc.add(t);
        if (s.getBoolean("tronque", false)) {
            Paragraph p = new Paragraph("Liste limit\u00e9e aux 500 premi\u00e8res entr\u00e9es de la p\u00e9riode.", police(8, false, GRIS));
            p.setSpacingBefore(4);
            doc.add(p);
        }
    }

    private void consultation(Document doc, JsonObject c) throws DocumentException {
        titre(doc, "Pr\u00e9paration de ma consultation");
        JsonObject rdv = c.getJsonObject("rendezVous");
        PdfPTable infos = new PdfPTable(new float[]{1f, 3f});
        infos.setWidthPercentage(100);
        ligneInfo(infos, "Rendez-vous", texte(rdv, "titre"));
        ligneInfo(infos, "Date", LocalDateTime.parse(texte(rdv, "dateHeure")).format(HEURE));
        if (rdv.containsKey("lieu")) {
            ligneInfo(infos, "Lieu", texte(rdv, "lieu"));
        }
        if (rdv.containsKey("professionnel")) {
            String qui = texte(rdv, "professionnel") + (rdv.containsKey("specialite") ? " (" + texte(rdv, "specialite") + ")" : "");
            ligneInfo(infos, "Avec", qui);
        }
        doc.add(infos);

        Paragraph q = new Paragraph("Mes questions", police(10, true, NOIR));
        q.setSpacingBefore(10);
        q.setSpacingAfter(4);
        doc.add(q);
        JsonArray questions = c.getJsonArray("questions");
        if (questions == null || questions.isEmpty()) {
            vide(doc);
        } else {
            int i = 1;
            for (JsonValue v : questions) {
                JsonObject o = v.asJsonObject();
                String marque = o.getBoolean("abordee", false) ? "\u2611 " : "\u2610 ";
                doc.add(bloc(i++ + ". " + marque + texte(o, "texte"), police(10, false, NOIR)));
            }
        }
        if (c.containsKey("notesPersonnelles")) {
            Paragraph n = new Paragraph("Mes notes", police(10, true, NOIR));
            n.setSpacingBefore(10);
            n.setSpacingAfter(4);
            doc.add(n);
            doc.add(bloc(texte(c, "notesPersonnelles"), police(10, false, NOIR)));
        }
    }

    // ------------------------------------------------------------------ outils de mise en page

    private static void titre(Document doc, String texte) throws DocumentException {
        Paragraph p = new Paragraph(texte, police(14, true, ROSE));
        p.setSpacingBefore(18);
        p.setSpacingAfter(6);
        doc.add(p);
    }

    private static void vide(Document doc) throws DocumentException {
        doc.add(new Paragraph("Aucune entr\u00e9e sur cette p\u00e9riode.", police(9, false, GRIS)));
    }

    private static PdfPTable tableau(float[] largeurs, String... entetes) {
        PdfPTable t = new PdfPTable(largeurs);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        for (String e : entetes) {
            PdfPCell c = new PdfPCell(new Phrase(e, police(8, true, Color.WHITE)));
            c.setBackgroundColor(ROSE);
            c.setBorderColor(ROSE);
            c.setPadding(5);
            t.addCell(c);
        }
        return t;
    }

    private static PdfPCell cellule(String t, Font f) {
        String valeur = t == null ? "" : t;
        PdfPCell c = new PdfPCell(new Phrase(valeur, f));
        c.setPadding(4);
        c.setBorderColor(BORD);
        if (arabe(valeur)) {
            c.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
            c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        }
        return c;
    }

    /** Titre en gras puis description, dans la meme cellule. */
    private static PdfPCell celluleDouble(String titre, String description) {
        Phrase p = new Phrase();
        p.add(new Chunk(titre == null ? "" : titre, police(9, true, NOIR)));
        if (description != null && !description.isEmpty()) {
            p.add(new Chunk("\n" + description, police(9, false, NOIR)));
        }
        PdfPCell c = new PdfPCell(p);
        c.setPadding(4);
        c.setBorderColor(BORD);
        if (arabe(titre) || arabe(description)) {
            c.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
            c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        }
        return c;
    }

    private static PdfPCell sansBord(String t, Font f, int alignement) {
        PdfPCell c = new PdfPCell(new Phrase(t, f));
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(alignement);
        return c;
    }

    private static void ligneInfo(PdfPTable t, String nom, String valeur) {
        PdfPCell a = new PdfPCell(new Phrase(nom, police(9, true, GRIS)));
        a.setBorder(Rectangle.NO_BORDER);
        a.setPadding(2);
        t.addCell(a);
        PdfPCell b = new PdfPCell(new Phrase(valeur, police(10, false, NOIR)));
        b.setBorder(Rectangle.NO_BORDER);
        b.setPadding(2);
        if (arabe(valeur)) {
            b.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
            b.setHorizontalAlignment(Element.ALIGN_RIGHT);
        }
        t.addCell(b);
    }

    /** Bloc de texte libre : dans une cellule pour pouvoir passer en lecture de droite a gauche si besoin. */
    private static PdfPTable bloc(String t, Font f) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        PdfPCell c = new PdfPCell(new Phrase(t, f));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3);
        if (arabe(t)) {
            c.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
            c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        }
        table.addCell(c);
        return table;
    }

    static boolean arabe(String t) {
        if (t == null) {
            return false;
        }
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c >= 0x0600 && c <= 0x06FF) || (c >= 0x0750 && c <= 0x077F)
                    || (c >= 0xFB50 && c <= 0xFDFF) || (c >= 0xFE70 && c <= 0xFEFF)) {
                return true;
            }
        }
        return false;
    }

    private static String duree(int minutes) {
        return minutes < 60 ? minutes + " min" : (minutes / 60) + " h " + String.format("%02d", minutes % 60);
    }

    private static boolean contient(JsonArray a, String valeur) {
        if (a == null) {
            return false;
        }
        for (JsonValue v : a) {
            if (v instanceof jakarta.json.JsonString js && js.getString().equals(valeur)) {
                return true;
            }
        }
        return false;
    }

    private static String texte(JsonObject o, String cle) {
        return o == null ? "" : o.getString(cle, "");
    }

    /** Pied de page sur chaque page ; filigrane en mode apercu. */
    private static class Decor extends PdfPageEventHelper {
        private final boolean apercu;

        Decor(boolean apercu) {
            this.apercu = apercu;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            float milieu = (document.left() + document.right()) / 2;
            String pied = "Document personnel \u00e9tabli avec Lumina \u2013 outil d\u2019organisation, sans valeur m\u00e9dicale \u2013 page "
                    + document.getPageNumber();
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER,
                    new Phrase(pied, police(7, false, GRIS)), milieu, 28, 0);
            if (apercu) {
                ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER,
                        new Phrase("APER\u00c7U \u2013 non valid\u00e9", police(8, true, ROSE)), milieu, 40, 0);
                PdfContentByte fond = writer.getDirectContentUnder();
                fond.saveState();
                PdfGState g = new PdfGState();
                g.setFillOpacity(0.10f);
                fond.setGState(g);
                ColumnText.showTextAligned(fond, Element.ALIGN_CENTER,
                        new Phrase("APER\u00c7U", police(110, true, ROSE)), 297, 400, 45);
                fond.restoreState();
            }
        }
    }
}
