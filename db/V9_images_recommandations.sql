-- =====================================================================
-- Lumina - V9 : copie locale de l'image de chaque recommandation
-- (image de la page source de l'evenement). A executer APRES V4 a V8. Idempotent.
-- origine : 'web' (evenement_web) ou 'verifie' (contenu verifie, via son lien officiel).
-- octets NULL = aucune image trouvee ; la recherche est retentee apres 1 jour.
-- =====================================================================
CREATE TABLE IF NOT EXISTS image_recommandation (
    origine   VARCHAR(10) NOT NULL CHECK (origine IN ('web','verifie')),
    ref_id    BIGINT NOT NULL,
    type_mime VARCHAR(30),
    octets    BYTEA,
    date_maj  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (origine, ref_id)
);
GRANT SELECT, INSERT, UPDATE, DELETE ON image_recommandation TO lumina_app;
