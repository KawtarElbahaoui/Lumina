
# Lumina

Plateforme web d'accompagnement et de suivi personnel pour les patientes atteintes du cancer du sein. Chaque patiente dispose d'un espace privé pour organiser son parcours, suivre ses ressentis, conserver ses documents et préparer ses consultations.

> Lumina est un outil d'organisation. Il ne pose aucun diagnostic, ne recommande aucun traitement et ne modifie aucune prescription.

## Fonctionnalités

- Compte patiente et profil personnel
- Tableau de bord, frise chronologique du parcours, rendez-vous
- Journal des symptômes, journal vocal et carte corporelle
- Préparation des consultations et résumé personnel PDF
- Numérisation des ordonnances (OCR) et coffre-fort documentaire
- Notifications (motivation, rappels, événements associatifs)
- Assistant intelligent d'information
- Interface en français, arabe et darija (affichage RTL)

## Technologies

| Couche | Technologies |
|---|---|
| Frontend | React, TypeScript, Tailwind CSS |
| Backend | Java, Jakarta EE, Maven |
| Base de données | PostgreSQL |
| Outils | Git, GitHub, IntelliJ IDEA, pgAdmin, Postman |

## Structure du projet

```
Lumina/
├── backend/    API et logique métier
├── frontend/   Application React
├── db/         Scripts SQL (schéma et données de test)
└── README.md
```

## Base de données

La base `lumina` contient 24 tables et 7 vues.

| Fichier | Rôle |
|---|---|
| `db/V1_schema_complet.sql` | Schéma complet : tables, vues, fonctions, déclencheurs, rôles |
| `db/V2_donnees_test.sql` | Données fictives pour le développement (facultatif) |

### Installation en local

1. Créer la base : `CREATE DATABASE lumina;`
2. Se connecter à `lumina`, puis exécuter `V1_schema_complet.sql`.
3. Exécuter `V2_donnees_test.sql` (facultatif).
4. Vérifier : la requête `SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public';` doit renvoyer 31.

Avant d'exécuter V1, remplacez les mots de passe `CHANGER_MOI_app` et `CHANGER_MOI_stats` par les vôtres. Ne commitez jamais la version modifiée.

Chaque développeur utilise sa propre base locale. Toute modification de la base s'écrit dans un nouveau fichier SQL (V3, V4…) envoyé sur GitHub, que l'autre exécute ensuite chez lui.

## Configuration

Aucun secret n'est stocké dans le dépôt. Chacun définit en local :

| Variable | Rôle |
|---|---|
| `DB_URL` | Adresse de la base (par défaut `jdbc:postgresql://localhost:5432/lumina`) |
| `DB_USER` | Utilisateur (par défaut `lumina_app`) |
| `DB_PASSWORD` | Mot de passe de la base |
| `JWT_SECRET` | Clé secrète des jetons de connexion |

Le fichier `.env` est ignoré par Git. Un fichier `.env.example` (noms de variables, sans valeurs) sert de modèle.

## Travail en équipe

- `git pull` avant de commencer à coder.
- Une branche par fonctionnalité (`git checkout -b nom-fonction`), puis une Pull Request relue par l'autre.
- Ne pas modifier le même fichier en même temps.
- Petits commits avec un message clair.

## Plan de réalisation

| Version | Contenu |
|---|---|
| MVP | Authentification, profil, tableau de bord, journal manuel, parcours, rendez-vous |
| V1.1 | Journal vocal, carte corporelle, consultations, résumé PDF |
| V1.2 | OCR, coffre-fort documentaire, assistant intelligent |
| V1.3 | Notifications push, préférences, contenus externes vérifiés |

## Sécurité et données

- Chaque patiente ne voit que ses propres données.
- Mots de passe hachés, jamais stockés en clair.
- Données fictives ou anonymisées uniquement pour la démonstration.
- Avant tout déploiement réel au Maroc, vérifier les obligations sur les données personnelles et de santé (loi 09-08, CNDP).

## Équipe

Projet réalisé par Kawtar El BAHAOUI et EL AKKARY Wissal dans le cadre d'un projet académique.
