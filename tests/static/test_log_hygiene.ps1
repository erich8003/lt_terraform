<#
.SYNOPSIS
  Verifica que los logs de los servicios no contienen tokens, contraseñas ni datos de pago (FR-022).
#>
param([Parameter(Mandatory)][string]$AdminPassword)
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$kc = Join-Path $root 'infra/envs/local/kubeconfig'
$fail = 0
$patterns = @('eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.', 'Bearer\s+[A-Za-z0-9._-]{20,}', 'password"?\s*[:=]\s*"?[^\s"\[]', [regex]::Escape($AdminPassword), 'card_number|cvv')
foreach ($svc in 'auth', 'user', 'product', 'order', 'payment', 'notification') {
  $logs = kubectl --kubeconfig $kc logs -n apps -l "app.kubernetes.io/name=$svc" --tail=2000 --all-containers 2>&1 | Out-String
  foreach ($p in $patterns) {
    if ($logs -match $p) { Write-Host "[FALLO] $svc contiene el patrón: $p" -ForegroundColor Red; $fail++ }
  }
  Write-Host "[OK]    logs de $svc revisados ($($logs.Length) caracteres)"
}
if ($fail) { exit 1 }
Write-Host 'Higiene de logs verificada.' -ForegroundColor Green
