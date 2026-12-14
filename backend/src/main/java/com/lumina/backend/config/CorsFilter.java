package com.lumina.backend.config;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

/**
 * Autorise le frontend React (Vite, http://localhost:5173) a appeler l'API.
 * Equivalent du CORS de Spring Security. En production, ajouter l'adresse du site dans CORS_ORIGINS.
 */
@Provider
@PreMatching
public class CorsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    /** Origines autorisees : variable d'environnement CORS_ORIGINS (separees par des virgules), sinon le Vite local. */
    private static final java.util.Set<String> ALLOWED_ORIGINS = origines();

    private static java.util.Set<String> origines() {
        String v = System.getenv("CORS_ORIGINS");
        java.util.Set<String> r = new java.util.HashSet<>();
        r.add("http://localhost:5173");
        if (v != null) {
            for (String o : v.split(",")) {
                String t = o.trim();
                if (t.endsWith("/")) t = t.substring(0, t.length() - 1);
                if (!t.isEmpty()) r.add(t);
            }
        }
        return r;
    }

    /** Repond directement aux requetes "preflight" (OPTIONS) envoyees par le navigateur. */
    @Override
    public void filter(ContainerRequestContext request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())
                && request.getHeaderString("Origin") != null) {
            request.abortWith(Response.ok().build());
        }
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        String origin = request.getHeaderString("Origin");
        if (origin != null && ALLOWED_ORIGINS.contains(origin)) {
            MultivaluedMap<String, Object> headers = response.getHeaders();
            headers.putSingle("Access-Control-Allow-Origin", origin);
            headers.putSingle("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            headers.putSingle("Access-Control-Allow-Headers", "Authorization, Content-Type");
            headers.putSingle("Vary", "Origin");
        }
    }
}
