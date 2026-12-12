# Phase 7 : coffre-fort (Mes documents), OCR, assistant IA

Ce zip est le **projet Lumina complet** (phases 1 à 7), construit sur ton `Lumina-complet-phase6.zip`.
Dézippe-le à la place de ton ancien dossier (ou copie seulement `backend` et `frontend`). `db/` ne change pas.
**Aucune migration SQL** : les tables `document`, `extraction_ocr`, `conversation_assistant` et `message_assistant` existent déjà dans `V1`,
et les consentements `ocr` et `assistant_ia` sont déjà gérés par `ConsentementService`. `pom.xml` ne change pas.

## 1. Backend (`backend/src/main/java/com/lumina/backend/`)

### Fichier modifié (1)
- `entity/Document.java` : ajout de `evenementId`, `createdAt`, `updatedAt` (la colonne générée `recherche` n'est pas mappée ; la recherche est en SQL natif).

### Fichiers nouveaux (22)
| Bloc | Fichiers |
|---|---|
| Coffre-fort | `dto/DocumentDto`, `dto/DocumentRequest`, `service/DocumentService`, `resource/DocumentResource` |
| OCR | `entity/ExtractionOcr`, `dto/OcrDto`, `dto/OcrDonnees`, `service/OcrClient`, `service/OcrService`, `resource/OcrDocumentResource`, `resource/OcrResource` |
| Assistant | `entity/ConversationAssistant`, `entity/MessageAssistant`, `dto/ConversationDto`, `dto/ConversationRequest`, `dto/MessageDto`, `dto/MessageRequest`, `dto/MessageValidationRequest`, `dto/EchangeDto`, `service/AssistantClient`, `service/AssistantService`, `resource/AssistantResource` |

Et `backend/tests/test-phase7.ps1` (test automatique).

### Compiler et déployer
```
cd C:\Users\pc\Desktop\Lumina\backend
mvnw.cmd clean package
mvnw.cmd wildfly:redeploy
```

### Variables facultatives (avant `standalone.bat`)
```
$env:OCR_API_KEY="..."            # sans clé : la patiente saisit elle-même les informations lues sur le document
$env:OCR_API_URL="https://api.ocr.space/parse/image"   # défaut : OCR.space (format de réponse attendu : ParsedResults[].ParsedText)
$env:OCR_LANGUAGE="fre"           # fre (défaut), ara, eng

$env:ASSISTANT_API_KEY="..."      # sans clé : l'assistant répond 503, mais refuse quand même les demandes de diagnostic
$env:ASSISTANT_API_URL="https://api.groq.com/openai/v1/chat/completions"   # défaut : OpenAI (API "chat/completions")
$env:ASSISTANT_MODEL="llama-3.3-70b-versatile"             # défaut : gpt-4o-mini
```
Les clés ne vont jamais dans le projet, dans Git ni dans React. Le plan proposait Tess4J pour l'OCR : je l'ai écarté car il demande des
bibliothèques natives et des fichiers `tessdata` difficiles à faire tourner sous WildFly. Un service externe se branche avec 2 variables.
L'offre gratuite d'OCR.space limite les fichiers à environ 1 Mo : au-delà, la lecture échoue proprement et la patiente saisit à la main.

### Routes (toutes avec `Authorization: Bearer ...`)
| Module | Routes |
|---|---|
| Documents | `POST /api/documents` (multipart : `fichier`, `nom`, `typeDocument`, `categorie`, `description`, `dateDocument`, `evenementId`, `origine`), `GET /api/documents?q=&type=`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`, `GET /{id}/fichier?inline=` |
| OCR | `POST /api/documents/{id}/ocr`, `GET /api/documents/{id}/ocr`, `GET /api/ocr/{id}`, `POST /api/ocr/{id}/confirmation` (corps : `date`, `professionnel`, `texte`), `POST /api/ocr/{id}/rejet` |
| Assistant | `POST/GET /api/assistant/conversations`, `GET/DELETE /{id}`, `POST /{id}/messages` (`contenu`, `partager`), `POST /api/assistant/messages/{id}/validation` (`valide`) |

### Règles respectées
- Identité toujours lue dans le jeton ; objet d'une autre patiente = **404** (documents, lectures OCR, conversations, messages).
- **Coffre-fort** : le format est reconnu par les premiers octets (PDF, JPEG, PNG), pas par le nom ; 8 Mo maximum ; fichier rangé hors du dossier public sous un nom généré ; SHA-256 enregistré ; la réponse ne contient jamais le chemin de stockage ; téléchargement uniquement par `/documents/{id}/fichier` (`Cache-Control: no-store`, `nosniff`) ; téléchargements et suppressions inscrits dans `journal_audit` (`DOC_DOWNLOAD`, `DOC_DELETE`). Supprimer un résumé PDF depuis Mes documents supprime aussi la ligne `resume_personnel` liée.
- **OCR** : consentement `ocr` obligatoire (403) ; le résultat est toujours `a_verifier` ; seule la patiente le confirme (`donnees_corrigees` + `date_confirmation` écrits ensemble, comme l'exige la contrainte SQL) ; les champs douteux (date absente ou multiple, professionnel absent, texte très bruité) sont signalés ; **aucune ordonnance, aucun rappel de médicament, aucune dose** n'est créé ou déduit ; le texte lu n'est jamais écrit dans les journaux ni dans `journal_audit`.
- **Assistant** : consentement `assistant_ia` obligatoire (403) ; appels au modèle faits par le serveur seulement ; la consigne système interdit diagnostic, pronostic, traitement et modification de prescription ; **en plus**, une vérification côté serveur refuse poliment ces demandes avant tout appel (français et arabe) ; le contexte envoyé se limite aux rubriques cochées pour chaque message (symptômes des 30 derniers jours, rendez-vous, parcours), sans identité ni documents ; une synthèse n'est « validée » que si la patiente le décide.

### Test automatique
```
cd C:\Users\pc\Desktop\Lumina\backend
powershell -ExecutionPolicy Bypass -File tests\test-phase7.ps1
```
Il crée 2 comptes jetables et vérifie les trois modules et l'isolation entre patientes. Il fonctionne sans clé OCR ni clé d'assistant.

## 2. Frontend (adapté à ta phase 6)

### Fichiers nouveaux
`src/api/phase7.ts`, `src/routes/routesPhase7.tsx`, `src/features/documents/{MesDocuments,DocumentDetail,CorrectionOcr}.tsx`,
`src/features/assistant/Assistant.tsx`, `src/i18n/phase7.fr.json`, `src/i18n/phase7.ar.json`.

### Fichiers de la phase 6 modifiés (déjà intégrés dans ce zip)
- `src/main.tsx` : import de `routesPhase7` et de `MesDocuments`, ligne `'/documents': <MesDocuments />` dans `pages` (remplace la page « Disponible dans une prochaine phase »), et `{routesPhase7}` après `{routesPhase6}`.
- `src/i18n/index.ts` : fusion des textes de la phase 7 (`fr7`, `ar7`).

Si tu as modifié `main.tsx` ou `index.ts` depuis (par exemple pour la phase 8), **ne les remplace pas** : reporte seulement ces lignes (cherche `Phase7`, `MesDocuments`, `fr7`, `ar7`).
Les entrées du menu ne changent pas (les 7 espaces du cahier) : l'assistant s'ouvre depuis le bouton « Assistant » de Mes documents.

### Pages
- `/documents` : liste, recherche (nom, catégorie, description), filtre par type, import de fichier ou photo, téléchargement, suppression ; boutons vers le résumé PDF et l'assistant
- `/documents/:id` : aperçu du fichier, modification des informations, téléchargement, suppression, lecture OCR (avec demande de consentement)
- `/documents/:id/ocr` : écran de correction (champs douteux en jaune), confirmation ou rejet
- `/assistant` : consentement, conversations, choix des données partagées pour chaque message, validation des synthèses

## 3. Ce qui est vérifié, et ce qui ne l'est pas
- **Backend** : tout le code de la phase 7 a été compilé avec `javac` contre des remplaçants (stubs) des API Jakarta : aucune erreur. La logique pure a été exécutée : reconnaissance PDF/JPEG/PNG, nom de fichier sûr, SHA-256, extraction de date et de professionnel, champs incertains, et refus de 15 demandes de diagnostic/pronostic/traitement (en français et en arabe) sans bloquer 6 demandes normales. **Non testé** sur un vrai WildFly ni contre une vraie base : c'est le rôle de `test-phase7.ps1`. Points à surveiller au premier démarrage : la validation Hibernate des 2 nouvelles entités (`ExtractionOcr`, `MessageAssistant`) et la recherche `websearch_to_tsquery` ; si `mvnw clean package` ou WildFly signale une erreur, copie-la-moi.
- **Frontend** : les types React ne sont pas installables ici (réseau coupé), donc `tsc --noEmit` et `vite build` n'ont **pas** pu être exécutés. Lance `npm run build` chez toi et envoie-moi les erreurs éventuelles.
- Le texte lu par l'OCR et les réponses de l'assistant dépendent de ton service externe : relis toujours ce que l'OCR propose, c'est le principe de l'écran de correction.
- Les textes de l'interface sont en français et en arabe (la darija utilise l'arabe, comme avant).
