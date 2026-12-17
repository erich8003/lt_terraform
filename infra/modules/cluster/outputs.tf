output "kubeconfig_path" {
  description = "Ruta del kubeconfig del clúster."
  value       = kind_cluster.this.kubeconfig_path
}

output "namespaces" {
  description = "Namespaces creados."
  value       = { for k, v in kubernetes_namespace_v1.ns : k => v.metadata[0].name }
}

output "ready" {
  description = "Marcador de dependencia: el clúster, la CNI y los namespaces están listos."
  value       = helm_release.metrics_server.id
}
