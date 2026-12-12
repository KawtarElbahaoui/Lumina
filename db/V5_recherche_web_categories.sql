-- V5 : les resultats web couvrent maintenant 3 categories (evenement, medecin_specialiste, association).
-- Idempotent : peut etre rejoue sans risque.
ALTER TABLE evenement_web ADD COLUMN IF NOT EXISTS categorie VARCHAR(30) NOT NULL DEFAULT 'evenement';
ALTER TABLE evenement_web DROP CONSTRAINT IF EXISTS evenement_web_categorie_check;
ALTER TABLE evenement_web ADD CONSTRAINT evenement_web_categorie_check
    CHECK (categorie IN ('evenement','medecin_specialiste','association'));
CREATE INDEX IF NOT EXISTS idx_evenement_web_categorie ON evenement_web (categorie);
GRANT SELECT, INSERT, UPDATE, DELETE ON evenement_web TO lumina_app;
