package com.lumina.backend.config;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * Point d'entree de l'API REST (JAX-RS).
 * Toutes les ressources sont servies sous /api (equivalent du "/api/..." de Spring).
 */
@ApplicationPath("/api")
public class RestApplication extends Application {
}
