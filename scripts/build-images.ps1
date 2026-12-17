<#
.SYNOPSIS
  Compila los microservicios Java con Maven (incluye sus pruebas), construye las imágenes y las carga en kind.
.PARAMETER ClusterName
  Nombre del clúster kind (por defecto lt-microservices).
.PARAMETER NoLoad
  Solo construye; no carga en kind (útil antes de crear el clúster).
.PARAMETER NoBuild
  Solo carga imágenes ya construidas.
.PARAMETER SkipTests
  Omite las pruebas unitarias al compilar.
#>
param(
  [string]$ClusterName = 'lt-microservices',
  [string]$Tag = 'local',
  [switch]$NoLoad,
  [switch]$NoBuild,
  [switch]$SkipTests
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$ctx = Join-Path $root 'services'
$images = 'auth', 'user', 'product', 'order', 'payment', 'notification', 'alert-webhook', 'queue-exporter'

if (-not $NoBuild) {
  Write-Host '==> Compilando con Maven (JDK 21)'
  $mvnArgs = @('-B', '-ntp', '-q', '-f', (Join-Path $ctx 'pom.xml'), 'package')
  if ($SkipTests) { $mvnArgs += '-DskipTests' }
  & mvn @mvnArgs
  if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación o las pruebas de Maven' }

  foreach ($s in $images) {
    Write-Host "==> Construyendo lt/${s}:$Tag"
    docker build -f (Join-Path $ctx 'Dockerfile') --build-arg "MODULE=$s" -t "lt/${s}:$Tag" $ctx
    if ($LASTEXITCODE -ne 0) { throw "Falló la imagen $s" }
  }
}

if (-not $NoLoad) {
  foreach ($s in $images) {
    Write-Host "==> Cargando lt/${s}:$Tag en kind ($ClusterName)"
    kind load docker-image "lt/${s}:$Tag" --name $ClusterName
    if ($LASTEXITCODE -ne 0) { throw "Falló la carga de $s en kind" }
  }
}
Write-Host 'Imágenes listas.' -ForegroundColor Green
