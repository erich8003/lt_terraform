<#
.SYNOPSIS
  Abre grafana con un port-forward temporal enlazado solo a 127.0.0.1 (no se publica ningún puerto en el clúster).
  Ctrl+C cierra el túnel.
#>
$kubeconfig = Join-Path (Split-Path -Parent $PSScriptRoot) 'infra/envs/local/kubeconfig'
$local = '3000:80'.Split(':')[0]
Write-Host "grafana en http://127.0.0.1:$local (Ctrl+C para cerrar)"
kubectl --kubeconfig $kubeconfig port-forward -n observability svc/kps-grafana 3000:80 --address 127.0.0.1
