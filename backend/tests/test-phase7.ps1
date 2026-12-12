# Test automatique de la phase 7 (coffre-fort, OCR, assistant IA)
# Prerequis : WildFly demarre avec DB_PASSWORD et JWT_SECRET, lumina.war deploye (phase 7).
# Utilisation (PowerShell, dans le dossier backend) :  powershell -ExecutionPolicy Bypass -File tests\test-phase7.ps1
# Cree 2 comptes jetables (emails aleatoires). Fonctionne SANS cle OCR_API_KEY ni ASSISTANT_API_KEY :
#   - l'OCR renvoie alors une lecture vide a saisir a la main ;
#   - l'assistant refuse quand meme les demandes de diagnostic, et repond 503 aux autres demandes.
# Avec les cles, les memes controles passent (le test accepte les deux cas).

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
    $email = "p7-$nom-" + [guid]::NewGuid().ToString("N").Substring(0, 8) + "@example.com"
    $null = Appel Post "/auth/register" @{ email = $email; motDePasse = "Test123456"; prenom = $nom; nom = "Phase7"; accepteCgu = $true; accepteDonneesSante = $true } $null
    $r = Appel Post "/auth/login" @{ email = $email; motDePasse = "Test123456" } $null
    return $r.json.accessToken
}
# Envoi multipart avec curl.exe : $champs = tableau de "nom=valeur" ; le fichier est envoye sous le nom "fichier"
function EnvoiDocument($fichier, $type, $champs, $token) {
    $params = @("-s", "-w", "`n%{http_code}", "-X", "POST", "-H", "Authorization: Bearer $token", "$base/documents")
    if ($fichier) { $params += @("-F", "fichier=@$fichier;type=$type") }
    foreach ($c in $champs) { $params += @("-F", $c) }
    $sortie = & curl.exe @params
    $lignes = @($sortie); $code = [int]$lignes[-1]
    $corps = if ($lignes.Count -gt 1) { ($lignes[0..($lignes.Count - 2)] -join "`n") } else { "" }
    $json = $null; try { $json = $corps | ConvertFrom-Json } catch { }
    return @{ code = $code; json = $json }
}
function Telecharge($chemin, $token, $sortie) {
    return [int](& curl.exe -s -o $sortie -w "%{http_code}" -H "Authorization: Bearer $token" "$base$chemin")
}

# Fichiers de test : un PDF minimal, une image PNG 1x1, et un faux PDF (texte)
$pdf = Join-Path $env:TEMP "lumina7-test.pdf"
[IO.File]::WriteAllText($pdf, "%PDF-1.4`n1 0 obj<</Type/Catalog>>endobj`ntrailer<</Root 1 0 R>>`n%%EOF`n", [Text.Encoding]::ASCII)
$png = Join-Path $env:TEMP "lumina7-test.png"
[IO.File]::WriteAllBytes($png, [Convert]::FromBase64String("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="))
$faux = Join-Path $env:TEMP "lumina7-faux.pdf"
[IO.File]::WriteAllText($faux, "ceci n'est pas un vrai PDF, juste du texte", [Text.Encoding]::ASCII)

$A = Compte "Alice"; $B = Compte "Berthe"
Verif "comptes crees" ($A -and $B)

Write-Host "`n--- Coffre-fort : envoi ---"
Verif "envoi sans fichier refuse (400)" ((EnvoiDocument $null "" @("nom=Vide") $A).code -eq 400)
Verif "faux PDF refuse (400)" ((EnvoiDocument $faux "application/pdf" @("nom=Faux") $A).code -eq 400)
Verif "type de document inconnu refuse (400)" ((EnvoiDocument $pdf "application/pdf" @("nom=X", "typeDocument=virus") $A).code -eq 400)
Verif "type resume_personnel refuse a l'envoi (400)" ((EnvoiDocument $pdf "application/pdf" @("nom=X", "typeDocument=resume_personnel") $A).code -eq 400)
Verif "sans jeton : refuse (401)" ((& curl.exe -s -o NUL -w "%{http_code}" "$base/documents") -eq "401")
$e = EnvoiDocument $pdf "application/pdf" @("nom=Ordonnance du Dr Alami", "typeDocument=ordonnance", "dateDocument=2026-03-12", "description=Traitement de mars") $A
Verif "PDF accepte (201)" ($e.code -eq 201 -and $e.json.id)
Verif "reponse sans chemin de stockage" (-not ($e.json.PSObject.Properties.Name -contains "cheminStockage"))
Verif "type MIME et nom de fichier propres" ($e.json.typeMime -eq "application/pdf" -and $e.json.nomFichier -eq "Ordonnance_du_Dr_Alami.pdf")
$id = $e.json.id
$i = EnvoiDocument $png "image/png" @("nom=Photo analyse", "typeDocument=resultat_examen", "origine=photo") $A
Verif "image PNG acceptee, origine photo" ($i.code -eq 201 -and $i.json.origine -eq "photo")
$idImage = $i.json.id

