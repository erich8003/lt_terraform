<#
.SYNOPSIS
  Ejecuta la prueba de carga k6 (en Docker, sin instalar k6) y registra la evolución de réplicas del HPA.
  Escribe la evidencia en docs/evidencias/us3-escalado.txt
#>
param([Parameter(Mandatory)][string]$AdminPassword)
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$kc = Join-Path $root 'infra/envs/local/kubeconfig'
$out = Join-Path $root 'docs/evidencias/us3-escalado.txt'
"Prueba de carga $(Get-Date -Format s)" | Set-Content $out -Encoding utf8

$watch = Start-Job -ArgumentList $kc, $out -ScriptBlock {
  param($kc, $out)
  while ($true) {
    "$(Get-Date -Format T)  $(kubectl --kubeconfig $kc get hpa order -n apps --no-headers)" | Add-Content $out -Encoding utf8
    Start-Sleep -Seconds 10
  }
}
try {
  docker run --rm --add-host=host.docker.internal:host-gateway -v "${root}/tests/load:/scripts" grafana/k6 run `
    -e BASE_URL=https://host.docker.internal:8443 -e ADMIN_PASSWORD=$AdminPassword /scripts/orders.js 2>&1 | Tee-Object -FilePath $out -Append
  Start-Sleep -Seconds 90  # observar la reducción de réplicas
} finally {
  Stop-Job $watch; Receive-Job $watch | Out-Null; Remove-Job $watch
}
"`nRéplicas finales:" | Add-Content $out -Encoding utf8
kubectl --kubeconfig $kc get deploy order -n apps | Add-Content $out -Encoding utf8
Write-Host "Evidencia en $out"
