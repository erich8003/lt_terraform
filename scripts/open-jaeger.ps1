<#
.SYNOPSIS
  Abre jaeger con un port-forward temporal enlazado solo a 127.0.0.1 (no se publica ningún puerto en el clúster).
  Ctrl+C cierra el túnel.
#>
$kubeconfig = Join-Path (Split-Path -Parent $PSScriptRoot) 'infra/envs/local/kubeconfig'
$local = '16686:16686'.Split(':')[0]
Write-Host "jaeger en http://127.0.0.1:$local (Ctrl+C para cerrar)"
kubectl --kubeconfig $kubeconfig port-forward -n observability svc/jaeger-collector 16686:16686 --address 127.0.0.1
