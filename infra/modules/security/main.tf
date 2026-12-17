terraform {
  required_providers {
    kubernetes = { source = "hashicorp/kubernetes" }
    random     = { source = "hashicorp/random" }
    tls        = { source = "hashicorp/tls" }
  }
}

locals {
  apps = var.namespaces["apps"]
  data = var.namespaces["data"]
  msg  = var.namespaces["messaging"]
}

# --- Secretos generados (nunca en código ni en variables en claro) -------------------------------
resource "random_password" "db" {
  for_each = toset(var.services)
  length   = 24
  special  = false
}

resource "random_password" "redis" {
  length  = 24
  special = false
}

resource "random_password" "postgres_admin" {
  length  = 24
  special = false
}

resource "random_password" "admin_user" {
  length  = 20
  special = false
}

resource "random_password" "grafana" {
  length  = 16
  special = false
}

# --- Par de claves JWT RS256: la privada solo la ve Auth; la pública la ven gateway y servicios --
resource "tls_private_key" "jwt" {
  algorithm = "RSA"
  rsa_bits  = 2048
}

resource "kubernetes_secret_v1" "jwt_private" {
  metadata {
    name      = "auth-jwt-private"
    namespace = local.apps
    labels    = var.labels
  }
  data = { JWT_PRIVATE_KEY = tls_private_key.jwt.private_key_pem_pkcs8 }
}

resource "kubernetes_secret_v1" "admin" {
  metadata {
    name      = "auth-admin"
    namespace = local.apps
    labels    = var.labels
  }
  data = {
    ADMIN_EMAIL    = var.admin_email
    ADMIN_PASSWORD = random_password.admin_user.result
  }
}

# Una base y un usuario por servicio (FR-009). La URL es el único dato que ve cada servicio.
resource "kubernetes_secret_v1" "db_url" {
  for_each = toset(var.services)

  metadata {
    name      = "${each.key}-db"
    namespace = local.apps
    labels    = var.labels
  }
  data = {
    DATABASE_URL = "postgresql://${each.key}:${random_password.db[each.key].result}@postgres.data.svc.cluster.local:5432/${each.key}_db"
  }
}

resource "kubernetes_secret_v1" "redis_url" {
  metadata {
    name      = "product-redis"
    namespace = local.apps
    labels    = var.labels
  }
  data = { REDIS_URL = "redis://:${random_password.redis.result}@redis.data.svc.cluster.local:6379/0" }
}

# --- Identidad por servicio: ServiceAccount sin token (no usan la API de Kubernetes → sin RBAC) --
resource "kubernetes_service_account_v1" "svc" {
  for_each = toset(var.services)

  metadata {
    name      = each.key
    namespace = local.apps
    labels    = var.labels
  }
  automount_service_account_token = false
}

# --- NetworkPolicy: denegación por defecto (equivalente a security groups) -----------------------
resource "kubernetes_network_policy_v1" "default_deny" {
  for_each = { apps = local.apps, data = local.data }

  metadata {
    name      = "default-deny-all"
    namespace = each.value
    labels    = var.labels
  }
  spec {
    pod_selector {}
    policy_types = ["Ingress", "Egress"]
  }
}

resource "kubernetes_network_policy_v1" "allow_dns" {
  for_each = { apps = local.apps, data = local.data, messaging = local.msg }

  metadata {
    name      = "allow-dns"
    namespace = each.value
    labels    = var.labels
  }
  spec {
    pod_selector {}
    policy_types = ["Egress"]
    egress {
      to {
        namespace_selector {
          match_labels = { "kubernetes.io/metadata.name" = "kube-system" }
        }
      }
      ports {
        port     = 53
        protocol = "UDP"
      }
      ports {
        port     = 53
        protocol = "TCP"
      }
    }
  }
}

# data: solo apps puede hablar con Postgres y Redis; los pods de data se hablan entre sí.
resource "kubernetes_network_policy_v1" "data_from_apps" {
  metadata {
    name      = "allow-apps-to-data"
    namespace = local.data
    labels    = var.labels
  }
  spec {
    pod_selector {}
    policy_types = ["Ingress"]
    ingress {
      from {
        namespace_selector {
          match_labels = { "kubernetes.io/metadata.name" = "apps" }
        }
      }
      ports {
        port     = 5432
        protocol = "TCP"
      }
      ports {
        port     = 6379
        protocol = "TCP"
      }
    }
    ingress {
      from {
        pod_selector {}
      }
    }
  }
}

resource "kubernetes_network_policy_v1" "data_internal_egress" {
  metadata {
    name      = "allow-data-internal-egress"
    namespace = local.data
    labels    = var.labels
  }
  spec {
    pod_selector {}
    policy_types = ["Egress"]
    egress {
      to {
        pod_selector {}
      }
    }
  }
}

# messaging: solo apps (y el propio namespace) puede usar LocalStack (4566).
resource "kubernetes_network_policy_v1" "messaging_ingress" {
  metadata {
    name      = "allow-apps-to-localstack"
    namespace = local.msg
    labels    = var.labels
  }
  spec {
    pod_selector {}
    policy_types = ["Ingress"]
    ingress {
      from {
        namespace_selector {
          match_labels = { "kubernetes.io/metadata.name" = "apps" }
        }
      }
      from {
        namespace_selector {
          match_labels = { "kubernetes.io/metadata.name" = "observability" }
        }
      }
      from {
        pod_selector {}
      }
      ports {
        port     = 4566
        protocol = "TCP"
      }
    }
  }
}
