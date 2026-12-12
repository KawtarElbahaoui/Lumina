-- =====================================================================
-- Lumina - V7 : image de chaque resultat web (image de la page ou il a ete trouve : og:image)
-- A executer APRES V4 et V5. Idempotent. Aucune donnee existante n'est supprimee.
-- =====================================================================
ALTER TABLE evenement_web ADD COLUMN IF NOT EXISTS image_url VARCHAR(1000);
ALTER TABLE evenement_web DROP CONSTRAINT IF EXISTS evenement_web_image_url_check;
ALTER TABLE evenement_web ADD CONSTRAINT evenement_web_image_url_check
    CHECK (image_url IS NULL OR image_url ~* '^https?://');
GRANT SELECT, INSERT, UPDATE, DELETE ON evenement_web TO lumina_app;