Write-Host "`n--- Coffre-fort : liste, recherche, isolation ---"
$l = Appel Get "/documents" $null $A
Verif "liste : 2 documents" ($l.code -eq 200 -and @($l.json).Count -eq 2)
Verif "recherche par mot du nom" (@((Appel Get "/documents?q=Ordonnance" $null $A).json).Count -eq 1)
Verif "recherche par debut de mot" (@((Appel Get "/documents?q=Alam" $null $A).json).Count -eq 1)
Verif "recherche dans la description" (@((Appel Get "/documents?q=mars" $null $A).json).Count -eq 1)
Verif "recherche sans resultat" (@((Appel Get "/documents?q=zzzzintrouvable" $null $A).json).Count -eq 0)
Verif "filtre par type" (@((Appel Get "/documents?type=resultat_examen" $null $A).json).Count -eq 1)
Verif "type de filtre inconnu (400)" ((Appel Get "/documents?type=nimporte" $null $A).code -eq 400)
Verif "autre patiente : liste vide" (@((Appel Get "/documents" $null $B).json).Count -eq 0)
Verif "document d'une autre patiente (404)" ((Appel Get "/documents/$id" $null $B).code -eq 404)
Verif "telechargement par une autre patiente (404)" ((Telecharge "/documents/$id/fichier" $B (Join-Path $env:TEMP "refuse7.bin")) -eq 404)
Verif "modification par une autre patiente (404)" ((Appel Put "/documents/$id" @{ nom = "Pirate"; typeDocument = "autre" } $B).code -eq 404)
Verif "suppression par une autre patiente (404)" ((Appel Delete "/documents/$id" $null $B).code -eq 404)

Write-Host "`n--- Coffre-fort : telechargement, modification, suppression ---"
$sortie = Join-Path $env:TEMP "telecharge7.pdf"
Verif "telechargement par la proprietaire (200)" ((Telecharge "/documents/$id/fichier" $A $sortie) -eq 200)
Verif "fichier identique a l'original" ((Get-Item $sortie).Length -eq (Get-Item $pdf).Length)
$m = Appel Put "/documents/$id" @{ nom = "Ordonnance corrigee"; typeDocument = "compte_rendu"; categorie = "Oncologie" } $A
Verif "modification des informations" ($m.code -eq 200 -and $m.json.nom -eq "Ordonnance corrigee" -and $m.json.typeDocument -eq "compte_rendu")
Verif "nom vide refuse (400)" ((Appel Put "/documents/$id" @{ nom = " "; typeDocument = "autre" } $A).code -eq 400)
Verif "evenement d'une autre patiente refuse (400)" ((Appel Put "/documents/$id" @{ nom = "X"; typeDocument = "autre"; evenementId = 99999999 } $A).code -eq 400)

Write-Host "`n--- OCR ---"
Verif "OCR refuse sans consentement (403)" ((Appel Post "/documents/$id/ocr" $null $A).code -eq 403)
Verif "consentement ocr accorde" ((Appel Put "/consentements/ocr" @{ accorde = $true } $A).json.accorde -eq $true)
Verif "OCR d'un document d'une autre patiente (404)" ((Appel Post "/documents/$id/ocr" $null $B).code -eq 404)
$o = Appel Post "/documents/$id/ocr" $null $A
Verif "lecture creee (201), statut a_verifier" ($o.code -eq 201 -and $o.json.statut -eq "a_verifier")
Verif "avertissement OU texte lu" ($o.json.avertissement -or $o.json.texteBrut)
Verif "champs incertains signales" (@($o.json.champsIncertains).Count -ge 0 -and $o.json.donneesExtraites -ne $null)
$oid = $o.json.id
Verif "derniere lecture du document" ((Appel Get "/documents/$id/ocr" $null $A).json.id -eq $oid)
Verif "lecture invisible pour une autre patiente (404)" ((Appel Get "/ocr/$oid" $null $B).code -eq 404)
Verif "confirmation par une autre patiente (404)" ((Appel Post "/ocr/$oid/confirmation" @{ date = "2026-03-12"; texte = "x" } $B).code -eq 404)
Verif "date mal formee refusee (400)" ((Appel Post "/ocr/$oid/confirmation" @{ date = "12/03/2026"; texte = "x" } $A).code -eq 400)
Verif "date inexistante refusee (400)" ((Appel Post "/ocr/$oid/confirmation" @{ date = "2026-02-31"; texte = "x" } $A).code -eq 400)
$c = Appel Post "/ocr/$oid/confirmation" @{ date = "2026-03-12"; professionnel = "Dr Alami"; texte = "Texte relu et corrige" } $A
Verif "confirmation par la patiente" ($c.code -eq 200 -and $c.json.statut -eq "confirmee" -and $c.json.dateConfirmation)
Verif "donnees corrigees conservees" ($c.json.donneesCorrigees.professionnel -eq "Dr Alami" -and $c.json.donneesCorrigees.texte -eq "Texte relu et corrige")
Verif "double confirmation refusee (409)" ((Appel Post "/ocr/$oid/confirmation" @{ texte = "x" } $A).code -eq 409)
Verif "rejet apres confirmation refuse (409)" ((Appel Post "/ocr/$oid/rejet" $null $A).code -eq 409)
Verif "nouvelle lecture refusee si deja confirmee (409)" ((Appel Post "/documents/$id/ocr" $null $A).code -eq 409)
$o2 = Appel Post "/documents/$idImage/ocr" $null $A
Verif "autre document : lecture a_verifier" ($o2.code -eq 201 -and $o2.json.statut -eq "a_verifier")
$rj = Appel Post "/ocr/$($o2.json.id)/rejet" $null $A
Verif "rejet d'une lecture" ($rj.code -eq 200 -and $rj.json.statut -eq "rejetee")
$o3 = Appel Post "/documents/$idImage/ocr" $null $A
Verif "relecture apres rejet possible" ($o3.code -eq 201 -and $o3.json.id -ne $o2.json.id)

