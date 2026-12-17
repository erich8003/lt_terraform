terraform {
  required_providers {
    kubernetes = { source = "hashicorp/kubernetes" }
  }
}

locals {
  pg_labels    = merge(var.labels, { "app.kubernetes.io/name" = "postgres" })
  redis_labels = merge(var.labels, { "app.kubernetes.io/name" = "redis" })
}

resource "kubernetes_secret_v1" "postgres" {
  metadata {
    name      = "postgres-admin"
    namespace = var.namespace
    labels    = var.labels
  }
  data = { POSTGRES_PASSWORD = var.postgres_admin_password }
}

# --- PostgreSQL 16: instancia única con volumen persistente ------------------------------------
resource "kubernetes_stateful_set_v1" "postgres" {
  metadata {
    name      = "postgres"
    namespace = var.namespace
    labels    = local.pg_labels
  }
  spec {
    service_name = "postgres"
    replicas     = 1
    selector {
      match_labels = { "app.kubernetes.io/name" = "postgres" }
    }
    template {
      metadata {
        labels = local.pg_labels
      }
      spec {
        security_context {
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }
        container {
          name  = "postgres"
          image = "postgres:16-alpine"
          port {
            container_port = 5432
          }
          env {
            name = "POSTGRES_PASSWORD"
            value_from {
              secret_key_ref {
                name = kubernetes_secret_v1.postgres.metadata[0].name
                key  = "POSTGRES_PASSWORD"
              }
            }
          }
          env {
            name  = "PGDATA"
            value = "/var/lib/postgresql/data/pgdata"
          }
          readiness_probe {
            exec {
              command = ["pg_isready", "-U", "postgres"]
            }
            initial_delay_seconds = 5
            period_seconds        = 5
          }
          liveness_probe {
            exec {
              command = ["pg_isready", "-U", "postgres"]
            }
            initial_delay_seconds = 30
            period_seconds        = 10
          }
          # La imagen arranca como root para preparar PGDATA y luego baja a "postgres":
          # se descartan todas las capacidades salvo las necesarias para ese cambio.
          security_context {
            allow_privilege_escalation = false
            capabilities {
              drop = ["ALL"]
              add  = ["CHOWN", "DAC_OVERRIDE", "FOWNER", "SETGID", "SETUID"]
            }
          }
          resources {
            requests = { cpu = "100m", memory = "256Mi" }
            limits   = { cpu = "500m", memory = "512Mi" }
          }
          volume_mount {
            name       = "data"
            mount_path = "/var/lib/postgresql/data"
          }
        }
      }
    }
    volume_claim_template {
      metadata {
        name   = "data"
        labels = local.pg_labels
      }
      spec {
        access_modes = ["ReadWriteOnce"]
        resources {
          requests = { storage = var.storage_size }
        }
      }
    }
  }
  wait_for_rollout = true
}

resource "kubernetes_service_v1" "postgres" {
  metadata {
    name      = "postgres"
    namespace = var.namespace
    labels    = local.pg_labels
  }
  spec {
    selector = { "app.kubernetes.io/name" = "postgres" }
    port {
      port        = 5432
      target_port = 5432
    }
  }
}

# --- Job de inicialización: una base y un usuario por servicio con permisos solo sobre la suya ---
resource "kubernetes_secret_v1" "db_init" {
  metadata {
    name      = "postgres-init-passwords"
    namespace = var.namespace
    labels    = var.labels
  }
  data = { for s in var.services : "PW_${upper(s)}" => var.db_passwords[s] }
}

resource "kubernetes_config_map_v1" "db_init" {
  metadata {
    name      = "postgres-init-script"
    namespace = var.namespace
    labels    = var.labels
  }
  data = {
    "init.sh" = <<-EOT
      #!/bin/sh
      set -eu
      export PGPASSWORD="$POSTGRES_PASSWORD"
      PSQL="psql -h postgres -U postgres -v ON_ERROR_STOP=1 -tA"
      for i in $(seq 1 60); do pg_isready -h postgres -U postgres && break; sleep 2; done
      for svc in ${join(" ", var.services)}; do
        up=$(echo "$svc" | tr '[:lower:]' '[:upper:]')
        pw=$(printenv "PW_$up")
        exists=$($PSQL -c "SELECT 1 FROM pg_roles WHERE rolname='$svc'")
        if [ -z "$exists" ]; then
          $PSQL -c "CREATE ROLE \"$svc\" LOGIN PASSWORD '$pw'"
        else
          $PSQL -c "ALTER ROLE \"$svc\" PASSWORD '$pw'"
        fi
        dbexists=$($PSQL -c "SELECT 1 FROM pg_database WHERE datname='$${svc}_db'")
        if [ -z "$dbexists" ]; then
          $PSQL -c "CREATE DATABASE \"$${svc}_db\" OWNER \"$svc\""
        fi
        $PSQL -c "REVOKE ALL ON DATABASE \"$${svc}_db\" FROM PUBLIC"
        $PSQL -c "GRANT ALL ON DATABASE \"$${svc}_db\" TO \"$svc\""
      done
      echo "Bases creadas: ${join(", ", var.services)}"
    EOT
  }
}

