terraform {
  required_providers {
    helm       = { source = "hashicorp/helm" }
    kubernetes = { source = "hashicorp/kubernetes" }
  }
}

locals {
  full = var.profile == "full"
  t    = var.thresholds
  # Imágenes Java propias (servicios/alert-webhook y servicios/queue-exporter), cargadas en kind.
  webhook_image  = "lt/alert-webhook:${var.image_tag}"
  exporter_image = "lt/queue-exporter:${var.image_tag}"
}

# --- Receptor de alertas (notificación al operador) ---------------------------------------------
resource "kubernetes_deployment_v1" "webhook" {
  metadata {
    name      = "alert-webhook"
    namespace = var.namespace
    labels    = merge(var.labels, { "app.kubernetes.io/name" = "alert-webhook" })
  }
  spec {
    replicas = 1
    selector {
      match_labels = { "app.kubernetes.io/name" = "alert-webhook" }
    }
    template {
      metadata {
        labels = merge(var.labels, { "app.kubernetes.io/name" = "alert-webhook" })
      }
      spec {
        security_context {
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }
        container {
          name              = "webhook"
          image             = local.webhook_image
          image_pull_policy = "IfNotPresent"
          port {
            container_port = 8080
          }
          volume_mount {
            name       = "tmp"
            mount_path = "/tmp"
          }
          security_context {
            run_as_non_root            = true
            run_as_user                = 10001
            allow_privilege_escalation = false
            read_only_root_filesystem  = true
            capabilities {
              drop = ["ALL"]
            }
          }
          readiness_probe {
            tcp_socket {
              port = 8080
            }
            initial_delay_seconds = 20
            period_seconds        = 10
          }
          liveness_probe {
            tcp_socket {
              port = 8080
            }
            initial_delay_seconds = 60
            period_seconds        = 20
          }
          resources {
            requests = { cpu = "50m", memory = "160Mi" }
            limits   = { cpu = "500m", memory = "320Mi" }
          }
        }
        volume {
          name = "tmp"
          empty_dir {}
        }
      }
    }
  }
}

resource "kubernetes_service_v1" "webhook" {
  metadata {
    name      = "alert-webhook"
    namespace = var.namespace
    labels    = var.labels
  }
  spec {
    selector = { "app.kubernetes.io/name" = "alert-webhook" }
    port {
      port        = 8080
      target_port = 8080
    }
  }
}

# --- Exportador de profundidad de colas (SQS → Prometheus) --------------------------------------
resource "kubernetes_deployment_v1" "queue_exporter" {
  metadata {
    name      = "queue-exporter"
    namespace = var.namespace
    labels    = merge(var.labels, { "app.kubernetes.io/name" = "queue-exporter" })
  }
  spec {
    replicas = 1
    selector {
      match_labels = { "app.kubernetes.io/name" = "queue-exporter" }
    }
    template {
      metadata {
        labels = merge(var.labels, { "app.kubernetes.io/name" = "queue-exporter" })
      }
      spec {
        security_context {
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }
        container {
          name              = "exporter"
          image             = local.exporter_image
          image_pull_policy = "IfNotPresent"
          env {
            name  = "AWS_ENDPOINT_URL"
            value = var.localstack_endpoint
          }
          port {
            container_port = 9100
          }
          volume_mount {
            name       = "tmp"
            mount_path = "/tmp"
          }
          security_context {
            run_as_non_root            = true
            run_as_user                = 10001
            allow_privilege_escalation = false
            read_only_root_filesystem  = true
            capabilities {
              drop = ["ALL"]
            }
          }
          readiness_probe {
            tcp_socket {
              port = 9100
            }
            initial_delay_seconds = 20
            period_seconds        = 10
          }
          liveness_probe {
            tcp_socket {
              port = 9100
            }
            initial_delay_seconds = 60
            period_seconds        = 20
          }
          resources {
            requests = { cpu = "50m", memory = "160Mi" }
            limits   = { cpu = "500m", memory = "320Mi" }
          }
        }
        volume {
          name = "tmp"
          empty_dir {}
        }
      }
    }
  }
}

resource "kubernetes_service_v1" "queue_exporter" {
  metadata {
    name      = "queue-exporter"
    namespace = var.namespace
    labels    = var.labels
  }
  spec {
    selector = { "app.kubernetes.io/name" = "queue-exporter" }
    port {
      port        = 9100
      target_port = 9100
    }
  }
}


