# Phase 8 : notifications, rappels, recommandations

Ce zip est le **projet Lumina complet** (phases 1 à 8), construit sur la phase 7.
**Aucune migration SQL** : `notification`, `preference_notification`, `abonnement_push`, `rappel_medicament`, `contenu_externe`,
`v_recommandations` et les fonctions `generer_notifications_externes`, `generer_messages_motivation`, `purger_tokens_expires`
existent déjà dans `V1`. Tout le SQL de cette phase a été exécuté sur un vrai PostgreSQL (16) avec ton schéma `V1` et `V2`.

## 1. Backend (`backend/src/main/java/com/lumina/backend/`)

### Fichiers modifiés (2)
- `pom.xml` : ajout de `nl.martijndwars:web-push 5.1.1` et `bcprov-jdk15on 1.70` (Maven les télécharge au premier build).
- `resource/ConsentementResource.java` : quand la patiente retire `notifications_push`, ses appareils sont désactivés.

### Fichiers nouveaux
| Bloc | Fichiers |
|---|---|
| Notifications | `dto/NotificationDto`, `service/NotificationService`, `resource/NotificationResource` (`/notifications`, `/notifications/compteur`, `/notifications/{id}/lecture`, `/notifications/lecture`) |
| Préférences | `dto/PreferenceDto`, `dto/PreferenceRequest`, `service/PreferenceService`, `resource/PreferenceNotificationResource` (`/preferences-notification`) |
| Rappels de médicaments | `dto/RappelDto`, `dto/RappelRequest`, `service/RappelService`, `resource/RappelMedicamentResource` (`/rappels-medicaments`) |
| Recommandations | `dto/RecommandationDto`, `service/RecommandationService`, `resource/RecommandationResource` (`/recommandations?ville=&region=&categorie=&q=`) |
| Push | `dto/AbonnementRequest`, `service/AbonnementPushService`, `push/PushClient`, `resource/PushResource` (`/push/etat`, `/push/abonnements`, `/push/abonnements/retrait`) |
| Tâches planifiées | `scheduler/NotificationScheduler`, `service/NotificationJobs`, `util/Sql` |

### Tâches planifiées (minuteries EJB non persistantes)
| Fréquence | Travail |
|---|---|
| chaque minute | diffusion : les notifications arrivées à échéance deviennent visibles ; push si autorisé |
| toutes les 5 min | création des rappels de médicaments du jour (heures saisies par la patiente) |
| chaque heure (h:10) | `generer_notifications_externes()` (événements et offres vérifiés, région, préférences) |
| chaque jour 9 h Maroc | `generer_messages_motivation()` (selon la fréquence choisie) |
| chaque nuit 3 h 30 | `purger_tokens_expires()` |

### Règles respectées
- Jamais de dose : ni colonne, ni champ, ni texte. Le rappel contient seulement le nom saisi par la patiente.
- Le push exige l'accord explicite (`notifications_push`). Sans accord, ou sans clés VAPID, ou si l'envoi échoue : la notification reste
  consultable dans l'application (statut `envoyee` ou `echec`, drapeau `lue`).
- L'écran verrouillé n'affiche jamais de nom de médicament ni d'objet de rendez-vous (texte neutre dans le push).
- Une catégorie désactivée annule les notifications qui n'étaient pas encore envoyées.
- Les recommandations ne renvoient que du contenu vérifié, de source fiable, non expiré ; date de mise à jour et lien officiel toujours affichés.
- La notification ou le rappel d'une autre patiente donne 404.

## 2. Clés VAPID (pour le push)
```
npx web-push generate-vapid-keys
$env:VAPID_PUBLIC_KEY="..."
$env:VAPID_PRIVATE_KEY="..."
$env:VAPID_SUBJECT="mailto:ton.adresse@exemple.com"
```
À définir avant `standalone.bat`, comme `DB_PASSWORD`. Sans ces variables le push est simplement désactivé (message dans l'écran Paramètres).
Le push exige HTTPS, sauf sur `localhost`.

## 3. Frontend (`frontend/`)
Nouveaux : `public/sw.js` (service worker), `src/api/phase8.ts`, `src/lib/push.ts`, `src/routes/routesPhase8.tsx`,
`src/features/notifications/{Notifications,PreferencesNotifications}.tsx`, `src/features/rappels/RappelsMedicaments.tsx`,
`src/features/recommandations/MesRecommandations.tsx`, `src/i18n/phase8.fr.json`, `phase8.ar.json`.
Modifiés : `main.tsx` (page `/recommandations`, routes phase 8), `features/parametres/Parametres.tsx` (section réglages),
`features/dashboard/VueEnsemble.tsx` (la carte « notifications » ouvre `/notifications`), `i18n/index.ts`.
Aucune dépendance npm nouvelle.

## 4. Tester
```
cd backend
mvnw.cmd clean package
mvnw.cmd wildfly:redeploy
powershell -ExecutionPolicy Bypass -File tests\test-phase8.ps1          # environ 3 min
powershell -ExecutionPolicy Bypass -File tests\test-phase8.ps1 -Long    # + rappel de médicament (jusqu'à 9 min)
```

## 5. Ce qui a été vérifié, et ce qui ne l'a pas été
- Vérifié : le backend compile contre des stubs Jakarta ; chaque requête SQL a été exécutée sur PostgreSQL 16 (insertion de rappel, génération sans doublon,
  réservation des échéances, préférences, les 3 fonctions, vue des recommandations) ; toutes les clés i18n fr/ar existent.
- **Non vérifié** : déploiement réel sur WildFly (validation Hibernate, minuteries EJB), `PushClient` (la bibliothèque web-push n'a pas pu être téléchargée ici ;
  si une signature diffère, seul ce fichier est à ajuster), compilation TypeScript complète (pas de types React ici), envoi push réel sur navigateur.
- Le test PowerShell n'a pas été exécuté (pas de WildFly ici).
