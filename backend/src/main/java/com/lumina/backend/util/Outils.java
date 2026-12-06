package com.lumina.backend.util;

import com.lumina.backend.exception.ApiException;
import jakarta.ws.rs.core.SecurityContext;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/** Petites fonctions partagees par les services et les ressources de la phase 3. */
public final class Outils {
    public static final String ZONE_PAR_DEFAUT = "Africa/Casablanca";

    private Outils() {
    }

    /** L'identifiant de la patiente vient TOUJOURS du jeton, jamais de la requete. */
    public static Long patienteId(SecurityContext security) {
        return Long.valueOf(security.getUserPrincipal().getName());
    }

    /** Texte vide ou blanc -> null, sinon texte sans espaces autour. */
    public static String nettoyer(String texte) {
        if (texte == null) {
            return null;
        }
        String t = texte.trim();
        return t.isEmpty() ? null : t;
    }

    /** Lit une date AAAA-MM-JJ passee en parametre d'URL (null si absente). */
    public static LocalDate date(String valeur, String nomParametre) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valeur.trim());
        } catch (DateTimeParseException e) {
            throw new ApiException(400, "Parametre " + nomParametre + " invalide (format AAAA-MM-JJ attendu)");
        }
    }

    public static ZoneId zone(String id) {
        try {
            return ZoneId.of(id == null ? ZONE_PAR_DEFAUT : id);
        } catch (DateTimeException e) {
            return ZoneId.of(ZONE_PAR_DEFAUT);
        }
    }

    public static void verifierPagination(int limit, int offset) {
        if (limit < 1 || limit > 200) {
            throw new ApiException(400, "limit doit etre entre 1 et 200");
        }
        if (offset < 0) {
            throw new ApiException(400, "offset doit etre positif ou nul");
        }
    }
}