# --- Trazas: Jaeger all-in-one con OTLP (solo perfil full) ---------------------------------------
resource "kubernetes_deployment_v1" "jaeger" {
  count = local.full ? 1 : 0

  metadata {
    name      = "jaeger"
    namespace = var.namespace
    labels    = merge(var.labels, { "app.kubernetes.io/name" = "jaeger" })
  }
  spec {
    replicas = 1
    selector {
      match_labels = { "app.kubernetes.io/name" = "jaeger" }
    }
    template {
      metadata {
        labels = merge(var.labels, { "app.kubernetes.io/name" = "jaeger" })
      }
      spec {
        security_context {
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }
        container {
          name  = "jaeger"
          image = "jaegertracing/all-in-one:1.62.0"
          env {
            name  = "COLLECTOR_OTLP_ENABLED"
            value = "true"
          }
          port {
            container_port = 16686
          }
          port {
            container_port = 4318
          }
          security_context {
            allow_privilege_escalation = false
            capabilities {
              drop = ["ALL"]
            }
          }
          readiness_probe {
            tcp_socket {
              port = 16686
            }
            period_seconds = 10
          }
          liveness_probe {
            tcp_socket {
              port = 16686
            }
            initial_delay_seconds = 15
            period_seconds        = 20
          }
          resources {
            requests = { cpu = "50m", memory = "128Mi" }
            limits   = { cpu = "500m", memory = "384Mi" }
          }
        }
      }
    }
  }
}

resource "kubernetes_service_v1" "jaeger" {
  count = local.full ? 1 : 0

  metadata {
    name      = "jaeger-collector"
    namespace = var.namespace
    labels    = var.labels
  }
  spec {
    selector = { "app.kubernetes.io/name" = "jaeger" }
    port {
      name        = "otlp-http"
      port        = 4318
      target_port = 4318
    }
    port {
      name        = "ui"
      port        = 16686
      target_port = 16686
    }
  }
}

# --- Logs: Loki + Promtail (solo perfil full) -----------------------------------------------------
resource "helm_release" "loki" {
  count = local.full ? 1 : 0

  name       = "loki"
  namespace  = var.namespace
  repository = "https://grafana.github.io/helm-charts"
  chart      = "loki-stack"
  version    = "2.10.2"
  wait       = true
  timeout    = 600

  values = [yamlencode({
    # isDefault=false: el datasource predeterminado de Grafana es Prometheus; dos predeterminados
    # hacen que Grafana no arranque ("Only one datasource per organization can be marked as default").
    loki     = { enabled = true, isDefault = false, persistence = { enabled = false } }
    promtail = { enabled = true }
    grafana  = { enabled = false }
  })]
}

# --- Panel operativo (Grafana lo carga desde un ConfigMap con la etiqueta grafana_dashboard) ----
resource "kubernetes_config_map_v1" "dashboard" {
  metadata {
    name      = "dashboard-platform"
    namespace = var.namespace
    labels    = merge(var.labels, { grafana_dashboard = "1" })
  }
  data = {
    "platform.json" = file("${path.module}/dashboards/platform.json")
  }
}

