<#
.SYNOPSIS
  Despliega toda la plataforma en el PC local (kind + Terraform). Idempotente.
.DESCRIPTION
  Etapas (los providers kubernetes/helm/aws dependen del clúster y de LocalStack):
    1. Construye las imágenes.
    2. terraform apply -target del clúster kind.
    3. Carga las imágenes en kind.
    4. terraform apply del clúster completo y de LocalStack.
    5. Abre un port-forward TEMPORAL a LocalStack (127.0.0.1:4566) y aplica el resto.
.PARAMETER Profile
  full (16 GB) o reduced (8 GB, sin Loki ni Jaeger).
#>
param(
  [ValidateSet('full', 'reduced')][string]$Profile = 'full',
  [string]$ClusterName = 'lt-microservices'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$tf = Join-Path $root 'infra/envs/local'
$kubeconfig = Join-Path $tf 'kubeconfig'
$sw = [Diagnostics.Stopwatch]::StartNew()
$pf = $null

function Invoke-Tf {
  param([string[]]$TfArgs)
  & terraform "-chdir=$tf" @TfArgs
  if ($LASTEXITCODE -ne 0) { throw "terraform $($TfArgs -join ' ') falló" }
}

try {
  Write-Host '==> 1/5 Construyendo imágenes' -ForegroundColor Cyan
  & (Join-Path $PSScriptRoot 'build-images.ps1') -ClusterName $ClusterName -NoLoad

  Write-Host '==> 2/5 Creando el clúster kind' -ForegroundColor Cyan
  Invoke-Tf @('init', '-input=false')
  Invoke-Tf @('apply', '-auto-approve', '-input=false', "-var=profile=$Profile", '-target=module.cluster.kind_cluster.this')

  Write-Host '==> 3/5 Cargando imágenes en kind' -ForegroundColor Cyan
  & (Join-Path $PSScriptRoot 'build-images.ps1') -ClusterName $ClusterName -NoBuild

  Write-Host '==> 4/5 CNI, namespaces y LocalStack' -ForegroundColor Cyan
  Invoke-Tf @('apply', '-auto-approve', '-input=false', "-var=profile=$Profile", '-target=module.cluster', '-target=module.messaging.helm_release.localstack')

  Write-Host '==> 5/5 Plataforma completa (port-forward temporal a LocalStack en 127.0.0.1:4566)' -ForegroundColor Cyan
  $pf = Start-Process -FilePath kubectl -PassThru -WindowStyle Hidden -ArgumentList @(
    '--kubeconfig', $kubeconfig, 'port-forward', '-n', 'messaging', 'svc/localstack', '4566:4566', '--address', '127.0.0.1')
  $ready = $false
  foreach ($i in 1..60) {
    try { Invoke-RestMethod 'http://127.0.0.1:4566/_localstack/health' -TimeoutSec 2 | Out-Null; $ready = $true; break } catch { Start-Sleep -Seconds 2 }
  }
  if (-not $ready) { throw 'LocalStack no responde en 127.0.0.1:4566' }
  Invoke-Tf @('apply', '-auto-approve', '-input=false', "-var=profile=$Profile")
}
finally {
  if ($pf -and -not $pf.HasExited) { Stop-Process -Id $pf.Id -Force }   # el port-forward es temporal
}

$url = & terraform "-chdir=$tf" output -raw gateway_url
$admin = & terraform "-chdir=$tf" output -raw admin_email
Write-Host "`nPlataforma lista en $([math]::Round($sw.Elapsed.TotalMinutes,1)) min." -ForegroundColor Green
Write-Host "  API:        $url   (certificado autofirmado: use -k en curl o desactive la verificación SSL en Postman)"
Write-Host "  Admin:      $admin   (contraseña: terraform -chdir=infra/envs/local output -raw admin_password)"
Write-Host "  Grafana:    scripts/open-grafana.ps1   |   Jaeger: scripts/open-jaeger.ps1"
