package com.lumina.backend.util;

/** Petits morceaux de SQL communs : les dates sont rendues par la base en texte ISO-8601 (UTC), sans ambiguite de type. */
public final class Sql {
    private Sql() {
    }

    /** Ex. iso("n.date_envoi") -> to_char(n.date_envoi AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'). NULL reste NULL. */
    public static String iso(String colonne) {
        return "to_char(" + colonne + " AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"')";
    }
}
