<#
.SYNOPSIS
  Mensajería resiliente (FR-010): con Payment caído la orden no se pierde y se procesa al volver;
  los mensajes que fallan repetidamente terminan en la DLQ.
.PARAMETER AdminPassword
  Contraseña del admin (terraform output -raw admin_password).
#>
param([Parameter(Mandatory)][string]$AdminPassword, [string]$BaseUrl = 'https://localhost:8443')
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$kc = Join-Path $root 'infra/envs/local/kubeconfig'
function Api($method, $path, $body, $token) {
  $h = @{}; if ($token) { $h.Authorization = "Bearer $token" }
  Invoke-RestMethod -SkipCertificateCheck -Method $method -Uri "$BaseUrl$path" -Headers $h -ContentType 'application/json' -Body ($body | ConvertTo-Json -Depth 5 -Compress)
}
$email = "res$(Get-Date -Format 'HHmmss')@lt.local"
Api POST /auth/register @{ email = $email; password = 'Clave-segura-123'; full_name = 'Resiliencia' } | Out-Null
$user = (Api POST /auth/login @{ email = $email; password = 'Clave-segura-123' }).access_token
$admin = (Api POST /auth/login @{ email = 'admin@lt.local'; password = $AdminPassword }).access_token
$prod = Api POST /products @{ name = "Resiliencia $email"; price = 10; stock = 10 } $admin

Write-Host '1) Payment a 0 réplicas...'
kubectl --kubeconfig $kc scale deploy/payment -n apps --replicas=0 | Out-Null
kubectl --kubeconfig $kc patch hpa payment -n apps -p '{"spec":{"minReplicas":1}}' | Out-Null
$order = Api POST /orders @{ items = @(@{ product_id = $prod.id; quantity = 1 }) } $user
Start-Sleep -Seconds 5
$st = (Api GET "/orders/$($order.id)" $null $user).status
Write-Host "   estado sin Payment: $st (esperado CREATED)"
if ($st -ne 'CREATED') { throw 'La orden no debería haberse pagado sin Payment' }

Write-Host '2) Payment vuelve...'
kubectl --kubeconfig $kc scale deploy/payment -n apps --replicas=2 | Out-Null
foreach ($i in 1..40) {
  Start-Sleep -Seconds 3
  $st = (Api GET "/orders/$($order.id)" $null $user).status
  if ($st -eq 'PAID') { break }
}
Write-Host "   estado tras recuperar: $st (esperado PAID)"
if ($st -ne 'PAID') { throw 'La orden no se procesó al recuperarse Payment' }

Write-Host '3) DLQ: se envía un mensaje inválido a payment-q y se espera que termine en payment-q-dlq...'
$pf = Start-Process kubectl -PassThru -WindowStyle Hidden -ArgumentList @('--kubeconfig', $kc, 'port-forward', '-n', 'messaging', 'svc/localstack', '4566:4566', '--address', '127.0.0.1')
try {
  Start-Sleep -Seconds 4
  # Mensaje con tipo conocido pero sin datos: el manejador falla y SQS lo reintenta hasta la DLQ
  $bad = '{"event_id":"poison-1","type":"order.created","occurred_at":"now","data":{}}'
  $sqs = 'http://127.0.0.1:4566'
  $qUrl = 'http://127.0.0.1:4566/000000000000/payment-q'
  $dlqUrl = 'http://127.0.0.1:4566/000000000000/payment-q-dlq'
  Invoke-RestMethod -Method Post -Uri $sqs -ContentType 'application/x-www-form-urlencoded' -Body @{ Action = 'SendMessage'; Version = '2012-11-05'; QueueUrl = $qUrl; MessageBody = $bad } | Out-Null
  $n = 0
  foreach ($i in 1..30) {
    Start-Sleep -Seconds 5
    $n = [int]((Invoke-RestMethod -Method Post -Uri $sqs -Body "Action=GetQueueAttributes&Version=2012-11-05&QueueUrl=$dlqUrl&AttributeName.1=ApproximateNumberOfMessages" -ContentType 'application/x-www-form-urlencoded').GetQueueAttributesResponse.GetQueueAttributesResult.Attribute | Where-Object Name -eq 'ApproximateNumberOfMessages').Value
    if ([int]$n -ge 1) { break }
  }
  Write-Host "   mensajes en payment-q-dlq: $n (esperado >= 1)"
  if ([int]$n -lt 1) { throw 'El mensaje no llegó a la DLQ' }
} finally { if ($pf -and -not $pf.HasExited) { Stop-Process -Id $pf.Id -Force } }
Write-Host 'Resiliencia verificada.' -ForegroundColor Green
