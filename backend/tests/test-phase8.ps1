# Test automatique de la phase 8 (notifications, preferences, rappels de medicaments, push, recommandations)
# Prerequis : WildFly demarre avec DB_PASSWORD et JWT_SECRET, lumina.war deploye (phase 8), donnees V2 chargees (optionnel).
# Utilisation (PowerShell, dans le dossier backend) :
#     powershell -ExecutionPolicy Bypass -File tests\test-phase8.ps1            (environ 3 minutes : attend le rappel de rendez-vous)
#     powershell -ExecutionPolicy Bypass -File tests\test-phase8.ps1 -Long      (ajoute l'attente du rappel de medicament, jusqu'a 9 minutes)
# Cree 2 comptes jetables. Fonctionne SANS cles VAPID : le push est alors simplement desactive (le test l'accepte).
param([switch]$Long)

$base = "http://localhost:8080/api"
$script:ok = 0
$script:ko = 0

function Appel($methode, $chemin, $corps, $token) {
    $p = @{ Method = $methode; Uri = "$base$chemin"; UseBasicParsing = $true; ContentType = "application/json; charset=utf-8" }
    if ($corps -ne $null) { $p.Body = [System.Text.Encoding]::UTF8.GetBytes(($corps | ConvertTo-Json -Depth 6)) }
    if ($token) { $p.Headers = @{ Authorization = "Bearer $token" } }
    $code = 0; $texte = ""
    try { $r = Invoke-WebRequest @p; $code = [int]$r.StatusCode; $texte = $r.Content }
    catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if ($resp -ne $null) { $code = [int]$resp.StatusCode; $texte = (New-Object System.IO.StreamReader($resp.GetResponseStream())).ReadToEnd() }
    }
    $json = $null
    if ($texte) { try { $json = $texte | ConvertFrom-Json } catch { } }
    return @{ code = $code; json = $json; texte = $texte }
}
function Verif($nom, $condition) {
    if ($condition) { Write-Host "[OK]    $nom" -ForegroundColor Green; $script:ok++ }
    else { Write-Host "[ECHEC] $nom" -ForegroundColor Red; $script:ko++ }
}
function Compte($nom) {
    $email = "p8-$nom-" + [guid]::NewGuid().ToString("N").Substring(0, 8) + "@example.com"
    $null = Appel Post "/auth/register" @{ email = $email; motDePasse = "Test123456"; prenom = $nom; nom = "Phase8"; accepteCgu = $true; accepteDonneesSante = $true } $null
    $r = Appel Post "/auth/login" @{ email = $email; motDePasse = "Test123456" } $null
    return $r.json.accessToken
}

$A = Compte "Alice"; $B = Compte "Berthe"

Write-Host "`n--- Preferences ---"
$p = Appel Get "/preferences-notification" $null $A
Verif "5 categories de preferences" ($p.code -eq 200 -and @($p.json).Count -eq 5)
$rdvPref = @($p.json) | Where-Object { $_.categorie -eq "rappel_rdv" }
Verif "rappel de rendez-vous actif par defaut (12 h)" ($rdvPref.active -eq $true -and $rdvPref.delaiRappelHeures -eq 12)
$m = Appel Put "/preferences-notification/motivation" @{ active = $true; frequence = "hebdomadaire" } $A
Verif "frequence de motivation modifiee" ($m.code -eq 200 -and $m.json.frequence -eq "hebdomadaire")
Verif "frequence invalide (400)" ((Appel Put "/preferences-notification/motivation" @{ frequence = "tous-les-jours" } $A).code -eq 400)
Verif "delai hors limites (400)" ((Appel Put "/preferences-notification/rappel_rdv" @{ delaiRappelHeures = 200 } $A).code -eq 400)
Verif "categorie inconnue (404)" ((Appel Put "/preferences-notification/inconnue" @{ active = $false } $A).code -eq 404)
Verif "preferences de B inchangees" ((@((Appel Get "/preferences-notification" $null $B).json) | Where-Object { $_.categorie -eq "motivation" }).frequence -eq "normale")
Verif "sans jeton (401)" ((Appel Get "/preferences-notification" $null $null).code -eq 401)

