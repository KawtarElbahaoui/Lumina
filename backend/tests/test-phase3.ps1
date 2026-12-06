# Test automatique de la phase 3 (Profil, Symptomes, Parcours, Rendez-vous, Tableau de bord)
# Prerequis : WildFly demarre avec DB_PASSWORD et JWT_SECRET, lumina.war deploye.
# Utilisation (PowerShell, dans le dossier backend) :  .\tests\test-phase3.ps1
# Le script cree 2 comptes jetables (emails aleatoires) : test2 et test3 ne sont pas touches.

$base = "http://localhost:8080/api"
$script:ok = 0
$script:ko = 0
$inv = [System.Globalization.CultureInfo]::InvariantCulture

function Appel($methode, $chemin, $corps, $token) {
    $p = @{ Method = $methode; Uri = "$base$chemin"; UseBasicParsing = $true; ContentType = "application/json; charset=utf-8" }
    if ($corps -ne $null) { $p.Body = [System.Text.Encoding]::UTF8.GetBytes(($corps | ConvertTo-Json -Depth 5)) }
    if ($token) { $p.Headers = @{ Authorization = "Bearer $token" } }
    $code = 0
    $texte = ""
    try {
        $r = Invoke-WebRequest @p
        $code = [int]$r.StatusCode
        $texte = $r.Content
    } catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if ($resp -ne $null) {
            $code = [int]$resp.StatusCode
            $lecteur = New-Object System.IO.StreamReader($resp.GetResponseStream())
            $texte = $lecteur.ReadToEnd()
        }
    }
    $json = $null
    if ($texte) { try { $json = $texte | ConvertFrom-Json } catch { } }
    return @{ code = $code; json = $json; texte = $texte }
}

function Nb($json) { if ($json -eq $null) { return 0 } else { return @($json).Count } }

function Verif($nom, $condition) {
    if ($condition) { Write-Host "[OK]    $nom" -ForegroundColor Green; $script:ok++ }
    else { Write-Host "[ECHEC] $nom" -ForegroundColor Red; $script:ko++ }
}

function CreerCompte($email) {
    $b = @{ email = $email; motDePasse = "Test123456"; prenom = "Test"; nom = "Phase3"; accepteCgu = $true; accepteDonneesSante = $true }
    $r = Appel "POST" "/auth/register" $b $null
    if ($r.code -ne 201) { Write-Host "Inscription impossible ($($r.code)) : $($r.texte)" -ForegroundColor Red; exit 1 }
    $l = Appel "POST" "/auth/login" @{ email = $email; motDePasse = "Test123456" } $null
    if ($l.code -ne 200) { Write-Host "Connexion impossible ($($l.code)) : $($l.texte)" -ForegroundColor Red; exit 1 }
    return $l.json.accessToken
}

$s = Get-Random -Maximum 99999999
$A = CreerCompte "phase3a$s@example.com"
$B = CreerCompte "phase3b$s@example.com"
Write-Host "Comptes de test crees (A et B)." -ForegroundColor Cyan

Write-Host "`n--- Securite : aucune route sans jeton ---"
foreach ($c in @("/profil", "/symptomes", "/evenements", "/rendez-vous", "/dashboard", "/zones-corporelles")) {
    Verif "GET $c sans jeton = 401" ((Appel "GET" $c $null $null).code -eq 401)
}

Write-Host "`n--- Profil ---"
$r = Appel "GET" "/profil" $null $A
Verif "GET /profil = 200 (langue fr par defaut)" ($r.code -eq 200 -and $r.json.langue -eq "fr")
$r = Appel "PUT" "/profil" @{ prenom = "Amina"; nom = "Alaoui"; ville = "Casablanca"; region = "Casablanca-Settat"; dateNaissance = "1980-05-12"; telephone = "+212 600 000 000"; langue = "ar" } $A
Verif "PUT /profil = 200 et ville enregistree" ($r.code -eq 200 -and $r.json.ville -eq "Casablanca" -and $r.json.langue -eq "ar")
$r = Appel "GET" "/profil" $null $A
Verif "GET /profil relit les nouvelles valeurs" ($r.json.prenom -eq "Amina" -and $r.json.dateNaissance -eq "1980-05-12")
Verif "PUT /profil langue invalide = 400" ((Appel "PUT" "/profil" @{ langue = "xx" } $A).code -eq 400)
Verif "PUT /profil latitude seule = 400" ((Appel "PUT" "/profil" @{ latitude = 33.57 } $A).code -eq 400)
Verif "PUT /profil fuseau inconnu = 400" ((Appel "PUT" "/profil" @{ fuseauHoraire = "Mars/Olympus" } $A).code -eq 400)
$r = Appel "GET" "/profil" $null $B
Verif "Le profil de B n'a pas ete modifie" ($r.json.prenom -eq "Test" -and $r.json.langue -eq "fr")

