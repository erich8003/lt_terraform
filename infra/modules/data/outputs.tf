output "ready" {
  description = "Marcador de dependencia: PostgreSQL con bases creadas y Redis disponibles."
  value       = [kubernetes_job_v1.db_init.id, kubernetes_deployment_v1.redis.id]
}
