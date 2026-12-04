-- =====================================================================
-- LUMINA - Base de données PostgreSQL 15+  (V1 complète, prête pour le backend)
-- Fichier compatible Flyway : src/main/resources/db/migration/V1__schema_complet.sql
-- Alignée sur le cahier des charges V3.1 :
--   * acteur unique : la patiente (pas de compte médecin/asso/admin)
--   * Mes recommandations (6.3) : médecins, associations, tables rondes, événements
--   * Rappels de médicaments et de rendez-vous (7.7)
--   * Résumé PDF intégré à Mes documents (6.2.2)
--   * Isolation des données renforcée par clés étrangères composites
-- À exécuter sur une base VIDE.   createdb lumina && psql -d lumina -f ce_fichier.sql
-- (PostgreSQL 15 requis pour ON DELETE SET NULL (colonne))
-- =====================================================================

BEGIN;

CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

-- =====================================================================
-- 1. COMPTE, PROFIL, CONSENTEMENTS
-- =====================================================================
CREATE TABLE patiente (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email               VARCHAR(255) NOT NULL,
    mot_de_passe_hash   VARCHAR(255) NOT NULL,           -- Argon2id / bcrypt, jamais en clair
    statut              VARCHAR(20)  NOT NULL DEFAULT 'actif'
                        CHECK (statut IN ('actif','suspendu','supprime')),
    email_verifie       BOOLEAN      NOT NULL DEFAULT FALSE,
    tentatives_echec    SMALLINT     NOT NULL DEFAULT 0 CHECK (tentatives_echec >= 0),
    derniere_connexion  TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_patiente_email ON patiente (lower(email));

CREATE TABLE profil_patiente (
    patiente_id     BIGINT PRIMARY KEY REFERENCES patiente(id) ON DELETE CASCADE,
    prenom          VARCHAR(100),
    nom             VARCHAR(100),
    date_naissance  DATE,
    telephone       VARCHAR(30),
    ville           VARCHAR(100),                        -- référence pour Mes recommandations
    region          VARCHAR(100),
    latitude        NUMERIC(9,6),                        -- optionnel, tri par proximité
    longitude       NUMERIC(9,6),
    langue          VARCHAR(5) NOT NULL DEFAULT 'fr' CHECK (langue IN ('fr','ar','ary')),
    fuseau_horaire  VARCHAR(50) NOT NULL DEFAULT 'Africa/Casablanca',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE consentement (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id     BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    type            VARCHAR(40) NOT NULL
                    CHECK (type IN ('cgu','donnees_sante','notifications_push',
                                    'transcription_vocale','ocr','assistant_ia','geolocalisation')),
    accorde         BOOLEAN NOT NULL,
    version_texte   VARCHAR(30),
    date_decision   TIMESTAMPTZ NOT NULL DEFAULT now(),
    date_revocation TIMESTAMPTZ,
    CONSTRAINT ck_consentement_dates
        CHECK (date_revocation IS NULL OR date_revocation >= date_decision)
);
CREATE INDEX ix_consentement_patiente ON consentement (patiente_id, type, date_decision DESC);

-- =====================================================================
-- 2. CARTE CORPORELLE (référence)
-- =====================================================================
CREATE TABLE zone_corporelle (
    id          SMALLINT PRIMARY KEY,
    code        VARCHAR(30) NOT NULL UNIQUE,
    libelle_fr  VARCHAR(80) NOT NULL,
    libelle_ar  VARCHAR(80)
);

INSERT INTO zone_corporelle (id, code, libelle_fr, libelle_ar) VALUES
 (1,  'SEIN_GAUCHE',       'Sein gauche',      'الثدي الأيسر'),
 (2,  'SEIN_DROIT',        'Sein droit',       'الثدي الأيمن'),
 (3,  'THORAX',            'Thorax',           'الصدر'),
 (4,  'AISSELLE_GAUCHE',   'Aisselle gauche',  'الإبط الأيسر'),
 (5,  'AISSELLE_DROITE',   'Aisselle droite',  'الإبط الأيمن'),
 (6,  'BRAS_GAUCHE',       'Bras gauche',      'الذراع الأيسر'),
 (7,  'BRAS_DROIT',        'Bras droit',       'الذراع الأيمن'),
 (8,  'EPAULE_GAUCHE',     'Épaule gauche',    'الكتف الأيسر'),
 (9,  'EPAULE_DROITE',     'Épaule droite',    'الكتف الأيمن'),
 (10, 'COU',               'Cou',              'العنق'),
 (11, 'CLAVICULE_GAUCHE',  'Clavicule gauche', 'الترقوة اليسرى'),
 (12, 'CLAVICULE_DROITE',  'Clavicule droite', 'الترقوة اليمنى');

-- =====================================================================
-- 3. PARCOURS ET RENDEZ-VOUS (créés avant les tables qui les référencent)
-- =====================================================================
CREATE TABLE evenement_parcours (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id     BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    type            VARCHAR(30) NOT NULL
                    CHECK (type IN ('examen','consultation','seance_traitement',
                                    'hospitalisation','suivi','autre')),
    date_evenement  DATE NOT NULL,
    titre           VARCHAR(200) NOT NULL,
    description     TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_evenement_id_patiente UNIQUE (id, patiente_id)
);
CREATE INDEX ix_evenement_patiente_date ON evenement_parcours (patiente_id, date_evenement);

-- statut passé / à venir calculé (jamais périmé)
CREATE VIEW v_evenement_parcours AS
SELECT e.*,
       CASE WHEN e.date_evenement < CURRENT_DATE THEN 'passe' ELSE 'a_venir' END AS statut
FROM evenement_parcours e;

CREATE TABLE rendez_vous (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id     BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    evenement_id    BIGINT,
    titre           VARCHAR(200) NOT NULL,
    date_heure      TIMESTAMPTZ NOT NULL,
    lieu            VARCHAR(255),
    professionnel   VARCHAR(150),                          -- texte libre : pas de compte médecin
    specialite      VARCHAR(100),
    notes           TEXT,
    statut          VARCHAR(20) NOT NULL DEFAULT 'prevu'
                    CHECK (statut IN ('prevu','effectue','annule')),
    rappel_actif    BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_rdv_id_patiente UNIQUE (id, patiente_id),
    CONSTRAINT fk_rdv_evenement FOREIGN KEY (evenement_id, patiente_id)
        REFERENCES evenement_parcours(id, patiente_id) ON DELETE SET NULL (evenement_id)
);
CREATE INDEX ix_rdv_patiente_date ON rendez_vous (patiente_id, date_heure);

-- =====================================================================
-- 4. JOURNAL VOCAL ET SYMPTÔMES
-- =====================================================================
CREATE TABLE note_vocale (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id             BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    chemin_audio            VARCHAR(500),
    duree_secondes          INTEGER CHECK (duree_secondes IS NULL OR duree_secondes >= 0),
    langue_detectee         VARCHAR(5) CHECK (langue_detectee IS NULL OR langue_detectee IN ('fr','ar','ary')),
    transcription_brute     TEXT,
    transcription_corrigee  TEXT,
    statut                  VARCHAR(20) NOT NULL DEFAULT 'en_attente'
                            CHECK (statut IN ('en_attente','validee','annulee')),
    date_validation         TIMESTAMPTZ,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_note_id_patiente UNIQUE (id, patiente_id),
    -- aucune transcription définitive sans validation explicite
    CONSTRAINT ck_note_validation CHECK (
        statut <> 'validee'
        OR (date_validation IS NOT NULL
            AND transcription_corrigee IS NOT NULL
            AND length(trim(transcription_corrigee)) > 0)
    )
);
CREATE INDEX ix_note_vocale_patiente ON note_vocale (patiente_id, created_at DESC);

CREATE TABLE symptome (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id         BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    date_observation    TIMESTAMPTZ NOT NULL,
    type_symptome       VARCHAR(20) NOT NULL
                        CHECK (type_symptome IN ('fatigue','douleur','nausee','sommeil','autre')),
    type_autre          VARCHAR(100),
    intensite           SMALLINT CHECK (intensite IS NULL OR intensite BETWEEN 0 AND 10),
    duree_minutes       INTEGER  CHECK (duree_minutes IS NULL OR duree_minutes >= 0),
    commentaire         TEXT,
    zone_corporelle_id  SMALLINT REFERENCES zone_corporelle(id),
    note_vocale_id      BIGINT,
    source_saisie       VARCHAR(20) NOT NULL DEFAULT 'manuel'
                        CHECK (source_saisie IN ('manuel','vocal','carte_corporelle')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_symptome_id_patiente UNIQUE (id, patiente_id),
    CONSTRAINT fk_symptome_note FOREIGN KEY (note_vocale_id, patiente_id)
        REFERENCES note_vocale(id, patiente_id) ON DELETE SET NULL (note_vocale_id),
    CONSTRAINT ck_symptome_autre CHECK (
        type_symptome <> 'autre'
        OR (type_autre IS NOT NULL AND length(trim(type_autre)) > 0)
    )
);
CREATE INDEX ix_symptome_patiente_date ON symptome (patiente_id, date_observation DESC);
CREATE INDEX ix_symptome_zone          ON symptome (patiente_id, zone_corporelle_id);

-- =====================================================================
-- 5. PRÉPARATION DES CONSULTATIONS
-- =====================================================================
CREATE TABLE preparation_consultation (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id         BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    rendez_vous_id      BIGINT NOT NULL,
    notes_personnelles  TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_preparation_rdv UNIQUE (rendez_vous_id),
    CONSTRAINT uq_preparation_id_patiente UNIQUE (id, patiente_id),
    CONSTRAINT fk_preparation_rdv FOREIGN KEY (rendez_vous_id, patiente_id)
        REFERENCES rendez_vous(id, patiente_id) ON DELETE CASCADE
);

CREATE TABLE question_consultation (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id     BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    preparation_id  BIGINT NOT NULL,
    texte           TEXT NOT NULL CHECK (length(trim(texte)) > 0),
    ordre           SMALLINT NOT NULL DEFAULT 0,
    origine         VARCHAR(20) NOT NULL DEFAULT 'patiente' CHECK (origine IN ('patiente','assistant')),
    abordee         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_question_preparation FOREIGN KEY (preparation_id, patiente_id)
        REFERENCES preparation_consultation(id, patiente_id) ON DELETE CASCADE
);
CREATE INDEX ix_question_preparation ON question_consultation (preparation_id, ordre);

-- =====================================================================
-- 6. COFFRE-FORT, OCR, RÉSUMÉ PDF (Mes documents)
-- =====================================================================
CREATE TABLE document (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id         BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    nom                 VARCHAR(255) NOT NULL,
    type_document       VARCHAR(30) NOT NULL
                        CHECK (type_document IN ('ordonnance','compte_rendu','resultat_examen',
                                                 'convocation','resume_personnel','autre')),
    categorie           VARCHAR(100),
    description         TEXT,
    date_document       DATE,
    nom_fichier         VARCHAR(255) NOT NULL,
    type_mime           VARCHAR(100) NOT NULL,
    taille_octets       BIGINT NOT NULL CHECK (taille_octets >= 0),
    chemin_stockage     VARCHAR(500) NOT NULL,             -- stockage privé hors web root
    empreinte_sha256    CHAR(64) CHECK (empreinte_sha256 IS NULL OR empreinte_sha256 ~ '^[0-9a-fA-F]{64}$'),
    origine             VARCHAR(20) NOT NULL DEFAULT 'import'
                        CHECK (origine IN ('import','photo','genere')),
    evenement_id        BIGINT,
    recherche           TSVECTOR GENERATED ALWAYS AS (
                            to_tsvector('french',
                                coalesce(nom,'') || ' ' || coalesce(categorie,'') || ' ' || coalesce(description,''))
                        ) STORED,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_document_id_patiente UNIQUE (id, patiente_id),
    CONSTRAINT fk_document_evenement FOREIGN KEY (evenement_id, patiente_id)
        REFERENCES evenement_parcours(id, patiente_id) ON DELETE SET NULL (evenement_id)
);
CREATE INDEX ix_document_patiente  ON document (patiente_id, type_document, created_at DESC);
CREATE INDEX ix_document_recherche ON document USING GIN (recherche);

CREATE TABLE extraction_ocr (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id         BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    document_id         BIGINT NOT NULL,
    texte_brut          TEXT,
    donnees_extraites   JSONB NOT NULL DEFAULT '{}'::jsonb,
    champs_incertains   JSONB NOT NULL DEFAULT '[]'::jsonb,
    donnees_corrigees   JSONB,
    score_confiance     NUMERIC(4,3) CHECK (score_confiance IS NULL OR score_confiance BETWEEN 0 AND 1),
    statut              VARCHAR(30) NOT NULL DEFAULT 'a_verifier'
                        CHECK (statut IN ('a_verifier','confirmee','rejetee')),
    date_confirmation   TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_ocr_document FOREIGN KEY (document_id, patiente_id)
        REFERENCES document(id, patiente_id) ON DELETE CASCADE,
    CONSTRAINT ck_ocr_confirmation CHECK (
        statut <> 'confirmee'
        OR (date_confirmation IS NOT NULL AND donnees_corrigees IS NOT NULL)
    )
);
CREATE INDEX ix_ocr_document ON extraction_ocr (patiente_id, document_id);

CREATE TABLE resume_personnel (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id       BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    document_id       BIGINT,                              -- PDF conservé dans le coffre-fort
    periode_debut     DATE NOT NULL,
    periode_fin       DATE NOT NULL,
    rubriques         JSONB NOT NULL DEFAULT '["parcours","symptomes","consultation"]'::jsonb,
    version_modele    VARCHAR(30) NOT NULL DEFAULT '1.0',  -- modèle graphique commun
    statut            VARCHAR(20) NOT NULL DEFAULT 'apercu' CHECK (statut IN ('apercu','valide')),
    donnees_snapshot  JSONB NOT NULL DEFAULT '{}'::jsonb,  -- données réellement utilisées
    generated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    date_validation   TIMESTAMPTZ,
    CONSTRAINT fk_resume_document FOREIGN KEY (document_id, patiente_id)
        REFERENCES document(id, patiente_id) ON DELETE SET NULL (document_id),
    CONSTRAINT ck_resume_periode CHECK (periode_fin >= periode_debut),
    CONSTRAINT ck_resume_validation CHECK (statut = 'apercu' OR date_validation IS NOT NULL)
);
CREATE INDEX ix_resume_patiente ON resume_personnel (patiente_id, generated_at DESC);

-- =====================================================================
-- 7. RAPPELS DE MÉDICAMENTS (section 7.7)
-- =====================================================================
CREATE TABLE rappel_medicament (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id     BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    document_id     BIGINT,                                -- ordonnance d'origine (optionnel)
    nom_medicament  VARCHAR(200) NOT NULL,                 -- saisi/confirmé par la patiente
    jours_semaine   SMALLINT[] NOT NULL DEFAULT '{1,2,3,4,5,6,7}'
                    CHECK (jours_semaine <@ ARRAY[1,2,3,4,5,6,7]::smallint[]
                           AND cardinality(jours_semaine) > 0),
    horaires        TIME[] NOT NULL CHECK (cardinality(horaires) > 0),
    date_debut      DATE,
    date_fin        DATE,
    statut          VARCHAR(20) NOT NULL DEFAULT 'actif' CHECK (statut IN ('actif','suspendu')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- volontairement AUCUNE colonne de dose : l'application ne déduit ni ne fixe de traitement
    CONSTRAINT uq_rappel_id_patiente UNIQUE (id, patiente_id),
    CONSTRAINT fk_rappel_document FOREIGN KEY (document_id, patiente_id)
        REFERENCES document(id, patiente_id) ON DELETE SET NULL (document_id),
    CONSTRAINT ck_rappel_dates CHECK (date_fin IS NULL OR date_debut IS NULL OR date_fin >= date_debut)
);
CREATE INDEX ix_rappel_patiente ON rappel_medicament (patiente_id, statut);

-- =====================================================================
-- 8. SOURCES ET CONTENUS EXTERNES (notifications + Mes recommandations)
-- =====================================================================
CREATE TABLE source_externe (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nom             VARCHAR(200) NOT NULL,
    type            VARCHAR(30) NOT NULL
                    CHECK (type IN ('association','partenaire_commercial','etablissement_sante',
                                    'professionnel_sante','organisateur')),
    site_web        VARCHAR(500),
    contact_public  VARCHAR(255),
    fiable          BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE contenu_externe (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id           BIGINT NOT NULL REFERENCES source_externe(id) ON DELETE RESTRICT,
    categorie           VARCHAR(30) NOT NULL
                        CHECK (categorie IN ('medecin_specialiste','association','table_ronde',
                                             'evenement','conference','atelier',
                                             'journee_sensibilisation','offre_partenaire')),
    titre               VARCHAR(255) NOT NULL,
    contenu             TEXT NOT NULL,
    specialite          VARCHAR(100),                      -- pour medecin_specialiste
    conditions          TEXT,
    lien_officiel       VARCHAR(500),
    coordonnees         VARCHAR(255),
    adresse             VARCHAR(255),
    ville               VARCHAR(100),
    region              VARCHAR(100),
    latitude            NUMERIC(9,6),
    longitude           NUMERIC(9,6),
    date_debut          TIMESTAMPTZ,
    date_fin            TIMESTAMPTZ,
    date_publication    TIMESTAMPTZ NOT NULL DEFAULT now(),
    date_validite       TIMESTAMPTZ,
    date_mise_a_jour    TIMESTAMPTZ NOT NULL DEFAULT now(),  -- visible dans la fiche
    statut_verification VARCHAR(20) NOT NULL DEFAULT 'non_verifie'
                        CHECK (statut_verification IN ('non_verifie','verifie','rejete')),
    verifie_par         VARCHAR(150),
    date_verification   TIMESTAMPTZ,
    CONSTRAINT ck_contenu_dates CHECK (date_fin IS NULL OR date_debut IS NULL OR date_fin >= date_debut),
    CONSTRAINT ck_contenu_verification CHECK (
        statut_verification <> 'verifie'
        OR (date_verification IS NOT NULL AND verifie_par IS NOT NULL)
    )
);
CREATE INDEX ix_contenu_diffusion ON contenu_externe (categorie, statut_verification, date_validite);
CREATE INDEX ix_contenu_region    ON contenu_externe (region, ville);

-- Contenus vérifiés, source fiable, non expirés (règles 10 et 11)
CREATE VIEW v_contenu_diffusable AS
SELECT c.*
FROM contenu_externe c
JOIN source_externe s ON s.id = c.source_id
WHERE c.statut_verification = 'verifie'
  AND s.fiable = TRUE
  AND (c.date_validite IS NULL OR c.date_validite > now())
  AND (c.date_fin      IS NULL OR c.date_fin      >= now());

-- Alimente l'espace "Mes recommandations" (hors offres commerciales)
CREATE VIEW v_recommandations AS
SELECT * FROM v_contenu_diffusable WHERE categorie <> 'offre_partenaire';

-- =====================================================================
-- 9. NOTIFICATIONS
-- =====================================================================
CREATE TABLE preference_notification (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id         BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    categorie           VARCHAR(30) NOT NULL
                        CHECK (categorie IN ('motivation','rappel_rdv','rappel_medicament',
                                             'evenement_association','offre')),
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    frequence           VARCHAR(20) NOT NULL DEFAULT 'normale'
                        CHECK (frequence IN ('faible','normale','quotidienne','hebdomadaire')),
    delai_rappel_heures SMALLINT NOT NULL DEFAULT 12 CHECK (delai_rappel_heures BETWEEN 0 AND 168),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_pref_patiente_categorie UNIQUE (patiente_id, categorie)
);

CREATE TABLE abonnement_push (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id  BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    endpoint     TEXT NOT NULL UNIQUE,
    cle_p256dh   TEXT NOT NULL,
    cle_auth     TEXT NOT NULL,
    user_agent   VARCHAR(255),
    actif        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_push_patiente ON abonnement_push (patiente_id) WHERE actif;

CREATE TABLE notification (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id           BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    categorie             VARCHAR(30) NOT NULL
                          CHECK (categorie IN ('motivation','rappel_rdv','rappel_medicament',
                                               'evenement_association','offre')),
    titre                 VARCHAR(200) NOT NULL,
    corps                 TEXT NOT NULL,
    contenu_externe_id    BIGINT REFERENCES contenu_externe(id) ON DELETE SET NULL,
    rendez_vous_id        BIGINT,
    rappel_medicament_id  BIGINT,
    date_planifiee        TIMESTAMPTZ NOT NULL,
    date_envoi            TIMESTAMPTZ,
    statut                VARCHAR(20) NOT NULL DEFAULT 'planifiee'
                          CHECK (statut IN ('planifiee','envoyee','echec','annulee')),
    lue                   BOOLEAN NOT NULL DEFAULT FALSE,   -- reste consultable en cas d'échec push
    date_lecture          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_notif_rdv FOREIGN KEY (rendez_vous_id, patiente_id)
        REFERENCES rendez_vous(id, patiente_id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_rappel FOREIGN KEY (rappel_medicament_id, patiente_id)
        REFERENCES rappel_medicament(id, patiente_id) ON DELETE CASCADE,
    CONSTRAINT ck_notif_rdv    CHECK (categorie <> 'rappel_rdv'        OR rendez_vous_id IS NOT NULL),
    CONSTRAINT ck_notif_rappel CHECK (categorie <> 'rappel_medicament' OR rappel_medicament_id IS NOT NULL),
    CONSTRAINT ck_notif_externe CHECK (
        categorie NOT IN ('evenement_association','offre') OR contenu_externe_id IS NOT NULL
    )
);
CREATE INDEX ix_notif_patiente  ON notification (patiente_id, created_at DESC);
CREATE INDEX ix_notif_a_envoyer ON notification (date_planifiee) WHERE statut = 'planifiee';
-- évite d'envoyer deux fois le même contenu externe à une patiente
CREATE UNIQUE INDEX ux_notif_patiente_contenu ON notification (patiente_id, contenu_externe_id)
    WHERE contenu_externe_id IS NOT NULL;

-- =====================================================================
-- 10. ASSISTANT INTELLIGENT
-- =====================================================================
CREATE TABLE conversation_assistant (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id  BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    titre        VARCHAR(200),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_conversation_id_patiente UNIQUE (id, patiente_id)
);

CREATE TABLE message_assistant (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id      BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    conversation_id  BIGINT NOT NULL,
    role             VARCHAR(10) NOT NULL CHECK (role IN ('patiente','assistant')),
    contenu          TEXT NOT NULL,
    valide_patiente  BOOLEAN,                               -- synthèses validées par la patiente
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_message_conversation FOREIGN KEY (conversation_id, patiente_id)
        REFERENCES conversation_assistant(id, patiente_id) ON DELETE CASCADE
);
CREATE INDEX ix_message_conversation ON message_assistant (conversation_id, created_at);

-- =====================================================================
-- 11. JOURNAL D'AUDIT
-- =====================================================================
CREATE TABLE journal_audit (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id  BIGINT REFERENCES patiente(id) ON DELETE SET NULL,
    action       VARCHAR(60) NOT NULL,   -- LOGIN, LOGIN_ECHEC, DOC_DOWNLOAD, DOC_DELETE, RESUME_EXPORT...
    entite       VARCHAR(60),
    entite_id    BIGINT,
    adresse_ip   INET,
    details      JSONB,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_patiente ON journal_audit (patiente_id, created_at DESC);
CREATE INDEX ix_audit_action   ON journal_audit (action, created_at DESC);

-- =====================================================================
-- 12. TRIGGERS
-- =====================================================================
DO $$
DECLARE t TEXT;
BEGIN
  FOREACH t IN ARRAY ARRAY['patiente','profil_patiente','symptome','evenement_parcours',
                           'rendez_vous','preparation_consultation','document',
                           'rappel_medicament','preference_notification']
  LOOP
    EXECUTE format('CREATE TRIGGER trg_%s_updated BEFORE UPDATE ON %I
                    FOR EACH ROW EXECUTE FUNCTION set_updated_at()', t, t);
  END LOOP;
END $$;

CREATE OR REPLACE FUNCTION init_patiente_data() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO profil_patiente (patiente_id) VALUES (NEW.id);
    INSERT INTO preference_notification (patiente_id, categorie, active) VALUES
        (NEW.id, 'motivation',            TRUE),
        (NEW.id, 'rappel_rdv',            TRUE),
        (NEW.id, 'rappel_medicament',     TRUE),
        (NEW.id, 'evenement_association', TRUE),
        (NEW.id, 'offre',                 TRUE);
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_patiente_init
AFTER INSERT ON patiente
FOR EACH ROW EXECUTE FUNCTION init_patiente_data();

-- =====================================================================
-- 13. STATISTIQUES TECHNIQUES (propriétaire, via pgAdmin ; aucune donnée médicale)
-- =====================================================================
CREATE VIEW v_statistiques_plateforme AS
SELECT
    COUNT(*) FILTER (WHERE statut = 'actif')                              AS comptes_actifs,
    COUNT(*)                                                              AS comptes_total,
    COUNT(*) FILTER (WHERE created_at >= date_trunc('month', now()))      AS inscriptions_mois_courant,
    COUNT(*) FILTER (WHERE derniere_connexion >= now() - interval '30 days') AS actives_30_jours
FROM patiente;

CREATE VIEW v_inscriptions_mensuelles AS
SELECT date_trunc('month', created_at)::date AS mois,
       COUNT(*)                              AS nombre_inscriptions
FROM patiente
GROUP BY 1
ORDER BY 1;


-- =====================================================================
-- 12 bis. TABLES TECHNIQUES POUR LE BACKEND
-- =====================================================================
-- Jetons d'authentification (refresh token, réinitialisation mot de passe, vérification email)
-- On stocke uniquement le HASH SHA-256 du jeton, jamais le jeton lui-même.
CREATE TABLE token_auth (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patiente_id  BIGINT NOT NULL REFERENCES patiente(id) ON DELETE CASCADE,
    type         VARCHAR(20) NOT NULL CHECK (type IN ('refresh','reset_password','verify_email')),
    token_hash   CHAR(64) NOT NULL UNIQUE,
    expires_at   TIMESTAMPTZ NOT NULL,
    used_at      TIMESTAMPTZ,
    adresse_ip   INET,
    user_agent   VARCHAR(255),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_token_patiente ON token_auth (patiente_id, type);
CREATE INDEX ix_token_expiration ON token_auth (expires_at);

-- Messages de motivation (bienveillants, non culpabilisants, sans comparaison)
CREATE TABLE message_motivation (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    langue  VARCHAR(5) NOT NULL CHECK (langue IN ('fr','ar','ary')),
    texte   VARCHAR(500) NOT NULL,
    actif   BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO message_motivation (langue, texte) VALUES
 ('fr','Prenez un moment pour vous. Vous avancez à votre rythme.'),
 ('fr','Chaque étape compte. Accordez-vous le temps nécessaire.'),
 ('fr','Pensez à noter les informations utiles pour votre prochain rendez-vous.'),
 ('fr','Prenez soin de vous, un jour à la fois.'),
 ('ar','خذي لحظة لنفسك. أنتِ تتقدمين بالإيقاع الذي يناسبك.'),
 ('ar','كل خطوة لها قيمتها. امنحي نفسك الوقت الذي تحتاجينه.'),
 ('ar','تذكري تدوين المعلومات المفيدة لموعدك القادم.'),
 ('ar','اعتني بنفسك، يومًا بعد يوم.'),
 ('ary','خدي وقت ديالك. غادي بشوية وبالإيقاع ديالك.'),
 ('ary','كل خطوة مهمة. عطي لراسك الوقت اللي كتحتاج.'),
 ('ary','ما تنسايش تكتبي المعلومات المهمة قبل الموعد الجاي.'),
 ('ary','دبري على راسك، نهار بنهار.');

-- =====================================================================
-- 12 ter. FONCTIONS AUTOMATIQUES (planification des notifications)
-- =====================================================================

-- (a) Rappel de rendez-vous : recalculé à chaque création / modification d'un RDV.
--     Rappel principal = date_heure - délai (12 h par défaut, réglable par la patiente).
--     Si le RDV tombe le lendemain du rappel : « Rappel : vous avez un rendez-vous demain. »
CREATE OR REPLACE FUNCTION planifier_rappel_rdv() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_actif BOOLEAN;
    v_delai SMALLINT;
    v_tz    TEXT;
    v_quand TIMESTAMPTZ;
    v_corps TEXT;
BEGIN
    DELETE FROM notification
     WHERE rendez_vous_id = NEW.id AND categorie = 'rappel_rdv' AND statut = 'planifiee';

    IF NEW.statut <> 'prevu' OR NOT NEW.rappel_actif THEN
        RETURN NEW;
    END IF;

    SELECT COALESCE(pn.active, TRUE),
           COALESCE(pn.delai_rappel_heures, 12),
           COALESCE(pp.fuseau_horaire, 'Africa/Casablanca')
      INTO v_actif, v_delai, v_tz
      FROM patiente p
      LEFT JOIN preference_notification pn ON pn.patiente_id = p.id AND pn.categorie = 'rappel_rdv'
      LEFT JOIN profil_patiente pp         ON pp.patiente_id = p.id
     WHERE p.id = NEW.patiente_id;

    IF NOT v_actif THEN
        RETURN NEW;
    END IF;

    v_quand := NEW.date_heure - make_interval(hours => v_delai);
    IF v_quand <= now() THEN
        RETURN NEW;
    END IF;

    IF (NEW.date_heure AT TIME ZONE v_tz)::date = (v_quand AT TIME ZONE v_tz)::date + 1 THEN
        v_corps := 'Rappel : vous avez un rendez-vous demain.';
    ELSE
        v_corps := format('Rappel : vous avez un rendez-vous dans %s heures.', v_delai);
    END IF;

    INSERT INTO notification (patiente_id, categorie, titre, corps, rendez_vous_id, date_planifiee)
    VALUES (NEW.patiente_id, 'rappel_rdv', 'Rappel de rendez-vous',
            v_corps || ' (' || NEW.titre || ')', NEW.id, v_quand);
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_rdv_rappel
AFTER INSERT OR UPDATE OF date_heure, rappel_actif, statut, titre ON rendez_vous
FOR EACH ROW EXECUTE FUNCTION planifier_rappel_rdv();

-- (b) Notifications d'événements associatifs et d'offres (tâche planifiée du backend, ex. toutes les heures).
--     Respecte : contenu vérifié + non expiré, préférences de la patiente, région.
--     Les médecins et associations restent dans « Mes recommandations » (pas de notification).
CREATE OR REPLACE FUNCTION generer_notifications_externes() RETURNS INTEGER
LANGUAGE plpgsql AS $$
DECLARE v_nb INTEGER;
BEGIN
    INSERT INTO notification (patiente_id, categorie, titre, corps, contenu_externe_id, date_planifiee)
    SELECT p.id,
           CASE WHEN c.categorie = 'offre_partenaire' THEN 'offre' ELSE 'evenement_association' END,
           c.titre, c.contenu, c.id, now()
      FROM patiente p
      JOIN profil_patiente pp ON pp.patiente_id = p.id
      JOIN v_contenu_diffusable c ON c.categorie NOT IN ('medecin_specialiste','association')
      JOIN preference_notification pn
        ON pn.patiente_id = p.id AND pn.active
       AND pn.categorie = CASE WHEN c.categorie = 'offre_partenaire' THEN 'offre' ELSE 'evenement_association' END
     WHERE p.statut = 'actif'
       AND (c.region IS NULL OR pp.region IS NULL OR lower(c.region) = lower(pp.region))
    ON CONFLICT (patiente_id, contenu_externe_id) WHERE contenu_externe_id IS NOT NULL DO NOTHING;
    GET DIAGNOSTICS v_nb = ROW_COUNT;
    RETURN v_nb;
END;
$$;

-- (c) Messages de motivation (tâche planifiée, ex. chaque jour). Fréquence choisie par la patiente.
CREATE OR REPLACE FUNCTION generer_messages_motivation() RETURNS INTEGER
LANGUAGE plpgsql AS $$
DECLARE v_nb INTEGER;
BEGIN
    INSERT INTO notification (patiente_id, categorie, titre, corps, date_planifiee)
    SELECT p.id, 'motivation', 'Lumina', m.texte, now()
      FROM patiente p
      JOIN profil_patiente pp ON pp.patiente_id = p.id
      JOIN preference_notification pn
        ON pn.patiente_id = p.id AND pn.categorie = 'motivation' AND pn.active
      CROSS JOIN LATERAL (
            SELECT mm.texte FROM message_motivation mm
             WHERE mm.actif AND mm.langue = pp.langue
             ORDER BY random() LIMIT 1) m
     WHERE p.statut = 'actif'
       AND NOT EXISTS (
            SELECT 1 FROM notification n
             WHERE n.patiente_id = p.id AND n.categorie = 'motivation'
               AND n.created_at > now() - CASE pn.frequence
                                            WHEN 'quotidienne' THEN interval '1 day'
                                            WHEN 'normale'     THEN interval '3 days'
                                            ELSE                    interval '7 days' END);
    GET DIAGNOSTICS v_nb = ROW_COUNT;
    RETURN v_nb;
END;
$$;

-- (d) Nettoyage des jetons expirés (tâche planifiée, ex. chaque nuit)
CREATE OR REPLACE FUNCTION purger_tokens_expires() RETURNS INTEGER
LANGUAGE plpgsql AS $$
DECLARE v_nb INTEGER;
BEGIN
    DELETE FROM token_auth WHERE expires_at < now() - interval '7 days';
    GET DIAGNOSTICS v_nb = ROW_COUNT;
    RETURN v_nb;
END;
$$;

-- =====================================================================
-- 12 quater. VUES UTILES AU TABLEAU DE BORD
-- =====================================================================
CREATE VIEW v_prochains_rdv AS
SELECT * FROM rendez_vous WHERE statut = 'prevu' AND date_heure >= now();

CREATE VIEW v_notifications_non_lues AS
SELECT patiente_id, COUNT(*) AS nombre
FROM notification
WHERE NOT lue AND statut IN ('envoyee','echec')
GROUP BY patiente_id;

-- =====================================================================
-- 12 quinquies. COMMENTAIRES (documentation dans la base)
-- =====================================================================
COMMENT ON TABLE patiente               IS 'Compte de la patiente (acteur unique). Mot de passe haché uniquement.';
COMMENT ON TABLE note_vocale            IS 'Journal vocal : validée uniquement après relecture par la patiente.';
COMMENT ON TABLE extraction_ocr         IS 'Résultat OCR à vérifier ; confirmé seulement par la patiente.';
COMMENT ON TABLE resume_personnel       IS 'Résumé PDF intégré à Mes documents ; modèle graphique commun.';
COMMENT ON TABLE rappel_medicament      IS 'Rappels saisis par la patiente. Aucune dose : l''application ne prescrit rien.';
COMMENT ON TABLE contenu_externe        IS 'Contenus externes vérifiés : recommandations, événements, offres.';
COMMENT ON TABLE journal_audit          IS 'Journal des opérations sensibles (append-only pour l''application).';
COMMENT ON TABLE token_auth             IS 'Jetons hachés : refresh, reset mot de passe, vérification email.';

-- =====================================================================
-- 12 sexies. RÔLES ET DROITS (principe du moindre privilège)
--   !! CHANGER LES MOTS DE PASSE avant tout usage hors développement !!
-- =====================================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'lumina_app') THEN
        CREATE ROLE lumina_app LOGIN PASSWORD 'CHANGER_MOI_app';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'lumina_stats') THEN
        CREATE ROLE lumina_stats LOGIN PASSWORD 'CHANGER_MOI_stats';
    END IF;
END $$;

-- Rôle utilisé par le backend Jakarta EE
GRANT USAGE ON SCHEMA public TO lumina_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO lumina_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO lumina_app;
GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA public TO lumina_app;
REVOKE UPDATE, DELETE ON journal_audit  FROM lumina_app;   -- audit en ajout seul
REVOKE INSERT, UPDATE, DELETE ON zone_corporelle FROM lumina_app;

-- Rôle du propriétaire : statistiques uniquement, aucune donnée médicale
GRANT USAGE ON SCHEMA public TO lumina_stats;
GRANT SELECT ON v_statistiques_plateforme, v_inscriptions_mensuelles TO lumina_stats;

COMMIT;

-- =====================================================================
-- NOTES POUR LE DÉVELOPPEMENT
-- 1. Le backend Jakarta EE doit filtrer chaque requête par patiente_id
--    (les FK composites sécurisent la cohérence, pas l'autorisation).
-- 2. Rappel RDV : planifier à date_heure - delai_rappel_heures (12 h par défaut)
--    et un rappel "vous avez un rendez-vous demain" si RDV le lendemain.
-- 3. Les contenus externes ne sont lus que via v_contenu_diffusable / v_recommandations.
-- 4. Fichiers audio/documents : stockage privé, téléchargement contrôlé côté serveur.
-- 5. Tâches planifiées à appeler depuis le backend (@Schedule / EJB Timer) :
--      SELECT generer_notifications_externes();  (toutes les heures)
--      SELECT generer_messages_motivation();     (chaque jour)
--      SELECT purger_tokens_expires();           (chaque nuit)
--    L'envoi push lui-même (statut planifiee -> envoyee/echec) reste fait par le backend.
-- 6. Données fictives ou anonymisées uniquement pour la démonstration académique.
-- =====================================================================