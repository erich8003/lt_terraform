<#
.SYNOPSIS
  Verifica los prerrequisitos gratuitos para desplegar la plataforma en el PC local (FR-029).
#>
$ErrorActionPreference = 'Continue'
$ok = $true

function Test-Tool($name, $versionArgs = @('--version')) {
  $cmd = Get-Command $name -ErrorAction SilentlyContinue
  if ($cmd) {
    $v = try { (& $name @versionArgs 2>&1 | Select-Object -First 1) } catch { 'instalado' }
    Write-Host ("[OK]    {0,-10} {1}" -f $name, $v)
  } else {
    Write-Host ("[FALTA] {0,-10} instale esta herramienta (ver README)" -f $name) -ForegroundColor Red
    $script:ok = $false
  }
}

Write-Host '== Herramientas requeridas =='
Test-Tool docker
Test-Tool terraform @('version')
Test-Tool kubectl @('version', '--client')
Test-Tool kind @('version')
Test-Tool node
Test-Tool java @("-version")
Test-Tool mvn @("-v")

Write-Host "`n== Herramientas opcionales (análisis y pruebas) =="
foreach ($t in 'tflint', 'checkov', 'trivy', 'k6', 'newman', 'helm') {
  if (Get-Command $t -ErrorAction SilentlyContinue) { Write-Host "[OK]    $t" } else { Write-Host "[OPC]   $t no instalado" -ForegroundColor Yellow }
}

Write-Host "`n== Docker =="
docker info --format '{{.ServerVersion}}' 2>$null | ForEach-Object { Write-Host "[OK]    motor Docker $_" }
if ($LASTEXITCODE -ne 0) { Write-Host '[FALTA] el motor de Docker no responde; inicie Docker Desktop' -ForegroundColor Red; $ok = $false }

Write-Host "`n== Recursos del equipo =="
$ramGb = [math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB, 1)
$cpus = (Get-CimInstance Win32_ComputerSystem).NumberOfLogicalProcessors
$free = [math]::Round((Get-PSDrive -Name ((Get-Location).Drive.Name)).Free / 1GB, 1)
Write-Host "RAM: $ramGb GB, CPU lógicas: $cpus, disco libre: $free GB"
if ($ramGb -ge 15 -and $cpus -ge 6) {
  Write-Host 'Recomendado: perfil full (profile = "full").'
} elseif ($ramGb -ge 7.5) {
  Write-Host 'Recomendado: perfil reducido (profile = "reduced" en infra/envs/local/terraform.tfvars).' -ForegroundColor Yellow
} else {
  Write-Host '[FALTA] menos de 8 GB de RAM: la plataforma probablemente no se ejecute.' -ForegroundColor Red; $ok = $false
}
if ($free -lt 30) { Write-Host '[AVISO] se recomiendan 30 GB libres de disco.' -ForegroundColor Yellow }

if ($ok) { Write-Host "`nPrerrequisitos cumplidos." -ForegroundColor Green; exit 0 } else { Write-Host "`nFaltan prerrequisitos." -ForegroundColor Red; exit 1 }
