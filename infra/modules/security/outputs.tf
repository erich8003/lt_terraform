output "jwt_public_key_pem" {
  description = "Clave pública JWT (la usan el gateway y los servicios)."
  value       = tls_private_key.jwt.public_key_pem
}

output "db_passwords" {
  description = "Contraseñas de base de datos por servicio."
  value       = { for k, v in random_password.db : k => v.result }
  sensitive   = true
}

output "postgres_admin_password" {
  value     = random_password.postgres_admin.result
  sensitive = true
}

output "redis_password" {
  value     = random_password.redis.result
  sensitive = true
}

output "admin_password" {
  description = "Contraseña del usuario admin de demostración."
  value       = random_password.admin_user.result
  sensitive   = true
}

output "grafana_password" {
  value     = random_password.grafana.result
  sensitive = true
}

output "ready" {
  description = "Marcador de dependencia: secretos, cuentas y políticas creados."
  value       = [for s in kubernetes_secret_v1.db_url : s.id]
}
