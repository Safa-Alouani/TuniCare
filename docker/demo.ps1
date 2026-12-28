# Demonstration de Evaluation-Service a travers la Gateway (lancer d'abord : docker compose up -d --build --wait)
# Utilisation : powershell -ExecutionPolicy Bypass -File docker/demo.ps1
$ErrorActionPreference = 'Stop'
$gateway = 'http://localhost:9000'
$rabbitUser = if ($env:RABBITMQ_USERNAME) { $env:RABBITMQ_USERNAME } else { 'tunicare' }
$rabbitPassword = if ($env:RABBITMQ_PASSWORD) { $env:RABBITMQ_PASSWORD } else { 'tunicare' }
$script:failed = 0

function Get-Token($user) {
    $form = @{ grant_type = 'password'; client_id = 'tunicare-frontend'; username = $user; password = $user }
    (Invoke-RestMethod -Method Post -Uri 'http://localhost:8180/realms/tunicare/protocol/openid-connect/token' -Body $form).access_token
}

# Appelle l'API, affiche le code HTTP et le compare au code attendu
function Test-Api($label, $expected, $method, $path, $token, $body) {
    $request = @{ Method = $method; Uri = "$gateway$path"; UseBasicParsing = $true; Headers = @{} }
    if ($token) { $request.Headers.Authorization = "Bearer $token" }
    if ($body) { $request.Body = ($body | ConvertTo-Json); $request.ContentType = 'application/json' }
    $content = $null
    try {
        $response = Invoke-WebRequest @request
        $status = [int]$response.StatusCode
        $content = $response.Content
    } catch {
        if (-not $_.Exception.Response) { throw }
        $status = [int]$_.Exception.Response.StatusCode
    }
    if ($status -eq $expected) { Write-Host "[OK]    $status  $label" -ForegroundColor Green }
    else { Write-Host "[ERREUR] $status (attendu $expected)  $label" -ForegroundColor Red; $script:failed++ }
    if ($content -is [string] -and $content.StartsWith('{')) { $content | ConvertFrom-Json }
}

$patient = Get-Token 'patient1'
$other = Get-Token 'patient2'
$doctor = Get-Token 'medecin1'
$patientId = '11111111-1111-4111-8111-111111111111'
$run = Get-Date -Format 'yyyyMMddHHmmss'
$appointment = "rdv-$run"

$provider = Test-Api 'Creer un medecin (Provider-Service)' 201 Post '/api/providers' $null @{
    providerCode = "DEMO-$run"; kind = 'INDIVIDUAL'; category = 'DOCTOR'; displayName = 'Dr Demo'
    email = 'dr.demo@tunicare.local'; phone = '+21670000000'
    professionalProfile = @{ firstName = 'Demo'; lastName = 'Docteur'; licenseNumber = "LIC-$run" }
}

# Appointment-Service n'existe pas encore : on publie a sa place l'evenement "rendez-vous termine"
$event = @{ appointmentId = $appointment; patientId = $patientId; providerId = $provider.id } | ConvertTo-Json -Compress
$message = @{ routing_key = 'appointment.completed'; payload = $event; payload_encoding = 'string'
    properties = @{ content_type = 'application/json'; delivery_mode = 2 } } | ConvertTo-Json
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("${rabbitUser}:$rabbitPassword"))
$published = Invoke-RestMethod -Method Post -Uri 'http://localhost:15672/api/exchanges/%2F/mediconnect.events/publish' `
    -Headers @{ Authorization = "Basic $basic" } -ContentType 'application/json' -Body $message
Write-Host "[RabbitMQ] appointment.completed publie, recu par une file : $($published.routed)"
Start-Sleep -Seconds 3

$review = @{ appointmentId = $appointment; rating = 5; comment = 'Tres bon medecin' }
$null = Test-Api 'Creer un avis sans jeton' 401 Post '/api/evaluations' $null $review
$null = Test-Api 'Creer un avis avec un jeton falsifie' 401 Post '/api/evaluations' "$($patient)x" $review
$null = Test-Api 'Creer un avis avec le role medecin' 403 Post '/api/evaluations' $doctor $review
$null = Test-Api 'Creer un avis avec la note 9' 400 Post '/api/evaluations' $patient @{ appointmentId = $appointment; rating = 9 }
$null = Test-Api "Evaluer le rendez-vous d'un autre patient" 403 Post '/api/evaluations' $other $review
$null = Test-Api 'Rendez-vous a evaluer' 200 Get '/api/evaluations/pending' $patient
$created = Test-Api 'Creer un avis' 201 Post '/api/evaluations' $patient $review
$null = Test-Api 'Creer un deuxieme avis' 409 Post '/api/evaluations' $patient $review
$null = Test-Api "Lire l'avis" 200 Get "/api/evaluations/$($created.id)"
$null = Test-Api "Modifier l'avis" 200 Put "/api/evaluations/$($created.id)" $patient @{ rating = 4 }
$null = Test-Api "Modifier l'avis d'un autre" 403 Put "/api/evaluations/$($created.id)" $other @{ rating = 1 }
$rating = Test-Api 'Note moyenne du medecin' 200 Get "/api/evaluations/provider/$($provider.id)/rating"
Write-Host "         moyenne = $($rating.averageRating), avis = $($rating.totalReviews)"
$null = Test-Api 'Profil du medecin (Provider appelle Evaluation)' 200 Get "/api/providers/$($provider.id)/profile"
$null = Test-Api "Supprimer l'avis" 204 Delete "/api/evaluations/$($created.id)" $patient
$null = Test-Api 'Lire un avis supprime' 404 Get "/api/evaluations/$($created.id)"
$null = Test-Api 'Swagger par la Gateway' 200 Get '/evaluation-service/v3/api-docs'
$null = Test-Api 'Page Swagger par la Gateway' 200 Get '/evaluation-service/swagger-ui.html'

if ($script:failed) { Write-Host "$script:failed test(s) en erreur" -ForegroundColor Red; exit 1 }
Write-Host 'Tout fonctionne. Email recu : http://localhost:8025' -ForegroundColor Green
