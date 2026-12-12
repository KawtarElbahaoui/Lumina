# Mon suivi évolué + Vue d'ensemble animée + centre de notifications

Ce zip est le **projet Lumina complet** (phases 1 à 8 + cette évolution).

## À faire, dans cet ordre (5 minutes)

### 1. Appliquer le script SQL (OBLIGATOIRE avant de relancer le backend)
Il ajoute une colonne et une table, sans rien supprimer. Il peut être rejoué sans risque.
```
psql -h localhost -p 6789 -U postgres -d lumina -f db\V3_suivi_notifications.sql
```
(Remplace `postgres` par le compte propriétaire de tes tables si besoin. Sans ce script, WildFly refusera de démarrer l'application : `en_cours` introuvable.)

### 2. Reconstruire et redéployer le backend
```
cd backend
.\mvnw.cmd clean package
.\mvnw.cmd wildfly:redeploy
```

### 3. Tester le backend
```
powershell -ExecutionPolicy Bypass -File tests\test-suivi.ps1
```

### 4. Frontend
```
cd ..\frontend
npm.cmd run dev
```
Ouvre http://localhost:5173 : **Vue d'ensemble** (accueil), **Mon suivi**, et la **cloche** en haut à droite.

## Ce qui a changé

### Mon suivi
| Demande | Réalisation |
|---|---|
| Bouton « Ajouter un nouveau symptôme » avec 2 options | Menu : **formulaire** (type, intensité 0–10, date/heure, en cours/terminé + durée, zone du corps, commentaire) ou **voix** |
| Voix : enregistrer, transcrire, repérer, vérifier, valider | Enregistrement → transcription → texte modifiable → « Repérer les symptômes » (type, intensité, durée, date « hier », zone, en cours) → chaque ligne est modifiable → **rien n'est enregistré avant « Valider et enregistrer »** |
| Filtre de période | « Période : 7 jours » → 7 / 30 / 90 jours / **période personnalisée** (les 2 dates n'apparaissent qu'à ce choix). Stats, courbes, camembert, analyse et historique se recalculent |
| 4 cartes de chiffres | Déclarations, types distincts, intensité moyenne /10, symptômes récurrents (3 jours différents ou plus). Calculées par le backend |
| Courbes interactives | Une couleur par symptôme, **légende cliquable** pour masquer/afficher, infobulle (date, type, intensité), aucun zéro inventé |
| Camembert | Total au centre, pourcentages, clic sur un type → ses déclarations |
| Analyse intelligente | 5 cartes (tendance, plus fréquents, régularité, conseil, action) **sans chat**, calculées par `GET /api/suivi/analyse`. Descriptif uniquement. Boutons : préparer mes questions, compléter, résumé de la période, voir les déclarations |
| Dernières déclarations / Voir tout | Liste + page `/suivi/historique` : filtres type / état / dates / « à compléter », fiche détaillée, modification, suppression avec confirmation |

### Notifications
- **Cloche** en haut à droite avec pastille de non lues et panneau : rubriques **Rendez-vous, Nouveaux documents, Rappels, Informations parcours, Suivi**, boutons **Consulter**, **Marquer comme lue**, **Tout marquer comme lu**. Afficher le panneau ne marque rien comme lu.
- Nouvelles notifications créées automatiquement : *Nouveau document* (à l'envoi d'un document), *Étape de votre parcours dans 2 jours*, *Votre suivi vous attend* (rien noté depuis 3 jours, au plus 1 par semaine). Tâches EJB (10 h, heure du Maroc).
- **Rappel des notifications non lues** : toutes les 5 minutes, une tâche EJB repère les notifications (documents, parcours, suivi, événements) non lues depuis **3 jours** (réglable de 1 à 30 jours sur la page Notifications, avec un maximum de 0 à 5 rappels, 2 par défaut). La notification d'origine est conservée ; la base garde `date_dernier_rappel` et `nombre_rappels`. Tout se fait dans **une seule requête verrouillée** : pas de doublon, pas de double envoi après un redémarrage ni si la tâche tourne deux fois. Le rappel est un push neutre (si les notifications push sont autorisées) et le badge « Rappel envoyé » apparaît sur la notification.
- Les rappels de rendez-vous et de médicaments ne sont **pas** relancés (leur heure est passée).

### Vue d'ensemble
Salutation selon l'heure (fond rose qui change doucement), **5 visages** (un clic ajoute une entrée « Humeur » dans Mon suivi, sans intensité inventée ; un second clic le même jour la met à jour), prochain rendez-vous (calendrier animé), **cercle de respiration** (10 s), **Ma lumière** (plus de rayons allumés selon vos entrées des 7 jours, jamais éteinte), **parcours** qui se dessine avec le point « Aujourd'hui » qui pulse, carte **Aujourd'hui** (symptômes sur 7 jours, documents, rappels de médicaments du jour : vrais chiffres). Tout s'arrête avec « réduire les animations » du système et reste lisible.

## Ce que j'ai vérifié, et ce que je n'ai pas pu vérifier
**Vérifié ici** :
- le SQL V3 (rejouable deux fois) et toutes les requêtes de notifications/rappels sur PostgreSQL 16 avec ton V1 + V2, y compris : un seul rappel, aucun rappel immédiat, plafond de rappels respecté, droits du compte `lumina_app` ;
- l'analyse du suivi (7 jours / 1 jour / vide / suivi régulier / période inversée) exécutée avec de fausses données ;
- l'extraction vocale sur 6 phrases FR et AR ;
- le backend compile (contre des classes Jakarta simulées) ; le frontend ne contient aucune erreur TypeScript hors celles dues à l'absence de `node_modules` ici ;
- toutes les clés de traduction FR/AR utilisées existent dans les deux langues.

**Pas pu vérifier ici** (pas de WildFly, pas de navigateur, pas de React/Recharts installés) : l'affichage réel et les animations, l'enregistrement du micro et la transcription (clé `TRANSCRIPTION_API_KEY` nécessaire), le push. C'est à confirmer chez toi : lance `test-suivi.ps1`, puis parcours les écrans.

**Limites assumées** :
- « Arrêter / Reprendre » : l'enregistrement s'arrête puis on peut en refaire un nouveau (le nouveau remplace le précédent) ; il n'y a pas de pause au milieu.
- L'extraction du texte dicté est une recherche de mots (fatigue, douleur, nausée, sommeil ; « x sur 10 », « depuis 2 jours », « hier », zones). Elle propose, la patiente corrige toujours avant de valider.
- Le résumé de période ouvre la page « Résumé PDF » avec les dates déjà choisies ; l'aperçu y est visible avant la validation du PDF.

## Tester le rappel automatique des non lues
Crée un document (donc une notification « Nouveau document »), puis vieillis-la en base :
```
psql -h localhost -p 6789 -U postgres -d lumina -c "UPDATE notification SET date_envoi = now() - interval '4 days' WHERE categorie = 'document' AND NOT lue;"
```
Dans les 5 minutes, la notification affiche « Rappel envoyé » et `nombre_rappels` passe à 1 ; elle n'est pas rappelée une deuxième fois avant 3 nouveaux jours.
