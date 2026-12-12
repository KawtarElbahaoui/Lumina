# Lumina – lot d'améliorations (phase 10)

## Ajouté
- **Paramètres** (4 onglets : profil, confidentialité, notifications, sécurité) : complétude du profil, fuseau horaire, consentements réels, changement de mot de passe (ferme toutes les sessions), export de toutes vos données (JSON).
  Backend : `POST /compte/mot-de-passe`, `GET /compte/export`.
- **Consultations** : vue liste / calendrier mensuel, recherche, « Ajouter à mon agenda » (.ics avec rappel 12 h), « Marquer comme effectué ».
- **Parcours** : barre de progression, prochaine étape avec compte à rebours, recherche, filtres par type, documents liés à chaque événement.
- **Navigation** : palette de commandes (Ctrl/Cmd+K), liens Rappels et Assistant dans le menu.

## Vérifié (hors ligne)
- Compilation Java du backend avec des stubs Jakarta ; TypeScript sans erreur nouvelle ; clés FR/AR complètes.

## Non vérifié (pas de WildFly ni de navigateur ici)
- Rendu visuel, `/compte/mot-de-passe` et `/compte/export` en conditions réelles, téléchargement .ics.

## Nouvelle identité visuelle « Iris et Aurore »
- Couleurs : violet **Iris** (action, marque), bleu nuit (menu, bandeaux), lumière **Aurore** corail/abricot (accents), gris teintés de bleu nuit, fond perle.
- Typographie : titres en Bricolage Grotesque, texte en Plus Jakarta Sans, arabe en Noto Sans Arabic (Google Fonts : Internet requis au premier chargement).
- Structure : menu flottant arrondi, bandeau de couleur en tête de chaque page, salutation immersive, indicateurs en dégradé, boutons lumineux, apparition douce à chaque changement de page.
- Tout est centralisé dans `src/index.css` (tokens) et `src/components/ui.ts` : toutes les pages en profitent.
- Vérifié : le CSS compile avec Tailwind 4 et une maquette (menu, bandeau, cartes, bouton) a été rendue dans un navigateur. Les vraies pages n'ont pas été lancées ici.

## Pages repensées (structure, pas seulement les couleurs)
- **Mon parcours** : frise à gauche, colonne latérale à droite (anneau de progression animé, prochaine étape avec compte à rebours).
- **Consultations** : grand bandeau « prochain rendez-vous », sélecteurs à segments, cartes avec liseré de statut.
- **Documents** : zone de dépôt par glisser-déposer (ou clic), filtres par type en pastilles, grille de cartes.
- **Rappels de médicaments** : une carte par médicament (heures, 7 jours en pastilles) + colonne « vos prises aujourd'hui » (heure passée / prochaine).
- **Recommandations** : filtres en pastilles, choix « près de chez moi / partout », cartes à bandeau de catégorie, bouton « Partout » dans l'écran vide.
- **Notifications** : liste à gauche, réglage des rappels à droite, non lues mises en avant.

## Recommandations reliées au web
- Une seule liste (plus de bascule « partout / près de moi ») : contenu vérifié + événements trouvés sur le web.
- La ville et la région du **profil** servent au classement : meme ville, puis meme region, puis le reste. Rien n'est cache ; les evenements deja passes sont en fin de liste.
- Les evenements du web sont **non verifies** : table separee `evenement_web`, etiquette « Trouve sur le web », lien vers la source et avertissement. Le contenu verifie reste regi par `v_recommandations`.
- Recherche web : API Serper, cle dans `SEARCH_API_KEY`. Une recherche par requete et par jour au maximum (table `recherche_web`), resultats filtres par theme (cancer du sein) et par date. Seules la ville et la region sont envoyees a Serper.
- Sans cle : la page marche avec le contenu verifie et affiche « recherche web non activee ».
- A faire : appliquer `db/V4_evenements_web.sql`, redeployer le backend, puis `backend\tests\test-recommandations.ps1`.

## Fichier des cles
- Copiez `.env.local.exemple` en `.env.local` (ignore par Git), remplissez-le, puis lancez `.\demarrer-wildfly.ps1` depuis le dossier Lumina : plus besoin de retaper les variables.

## Phase 11 — recommandations par catégorie, suivi, assistant, notifications

- **Recommandations** : plus que « Toutes », « Médecin spécialiste », « Événement », « Association ». La recherche web couvre maintenant ces 3 catégories (requêtes par ville, région et national). **Appliquer `db/V5_recherche_web_categories.sql`** (idempotent).
- **Suivi** : l'analyse automatique ajoute des observations calculées (jour le plus intense, moment de la journée, symptômes déclarés le même jour, zone la plus citée, évolution par symptôme). La dictée comprend aussi les intensités en mots et les durées en lettres. Aucune interprétation médicale.
- **Assistant** : robot flottant (tête animée) sur toutes les pages ; clic = conversation. La conversation est enregistrée dès le premier message. Si le service externe échoue ou n'a pas de clé, une réponse de secours par règles est donnée (orientation, écoute, préparation de questions).
- **Notifications de médicament** : une notification « Rappel enregistré » apparaît tout de suite à la création du rappel ; le rappel du jour fonctionne aussi sans profil complet. Les rappels du jour sont générés toutes les 5 minutes pour une heure comprise entre -30 et +10 minutes.

## Phase 13 — Vue d'ensemble repensée

Nouvelle page d'accueil décorée et organisée : bandeau d'accueil avec étoiles et actions, 4 tuiles colorées, puis 3 rubriques (Aujourd'hui, Ma santé, Mon parcours) en cartes à couleur par domaine, uniquement avec les données réelles de la patiente :
- **Accueil** : salutation, message du jour, 3 chiffres (prises à venir, jours avant le prochain rendez-vous, notifications non lues) et 4 actions rapides.
- **Aujourd'hui** : « Ma journée », frise heure par heure avec les prises de médicament (rappels actifs du jour) et les rendez-vous, repère « Maintenant » ; carte du prochain rendez-vous avec décompte.
- **Ma santé** : votre semaine (déclarations par jour, intensité moyenne, 3 dernières, les entrées « Humeur » sont écartées), humeur du jour, respiration.
- **Mon parcours** : frise des étapes et 3 recommandations (classées par zone côté serveur).
Fichiers : `features/dashboard/{VueEnsemble,RubanJour,SemaineSuivi,PourVous}.tsx`, clés `v15_*` dans `i18n/ux14.*.json`. Aucune modification du backend.
