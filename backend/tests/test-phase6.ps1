# Test automatique de la phase 6 (journal vocal, carte corporelle, consultations, resume PDF)
# Prerequis : WildFly demarre avec DB_PASSWORD et JWT_SECRET, lumina.war deploye (phase 6).
# Utilisation (PowerShell, dans le dossier backend) :  .\tests\test-phase6.ps1
# Cree 2 comptes jetables (emails aleatoires). Fonctionne SANS cle de transcription (saisie manuelle).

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
    $email = "p6-$nom-" + [guid]::NewGuid().ToString("N").Substring(0, 8) + "@example.com"
    $null = Appel Post "/auth/register" @{ email = $email; motDePasse = "Test123456"; prenom = $nom; nom = "Phase6"; accepteCgu = $true; accepteDonneesSante = $true } $null
    $r = Appel Post "/auth/login" @{ email = $email; motDePasse = "Test123456" } $null
    return $r.json.accessToken
}
# Fichier WAV valide d'une seconde de silence
function NouveauWav() {
    $chemin = Join-Path $env:TEMP "lumina-test.wav"
    $n = 16000; $ms = New-Object System.IO.MemoryStream; $w = New-Object System.IO.BinaryWriter($ms)
    $w.Write([Text.Encoding]::ASCII.GetBytes("RIFF")); $w.Write([int](36 + $n * 2)); $w.Write([Text.Encoding]::ASCII.GetBytes("WAVEfmt "))
    $w.Write([int]16); $w.Write([int16]1); $w.Write([int16]1); $w.Write([int]16000); $w.Write([int]32000); $w.Write([int16]2); $w.Write([int16]16)
    $w.Write([Text.Encoding]::ASCII.GetBytes("data")); $w.Write([int]($n * 2)); $w.Write((New-Object byte[] ($n * 2)))
    $w.Flush(); [IO.File]::WriteAllBytes($chemin, $ms.ToArray()); return $chemin
}
function EnvoiAudio($fichier, $token) {
    $sortie = & curl.exe -s -w "`n%{http_code}" -X POST -H "Authorization: Bearer $token" -F "audio=@$fichier;type=audio/wav" -F "langue=fr" -F "dureeSecondes=1" "$base/notes-vocales"
    $lignes = @($sortie); $code = [int]$lignes[-1]; $corps = ($lignes[0..($lignes.Count - 2)] -join "`n")
    $json = $null; try { $json = $corps | ConvertFrom-Json } catch { }
    return @{ code = $code; json = $json }
}

$A = Compte "Alice"; $B = Compte "Berthe"
Verif "comptes crees" ($A -and $B)

Write-Host "`n--- Consentement et journal vocal ---"
$wav = NouveauWav
Verif "audio refuse sans consentement (403)" ((EnvoiAudio $wav $A).code -eq 403)
Verif "consentement accorde" ((Appel Put "/consentements/transcription_vocale" @{ accorde = $true } $A).json.accorde -eq $true)
Verif "cgu non modifiable (400)" ((Appel Put "/consentements/cgu" @{ accorde = $false } $A).code -eq 400)
$e = EnvoiAudio $wav $A
Verif "audio accepte (201), note en_attente" ($e.code -eq 201 -and $e.json.statut -eq "en_attente")
Verif "avertissement OU transcription presente" ($e.json.avertissement -or $e.json.transcriptionBrute)
$id = $e.json.id
$txt = [IO.Path]::Combine($env:TEMP, "faux.wav"); [IO.File]::WriteAllText($txt, "ceci n'est pas de l'audio du tout")
Verif "faux fichier audio refuse (400)" ((EnvoiAudio $txt $A).code -eq 400)
Verif "note invisible pour une autre patiente (404)" ((Appel Get "/notes-vocales/$id" $null $B).code -eq 404)
Verif "validation avec texte vide refusee (400)" ((Appel Post "/notes-vocales/$id/validation" @{ transcription = "  " } $A).code -eq 400)
$v = Appel Post "/notes-vocales/$id/validation" @{ transcription = "Fatigue forte ce matin"; langue = "fr"; symptome = @{ typeSymptome = "fatigue"; intensite = 7; zoneCorporelleId = 3 } } $A
Verif "note validee + entree de suivi creee" ($v.code -eq 200 -and $v.json.statut -eq "validee" -and $v.json.symptomeId)
Verif "validation deux fois refusee (409)" ((Appel Post "/notes-vocales/$id/validation" @{ transcription = "x" } $A).code -eq 409)
$s = Appel Get "/symptomes/$($v.json.symptomeId)" $null $A
Verif "entree de suivi source vocal" ($s.json.sourceSaisie -eq "vocal")