Write-Host "`n--- Rappels de medicaments (jamais de dose) ---"
$r = Appel Post "/rappels-medicaments" @{ nomMedicament = "Medicament test"; joursSemaine = @(1, 3, 5); horaires = @("20:00", "08:00") } $A
Verif "creation du rappel (201)" ($r.code -eq 201 -and $r.json.nomMedicament -eq "Medicament test")
$rid = $r.json.id
Verif "horaires tries" (($r.json.horaires -join ",") -eq "08:00,20:00")
Verif "jours conserves" (($r.json.joursSemaine -join ",") -eq "1,3,5")
Verif "aucun champ de dose dans la reponse" ($r.texte -notmatch "dose")
Verif "sans horaire (400)" ((Appel Post "/rappels-medicaments" @{ nomMedicament = "X" } $A).code -eq 400)
Verif "horaire invalide (400)" ((Appel Post "/rappels-medicaments" @{ nomMedicament = "X"; horaires = @("25:99") } $A).code -eq 400)
Verif "jour invalide (400)" ((Appel Post "/rappels-medicaments" @{ nomMedicament = "X"; horaires = @("08:00"); joursSemaine = @(9) } $A).code -eq 400)
Verif "nom vide (400)" ((Appel Post "/rappels-medicaments" @{ nomMedicament = " "; horaires = @("08:00") } $A).code -eq 400)
Verif "fin avant debut (400)" ((Appel Post "/rappels-medicaments" @{ nomMedicament = "X"; horaires = @("08:00"); dateDebut = "2030-05-02"; dateFin = "2030-05-01" } $A).code -eq 400)
Verif "document d'une autre patiente (404)" ((Appel Post "/rappels-medicaments" @{ nomMedicament = "X"; horaires = @("08:00"); documentId = 999999999 } $A).code -eq 404)
$u = Appel Put "/rappels-medicaments/$rid" @{ nomMedicament = "Medicament test"; horaires = @("09:30"); statut = "suspendu" } $A
Verif "modification : pause et nouvelle heure" ($u.code -eq 200 -and $u.json.statut -eq "suspendu" -and $u.json.horaires[0] -eq "09:30" -and @($u.json.joursSemaine).Count -eq 7)
Verif "liste de A" (@((Appel Get "/rappels-medicaments" $null $A).json).Count -eq 1)
Verif "liste de B vide" (@((Appel Get "/rappels-medicaments" $null $B).json).Count -eq 0)
Verif "lecture par B (404)" ((Appel Get "/rappels-medicaments/$rid" $null $B).code -eq 404)
Verif "modification par B (404)" ((Appel Put "/rappels-medicaments/$rid" @{ nomMedicament = "Pirate"; horaires = @("08:00") } $B).code -eq 404)
Verif "suppression par B (404)" ((Appel Delete "/rappels-medicaments/$rid" $null $B).code -eq 404)
Verif "suppression par A (204)" ((Appel Delete "/rappels-medicaments/$rid" $null $A).code -eq 204)
Verif "rappel supprime (404)" ((Appel Get "/rappels-medicaments/$rid" $null $A).code -eq 404)

Write-Host "`n--- Push : autorisation explicite ---"
$e = Appel Get "/push/etat" $null $A
Verif "etat du push lisible" ($e.code -eq 200 -and $e.json.autorise -eq $false -and $e.json.appareilAbonne -eq $false)
$abo = @{ endpoint = "https://push.example.test/abo-" + [guid]::NewGuid().ToString("N"); p256dh = "BPtest-cle-publique"; auth = "authtest" }
Verif "abonnement sans autorisation (403)" ((Appel Post "/push/abonnements" $abo $A).code -eq 403)
Verif "autorisation donnee" ((Appel Put "/consentements/notifications_push" @{ accorde = $true } $A).code -eq 200)
Verif "endpoint non https (400)" ((Appel Post "/push/abonnements" @{ endpoint = "http://x.test/a"; p256dh = "a"; auth = "b" } $A).code -eq 400)
Verif "abonnement enregistre (204)" ((Appel Post "/push/abonnements" $abo $A).code -eq 204)
$e = Appel Get "/push/etat" $null $A
Verif "appareil abonne" ($e.json.autorise -eq $true -and $e.json.appareilAbonne -eq $true)
Verif "retrait de l'autorisation" ((Appel Put "/consentements/notifications_push" @{ accorde = $false } $A).code -eq 200)
$e = Appel Get "/push/etat" $null $A
Verif "plus aucun appareil actif apres retrait" ($e.json.autorise -eq $false -and $e.json.appareilAbonne -eq $false)
Verif "retrait de l'abonnement (204)" ((Appel Post "/push/abonnements/retrait" $abo $A).code -eq 204)

