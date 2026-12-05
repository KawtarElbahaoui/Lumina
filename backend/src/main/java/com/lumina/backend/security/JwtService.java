package com.lumina.backend.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;

/** Jeton d'acces de 15 minutes, signe avec la variable d'environnement JWT_SECRET. */
@ApplicationScoped
public class JwtService {
    public static final int DUREE_SECONDES = 15 * 60;

    private SecretKey key() {
        String secret = System.getenv("JWT_SECRET");
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET absent ou trop court (32 caracteres minimum)");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String creer(Long patienteId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(patienteId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(DUREE_SECONDES)))
                .signWith(key())
                .compact();
    }

    /** Leve une JwtException si le jeton est faux ou expire. */
    public Long lire(String token) {
        return Long.valueOf(Jwts.parser().verifyWith(key()).build()
                .parseSignedClaims(token).getPayload().getSubject());
    }
}
