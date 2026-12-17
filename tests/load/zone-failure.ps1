<#
.SYNOPSIS
  Demuestra la tolerancia a la pérdida de una zona lógica: detiene el nodo worker de zone-b y
  comprueba que la API sigue respondiendo desde zone-a. Escribe docs/evidencias/us3-zona.txt
#>
param([Parameter(Mandatory)][string]$AdminPassword, [string]$ClusterName = 'lt-microservices', [string]$BaseUrl = 'https://localhost:8443')
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$kc = Join-Path $root 'infra/envs/local/kubeconfig'
$out = Join-Path $root 'docs/evidencias/us3-zona.txt'
$log = New-Object System.Collections.Generic.List[string]
function Log($m) { $line = "$(Get-Date -Format T)  $m"; Write-Host $line; $log.Add($line) }

$token = (Invoke-RestMethod -SkipCertificateCheck -Method Post -Uri "$BaseUrl/auth/login" -ContentType 'application/json' `
  -Body (@{ email = 'admin@lt.local'; password = $AdminPassword } | ConvertTo-Json)).access_token
$node = (kubectl --kubeconfig $kc get nodes -l 'topology.kubernetes.io/zone=zone-b,!node-role.kubernetes.io/control-plane' -o name) -replace 'node/', ''
Log "Nodo de zone-b: $node"
Log (kubectl --kubeconfig $kc get pods -n apps -o wide | Out-String)

Log "Deteniendo el nodo $node (contenedor Docker)"
docker stop $node | Out-Null
$t0 = Get-Date; $okAfter = 0; $firstFail = $null; $lastFail = $null
foreach ($i in 1..60) {
  try {
    $r = Invoke-WebRequest -SkipCertificateCheck -Uri "$BaseUrl/products" -Headers @{ Authorization = "Bearer $token" } -TimeoutSec 3
    if ($r.StatusCode -eq 200) { $okAfter++ }
  } catch { if (-not $firstFail) { $firstFail = Get-Date }; $lastFail = Get-Date }
  Start-Sleep -Seconds 2
}
$gap = if ($firstFail) { [math]::Round(($lastFail - $firstFail).TotalSeconds) } else { 0 }
Log "Respuestas 200 durante la caída de zone-b: $okAfter de 60; interrupción máxima observada: ${gap}s (objetivo < 120 s)"
Log (kubectl --kubeconfig $kc get pods -n apps -o wide | Out-String)

Log 'Restaurando el nodo'
docker start $node | Out-Null
$log | Set-Content $out -Encoding utf8
if ($gap -ge 120) { Write-Host 'FALLO: interrupción >= 2 min' -ForegroundColor Red; exit 1 }
Write-Host "Evidencia en $out" -ForegroundColor Green