Write-Host "`n--- Symptomes ---"
$r = Appel "GET" "/zones-corporelles" $null $A
Verif "12 zones corporelles" ((Nb $r.json) -eq 12)
$r = Appel "POST" "/symptomes" @{ typeSymptome = "fatigue"; intensite = 6; commentaire = "Fatigue le matin" } $A
Verif "POST symptome fatigue = 201" ($r.code -eq 201 -and $r.json.id -gt 0)
$sid = $r.json.id
Verif "POST symptome 'autre' sans typeAutre = 400" ((Appel "POST" "/symptomes" @{ typeSymptome = "autre" } $A).code -eq 400)
Verif "POST symptome intensite 11 = 400" ((Appel "POST" "/symptomes" @{ typeSymptome = "douleur"; intensite = 11 } $A).code -eq 400)
Verif "POST symptome zone 99 = 400" ((Appel "POST" "/symptomes" @{ typeSymptome = "douleur"; zoneCorporelleId = 99 } $A).code -eq 400)
Verif "POST symptome date future = 400" ((Appel "POST" "/symptomes" @{ typeSymptome = "douleur"; dateObservation = "2099-01-01T10:00:00Z" } $A).code -eq 400)
Verif "POST symptome date illisible = 400" ((Appel "POST" "/symptomes" @{ typeSymptome = "douleur"; dateObservation = "demain" } $A).code -eq 400)
$r = Appel "POST" "/symptomes" @{ typeSymptome = "douleur"; intensite = 4; zoneCorporelleId = 1; sourceSaisie = "carte_corporelle" } $A
Verif "POST symptome douleur zone 1 = 201" ($r.code -eq 201 -and $r.json.zoneCorporelleId -eq 1)
Verif "GET /symptomes = 2" ((Nb (Appel "GET" "/symptomes" $null $A).json) -eq 2)
Verif "GET /symptomes?type=douleur = 1" ((Nb (Appel "GET" "/symptomes?type=douleur" $null $A).json) -eq 1)
Verif "GET /symptomes?du=mauvais = 400" ((Appel "GET" "/symptomes?du=mauvais" $null $A).code -eq 400)
$r = Appel "PUT" "/symptomes/$sid" @{ typeSymptome = "fatigue"; intensite = 3 } $A
Verif "PUT symptome = 200 et intensite 3" ($r.code -eq 200 -and $r.json.intensite -eq 3)
Write-Host "  Isolation entre patientes (A possede le symptome $sid) :" -ForegroundColor Cyan
Verif "B ne voit aucun symptome" ((Nb (Appel "GET" "/symptomes" $null $B).json) -eq 0)
Verif "B GET symptome de A = 404" ((Appel "GET" "/symptomes/$sid" $null $B).code -eq 404)
Verif "B PUT symptome de A = 404" ((Appel "PUT" "/symptomes/$sid" @{ typeSymptome = "fatigue" } $B).code -eq 404)
Verif "B DELETE symptome de A = 404" ((Appel "DELETE" "/symptomes/$sid" $null $B).code -eq 404)
Verif "A DELETE son symptome = 204" ((Appel "DELETE" "/symptomes/$sid" $null $A).code -eq 204)
Verif "A GET symptome supprime = 404" ((Appel "GET" "/symptomes/$sid" $null $A).code -eq 404)

Write-Host "`n--- Parcours ---"
$futur = (Get-Date).AddDays(7).ToString("yyyy-MM-dd", $inv)
$passe = (Get-Date).AddDays(-30).ToString("yyyy-MM-dd", $inv)
$r = Appel "POST" "/evenements" @{ type = "examen"; dateEvenement = $futur; titre = "Mammographie de controle" } $A
Verif "POST evenement futur = 201, statut a_venir" ($r.code -eq 201 -and $r.json.statut -eq "a_venir")
$eidFutur = $r.json.id
$r = Appel "POST" "/evenements" @{ type = "consultation"; dateEvenement = $passe; titre = "Premiere consultation"; description = "Avec le Dr X" } $A
Verif "POST evenement passe = 201, statut passe" ($r.code -eq 201 -and $r.json.statut -eq "passe")
Verif "POST evenement type invalide = 400" ((Appel "POST" "/evenements" @{ type = "voyage"; dateEvenement = $futur; titre = "x" } $A).code -eq 400)
Verif "POST evenement sans titre = 400" ((Appel "POST" "/evenements" @{ type = "autre"; dateEvenement = $futur } $A).code -eq 400)
$r = Appel "GET" "/evenements" $null $A
Verif "GET /evenements : 2 evenements, le plus ancien d'abord" ((Nb $r.json) -eq 2 -and $r.json[0].statut -eq "passe")
Verif "GET /evenements?statut=a_venir = 1" ((Nb (Appel "GET" "/evenements?statut=a_venir" $null $A).json) -eq 1)
$r = Appel "PUT" "/evenements/$eidFutur" @{ type = "examen"; dateEvenement = $futur; titre = "Mammographie (modifiee)" } $A
Verif "PUT evenement = 200" ($r.code -eq 200 -and $r.json.titre -like "*modifiee*")
Verif "B ne voit aucun evenement" ((Nb (Appel "GET" "/evenements" $null $B).json) -eq 0)
Verif "B GET evenement de A = 404" ((Appel "GET" "/evenements/$eidFutur" $null $B).code -eq 404)
Verif "B DELETE evenement de A = 404" ((Appel "DELETE" "/evenements/$eidFutur" $null $B).code -eq 404)

