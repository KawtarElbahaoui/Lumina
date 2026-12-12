# Test de "Mes recommandations" : liste unique (verifie + web), classement par zone du profil, actualisation web.
# Prerequis : WildFly demarre, lumina.war deploye (cette version), V4_evenements_web.sql applique sur la base.
# Sans SEARCH_API_KEY, l'actualisation doit repondre "non_configure" (la page marche quand meme).
# Utilisation (PowerShell, dans le dossier backend) :   powershell -ExecutionPolicy Bypass -File tests\test-recommandations.ps1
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
    $email = "rec-$nom-" + [guid]::NewGuid().ToString("N").Substring(0, 8) + "@example.com"
    $null = Appel Post "/auth/register" @{ email = $email; motDePasse = "Test123456"; prenom = $nom; nom = "Suivi"; accepteCgu = $true; accepteDonneesSante = $true } $null
    $r = Appel Post "/auth/login" @{ email = $email; motDePasse = "Test123456" } $null
    return $r.json.accessToken

$A = Compte "Alice"
Verif "compte cree" ($A -ne $null)

Write-Host "`n--- Liste ---"
$l = Appel Get "/recommandations" $null $A
Verif "liste accessible (200)" ($l.code -eq 200)
Verif "chaque element a origine et zone" (@($l.json | Where-Object { -not $_.origine -or $_.zone -eq $null }).Count -eq 0)
Verif "sans authentification : refuse" ((Appel Get "/recommandations" $null $null).code -eq 401)
Verif "categorie inconnue : 400" ((Appel Get "/recommandations?categorie=nimporte" $null $A).code -eq 400)
$assoc = Appel Get "/recommandations?categorie=association" $null $A
Verif "categorie association : aucun evenement du web" (@($assoc.json | Where-Object { $_.origine -eq "web" }).Count -eq 0)

Write-Host "`n--- Classement par zone du profil ---"
$null = Appel Put "/profil" @{ prenom = "Alice"; nom = "Rec"; ville = "Settat"; region = "Casablanca-Settat"; langue = "fr" } $A
$l2 = Appel Get "/recommandations" $null $A
Verif "liste toujours accessible apres mise a jour du profil" ($l2.code -eq 200)
Verif "tous les contenus restent affiches (aucun filtre par zone)" (@($l2.json).Count -ge @($l.json).Count)

Write-Host "`n--- Actualisation depuis le web ---"
$w = Appel Post "/recommandations/actualiser" $null $A
Verif "actualisation repond (200)" ($w.code -eq 200)
Verif "etat connu (ok, deja_a_jour, non_configure ou erreur)" (@("ok", "deja_a_jour", "non_configure", "erreur") -contains $w.json.etat)
Verif "sans authentification : refuse" ((Appel Post "/recommandations/actualiser" $null $null).code -eq 401)
Write-Host ("Etat de la recherche web : " + $w.json.etat + " (" + $w.json.ajoutes + " nouveaux)")

Write-Host "`n=== Resultat : $script:ok reussis, $script:ko echec(s) ==="
if ($script:ko -gt 0) { exit 1 }
