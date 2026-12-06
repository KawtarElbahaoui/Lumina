# Phase 3 - Modules du MVP (backend)

Regles communes
- Toutes les routes exigent `Authorization: Bearer <accessToken>` (sinon 401).
- L'identite de la patiente est lue dans le jeton, jamais dans la requete.
- Une patiente ne voit que ses donnees : l'objet d'une autre patiente repond **404**.
- Erreurs au format `{"status": 400, "erreur": "..."}`. JSON mal forme = 400.
- Dates : `AAAA-MM-JJ` (jour) et ISO avec fuseau, ex. `2026-12-20T09:30:00Z` (date et heure).
- Listes : `limit` (1-200, defaut 50) et `offset` (defaut 0).

| Module | Routes |
|---|---|
| Profil | `GET /api/profil`, `PUT /api/profil` |
| Symptomes | `GET/POST /api/symptomes`, `GET/PUT/DELETE /api/symptomes/{id}`, `GET /api/zones-corporelles` |
| Parcours | `GET/POST /api/evenements`, `GET/PUT/DELETE /api/evenements/{id}` |
| Rendez-vous | `GET/POST /api/rendez-vous`, `GET/PUT/DELETE /api/rendez-vous/{id}` |
| Tableau de bord | `GET /api/dashboard` |

Filtres : symptomes `?du&au&type`, evenements `?du&au&type&statut=passe|a_venir`,
rendez-vous `?du&au&statut&aVenir=true`.

Notes
- Langue : `fr`, `ar` ou `ary` (darija), valeurs de la base.
- `PUT /api/profil` : les champs absents sont vides, sauf `langue` et `fuseauHoraire` (inchanges).
- Le rappel de rendez-vous est cree par la base (trigger), pas par le code Java.

Test automatique : `powershell -ExecutionPolicy Bypass -File tests\test-phase3.ps1`
