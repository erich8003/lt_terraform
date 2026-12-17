<#
.SYNOPSIS
  Verifica el aislamiento de red y de datos (FR-006, FR-009, principio II):
   - Postgres, Redis, servicios y LocalStack no escuchan en el anfitrión.
   - Solo el gateway llega a los servicios; las bases no aceptan credenciales ajenas.
   - Los puertos 4566, 3000 y 16686 no escuchan salvo durante un port-forward explícito.
#>
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$kc = Join-Path $root 'infra/envs/local/kubeconfig'
$fail = 0
function Check($name, $ok) { if ($ok) { Write-Host "[OK]    $name" -ForegroundColor Green } else { Write-Host "[FALLO] $name" -ForegroundColor Red; $script:fail++ } }
function K { kubectl --kubeconfig $kc @args }

# 1) Puertos del anfitrión
foreach ($p in 4566, 3000, 16686, 5432, 6379, 8000) {
  $listen = Get-NetTCPConnection -State Listen -LocalPort $p -ErrorAction SilentlyContinue
  Check "El puerto $p no escucha en el anfitrión" (-not $listen)
}
Check 'La puerta de entrada (8443) sí escucha' ([bool](Get-NetTCPConnection -State Listen -LocalPort 8443 -ErrorAction SilentlyContinue))

# 2) Solo el gateway llega a los servicios: un pod ajeno en 'data' no alcanza a 'auth'
$out = K run netcheck --rm -i --restart=Never -n data --image=busybox:1.36 --command -- wget -q -T 4 -O- http://auth.apps.svc.cluster.local:8000/healthz 2>&1
Check "Un pod de 'data' no puede llamar a Auth (NetworkPolicy)" ($out -notmatch '"status"')

# 3) Credenciales de un servicio no abren la base de otro
$pw = K get secret user-db -n apps -o jsonpath='{.data.DATABASE_URL}' | ForEach-Object { [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($_)) }
if ($pw -match '://user:([^@]+)@') {
  $p = $Matches[1]
  $r = K exec -n data postgres-0 -- env PGPASSWORD=$p psql -h localhost -U user -d auth_db -c 'select 1' 2>&1
  Check "El usuario 'user' no puede abrir auth_db" ($r -match 'permission denied|FATAL')
  $r2 = K exec -n data postgres-0 -- env PGPASSWORD=$p psql -h localhost -U user -d user_db -c 'select 1' 2>&1
  Check "El usuario 'user' sí abre su propia base user_db" ($r2 -match '1 row')
}
if ($fail -gt 0) { Write-Host "`n$fail comprobación(es) fallaron" -ForegroundColor Red; exit 1 }
Write-Host "`nAislamiento verificado." -ForegroundColor Green
