output "ready" {
  description = "Marcador de dependencia: WAF y gateway desplegados."
  value       = kubernetes_ingress_v1.gateway.id
}

output "certificate_pem" {
  description = "Certificado autofirmado del gateway (para confiar en él en Postman o curl --cacert)."
  value       = tls_self_signed_cert.gateway.cert_pem
}
