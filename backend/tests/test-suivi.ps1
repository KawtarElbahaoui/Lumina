# Test automatique de "Mon suivi" evolue : declarations en cours/terminees, analyse par periode, extraction vocale,
# notifications (documents, reglage du rappel des non lues) et isolation entre patientes.
# Prerequis : WildFly demarre, lumina.war deploye (cette version), V3_suivi_notifications.sql applique sur la base.
# Utilisation (PowerShell, dans le dossier backend) :   powershell -ExecutionPolicy Bypass -File tests\test-suivi.ps1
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
    $email = "s9-$nom-" + [guid]::NewGuid().ToString("N").Substring(0, 8) + "@example.com"
    $null = Appel Post "/auth/register" @{ email = $email; motDePasse = "Test123456"; prenom = $nom; nom = "Suivi"; accepteCgu = $true; accepteDonneesSante = $true } $null
    $r = Appel Post "/auth/login" @{ email = $email; motDePasse = "Test123456" } $null
    return $r.json.accessToken
}
function Il($jours) { return (Get-Date).ToUniversalTime().AddDays(-$jours).ToString("yyyy-MM-ddTHH:mm:ssZ") }
function Jour($jours) { return (Get-Date).AddDays(-$jours).ToString("yyyy-MM-dd") }

$A = Compte "Alice"; $B = Compte "Berthe"
Verif "comptes crees" ($A -and $B)

Write-Host "`n--- Declarations : etat en cours / termine ---"
$s1 = Appel Post "/symptomes" @{ typeSymptome = "fatigue"; intensite = 6; dateObservation = (Il 1); enCours = $true; dureeMinutes = 2880; zoneCorporelleId = 6 } $A
Verif "creation d'un symptome en cours (201)" ($s1.code -eq 201 -and $s1.json.enCours -eq $true)
$s2 = Appel Post "/symptomes" @{ typeSymptome = "douleur"; intensite = 4; dateObservation = (Il 2); zoneCorporelleId = 1 } $A
Verif "par defaut : termine" ($s2.code -eq 201 -and $s2.json.enCours -eq $false)
$null = Appel Post "/symptomes" @{ typeSymptome = "fatigue"; intensite = 8; dateObservation = (Il 3) } $A
$null = Appel Post "/symptomes" @{ typeSymptome = "fatigue"; intensite = 5; dateObservation = (Il 4) } $A
$null = Appel Post "/symptomes" @{ typeSymptome = "sommeil"; dateObservation = (Il 5) } $A
$u = Appel Put "/symptomes/$($s1.json.id)" @{ typeSymptome = "fatigue"; intensite = 6; dateObservation = (Il 1); enCours = $false } $A
Verif "modification : le symptome devient termine" ($u.code -eq 200 -and $u.json.enCours -eq $false)
Verif "intensite 11 refusee (400)" ((Appel Post "/symptomes" @{ typeSymptome = "fatigue"; intensite = 11 } $A).code -eq 400)
Verif "date dans le futur refusee (400)" ((Appel Post "/symptomes" @{ typeSymptome = "fatigue"; dateObservation = (Get-Date).ToUniversalTime().AddDays(3).ToString("yyyy-MM-ddTHH:mm:ssZ") } $A).code -eq 400)

Write-Host "`n--- Analyse du suivi (periode) ---"
$an = Appel Get "/suivi/analyse?du=$(Jour 6)&au=$(Jour 0)" $null $A
Verif "analyse 7 jours (200)" ($an.code -eq 200)
Verif "total = 5 declarations" ($an.json.stats.total -eq 5)
Verif "3 types distincts" ($an.json.stats.typesDistincts -eq 3)
Verif "intensite moyenne = 5.75 (4 valeurs : 6, 4, 8, 5)" ([math]::Abs($an.json.stats.intensiteMoyenne - 5.75) -lt 0.01)
Verif "fatigue recurrente (3 jours differents)" ($an.json.stats.recurrents -eq 1)
Verif "repartition : fatigue 60 %" ((@($an.json.repartition) | Where-Object { $_.type -eq "fatigue" }).pourcentage -eq 60)
Verif "5 cartes : tendance, frequents, regularite, conseil, action" ((@($an.json.cartes) | ForEach-Object { $_.id }) -join "," -eq "tendance,frequents,regularite,conseil,action")
Verif "carte regularite : recurrence detectee" ((@($an.json.cartes) | Where-Object { $_.id -eq "regularite" }).cle -eq "avec_recurrence")
Verif "carte action : boutons proposes" (@((@($an.json.cartes) | Where-Object { $_.id -eq "action" }).actions).Count -ge 3)
Verif "aucun mot de diagnostic dans la reponse" ($an.texte -notmatch "diagnostic|maladie|traitement|prescri")
$court = Appel Get "/suivi/analyse?du=$(Jour 0)&au=$(Jour 0)" $null $A
Verif "periode d'un jour : pas assez de donnees -> message 'insuffisant'" ((@($court.json.cartes) | Where-Object { $_.id -eq "tendance" }).cle -eq "insuffisant")
Verif "periode inversee (400)" ((Appel Get "/suivi/analyse?du=$(Jour 0)&au=$(Jour 5)" $null $A).code -eq 400)
Verif "periode trop longue (400)" ((Appel Get "/suivi/analyse?du=2020-01-01&au=2026-01-01" $null $A).code -eq 400)
Verif "date mal formee (400)" ((Appel Get "/suivi/analyse?du=hier" $null $A).code -eq 400)
$vide = Appel Get "/suivi/analyse?du=$(Jour 6)&au=$(Jour 0)" $null $B
Verif "B ne voit pas les donnees de A (0 declaration)" ($vide.code -eq 200 -and $vide.json.stats.total -eq 0)
Verif "B : carte conseil 'commencer'" ((@($vide.json.cartes) | Where-Object { $_.id -eq "conseil" }).cle -eq "commencer")
Verif "sans jeton (401)" ((Appel Get "/suivi/analyse" $null $null).code -eq 401)

