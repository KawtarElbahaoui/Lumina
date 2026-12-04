-- =====================================================================
-- LUMINA - Données FICTIVES de test (OPTIONNEL : développement/démo)
-- Ne pas exécuter en production. Aucune donnée réelle.
-- Mots de passe : hash factice -> créer de vrais comptes via l'API d'inscription.
-- =====================================================================
BEGIN;

INSERT INTO patiente (email, mot_de_passe_hash, email_verifie) VALUES
 ('amina.test@example.com', '$argon2id$FICTIF-A-REMPLACER', TRUE),
 ('sara.test@example.com',  '$argon2id$FICTIF-A-REMPLACER', TRUE);

UPDATE profil_patiente SET prenom='Amina', nom='Test', ville='Safi',       region='Marrakech-Safi', langue='fr'
 WHERE patiente_id = (SELECT id FROM patiente WHERE email='amina.test@example.com');
UPDATE profil_patiente SET prenom='Sara',  nom='Test', ville='Casablanca', region='Casablanca-Settat', langue='ar'
 WHERE patiente_id = (SELECT id FROM patiente WHERE email='sara.test@example.com');

DO $$
DECLARE a BIGINT; ev BIGINT; nv BIGINT; rv BIGINT; prep BIGINT; doc BIGINT; src1 BIGINT; src2 BIGINT; src3 BIGINT;
BEGIN
    SELECT id INTO a FROM patiente WHERE email='amina.test@example.com';

    -- Parcours
    INSERT INTO evenement_parcours (patiente_id,type,date_evenement,titre) VALUES
      (a,'examen',        CURRENT_DATE - 40, 'Mammographie de contrôle'),
      (a,'seance_traitement', CURRENT_DATE - 20, 'Séance déclarée'),
      (a,'suivi',         CURRENT_DATE + 30, 'Suivi prévu');
    INSERT INTO evenement_parcours (patiente_id,type,date_evenement,titre)
      VALUES (a,'consultation', CURRENT_DATE + 3, 'Consultation oncologie') RETURNING id INTO ev;

    -- Rendez-vous (déclenche automatiquement la notification de rappel)
    INSERT INTO rendez_vous (patiente_id,evenement_id,titre,date_heure,lieu,professionnel,specialite)
      VALUES (a, ev, 'Consultation oncologie', now() + interval '3 days', 'Clinique fictive', 'Dr. Fictif', 'Oncologie')
      RETURNING id INTO rv;
    INSERT INTO preparation_consultation (patiente_id, rendez_vous_id, notes_personnelles)
      VALUES (a, rv, 'Penser à apporter les derniers résultats.') RETURNING id INTO prep;
    INSERT INTO question_consultation (patiente_id, preparation_id, texte, ordre) VALUES
      (a, prep, 'Quand aura lieu la prochaine séance ?', 1),
      (a, prep, 'Que faire en cas de fatigue importante ?', 2);

    -- Journal vocal validé + symptômes
    INSERT INTO note_vocale (patiente_id, transcription_brute, transcription_corrigee, langue_detectee, statut, date_validation)
      VALUES (a, 'je suis fatigué depuis hier', 'Je suis fatiguée depuis hier.', 'fr', 'validee', now()) RETURNING id INTO nv;
    INSERT INTO symptome (patiente_id,date_observation,type_symptome,intensite,duree_minutes,commentaire,source_saisie,note_vocale_id)
      VALUES (a, now() - interval '1 day', 'fatigue', 6, 480, 'Fatigue toute la journée', 'vocal', nv);
    INSERT INTO symptome (patiente_id,date_observation,type_symptome,intensite,zone_corporelle_id,source_saisie)
      VALUES (a, now() - interval '2 days', 'douleur', 4, 1, 'carte_corporelle');
    INSERT INTO symptome (patiente_id,date_observation,type_symptome,type_autre,intensite)
      VALUES (a, now(), 'autre', 'Maux de tête', 3);

    -- Document + OCR + rappel médicament
    INSERT INTO document (patiente_id,nom,type_document,nom_fichier,type_mime,taille_octets,chemin_stockage,origine)
      VALUES (a,'Ordonnance fictive','ordonnance','ordonnance.pdf','application/pdf',12345,'/data/privee/fictif/ordonnance.pdf','import')
      RETURNING id INTO doc;
    INSERT INTO extraction_ocr (patiente_id,document_id,texte_brut,donnees_extraites,champs_incertains)
      VALUES (a,doc,'Ordonnance du 01/11 ... Médicament X',
              '{"date":"2026-11-01","medicament":"Médicament X"}', '["medicament"]');
    INSERT INTO rappel_medicament (patiente_id,document_id,nom_medicament,horaires)
      VALUES (a,doc,'Médicament X (saisi par la patiente)', ARRAY['08:00','20:00']::time[]);

    -- Résumé PDF (aperçu)
    INSERT INTO resume_personnel (patiente_id,periode_debut,periode_fin)
      VALUES (a, CURRENT_DATE - 60, CURRENT_DATE);

    -- Sources + contenus externes (cas valides ET cas à bloquer, pour tester les règles 10 et 11)
    INSERT INTO source_externe (nom,type,site_web,fiable) VALUES ('Association fictive A','association','https://example.org',TRUE)
      RETURNING id INTO src1;
    INSERT INTO source_externe (nom,type,fiable) VALUES ('Partenaire fictif B','partenaire_commercial',TRUE) RETURNING id INTO src2;
    INSERT INTO source_externe (nom,type,fiable) VALUES ('Source non vérifiée C','organisateur',FALSE) RETURNING id INTO src3;

    INSERT INTO contenu_externe (source_id,categorie,titre,contenu,ville,region,date_debut,date_validite,statut_verification,verifie_par,date_verification,lien_officiel) VALUES
      (src1,'table_ronde','Table ronde patientes','Rencontre autour de l''accompagnement. Samedi à 14 h.','Safi','Marrakech-Safi',
         now()+interval '10 days', now()+interval '10 days','verifie','Équipe projet',now(),'https://example.org/table-ronde'),
      (src1,'association','Association fictive A','Association locale d''accompagnement.','Safi','Marrakech-Safi',
         NULL,NULL,'verifie','Équipe projet',now(),'https://example.org'),
      (src1,'medecin_specialiste','Dr. Fictif - Oncologie','Cabinet fictif.','Casablanca','Casablanca-Settat',
         NULL,NULL,'verifie','Équipe projet',now(),NULL),
      (src2,'offre_partenaire','Offre fictive -40 %','Réduction dans le cadre d''une campagne. Voir conditions.','Safi','Marrakech-Safi',
         NULL, now()+interval '15 days','verifie','Équipe projet',now(),'https://example.org/offre'),
      (src2,'offre_partenaire','Offre EXPIRÉE (ne doit pas être diffusée)','Expirée.',NULL,NULL,
         NULL, now()-interval '1 day','verifie','Équipe projet',now(),NULL),
      (src3,'evenement','Événement NON VÉRIFIÉ (ne doit pas être diffusé)','Non vérifié.',NULL,NULL,
         NULL,NULL,'non_verifie',NULL,NULL,NULL);
END $$;

-- Quelques données pour la 2e patiente (test d'isolation)
INSERT INTO symptome (patiente_id,date_observation,type_symptome,intensite)
SELECT id, now(), 'sommeil', 5 FROM patiente WHERE email='sara.test@example.com';

COMMIT;