Write-Host "`n--- Carte corporelle ---"
$r = Appel Post "/symptomes" @{ typeSymptome = "douleur"; intensite = 6; zoneCorporelleId = 1; sourceSaisie = "carte_corporelle"; commentaire = "tiraillement" } $A
Verif "ressenti ajoute sur la zone 1" ($r.code -eq 201)
$c = Appel Get "/carte-corporelle/resume" $null $A
Verif "12 zones renvoyees" (@($c.json).Count -eq 12)
Verif "zone 1 : 1 ressenti" ((@($c.json) | Where-Object { $_.zoneId -eq 1 }).nombre -eq 1)
Verif "autre patiente : zone 1 vide" ((@((Appel Get "/carte-corporelle/resume" $null $B).json) | Where-Object { $_.zoneId -eq 1 }).nombre -eq 0)
Verif "ressentis de la zone 1" (@((Appel Get "/carte-corporelle/zones/1/symptomes" $null $A).json).Count -eq 1)
Verif "zone inconnue (404)" ((Appel Get "/carte-corporelle/zones/99/symptomes" $null $A).code -eq 404)

Write-Host "`n--- Preparation de consultation ---"
$date = (Get-Date).AddDays(10).ToString("yyyy-MM-ddTHH:mm:ssZ")
$rdv = Appel Post "/rendez-vous" @{ titre = "Consultation de suivi"; dateHeure = $date; lieu = "Casablanca"; professionnel = "Dr Test" } $A
$rid = $rdv.json.id
Verif "rendez-vous cree" ($rdv.code -eq 201)
Verif "notes enregistrees" ((Appel Put "/consultations/$rid/notes" @{ notesPersonnelles = "Parler de la fatigue" } $A).json.notesPersonnelles -eq "Parler de la fatigue")
$q = Appel Post "/consultations/$rid/questions" @{ texte = "Que faire contre la fatigue ?" } $A
Verif "question ajoutee" ($q.code -eq 201)
Verif "question vide refusee (400)" ((Appel Post "/consultations/$rid/questions" @{ texte = " " } $A).code -eq 400)
Verif "question cochee abordee" ((Appel Put "/consultations/$rid/questions/$($q.json.id)" @{ abordee = $true } $A).json.abordee -eq $true)
$l = Appel Get "/consultations/$rid" $null $A
Verif "fiche : 1 question + symptomes recents" (@($l.json.questions).Count -eq 1 -and @($l.json.symptomesRecents).Count -ge 1)
Verif "fiche d'une autre patiente (404)" ((Appel Get "/consultations/$rid" $null $B).code -eq 404)
Verif "question d'une autre patiente (404)" ((Appel Delete "/consultations/$rid/questions/$($q.json.id)" $null $B).code -eq 404)
Verif "liste des consultations" (@((Appel Get "/consultations" $null $A).json).Count -ge 1)

Write-Host "`n--- Resume PDF (necessite OpenPDF dans le .war) ---"
$du = (Get-Date).AddDays(-30).ToString("yyyy-MM-dd"); $au = (Get-Date).AddDays(30).ToString("yyyy-MM-dd")
Verif "consultation sans rendezVousId refusee (400)" ((Appel Post "/resumes/apercu" @{ periodeDebut = $du; periodeFin = $au; rubriques = @("consultation") } $A).code -eq 400)
$ap = Appel Post "/resumes/apercu" @{ periodeDebut = $du; periodeFin = $au; rubriques = @("parcours", "symptomes", "consultation"); rendezVousId = $rid } $A
Verif "apercu cree" ($ap.code -eq 201 -and $ap.json.statut -eq "apercu")
$rsid = $ap.json.id
$f = Join-Path $env:TEMP "apercu6.pdf"
& curl.exe -s -o $f -H "Authorization: Bearer $A" "$base/resumes/$rsid/apercu"
Verif "apercu = vrai PDF" (((Get-Content $f -Encoding Byte -TotalCount 4) -join ",") -eq "37,80,68,70")
Verif "PDF valide pas disponible avant validation (409)" ((Appel Get "/resumes/$rsid/pdf" $null $A).code -eq 409)
Verif "apercu d'une autre patiente (404)" ((Appel Get "/resumes/$rsid" $null $B).code -eq 404)
$val = Appel Post "/resumes/$rsid/validation" $null $A
Verif "resume valide, range dans le coffre-fort" ($val.code -eq 200 -and $val.json.statut -eq "valide" -and $val.json.documentId)
$f2 = Join-Path $env:TEMP "final6.pdf"
& curl.exe -s -o $f2 -H "Authorization: Bearer $A" "$base/resumes/$rsid/pdf"
Verif "PDF final telechargeable" (((Get-Content $f2 -Encoding Byte -TotalCount 4) -join ",") -eq "37,80,68,70")
Verif "suppression d'un resume valide refusee (409)" ((Appel Delete "/resumes/$rsid" $null $A).code -eq 409)
Write-Host "`nPDF a regarder : $f2"

Write-Host "`nResultat : $($script:ok) OK, $($script:ko) ECHEC"