Write-Host "`n--- Rendez-vous ---"
$dans3j = (Get-Date).AddDays(3).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ", $inv)
$r = Appel "POST" "/rendez-vous" @{ titre = "Consultation oncologie"; dateHeure = $dans3j; lieu = "Clinique Al Madina"; professionnel = "Dr Y"; specialite = "Oncologie"; evenementId = $eidFutur } $A
Verif "POST rendez-vous = 201, statut prevu, rappel actif" ($r.code -eq 201 -and $r.json.statut -eq "prevu" -and $r.json.rappelActif -eq $true)
$rid = $r.json.id
Verif "POST rendez-vous sans date = 400" ((Appel "POST" "/rendez-vous" @{ titre = "x" } $A).code -eq 400)
Verif "POST rendez-vous statut invalide = 400" ((Appel "POST" "/rendez-vous" @{ titre = "x"; dateHeure = $dans3j; statut = "bof" } $A).code -eq 400)
Verif "B ne peut pas lier l'evenement de A = 400" ((Appel "POST" "/rendez-vous" @{ titre = "x"; dateHeure = $dans3j; evenementId = $eidFutur } $B).code -eq 400)
Verif "GET /rendez-vous?aVenir=true = 1" ((Nb (Appel "GET" "/rendez-vous?aVenir=true" $null $A).json) -eq 1)
Verif "B ne voit aucun rendez-vous" ((Nb (Appel "GET" "/rendez-vous" $null $B).json) -eq 0)
Verif "B GET rendez-vous de A = 404" ((Appel "GET" "/rendez-vous/$rid" $null $B).code -eq 404)
Verif "B PUT rendez-vous de A = 404" ((Appel "PUT" "/rendez-vous/$rid" @{ titre = "x"; dateHeure = $dans3j } $B).code -eq 404)
Verif "B DELETE rendez-vous de A = 404" ((Appel "DELETE" "/rendez-vous/$rid" $null $B).code -eq 404)

Write-Host "`n--- Tableau de bord (avant annulation) ---"
Appel "POST" "/symptomes" @{ typeSymptome = "sommeil"; intensite = 8 } $A | Out-Null
$d = Appel "GET" "/dashboard" $null $A
Verif "GET /dashboard = 200" ($d.code -eq 200)
Verif "dashboard : prenom de la patiente" ($d.json.patiente.prenom -eq "Amina")
Verif "dashboard : 1 prochain rendez-vous" ((Nb $d.json.prochainsRendezVous) -eq 1)
Verif "dashboard : 2 symptomes sur 7 jours, intensite moyenne 6" ($d.json.symptomes7Jours.nombre -eq 2 -and $d.json.symptomes7Jours.intensiteMoyenne -eq 6)
Verif "dashboard : prochain evenement present" ($d.json.prochainEvenement.id -eq $eidFutur)
Verif "dashboard : dernier evenement = passe" ($d.json.dernierEvenement.statut -eq "passe")
Verif "dashboard : message de motivation present" (-not [string]::IsNullOrEmpty($d.json.messageMotivation))
$db = Appel "GET" "/dashboard" $null $B
Verif "dashboard de B vide (aucune donnee de A)" ($db.code -eq 200 -and (Nb $db.json.prochainsRendezVous) -eq 0 -and $db.json.symptomes7Jours.nombre -eq 0 -and $db.json.prochainEvenement -eq $null)

Write-Host "`n--- Rendez-vous : modification et suppression ---"
$r = Appel "PUT" "/rendez-vous/$rid" @{ titre = "Consultation oncologie"; dateHeure = $dans3j; statut = "annule" } $A
Verif "PUT rendez-vous statut annule = 200" ($r.code -eq 200 -and $r.json.statut -eq "annule")
Verif "GET /rendez-vous?aVenir=true = 0 apres annulation" ((Nb (Appel "GET" "/rendez-vous?aVenir=true" $null $A).json) -eq 0)
Verif "A DELETE son rendez-vous = 204" ((Appel "DELETE" "/rendez-vous/$rid" $null $A).code -eq 204)
Verif "A DELETE son evenement = 204" ((Appel "DELETE" "/evenements/$eidFutur" $null $A).code -eq 204)

Write-Host ""
if ($script:ko -eq 0) { Write-Host "RESULTAT : $($script:ok) tests OK, aucun echec. Phase 3 validee." -ForegroundColor Green }
else { Write-Host "RESULTAT : $($script:ok) OK, $($script:ko) ECHEC(S). Copiez-moi les lignes [ECHEC]." -ForegroundColor Red }