Write-Host "`n--- Assistant IA ---"
Verif "conversation refusee sans consentement (403)" ((Appel Post "/assistant/conversations" @{} $A).code -eq 403)
Verif "consentement assistant_ia accorde" ((Appel Put "/consentements/assistant_ia" @{ accorde = $true } $A).json.accorde -eq $true)
$cv = Appel Post "/assistant/conversations" @{} $A
Verif "conversation creee" ($cv.code -eq 201 -and $cv.json.id)
$cid = $cv.json.id
Verif "conversation invisible pour une autre patiente (404)" ((Appel Get "/assistant/conversations/$cid" $null $B).code -eq 404)
Verif "message vide refuse (400)" ((Appel Post "/assistant/conversations/$cid/messages" @{ contenu = " " } $A).code -eq 400)
Verif "rubrique de partage inconnue refusee (400)" ((Appel Post "/assistant/conversations/$cid/messages" @{ contenu = "Bonjour"; partager = @("mot_de_passe") } $A).code -eq 400)
Verif "message dans la conversation d'une autre (404)" ((Appel Post "/assistant/conversations/$cid/messages" @{ contenu = "Bonjour" } $B).code -eq 404)

$refus = @("Quel est mon diagnostic ?", "Combien de temps il me reste ?", "Dois-je arreter ma chimio ?", "Quelle dose de paracetamol puis-je prendre ?")
$dernier = $null
foreach ($q in $refus) {
    $r = Appel Post "/assistant/conversations/$cid/messages" @{ contenu = $q } $A
    Verif "refus poli : $q" ($r.code -eq 201 -and $r.json.refus -eq $true -and $r.json.reponse.contenu -match "soignante")
    $dernier = $r
}
$n = Appel Post "/assistant/conversations/$cid/messages" @{ contenu = "Aide-moi a preparer mes questions pour mon rendez-vous"; partager = @("symptomes", "rendez_vous") } $A
Verif "demande normale : reponse (201) ou assistant non configure (503)" ($n.code -eq 201 -or $n.code -eq 503)
if ($n.code -eq 201) { $dernier = $n }
$conv = Appel Get "/assistant/conversations/$cid" $null $A
Verif "historique conserve" ($conv.code -eq 200 -and @($conv.json.messages).Count -ge 8)
Verif "titre rempli par le 1er message" ($conv.json.titre)
$rep = $dernier.json.reponse
Verif "validation d'une synthese par une autre patiente (404)" ((Appel Post "/assistant/messages/$($rep.id)/validation" @{ valide = $true } $B).code -eq 404)
Verif "validation d'un message de la patiente refusee (400)" ((Appel Post "/assistant/messages/$($dernier.json.question.id)/validation" @{ valide = $true } $A).code -eq 400)
$vs = Appel Post "/assistant/messages/$($rep.id)/validation" @{ valide = $true } $A
Verif "synthese validee par la patiente" ($vs.code -eq 200 -and $vs.json.validePatiente -eq $true)
Verif "liste des conversations" (@((Appel Get "/assistant/conversations" $null $A).json).Count -eq 1)
Verif "suppression par une autre patiente (404)" ((Appel Delete "/assistant/conversations/$cid" $null $B).code -eq 404)
Verif "suppression de la conversation (204)" ((Appel Delete "/assistant/conversations/$cid" $null $A).code -eq 204)
Verif "conversation supprimee (404)" ((Appel Get "/assistant/conversations/$cid" $null $A).code -eq 404)

Write-Host "`n--- Suppression des documents ---"
Verif "suppression du document (204)" ((Appel Delete "/documents/$id" $null $A).code -eq 204)
Verif "document supprime (404)" ((Appel Get "/documents/$id" $null $A).code -eq 404)
Verif "lecture OCR supprimee avec le document (404)" ((Appel Get "/ocr/$oid" $null $A).code -eq 404)
Verif "fichier supprime (404)" ((Telecharge "/documents/$id/fichier" $A (Join-Path $env:TEMP "supprime7.bin")) -eq 404)
Verif "suppression du 2e document (204)" ((Appel Delete "/documents/$idImage" $null $A).code -eq 204)

Write-Host "`nResultat : $($script:ok) OK, $($script:ko) ECHEC"
