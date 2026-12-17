<#
.SYNOPSIS
  Verifica el límite de tasa del WAF/gateway: una ráfaga debe recibir algunas respuestas 429.
#>
param([string]$BaseUrl = 'https://localhost:8443', [int]$Requests = 300)
$ErrorActionPreference = 'Stop'
$codes = @{}
1..$Requests | ForEach-Object -ThrottleLimit 50 -Parallel {
  $c = & curl.exe -sk -o NUL -w '%{http_code}' "$using:BaseUrl/products"
  $c
} | ForEach-Object { $codes[$_] = 1 + [int]$codes[$_] }
$codes.GetEnumerator() | Sort-Object Name | ForEach-Object { Write-Host ("HTTP {0}: {1}" -f $_.Name, $_.Value) }
if ($codes.ContainsKey('429')) { Write-Host 'OK: el límite de tasa respondió 429' -ForegroundColor Green; exit 0 }
Write-Host 'FALLO: no se observó ningún 429' -ForegroundColor Red; exit 1
