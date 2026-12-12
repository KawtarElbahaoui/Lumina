# Demarre WildFly avec les variables du fichier .env.local (dans le meme dossier que ce script).
# Utilisation, depuis le dossier Lumina :   .\demarrer-wildfly.ps1
$ErrorActionPreference = 'Stop'
$fichier = Join-Path $PSScriptRoot '.env.local'
if (-not (Test-Path $fichier)) {
    Write-Host "Fichier .env.local introuvable. Copiez .env.local.exemple en .env.local puis remplissez-le." -ForegroundColor Red
    exit 1
}
foreach ($ligne in Get-Content $fichier -Encoding UTF8) {
    $l = $ligne.Trim()
    if ($l -eq '' -or $l.StartsWith('#')) { continue }
    $i = $l.IndexOf('=')
    if ($i -lt 1) { continue }
    $nom = $l.Substring(0, $i).Trim()
    $valeur = $l.Substring($i + 1).Trim().Trim('"').Trim("'")
    if ($valeur -ne '') { Set-Item -Path "Env:$nom" -Value $valeur }
}
foreach ($obligatoire in 'DB_PASSWORD', 'JWT_SECRET') {
    if (-not [Environment]::GetEnvironmentVariable($obligatoire)) {
        Write-Host "$obligatoire est vide dans .env.local : renseignez-le avant de demarrer." -ForegroundColor Red
        exit 1
    }
}
$wildfly = $env:WILDFLY_HOME
if (-not $wildfly) { $wildfly = 'C:\Tools\wildfly-41.0.1.Final\wildfly' }
$demarrage = Join-Path $wildfly 'bin\standalone.bat'
if (-not (Test-Path $demarrage)) {
    Write-Host "standalone.bat introuvable : $demarrage (corrigez WILDFLY_HOME dans .env.local)" -ForegroundColor Red
    exit 1
}
# Affiche seulement quelles fonctions sont activees, jamais les valeurs
foreach ($n in 'TRANSCRIPTION_API_KEY', 'ASSISTANT_API_KEY', 'SEARCH_API_KEY') {
    $etat = if ([Environment]::GetEnvironmentVariable($n)) { 'activee' } else { 'non configuree' }
    Write-Host ("{0,-24} {1}" -f $n, $etat)
}
$smtp = if ($env:SMTP_HOST -and $env:SMTP_FROM) { 'ACTIVE (e-mail de confirmation envoye)' } else { 'NON configure (comptes actives sans e-mail)' }
Write-Host ("{0,-24} {1}" -f 'VERIFICATION E-MAIL', $smtp)
& $demarrage
