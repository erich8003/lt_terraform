output "ready" {
  description = "Marcador de dependencia: pila de observabilidad desplegada (CRDs de Prometheus disponibles)."
  value       = helm_release.stack.id
}
