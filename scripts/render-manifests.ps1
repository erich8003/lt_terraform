<#
.SYNOPSIS
  Renderiza los manifiestos Kubernetes de cada microservicio con `helm template` en k8s/rendered/ (entregable).
  Requiere helm (gratuito: https://helm.sh).
#>
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root 'k8s/rendered'
New-Item -ItemType Directory -Force $out | Out-Null
$labels = '--set', 'labels.proyecto=lt-microservices', '--set', 'labels.entorno=local', '--set', 'labels.propietario=estudiante'
$defs = @{
  auth         = @{ egress = @() ; from = @() }
  user         = @{ egress = @() ; from = @() }
  product      = @{ egress = @() ; from = @('order') }
  order        = @{ egress = @('product'); from = @() }
  payment      = @{ egress = @() ; from = @() }
  notification = @{ egress = @() ; from = @() }
}
foreach ($name in $defs.Keys) {
  $helmArgs = @('template', $name, (Join-Path $root 'charts/microservice'), '--namespace', 'apps',
    '--set', "name=$name", '--set', "image.repository=lt/$name", '--set', "serviceAccountName=$name") + $labels
  $i = 0; foreach ($s in $defs[$name].egress) { $helmArgs += '--set', "network.egressToServices[$i]=$s"; $i++ }
  $i = 0; foreach ($s in $defs[$name].from) { $helmArgs += '--set', "network.allowIngressFromServices[$i]=$s"; $i++ }
  helm @helmArgs | Set-Content (Join-Path $out "$name.yaml") -Encoding utf8
  Write-Host "k8s/rendered/$name.yaml"
}
