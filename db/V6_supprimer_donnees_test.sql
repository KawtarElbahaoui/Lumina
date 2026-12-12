-- Retire toutes les donnees [TEST] ajoutees par V6_donnees_test_parcours_suivi.sql
-- (psql ... -v email="votre.email@exemple.com" -f db\V6_supprimer_donnees_test.sql)
\set ON_ERROR_STOP on
BEGIN;
DELETE FROM symptome WHERE commentaire = '[TEST]' AND patiente_id = (SELECT id FROM patiente WHERE lower(email) = lower(:'email'));
DELETE FROM evenement_parcours WHERE titre LIKE '[TEST]%' AND patiente_id = (SELECT id FROM patiente WHERE lower(email) = lower(:'email'));
COMMIT;