Write-Host "`n--- Extraction vocale (propositions, rien n'est enregistre) ---"
$avant = @((Appel Get "/symptomes" $null $A).json).Count
$e = Appel Post "/suivi/extraction" @{ texte = "Hier j'ai eu une grande fatigue, 6 sur 10. J'ai aussi mal au bras gauche depuis 2 jours, intensité 4." } $A
Verif "extraction (200)" ($e.code -eq 200)
$f = @($e.json) | Where-Object { $_.typeSymptome -eq "fatigue" }
$d = @($e.json) | Where-Object { $_.typeSymptome -eq "douleur" }
Verif "fatigue reperee avec intensite 6" ($f.intensite -eq 6)
Verif "date 'hier' reconnue" ($f.dateObservation -like "*T12:00")
Verif "douleur : intensite 4, 2 jours, en cours, bras gauche (zone 6)" ($d.intensite -eq 4 -and $d.dureeMinutes -eq 2880 -and $d.enCours -eq $true -and $d.zoneCorporelleId -eq 6)
Verif "l'extraction n'enregistre rien" (@((Appel Get "/symptomes" $null $A).json).Count -eq $avant)
Verif "texte sans symptome : liste vide" (@((Appel Post "/suivi/extraction" @{ texte = "Il fait beau aujourd'hui." } $A).json).Count -eq 0)
Verif "texte vide (400)" ((Appel Post "/suivi/extraction" @{ texte = " " } $A).code -eq 400)
Verif "sans jeton (401)" ((Appel Post "/suivi/extraction" @{ texte = "fatigue" } $null).code -eq 401)

Write-Host "`n--- Notifications : categories, reglage du rappel, isolation ---"
$r = Appel Get "/notifications/reglage" $null $A
Verif "reglage par defaut : 3 jours, 2 rappels" ($r.code -eq 200 -and $r.json.delaiJours -eq 3 -and $r.json.maxRappels -eq 2)
$r = Appel Put "/notifications/reglage" @{ delaiJours = 5; maxRappels = 1 } $A
Verif "reglage modifie" ($r.code -eq 200 -and $r.json.delaiJours -eq 5 -and $r.json.maxRappels -eq 1)
Verif "reglage conserve" ((Appel Get "/notifications/reglage" $null $A).json.delaiJours -eq 5)
Verif "reglage de B inchange" ((Appel Get "/notifications/reglage" $null $B).json.delaiJours -eq 3)
Verif "delai 0 refuse (400)" ((Appel Put "/notifications/reglage" @{ delaiJours = 0; maxRappels = 1 } $A).code -eq 400)
Verif "delai 31 refuse (400)" ((Appel Put "/notifications/reglage" @{ delaiJours = 31; maxRappels = 1 } $A).code -eq 400)
Verif "6 rappels refuses (400)" ((Appel Put "/notifications/reglage" @{ delaiJours = 3; maxRappels = 6 } $A).code -eq 400)
Verif "reglage incomplet (400)" ((Appel Put "/notifications/reglage" @{ delaiJours = 3 } $A).code -eq 400)

$pdf = Join-Path $env:TEMP "lumina9-test.pdf"
[IO.File]::WriteAllText($pdf, "%PDF-1.4`n1 0 obj<</Type/Catalog>>endobj`ntrailer<</Root 1 0 R>>`n%%EOF`n", [Text.Encoding]::ASCII)
$sortie = & curl.exe -s -w "`n%{http_code}" -X POST -H "Authorization: Bearer $A" -F "fichier=@$pdf;type=application/pdf" -F "nom=Document de test" -F "typeDocument=autre" "$base/documents"
Verif "document envoye (201)" ([int](@($sortie)[-1]) -eq 201)
$n = Appel Get "/notifications?limit=50" $null $A
$nd = @($n.json) | Where-Object { $_.categorie -eq "document" }
Verif "une notification 'Nouveau document' est creee" ($nd -ne $null -and $nd.lue -eq $false)
Verif "elle a un lien interne /documents/..." ($nd.lien -like "/documents/*")
Verif "aucun rappel envoye pour une notification toute neuve" ($nd.nombreRappels -eq 0)
Verif "B ne voit pas la notification de A" (@((Appel Get "/notifications" $null $B).json).Count -eq 0)
Verif "compteur de non lues de A = 1 au moins" ((Appel Get "/notifications/compteur" $null $A).json.nonLues -ge 1)
$lecture = Appel Post "/notifications/$($nd.id)/lecture" $null $B
Verif "B ne peut pas marquer la notification de A (404)" ($lecture.code -eq 404)
Verif "afficher la liste ne marque rien comme lu" ((@((Appel Get "/notifications" $null $A).json) | Where-Object { $_.id -eq $nd.id }).lue -eq $false)
$lecture = Appel Post "/notifications/$($nd.id)/lecture" $null $A
Verif "marquer comme lue (200)" ($lecture.code -eq 200 -and $lecture.json.lue -eq $true)
Verif "tout marquer comme lu (200)" ((Appel Post "/notifications/lecture" $null $A).code -eq 200)
Verif "compteur remis a 0" ((Appel Get "/notifications/compteur" $null $A).json.nonLues -eq 0)

Write-Host "`n--- Resultat ---"
Write-Host "$script:ok OK, $script:ko ECHEC" -ForegroundColor $(if ($script:ko -eq 0) { "Green" } else { "Red" })
Write-Host "Le rappel automatique des non lues se verifie a part (voir README-SUIVI.md, etape 'Rappel apres N jours')."
