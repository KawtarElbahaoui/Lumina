package com.lumina.backend.service;

import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Stockage prive des fichiers (audio, PDF), HORS du dossier public de l'application.
 * Dossier : variable d'environnement LUMINA_STORAGE_DIR, sinon C:\Users\<vous>\lumina-storage.
 * Le nom du fichier est genere (UUID) : on n'utilise jamais le nom envoye par le client.
 */
@ApplicationScoped
public class StockageService {

    private Path racine() {
        String dossier = System.getenv("LUMINA_STORAGE_DIR");
        Path p = (dossier == null || dossier.isBlank())
                ? Path.of(System.getProperty("user.home"), "lumina-storage")
                : Path.of(dossier.trim());
        return p.toAbsolutePath().normalize();
    }

    /** Enregistre et renvoie le chemin RELATIF (c'est lui qui va en base). */
    public String enregistrer(String categorie, Long patienteId, String extension, byte[] contenu) {
        String relatif = categorie + "/" + patienteId + "/" + UUID.randomUUID() + "." + extension;
        try {
            Path cible = resoudre(relatif);
            Files.createDirectories(cible.getParent());
            Files.write(cible, contenu);
            return relatif;
        } catch (IOException e) {
            throw new ApiException(500, "Stockage du fichier impossible");
        }
    }

    public byte[] lire(String relatif) {
        try {
            return Files.readAllBytes(resoudre(relatif));
        } catch (IOException e) {
            throw new ApiException(404, "Fichier introuvable");
        }
    }

    /** Suppression silencieuse : un fichier deja absent n'est pas une erreur. */
    public void supprimer(String relatif) {
        if (relatif == null) {
            return;
        }
        try {
            Files.deleteIfExists(resoudre(relatif));
        } catch (IOException | ApiException e) {
            // rien a faire : le fichier sera ignore
        }
    }

    /** Refuse tout chemin qui sortirait du dossier de stockage (ex. ../../). */
    private Path resoudre(String relatif) {
        Path base = racine();
        Path p = base.resolve(relatif).normalize();
        if (!p.startsWith(base)) {
            throw new ApiException(400, "Chemin de fichier invalide");
        }
        return p;
    }
}
