# Phase 6 : journal vocal, carte corporelle, consultations, résumé PDF

Ce zip est le **projet Lumina complet** (phases 1 à 6), construit sur ton `Lumina_1.zip` : dézippe-le à la place de ton ancien dossier
(ou copie seulement `backend` et `frontend`). `db/` et `.git` ne changent pas ; le dossier `.idea` n'est pas inclus.
Ce qui est nouveau côté backend : les fichiers de la phase 6 + 2 fichiers modifiés (`pom.xml`, `entity/Symptome.java`).

## 1. Backend

### Fichiers modifiés (à remplacer)
- `backend/pom.xml` : ajout de la bibliothèque **OpenPDF 2.0.3** (génération du PDF).
- `backend/src/main/java/com/lumina/backend/entity/Symptome.java` : ajout du champ `noteVocaleId`.

### Compiler et déployer
```
cd C:\Users\pc\Desktop\Lumina\backend
mvnw.cmd clean package
mvnw.cmd wildfly:redeploy
```
Aucune migration SQL : toutes les tables existent déjà dans `V1`.

### Variables facultatives (avant `standalone.bat`)
```
$env:LUMINA_STORAGE_DIR="C:\lumina-storage"        # défaut : C:\Users\pc\lumina-storage
$env:TRANSCRIPTION_API_KEY="..."                    # sans clé : la patiente saisit le texte elle-même
$env:TRANSCRIPTION_API_URL="https://api.groq.com/openai/v1/audio/transcriptions"   # défaut : OpenAI
$env:TRANSCRIPTION_MODEL="whisper-large-v3"         # défaut : whisper-1
```
Sans clé, tout fonctionne quand même (message « transcription indisponible, saisissez le texte »).
La clé ne va jamais dans le projet ni sur GitHub. Whisper n'a pas de code pour la darija : elle est traitée comme de l'arabe.

### Nouvelles routes (toutes avec `Authorization: Bearer ...`)
| Module | Routes |
|---|---|
| Consentements | `GET /api/consentements`, `PUT /api/consentements/{type}` `{accorde}` |
| Journal vocal | `POST /api/notes-vocales` (multipart : `audio`, `langue`, `dureeSecondes`), `GET /api/notes-vocales?statut=`, `GET /{id}`, `POST /{id}/validation`, `POST /{id}/annulation` |
| Carte corporelle | `GET /api/carte-corporelle/resume?du=`, `GET /api/carte-corporelle/zones/{id}/symptomes` (l'ajout d'un ressenti réutilise `POST /api/symptomes`) |
| Consultations | `GET /api/consultations`, `GET /{rdvId}`, `PUT /{rdvId}/notes`, `POST /{rdvId}/questions`, `PUT/DELETE /{rdvId}/questions/{id}` |
| Résumé PDF | `POST /api/resumes/apercu`, `GET /api/resumes`, `GET /{id}`, `GET /{id}/apercu` (PDF), `POST /{id}/validation`, `GET /{id}/pdf`, `DELETE /{id}` (aperçu seulement) |

### Règles respectées
- Identité toujours lue dans le jeton ; objet d'une autre patiente = **404**.
- **Aucune transcription définitive sans validation** : le texte automatique reste dans `transcription_brute`, seul le texte relu va dans `transcription_corrigee`.
- L'audio n'est envoyé au service externe qu'avec le consentement `transcription_vocale` (403 sinon). Il est **supprimé** à la validation ou à l'annulation.
- Les fichiers (audio, PDF) sont stockés **hors du dossier public**, sous un nom généré (UUID). Le format audio est reconnu par ses premiers octets, pas par le nom.
- Le résumé PDF passe par aperçu (filigrane) puis validation ; le PDF validé est rangé dans la table `document` (`resume_personnel`, origine `genere`), donc visible dans « Mes documents » en phase 7. Chaque téléchargement est inscrit dans `journal_audit` (`RESUME_EXPORT`).
- La carte corporelle localise des ressentis ; aucun message n'interprète quoi que ce soit.

### Test automatique
```
cd C:\Users\pc\Desktop\Lumina\backend
powershell -ExecutionPolicy Bypass -File tests\test-phase6.ps1
```
Il crée 2 comptes jetables et vérifie les 4 modules et l'isolation entre patientes. Il affiche à la fin le chemin d'un PDF à ouvrir.

## 2. Frontend (adapté à ta phase 5)

Ce zip a été construit **sur le `frontend.zip` de ta phase 5** : mêmes composants (`PageHeader`, `Formulaire`, `Pastille`, `ui.ts`...),
mêmes couleurs, textes en français **et en arabe** (i18n), classes logiques pour le sens de lecture (RTL).

### Fichiers nouveaux
`src/api/phase6.ts`, `src/hooks/useEnregistreurAudio.ts`, `src/routes/routesPhase6.tsx`,
`src/features/vocal/JournalVocal.tsx`, `src/features/carte/{CarteCorporelle.tsx,zones.ts}`,
`src/features/consultations/ConsultationDetail.tsx`, `src/features/resume/ResumePdf.tsx`,
`src/i18n/phase6.fr.json`, `src/i18n/phase6.ar.json`.

### Fichiers de la phase 5 modifiés (déjà intégrés dans ce zip)
- `src/main.tsx` : ajout de `{routesPhase6}` (4 nouvelles pages).
- `src/i18n/index.ts` : fusion des textes de la phase 6 avec `fr.json` / `ar.json` (qui ne changent pas).
- `src/features/suivi/MonSuivi.tsx` : deux boutons « Journal vocal » et « Carte corporelle » dans l'en-tête.
- `src/features/consultations/MesConsultations.tsx` : bouton « Préparer » sur chaque rendez-vous (avec le nombre de questions) et bouton « Résumé PDF ».
- `src/layouts/AppLayout.tsx` : le menu reste surligné dans les sous-pages (`end` seulement pour l'accueil).

Si ta collègue a modifié ces fichiers depuis l'envoi, ne les remplace pas : reporte juste les lignes ajoutées (cherche `phase6`, `Link to="/suivi/vocal"`, `Préparer`).

### Pages
- `/suivi/vocal` : journal vocal (bouton dans Mon suivi)
- `/suivi/carte` : carte corporelle (bouton dans Mon suivi)
- `/consultations/:id` : préparation d'un rendez-vous (bouton « Préparer »)
- `/documents/resume` : résumé PDF (bouton dans Mes consultations ; la phase 7 pourra ajouter un lien dans Mes documents)

Le micro ne fonctionne que sur `localhost` ou en HTTPS.

## 3. Ce qui est vérifié, et ce qui ne l'est pas
- **Frontend** : `tsc --noEmit` et `vite build` passent sur ta phase 5 + ces fichiers.
- **Backend** : tout le code sauf la génération PDF a été compilé avec `javac` contre des remplaçants (stubs) des API Jakarta. Aucune erreur dans le code. **Non testé** sur un vrai WildFly, ni avec la vraie bibliothèque OpenPDF (non téléchargeable ici) : si `mvnw clean package` signale une erreur dans `PdfResumeService.java`, copie-la-moi.
- Points à regarder chez toi : le PDF s'ouvre et se lit bien ; un commentaire en **arabe** s'affiche de droite à gauche avec les lettres reliées (ajoute un symptôme avec un commentaire arabe, puis génère le résumé) ; l'envoi d'un audio de plus de 10 Mo est refusé par WildFly avant même notre code (limite de 8 Mo côté Lumina).
- Les textes de l'interface sont traduits en français et en arabe (la darija utilise l'arabe, comme dans ta phase 5). Le PDF du résumé, lui, est en français.
