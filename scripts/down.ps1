<#
.SYNOPSIS
  Destruye toda la plataforma local sin dejar residuos (clúster, volúmenes, estado, kubeconfig).
.PARAMETER PruneImages
  También elimina las imágenes lt/* de Docker.
#>
param(
  [string]$ClusterName = 'lt-microservices',
  [switch]$PruneImages
)
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
$tf = Join-Path $root 'infra/envs/local'
$kubeconfig = Join-Path $tf 'kubeconfig'
$pf = $null

try {
  if (Test-Path $kubeconfig) {
    Write-Host '==> terraform destroy (con port-forward temporal a LocalStack)' -ForegroundColor Cyan
    $pf = Start-Process -FilePath kubectl -PassThru -WindowStyle Hidden -ArgumentList @(
      '--kubeconfig', $kubeconfig, 'port-forward', '-n', 'messaging', 'svc/localstack', '4566:4566', '--address', '127.0.0.1')
    Start-Sleep -Seconds 5
    & terraform "-chdir=$tf" destroy -auto-approve -input=false
    if ($LASTEXITCODE -ne 0) { Write-Host 'terraform destroy falló; se elimina el clúster directamente.' -ForegroundColor Yellow }
  }
}
finally {
  if ($pf -and -not $pf.HasExited) { Stop-Process -Id $pf.Id -Force }
}

Write-Host '==> Limpieza de residuos' -ForegroundColor Cyan
if (Get-Command kind -ErrorAction SilentlyContinue) {
  if ((kind get clusters 2>$null) -contains $ClusterName) { kind delete cluster --name $ClusterName }
}
foreach ($p in 'kubeconfig', '.generated', 'terraform.tfstate', 'terraform.tfstate.backup', '.terraform') {
  $path = Join-Path $tf $p
  if (Test-Path $path) { Remove-Item $path -Recurse -Force }
}
if ($PruneImages) {
  docker images --format '{{.Repository}}:{{.Tag}}' | Where-Object { $_ -like 'lt/*' } | ForEach-Object { docker rmi -f $_ | Out-Null }
}
Write-Host 'Entorno eliminado.' -ForegroundColor Green