Write-Host "`n--- Mes recommandations (contenus verifies seulement) ---"
$rc = Appel Get "/recommandations" $null $A
Verif "liste des recommandations" ($rc.code -eq 200)
$tous = @($rc.json)
Verif "aucune offre commerciale" (@($tous | Where-Object { $_.categorie -eq "offre_partenaire" }).Count -eq 0)
Verif "chaque fiche a une date de mise a jour et une source" (@($tous | Where-Object { -not $_.dateMiseAJour -or -not $_.sourceNom }).Count -eq 0)
Verif "liens officiels : https ou http seulement" (@($tous | Where-Object { $_.lienOfficiel -and $_.lienOfficiel -notmatch "^https?://" }).Count -eq 0)
Verif "categorie inconnue (400)" ((Appel Get "/recommandations?categorie=pirate" $null $A).code -eq 400)
Verif "filtre ville inexistante : vide ou sans ville" (@((Appel Get "/recommandations?ville=VilleInexistanteXYZ" $null $A).json | Where-Object { $_.ville }).Count -eq 0)
Verif "recherche" ((Appel Get "/recommandations?q=zzzintrouvablezzz" $null $A).json.Count -eq 0)

Write-Host "`n--- Notifications : rappel de rendez-vous (attente jusqu'a 4 minutes) ---"
Verif "compteur a 0 au depart" ((Appel Get "/notifications/compteur" $null $A).json.nonLues -eq 0)
Verif "liste vide au depart" (@((Appel Get "/notifications" $null $A).json).Count -eq 0)
Verif "lecture d'une notification inexistante (404)" ((Appel Post "/notifications/999999999/lecture" $null $A).code -eq 404)
# Rendez-vous dans 12 h + 90 s : le rappel (12 h avant) est donc planifie dans 90 s par le declencheur de la base
$quand = [DateTime]::UtcNow.AddHours(12).AddSeconds(90).ToString("yyyy-MM-ddTHH:mm:ssZ")
$rdv = Appel Post "/rendez-vous" @{ titre = "RDV test phase 8"; dateHeure = $quand } $A
Verif "rendez-vous cree" ($rdv.code -eq 201 -or $rdv.code -eq 200)
$notif = $null
for ($i = 0; $i -lt 24 -and -not $notif; $i++) {
    Start-Sleep -Seconds 10
    $notif = @((Appel Get "/notifications" $null $A).json) | Where-Object { $_.categorie -eq "rappel_rdv" } | Select-Object -First 1
}
Verif "rappel de rendez-vous recu dans l'application" ($notif -ne $null)
if ($notif) {
    Verif "statut envoyee ou echec (consultable dans les deux cas)" ($notif.statut -eq "envoyee" -or $notif.statut -eq "echec")
    Verif "notification non lue" ($notif.lue -eq $false)
    Verif "compteur = 1" ((Appel Get "/notifications/compteur" $null $A).json.nonLues -eq 1)
    Verif "B ne voit pas la notification de A" (@((Appel Get "/notifications" $null $B).json).Count -eq 0)
    Verif "lecture par B (404)" ((Appel Post "/notifications/$($notif.id)/lecture" $null $B).code -eq 404)
    $l = Appel Post "/notifications/$($notif.id)/lecture" $null $A
    Verif "marquee comme lue" ($l.code -eq 200 -and $l.json.lue -eq $true)
    Verif "compteur = 0" ((Appel Get "/notifications/compteur" $null $A).json.nonLues -eq 0)
    Verif "filtre non lues vide" (@((Appel Get "/notifications?nonLues=true" $null $A).json).Count -eq 0)
    Verif "tout marquer comme lu" ((Appel Post "/notifications/lecture" $null $A).code -eq 200)
}

if ($Long) {
    Write-Host "`n--- Rappel de medicament (attente jusqu'a 9 minutes) ---"
    $heure = [TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([DateTime]::UtcNow, "Morocco Standard Time").AddMinutes(2).ToString("HH:mm")
    $rm = Appel Post "/rappels-medicaments" @{ nomMedicament = "Medicament attente"; horaires = @($heure) } $A
    Verif "rappel cree pour $heure (heure du Maroc)" ($rm.code -eq 201)
    $nm = $null
    for ($i = 0; $i -lt 54 -and -not $nm; $i++) {
        Start-Sleep -Seconds 10
        $nm = @((Appel Get "/notifications" $null $A).json) | Where-Object { $_.categorie -eq "rappel_medicament" } | Select-Object -First 1
    }
    Verif "notification de rappel de medicament recue" ($nm -ne $null)
    if ($nm) { Verif "le texte contient le nom saisi et aucune dose" ($nm.corps -match "Medicament attente" -and $nm.corps -notmatch "mg|dose") }
    Verif "mise en pause : plus de nouvelle echeance" ((Appel Put "/rappels-medicaments/$($rm.json.id)" @{ nomMedicament = "Medicament attente"; horaires = @($heure); statut = "suspendu" } $A).code -eq 200)
}

Write-Host "`nResultat : $($script:ok) OK, $($script:ko) ECHEC"
