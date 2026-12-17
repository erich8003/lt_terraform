<#
.SYNOPSIS
  Respaldo y restauración de PostgreSQL con pg_dump / psql (FR-011).
.EXAMPLE
  scripts/backup-db.ps1 -Action backup               # crea backups/<fecha>-<base>.sql
  scripts/backup-db.ps1 -Action restore -File backups/2026-01-01-order_db.sql -Database order_db
#>
param(
  [ValidateSet('backup', 'restore')][string]$Action = 'backup',
  [string]$Database = 'order_db',
  [string]$File
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$kc = Join-Path $root 'infra/envs/local/kubeconfig'
$pw = kubectl --kubeconfig $kc get secret postgres-admin -n data -o jsonpath='{.data.POSTGRES_PASSWORD}' | ForEach-Object { [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($_)) }
if ($Action -eq 'backup') {
  $dir = Join-Path $root 'backups'; New-Item -ItemType Directory -Force $dir | Out-Null
  $file = Join-Path $dir ("{0}-{1}.sql" -f (Get-Date -Format 'yyyyMMdd-HHmmss'), $Database)
  kubectl --kubeconfig $kc exec -n data postgres-0 -- env PGPASSWORD=$pw pg_dump -U postgres -d $Database | Set-Content $file -Encoding utf8
  Write-Host "Respaldo creado: $file"
} else {
  if (-not $File) { throw 'Indique -File con el respaldo a restaurar' }
  Get-Content $File -Raw | kubectl --kubeconfig $kc exec -i -n data postgres-0 -- env PGPASSWORD=$pw psql -U postgres -d $Database
  Write-Host "Restaurado $File en $Database"
}
