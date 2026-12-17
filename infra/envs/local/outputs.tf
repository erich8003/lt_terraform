output "gateway_url" {
  description = "URL de la puerta de entrada (WAF + API Gateway)."
  value       = "https://localhost:${var.gateway_host_port}"
}

output "admin_email" {
  description = "Usuario administrador de demostración."
  value       = var.admin_email
}

output "admin_password" {
  description = "Contraseña del administrador de demostración (terraform output -raw admin_password)."
  value       = module.security.admin_password
  sensitive   = true
}

output "grafana_password" {
  description = "Contraseña de Grafana (usuario admin)."
  value       = module.security.grafana_password
  sensitive   = true
}

output "gateway_certificate_pem" {
  description = "Certificado autofirmado del gateway."
  value       = module.edge.certificate_pem
}

output "kubeconfig_path" {
  value = module.cluster.kubeconfig_path
}
