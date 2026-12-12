# Diagnostic Lumina : teste vos cles et la base, sans jamais afficher de cle ni de mot de passe.
# Usage (depuis le dossier Lumina) :  Set-ExecutionPolicy -Scope Process Bypass ; .\diagnostic.ps1
$ErrorActionPreference = 'Continue'
$dossier = Split-Path -Parent $MyInvocation.MyCommand.Path
$fichier = Join-Path $dossier '.env.local'
if (-not (Test-Path $fichier)) { Write-Host "ERREUR : .env.local introuvable dans $dossier" -ForegroundColor Red; exit 1 }

$v = @{}
Get-Content $fichier -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') { $v[$Matches[1]] = $Matches[2].Trim().Trim('"').Trim("'") }
}
function Rempli($n) { return ($v.ContainsKey($n) -and $v[$n] -ne '') }
function Etat($ok, $texte) { if ($ok) { Write-Host "  [OK]  $texte" -ForegroundColor Green } else { Write-Host "  [!!]  $texte" -ForegroundColor Red } }

Write-Host "`n1. Variables dans .env.local (valeurs jamais affichees)"
foreach ($n in 'DB_PASSWORD','JWT_SECRET','ASSISTANT_API_KEY','ASSISTANT_API_URL','ASSISTANT_MODEL','TRANSCRIPTION_API_KEY','TRANSCRIPTION_API_URL','TRANSCRIPTION_MODEL','SEARCH_API_KEY') {
    Etat (Rempli $n) $n
}

function Appeler($url, $cle, $corps) {
    try {
        $r = Invoke-RestMethod -Uri $url -Method Post -Headers @{ Authorization = "Bearer $cle"; 'X-API-KEY' = $cle } -ContentType 'application/json; charset=utf-8' -Body ([System.Text.Encoding]::UTF8.GetBytes($corps)) -TimeoutSec 30
        return @{ code = 200; corps = $r }
    } catch {
        $code = 0; try { $code = [int]$_.Exception.Response.StatusCode } catch {}
        $msg = ''; try { $msg = $_.ErrorDetails.Message } catch {}
        if (-not $msg) { $msg = $_.Exception.Message }
        if ($msg.Length -gt 220) { $msg = $msg.Substring(0, 220) }
        return @{ code = $code; message = $msg }
    }
}

Write-Host "`n2. Assistant (chat)"
if (Rempli 'ASSISTANT_API_KEY') {
    $url = if (Rempli 'ASSISTANT_API_URL') { $v['ASSISTANT_API_URL'] } else { 'https://api.openai.com/v1/chat/completions' }
    $modele = if (Rempli 'ASSISTANT_MODEL') { $v['ASSISTANT_MODEL'] } else { 'gpt-4o-mini' }
    Write-Host "  adresse : $url   modele : $modele"
    $r = Appeler $url $v['ASSISTANT_API_KEY'] ('{"model":"' + $modele + '","max_tokens":20,"messages":[{"role":"user","content":"Dis bonjour."}]}')
    if ($r.code -eq 200) { Etat $true 'le service repond (code 200)' } else {
        Etat $false "refuse, code $($r.code) : $($r.message)"
        try {
            $liste = Invoke-RestMethod -Uri ($url -replace '/chat/completions.*$', '/models') -Headers @{ Authorization = "Bearer $($v['ASSISTANT_API_KEY'])" } -TimeoutSec 30
            $ids = @($liste.data | ForEach-Object { $_.id } | Where-Object { $_ -notmatch 'whisper|guard|tts|orpheus|playai' })
            Write-Host "  Modeles de chat accessibles avec VOTRE cle : $($ids -join ', ')" -ForegroundColor Yellow
            Write-Host "  -> mettez l'un d'eux dans ASSISTANT_MODEL (.env.local), puis relancez WildFly." -ForegroundColor Yellow
        } catch { Write-Host "  (liste des modeles indisponible)" -ForegroundColor Yellow }
    }
} else { Etat $false 'ASSISTANT_API_KEY vide : seule la reponse de secours est utilisee' }

Write-Host "`n3. Transcription (audio)"
if (Rempli 'TRANSCRIPTION_API_KEY') {
    $u = if (Rempli 'TRANSCRIPTION_API_URL') { $v['TRANSCRIPTION_API_URL'] } else { 'https://api.openai.com/v1/audio/transcriptions' }
    $modeles = $u -replace '/audio/transcriptions.*$', '/models'
    Write-Host "  adresse : $u"
    try {
        $m = Invoke-RestMethod -Uri $modeles -Headers @{ Authorization = "Bearer $($v['TRANSCRIPTION_API_KEY'])" } -TimeoutSec 30
        Etat $true 'la cle est acceptee par le service (code 200)'
        $nom = if (Rempli 'TRANSCRIPTION_MODEL') { $v['TRANSCRIPTION_MODEL'] } else { 'whisper-1' }
        $existe = @($m.data | Where-Object { $_.id -eq $nom }).Count -gt 0
        Etat $existe "modele '$nom' disponible"
    } catch {
        $code = 0; try { $code = [int]$_.Exception.Response.StatusCode } catch {}
        Etat $false "refuse, code $code (401 = cle fausse ; 404 = adresse fausse)"
    }
    Write-Host "  Rappel : la dictee demande aussi d'accepter 'transcription vocale' dans vos consentements (Parametres)."
} else { Etat $false 'TRANSCRIPTION_API_KEY vide : la dictee est indisponible' }

Write-Host "`n4. Recherche web (medecins, associations, evenements)"
if (Rempli 'SEARCH_API_KEY') {
    $r = Appeler 'https://google.serper.dev/search' $v['SEARCH_API_KEY'] '{"q":"association cancer du sein Maroc","gl":"ma","hl":"fr","num":10}'
    if ($r.code -eq 200) {
        $n = @($r.corps.organic).Count
        Etat $true "Serper repond : $n resultats pour 'association cancer du sein Maroc'"
    } else { Etat $false "refuse, code $($r.code) : $($r.message)" }
} else { Etat $false 'SEARCH_API_KEY vide : pas de medecins ni d associations venant du web' }

Write-Host "`n5. Base de donnees"
$psql = 'C:\Program Files\PostgreSQL\18\bin\psql.exe'
if ((Test-Path $psql) -and (Rempli 'DB_PASSWORD')) {
    $env:PGPASSWORD = $v['DB_PASSWORD']
    $q = "SELECT 'colonne categorie (V5) : ' || CASE WHEN EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='evenement_web' AND column_name='categorie') THEN 'OUI' ELSE 'NON -> appliquer db\V5_recherche_web_categories.sql' END;"
    & $psql -p 6789 -U lumina_app -h 127.0.0.1 -d lumina -t -A -c $q 2>&1
    & $psql -p 6789 -U lumina_app -h 127.0.0.1 -d lumina -t -A -c "SELECT 'resultats web ' || categorie || ' : ' || count(*) FROM evenement_web GROUP BY categorie ORDER BY 1;" 2>&1
    & $psql -p 6789 -U lumina_app -h 127.0.0.1 -d lumina -t -A -c "SELECT 'recherches web faites aujourd hui : ' || count(*) FROM recherche_web WHERE derniere > now() - interval '24 hours';" 2>&1
    Remove-Item Env:PGPASSWORD
} else { Write-Host "  psql ou DB_PASSWORD introuvable : etape ignoree" -ForegroundColor Yellow }

Write-Host "`nEnvoyez-moi tout ce texte (il ne contient aucune cle)."