# --- Prometheus + Alertmanager + Grafana -----------------------------------------------------------
resource "helm_release" "stack" {
  name       = "kps"
  namespace  = var.namespace
  repository = "https://prometheus-community.github.io/helm-charts"
  chart      = "kube-prometheus-stack"
  version    = "65.5.1"
  wait       = true
  timeout    = 900

  values = [yamlencode({
    fullnameOverride = "kps"
    grafana = {
      adminPassword = var.grafana_password
      sidecar       = { dashboards = { enabled = true, label = "grafana_dashboard", labelValue = "1" } }
      additionalDataSources = local.full ? [{
        name   = "Loki"
        type   = "loki"
        access = "proxy"
        url    = "http://loki.${var.namespace}.svc.cluster.local:3100"
        }, {
        name   = "Jaeger"
        type   = "jaeger"
        access = "proxy"
        url    = "http://jaeger-collector.${var.namespace}.svc.cluster.local:16686"
      }] : []
    }
    alertmanager = {
      config = {
        route = {
          receiver        = "webhook-local"
          group_by        = ["alertname", "service"]
          group_wait      = "10s"
          group_interval  = "30s"
          repeat_interval = "1h"
        }
        # "null": el chart enruta Watchdog/InfoInhibitor a este receptor; si falta, Alertmanager
        # rechaza la configuración y nunca arranca.
        receivers = [{ name = "null" }, {
          name = "webhook-local"
          webhook_configs = [{
            url           = "http://alert-webhook.${var.namespace}.svc.cluster.local:8080/"
            send_resolved = true
          }]
        }]
      }
    }
    prometheus = {
      prometheusSpec = {
        # Descubre ServiceMonitors y reglas de cualquier release/namespace
        serviceMonitorSelectorNilUsesHelmValues = false
        ruleSelectorNilUsesHelmValues           = false
        retention                               = "6h"
        resources = {
          requests = { cpu = "100m", memory = "400Mi" }
          limits   = { cpu = "1", memory = "1Gi" }
        }
        additionalScrapeConfigs = [{
          job_name        = "queue-exporter"
          scrape_interval = "15s"
          static_configs  = [{ targets = ["queue-exporter.${var.namespace}.svc.cluster.local:9100"] }]
        }]
      }
    }
    additionalPrometheusRulesMap = {
      platform = {
        groups = [{
          name = "plataforma"
          rules = [
            {
              alert       = "AltaTasaDeErrores5xx"
              expr        = "100 * sum by (service) (rate(http_server_requests_seconds_count{status=~\"5..\"}[2m])) / sum by (service) (rate(http_server_requests_seconds_count[2m])) > ${local.t.error_rate_percent}"
              for         = "1m"
              labels      = { severity = "critical" }
              annotations = { summary = "Más del ${local.t.error_rate_percent}% de errores 5xx en {{ $labels.service }}" }
            },
            {
              alert       = "LatenciaP95Alta"
              expr        = "histogram_quantile(0.95, sum by (le, service) (rate(http_server_requests_seconds_bucket[5m]))) > ${local.t.latency_p95_sec}"
              for         = "2m"
              labels      = { severity = "warning" }
              annotations = { summary = "Latencia p95 > ${local.t.latency_p95_sec}s en {{ $labels.service }}" }
            },
            {
              alert       = "CpuAlta"
              expr        = "100 * sum by (pod) (rate(container_cpu_usage_seconds_total{namespace=\"apps\",container!=\"\"}[2m])) / sum by (pod) (kube_pod_container_resource_limits{namespace=\"apps\",resource=\"cpu\"}) > ${local.t.cpu_percent}"
              for         = "2m"
              labels      = { severity = "warning" }
              annotations = { summary = "CPU > ${local.t.cpu_percent}% del límite en el pod {{ $labels.pod }}" }
            },
            {
              alert       = "MemoriaAlta"
              expr        = "100 * sum by (pod) (container_memory_working_set_bytes{namespace=\"apps\",container!=\"\"}) / sum by (pod) (kube_pod_container_resource_limits{namespace=\"apps\",resource=\"memory\"}) > ${local.t.memory_percent}"
              for         = "2m"
              labels      = { severity = "warning" }
              annotations = { summary = "Memoria > ${local.t.memory_percent}% del límite en el pod {{ $labels.pod }}" }
            },
            {
              alert       = "BaseDeDatosCaida"
              expr        = "kube_statefulset_status_replicas_ready{namespace=\"data\",statefulset=\"postgres\"} < 1"
              for         = "1m"
              labels      = { severity = "critical" }
              annotations = { summary = "PostgreSQL no está disponible" }
            },
            {
              alert       = "ServicioSinReplicas"
              expr        = "kube_deployment_status_replicas_available{namespace=\"apps\"} < 1"
              for         = "1m"
              labels      = { severity = "critical" }
              annotations = { summary = "El servicio {{ $labels.deployment }} no tiene réplicas disponibles" }
            },
            {
              alert       = "ColaConMuchosMensajes"
              expr        = "sqs_queue_messages{queue!~\".*-dlq\"} > ${local.t.queue_depth}"
              for         = "2m"
              labels      = { severity = "warning" }
              annotations = { summary = "La cola {{ $labels.queue }} acumula más de ${local.t.queue_depth} mensajes" }
            },
            {
              alert       = "MensajesEnDLQ"
              expr        = "sqs_queue_messages{queue=~\".*-dlq\"} >= ${local.t.dlq_messages}"
              for         = "30s"
              labels      = { severity = "critical" }
              annotations = { summary = "Hay mensajes fallidos en {{ $labels.queue }}" }
            },
          ]
        }]
      }
    }
  })]

  depends_on = [kubernetes_config_map_v1.dashboard]
}