resource "kubernetes_job_v1" "db_init" {
  metadata {
    name      = "postgres-init"
    namespace = var.namespace
    labels    = var.labels
  }
  spec {
    backoff_limit = 6
    template {
      metadata {
        labels = merge(var.labels, { "app.kubernetes.io/name" = "postgres-init" })
      }
      spec {
        restart_policy = "OnFailure"
        container {
          name    = "init"
          image   = "postgres:16-alpine"
          command = ["/bin/sh", "/scripts/init.sh"]
          env {
            name = "POSTGRES_PASSWORD"
            value_from {
              secret_key_ref {
                name = kubernetes_secret_v1.postgres.metadata[0].name
                key  = "POSTGRES_PASSWORD"
              }
            }
          }
          dynamic "env" {
            for_each = var.services
            content {
              name = "PW_${upper(env.value)}"
              value_from {
                secret_key_ref {
                  name = kubernetes_secret_v1.db_init.metadata[0].name
                  key  = "PW_${upper(env.value)}"
                }
              }
            }
          }
          volume_mount {
            name       = "script"
            mount_path = "/scripts"
          }
        }
        volume {
          name = "script"
          config_map {
            name = kubernetes_config_map_v1.db_init.metadata[0].name
          }
        }
      }
    }
  }
  wait_for_completion = true
  timeouts {
    create = "10m"
    update = "10m"
  }
  depends_on = [kubernetes_service_v1.postgres, kubernetes_stateful_set_v1.postgres]
}

# --- Redis 7: caché del catálogo --------------------------------------------------------------
resource "kubernetes_secret_v1" "redis" {
  metadata {
    name      = "redis-password"
    namespace = var.namespace
    labels    = var.labels
  }
  data = { REDIS_PASSWORD = var.redis_password }
}

resource "kubernetes_deployment_v1" "redis" {
  metadata {
    name      = "redis"
    namespace = var.namespace
    labels    = local.redis_labels
  }
  spec {
    replicas = 1
    selector {
      match_labels = { "app.kubernetes.io/name" = "redis" }
    }
    template {
      metadata {
        labels = local.redis_labels
      }
      spec {
        security_context {
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }
        container {
          name    = "redis"
          image   = "redis:7-alpine"
          command = ["sh", "-c", "exec redis-server --requirepass \"$REDIS_PASSWORD\" --save '' --appendonly no"]
          port {
            container_port = 6379
          }
          env {
            name = "REDIS_PASSWORD"
            value_from {
              secret_key_ref {
                name = kubernetes_secret_v1.redis.metadata[0].name
                key  = "REDIS_PASSWORD"
              }
            }
          }
          readiness_probe {
            tcp_socket {
              port = 6379
            }
            period_seconds = 5
          }
          liveness_probe {
            tcp_socket {
              port = 6379
            }
            initial_delay_seconds = 15
            period_seconds        = 20
          }
          security_context {
            run_as_non_root            = true
            run_as_user                = 999
            allow_privilege_escalation = false
            read_only_root_filesystem  = true # sin persistencia: no escribe en disco
            capabilities {
              drop = ["ALL"]
            }
          }
          resources {
            requests = { cpu = "50m", memory = "64Mi" }
            limits   = { cpu = "200m", memory = "128Mi" }
          }
        }
      }
    }
  }
}

resource "kubernetes_service_v1" "redis" {
  metadata {
    name      = "redis"
    namespace = var.namespace
    labels    = local.redis_labels
  }
  spec {
    selector = { "app.kubernetes.io/name" = "redis" }
    port {
      port        = 6379
      target_port = 6379
    }
  }
}
