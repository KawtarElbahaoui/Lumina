package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Envoi de courriels par SMTP (client minimal, sans dependance externe).
 * Configuration par variables d'environnement, jamais dans le code :
 *   SMTP_HOST, SMTP_PORT (587 par defaut), SMTP_SECURITY (starttls par defaut, ou ssl, ou none),
 *   SMTP_USER, SMTP_PASSWORD, SMTP_FROM (adresse d'expedition), APP_URL (adresse du site, pour les liens).
 * Le contenu des messages et les mots de passe ne sont jamais journalises.
 */
@ApplicationScoped
public class CourrielService {
    private static final Logger LOG = Logger.getLogger(CourrielService.class.getName());
    private static final int DELAI_MS = 15_000;

    public boolean disponible() {
        return !vide(System.getenv("SMTP_HOST")) && !vide(System.getenv("SMTP_FROM"));
    }

    /** Adresse publique du site (sans "/" final), utilisee pour construire les liens des courriels. */
    public String adresseSite() {
        String a = System.getenv("APP_URL");
        a = vide(a) ? "http://localhost:5173" : a.trim();
        return a.endsWith("/") ? a.substring(0, a.length() - 1) : a;
    }

    /** Courriel de verification d'adresse (francais et arabe), avec le lien a ouvrir. */
    public boolean envoyerVerification(String destinataire, String prenom, String jeton) {
        String lien = adresseSite() + "/verifier-email?token=" + jeton;
        String nom = prenom == null || prenom.isBlank() ? "" : " " + prenom.trim();
        String texte = "Bonjour" + nom + ",\r\n\r\n"
                + "Merci de vous etre inscrite sur Lumina. Pour confirmer votre adresse e-mail, ouvrez ce lien (valable 24 heures) :\r\n\r\n"
                + lien + "\r\n\r\n"
                + "Si vous n'etes pas a l'origine de cette inscription, ignorez simplement ce message : aucun compte ne sera active.\r\n\r\n"
                + "مرحبا" + nom + "،\r\n"
                + "لتأكيد بريدك الإلكتروني على Lumina افتحي الرابط أعلاه (صالح لمدة 24 ساعة). إذا لم تقومي بالتسجيل فتجاهلي هذه الرسالة.\r\n\r\n"
                + "L'equipe Lumina";
        return envoyer(destinataire, "Confirmez votre adresse e-mail - Lumina", texte);
    }

    /** Envoie un courriel texte. Renvoie false (sans lever d'exception) si l'envoi echoue. */
    public boolean envoyer(String destinataire, String sujet, String texte) {
        if (!disponible()) {
            return false;
        }
        try {
            envoyerVers(System.getenv("SMTP_HOST").trim(), port(), securite(), System.getenv("SMTP_USER"),
                    System.getenv("SMTP_PASSWORD"), System.getenv("SMTP_FROM").trim(), destinataire, sujet, texte);
            return true;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Envoi du courriel impossible : " + e.getClass().getSimpleName() + " " + messageCourt(e));
            return false;
        }
    }

    private static int port() {
        try {
            return Integer.parseInt(System.getenv("SMTP_PORT").trim());
        } catch (RuntimeException e) {
            return 587;
        }
    }

    private static String securite() {
        String s = System.getenv("SMTP_SECURITY");
        return vide(s) ? "starttls" : s.trim().toLowerCase();
    }

    /** Dialogue SMTP complet. Visible dans le paquet pour les tests. */
    static void envoyerVers(String hote, int port, String securite, String utilisateur, String motDePasse,
                            String expediteur, String destinataire, String sujet, String texte) throws IOException {
        String de = adresse(expediteur), a = adresse(destinataire);
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(hote, port), DELAI_MS);
        socket.setSoTimeout(DELAI_MS);
        try {
            if ("ssl".equals(securite)) {
                socket = enTls(socket, hote, port);
            }
            Dialogue d = new Dialogue(socket);
            d.attendre(220);
            String ehlo = d.commande("EHLO lumina", 250);
            if ("starttls".equals(securite)) {
                if (!ehlo.toUpperCase().contains("STARTTLS")) {
                    throw new IOException("Le serveur n'offre pas STARTTLS");
                }
                d.commande("STARTTLS", 220);
                d = new Dialogue(enTls(socket, hote, port));
                ehlo = d.commande("EHLO lumina", 250);
            }
            if (!vide(utilisateur)) {
                String jeton = Base64.getEncoder().encodeToString(("\0" + utilisateur + "\0" + (motDePasse == null ? "" : motDePasse)).getBytes(StandardCharsets.UTF_8));
                d.commandeSecrete("AUTH PLAIN " + jeton, 235);
            }
            d.commande("MAIL FROM:<" + de + ">", 250);
            d.commande("RCPT TO:<" + a + ">", 250);
            d.commande("DATA", 354);
            String corps = "From: Lumina <" + de + ">\r\nTo: <" + a + ">\r\n"
                    + "Subject: =?UTF-8?B?" + Base64.getEncoder().encodeToString(propre(sujet).getBytes(StandardCharsets.UTF_8)) + "?=\r\n"
                    + "MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n"
                    + Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(texte.getBytes(StandardCharsets.UTF_8))
                    + "\r\n.\r\n";
            d.brut(corps);
            d.attendre(250);
            d.commande("QUIT", 221);
        } finally {
            socket.close();
        }
    }

    private static Socket enTls(Socket socket, String hote, int port) throws IOException {
        SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(socket, hote, port, true);
        javax.net.ssl.SSLParameters p = ssl.getSSLParameters();
        p.setEndpointIdentificationAlgorithm("HTTPS"); // verifie que le certificat est bien celui du serveur
        ssl.setSSLParameters(p);
        ssl.startHandshake();
        return ssl;
    }

    /** Une adresse sans retour a la ligne ni chevron : empeche l'injection d'en-tetes. */
    private static String adresse(String s) {
        String a = s == null ? "" : s.trim();
        if (!a.matches("[^\\s<>\"\\r\\n]+@[^\\s<>\"\\r\\n]+")) {
            throw new IllegalArgumentException("Adresse invalide");
        }
        return a;
    }

    private static String propre(String s) {
        return s.replaceAll("[\\r\\n]+", " ");
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }

    private static String messageCourt(Exception e) {
        String m = e.getMessage();
        return m == null ? "" : m.substring(0, Math.min(m.length(), 120)).replaceAll("[\\r\\n]+", " ");
    }

    /** Lecture des reponses SMTP (y compris multi-lignes) et ecriture des commandes. */
    private static final class Dialogue {
        private final BufferedReader in;
        private final OutputStream out;

        Dialogue(Socket s) throws IOException {
            in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out = s.getOutputStream();
        }

        String commande(String c, int attendu) throws IOException {
            brut(c + "\r\n");
            return attendre(attendu);
        }

        /** Commande dont le contenu (mot de passe) ne doit apparaitre dans aucun message d'erreur. */
        void commandeSecrete(String c, int attendu) throws IOException {
            brut(c + "\r\n");
            attendre(attendu);
        }

        void brut(String s) throws IOException {
            out.write(s.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }

        String attendre(int attendu) throws IOException {
            StringBuilder tout = new StringBuilder();
            String ligne;
            while ((ligne = in.readLine()) != null) {
                tout.append(ligne).append('\n');
                if (ligne.length() >= 4 && ligne.charAt(3) == ' ' || ligne.length() == 3) {
                    int code = Integer.parseInt(ligne.substring(0, 3));
                    if (code != attendu) {
                        throw new IOException("SMTP " + code);
                    }
                    return tout.toString();
                }
            }
            throw new IOException("Connexion SMTP fermee");
        }
    }
}
