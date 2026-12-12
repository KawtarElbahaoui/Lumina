-- =====================================================================
-- Lumina - V4 : evenements trouves sur le web (partie "Mes recommandations")
-- A executer APRES V1 (et V3). Idempotent. Aucune donnee existante n'est supprimee.
-- Les evenements du web ne sont PAS verifies : ils vivent dans leur propre table,
-- separee de contenu_externe (dont la vue v_recommandations ne garde que le contenu verifie).
-- =====================================================================

CREATE TABLE IF NOT EXISTS evenement_web (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titre           VARCHAR(300) NOT NULL,
    extrait         TEXT NOT NULL,
    lien            VARCHAR(1000) NOT NULL CHECK (lien ~* '^https?://'),
    domaine         VARCHAR(200) NOT NULL,
    ville           VARCHAR(100),                 -- renseignee seulement si le texte de la page nomme cette ville
    region          VARCHAR(100),
    date_evenement  DATE,                         -- seulement si une date est lisible dans le titre ou l'extrait
    date_trouve     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_evenement_web_lien ON evenement_web (lien);
CREATE INDEX IF NOT EXISTS ix_evenement_web_zone ON evenement_web (ville, region);

-- Une recherche web par requete et par jour au maximum : economise le quota de la cle
CREATE TABLE IF NOT EXISTS recherche_web (
    requete     VARCHAR(300) PRIMARY KEY,
    derniere    TIMESTAMPTZ NOT NULL DEFAULT now()
);

DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'lumina_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON evenement_web, recherche_web TO lumina_app;
    END IF;
END $$;
