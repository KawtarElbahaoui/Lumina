-- =====================================================================
-- Lumina - V3 : "Mon suivi" evolue + rappels des notifications non lues
-- A executer APRES V1 (et V2 si vous voulez les donnees de test).
-- Idempotent : peut etre rejoue sans erreur. Aucune donnee existante n'est supprimee.
-- =====================================================================

-- 1. Une declaration peut etre "en cours" ou "terminee"
ALTER TABLE symptome ADD COLUMN IF NOT EXISTS en_cours BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Notifications : nouvelles categories, lien interne, suivi des rappels
ALTER TABLE notification DROP CONSTRAINT IF EXISTS notification_categorie_check;
ALTER TABLE notification ADD CONSTRAINT notification_categorie_check
    CHECK (categorie IN ('motivation','rappel_rdv','rappel_medicament','evenement_association','offre',
                         'document','parcours','suivi'));

ALTER TABLE notification ADD COLUMN IF NOT EXISTS lien                VARCHAR(200);
ALTER TABLE notification ADD COLUMN IF NOT EXISTS date_dernier_rappel TIMESTAMPTZ;
ALTER TABLE notification ADD COLUMN IF NOT EXISTS nombre_rappels      SMALLINT NOT NULL DEFAULT 0;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_notif_lien') THEN
        ALTER TABLE notification ADD CONSTRAINT ck_notif_lien
            CHECK (lien IS NULL OR lien LIKE '/%');           -- uniquement un chemin interne de l'application
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_notification_non_lues
    ON notification (patiente_id, date_planifiee DESC) WHERE NOT lue;

-- 3. Reglage (par patiente) du rappel pour notification non lue
CREATE TABLE IF NOT EXISTS reglage_rappel_non_lu (
    patiente_id  BIGINT PRIMARY KEY REFERENCES patiente(id) ON DELETE CASCADE,
    delai_jours  SMALLINT NOT NULL DEFAULT 3 CHECK (delai_jours BETWEEN 1 AND 30),
    max_rappels  SMALLINT NOT NULL DEFAULT 2 CHECK (max_rappels BETWEEN 0 AND 5),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 4. Droits du compte applicatif sur la nouvelle table (les droits de V1 ne couvrent que les tables deja existantes)
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'lumina_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON reglage_rappel_non_lu TO lumina_app;
    END IF;
END $$;
