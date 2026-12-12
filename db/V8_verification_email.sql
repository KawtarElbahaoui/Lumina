-- =====================================================================
-- Lumina - V8 : verification de l'adresse e-mail a l'inscription (lien envoye par SMTP)
-- La colonne patiente.email_verifie et le type de jeton 'verify_email' existent deja (V1).
-- A executer UNE SEULE FOIS, au moment d'activer la verification :
-- les comptes crees AVANT sont consideres comme verifies, pour que personne ne soit bloque.
-- Les comptes crees apres l'activation devront confirmer leur adresse avant de se connecter.
-- =====================================================================
UPDATE patiente SET email_verifie = TRUE WHERE email_verifie = FALSE;
