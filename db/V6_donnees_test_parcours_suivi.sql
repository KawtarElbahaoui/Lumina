-- =====================================================================
-- LUMINA - Donnees de TEST pour essayer "Mon parcours" et "Mon suivi"
-- Ajoute des etapes et des symptomes a UNE patiente EXISTANTE (la votre).
-- Tout est repere par "[TEST]" : voir V6_supprimer_donnees_test.sql pour tout retirer.
-- A ne jamais lancer en production : ce sont des donnees inventees.
--
-- Utilisation (PowerShell) :
--   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -h localhost -p 6789 -U postgres -d lumina `
--     -v email="votre.email@exemple.com" -f db\V6_donnees_test_parcours_suivi.sql
-- (un compte administrateur de la base est conseille ; lumina_app peut aussi marcher si ses droits suffisent)
-- Les dates sont relatives a aujourd'hui : relancez le script pour les "rafraichir" (il efface d'abord les anciennes donnees [TEST]).
-- =====================================================================
\set ON_ERROR_STOP on
BEGIN;
-- psql ne remplace pas :'email' dans un bloc DO : on le passe par un parametre de session
SELECT set_config('lumina.email', :'email', true);

DO $$
DECLARE
    p BIGINT;
BEGIN
    SELECT id INTO p FROM patiente WHERE lower(email) = lower(current_setting('lumina.email'));
    IF p IS NULL THEN
        RAISE EXCEPTION 'Aucune patiente avec cet e-mail : %', current_setting('lumina.email');
    END IF;

    -- on repart de zero pour les donnees [TEST] de cette patiente
    DELETE FROM symptome WHERE patiente_id = p AND commentaire = '[TEST]';
    DELETE FROM evenement_parcours WHERE patiente_id = p AND titre LIKE '[TEST]%';

    -- ---------------- Parcours : 4 etapes passees, 4 a venir (la plus proche dans 2 jours : taches en retard / du jour)
    INSERT INTO evenement_parcours (patiente_id, type, date_evenement, titre, description) VALUES
      (p, 'examen',            CURRENT_DATE - 75, '[TEST] Mammographie',            'Premier examen de controle.'),
      (p, 'consultation',      CURRENT_DATE - 60, '[TEST] Consultation oncologie',  'Presentation du plan de suivi.'),
      (p, 'seance_traitement', CURRENT_DATE - 24, '[TEST] Chimio cycle 1',          NULL),
      (p, 'seance_traitement', CURRENT_DATE - 3,  '[TEST] Chimio cycle 2',          'Seance terminee, retour a la maison.'),
      (p, 'consultation',      CURRENT_DATE + 2,  '[TEST] Consultation de controle', NULL),
      (p, 'seance_traitement', CURRENT_DATE + 18, '[TEST] Chimio cycle 3',          NULL),
      (p, 'hospitalisation',   CURRENT_DATE + 45, '[TEST] Chirurgie',               'Date a confirmer avec l''equipe.'),
      (p, 'suivi',             CURRENT_DATE + 80, '[TEST] Controle de suivi',       NULL);

    -- ---------------- Symptomes : 60 jours, avec des regularites pour faire apparaitre les analyses
    -- fatigue : presque chaque jour, plus forte les 4 jours qui suivent une seance (jours -24 et -3)
    INSERT INTO symptome (patiente_id, date_observation, type_symptome, intensite, commentaire, source_saisie)
    SELECT p, (CURRENT_DATE - d) + time '09:00' + (d % 3) * interval '4 hours', 'fatigue',
           LEAST(10, 2 + (d % 3) + CASE WHEN d IN (0,1,2,3) OR d IN (21,22,23,24) THEN 3 ELSE 0 END
                     + CASE WHEN extract(isodow FROM CURRENT_DATE - d) = 1 THEN 2 ELSE 0 END),
           '[TEST]', 'manuel'
    FROM generate_series(0, 59) d WHERE d % 4 <> 3;

    -- nausee : surtout apres les seances (declaree les memes jours que la fatigue)
    INSERT INTO symptome (patiente_id, date_observation, type_symptome, intensite, commentaire, source_saisie)
    SELECT p, (CURRENT_DATE - d) + time '12:30', 'nausee', 3 + (d % 3), '[TEST]', 'manuel'
    FROM generate_series(0, 59) d WHERE d IN (0,1,2,3, 21,22,23,24) OR d = 40;

    -- douleur : un jour sur cinq (la fatigue est declaree le lendemain)
    INSERT INTO symptome (patiente_id, date_observation, type_symptome, intensite, duree_minutes, zone_corporelle_id, commentaire, source_saisie)
    SELECT p, (CURRENT_DATE - d) + time '18:00', 'douleur', 3 + (d % 3), 20 + (d % 4) * 10,
           (SELECT id FROM zone_corporelle ORDER BY id LIMIT 1), '[TEST]', 'manuel'
    FROM generate_series(0, 59) d WHERE d % 5 = 0;

    -- sommeil
    INSERT INTO symptome (patiente_id, date_observation, type_symptome, intensite, commentaire, source_saisie)
    SELECT p, (CURRENT_DATE - d) + time '07:30', 'sommeil', 4 + (d % 3), '[TEST]', 'manuel'
    FROM generate_series(0, 59) d WHERE d % 6 = 1;

    -- un symptome libre, sans intensite (pour la carte "a completer")
    INSERT INTO symptome (patiente_id, date_observation, type_symptome, type_autre, commentaire, source_saisie)
    VALUES (p, now() - interval '2 days', 'autre', 'Maux de tete', '[TEST]', 'manuel');

    -- un jour tres charge (pour la carte "jours inhabituels")
    INSERT INTO symptome (patiente_id, date_observation, type_symptome, intensite, commentaire, source_saisie) VALUES
      (p, (CURRENT_DATE - 10) + time '08:00', 'douleur', 9, '[TEST]', 'manuel'),
      (p, (CURRENT_DATE - 10) + time '14:00', 'fatigue', 8, '[TEST]', 'manuel'),
      (p, (CURRENT_DATE - 10) + time '20:00', 'nausee',  7, '[TEST]', 'manuel');

    RAISE NOTICE 'Donnees de test ajoutees pour % (patiente %)', current_setting('lumina.email'), p;
END $$;

COMMIT;
