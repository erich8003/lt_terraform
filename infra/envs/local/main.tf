locals {
  labels = {
    proyecto    = var.project
    entorno     = var.environment
    propietario = var.owner
  }

  full         = var.profile == "full"
  min_replicas = local.full ? var.min_replicas : 1
  max_replicas = local.full ? var.max_replicas : 2

  aws_endpoint = "http://localstack.messaging.svc.cluster.local:4566"
  otlp         = local.full ? "http://jaeger-collector.observability.svc.cluster.local:4318" : ""

  # Colas que consume cada servicio (contracts/events.md) y relaciones de red entre servicios
  service_defs = {
    auth = {
      queue     = ""
      extra_env = {}
      extra_secrets = [
        { name = "JWT_PRIVATE_KEY", secret = "auth-jwt-private", key = "JWT_PRIVATE_KEY" },
        { name = "ADMIN_EMAIL", secret = "auth-admin", key = "ADMIN_EMAIL" },
        { name = "ADMIN_PASSWORD", secret = "auth-admin", key = "ADMIN_PASSWORD" },
      ]
      allow_from = []
      egress_to  = []
    }
    user = {
      queue         = "user-q"
      extra_env     = {}
      extra_secrets = []
      allow_from    = []
      egress_to     = []
    }
    product = {
      queue         = ""
      extra_env     = {}
      extra_secrets = [{ name = "REDIS_URL", secret = "product-redis", key = "REDIS_URL" }]
      allow_from    = ["order"]
      egress_to     = []
    }
    order = {
      queue         = "order-q"
      extra_env     = { PRODUCT_SERVICE_URL = "http://product.apps.svc.cluster.local:8000" }
      extra_secrets = []
      allow_from    = []
      egress_to     = ["product"]
    }
    payment = {
      queue         = "payment-q"
      extra_env     = {}
      extra_secrets = []
      allow_from    = []
      egress_to     = []
    }
    notification = {
      queue         = "notification-q"
      extra_env     = { RECEIPTS_BUCKET = "receipts" }
      extra_secrets = []
      allow_from    = []
      egress_to     = []
    }
  }

  services = keys(local.service_defs)
}

# --- Clúster kind de 3 nodos en 2 zonas lógicas -----------------------------------------------
module "cluster" {
  source = "../../modules/cluster"

  cluster_name      = var.cluster_name
  kubeconfig_path   = var.kubeconfig_path
  gateway_host_port = var.gateway_host_port
  labels            = local.labels
}

# --- Secretos, identidades y políticas de red ----------------------------------------------------
module "security" {
  source = "../../modules/security"

  services    = local.services
  labels      = local.labels
  admin_email = var.admin_email
  namespaces  = module.cluster.namespaces

  depends_on = [module.cluster]
}

# --- PostgreSQL (una base por servicio) y Redis ---------------------------------------------------
module "data" {
  source = "../../modules/data"

  namespace               = module.cluster.namespaces["data"]
  services                = local.services
  db_passwords            = module.security.db_passwords
  postgres_admin_password = module.security.postgres_admin_password
  redis_password          = module.security.redis_password
  labels                  = local.labels

  depends_on = [module.security]
}

# --- LocalStack: SNS, SQS (con DLQ) y S3 ----------------------------------------------------------
module "messaging" {
  source = "../../modules/messaging"

  namespace = module.cluster.namespaces["messaging"]
  tags      = local.labels

  depends_on = [module.security]
}

# --- Observabilidad: Prometheus, Alertmanager, Grafana, Loki, Jaeger ----------------------------
module "observability" {
  source = "../../modules/observability"

  namespace           = module.cluster.namespaces["observability"]
  profile             = var.profile
  grafana_password    = module.security.grafana_password
  thresholds          = var.alert_thresholds
  localstack_endpoint = local.aws_endpoint
  image_tag           = var.image_tag
  labels              = local.labels

  depends_on = [module.cluster, module.messaging]
}

# --- Borde: WAF (ingress-nginx + ModSecurity) y API Gateway (Kong con JWT) -----------------------
module "edge" {
  source = "../../modules/edge"

  namespace          = module.cluster.namespaces["edge"]
  jwt_public_key_pem = module.security.jwt_public_key_pem
  replicas           = local.full ? 2 : 1
  labels             = local.labels

  depends_on = [module.cluster]
}

# --- Microservicios -------------------------------------------------------------------------------
module "service" {
  source   = "../../modules/microservice"
  for_each = local.service_defs

  name         = each.key
  namespace    = module.cluster.namespaces["apps"]
  chart_path   = "${path.root}/../../../charts/microservice"
  image_tag    = var.image_tag
  min_replicas = local.min_replicas
  max_replicas = local.max_replicas
  cpu_target   = var.hpa_cpu_target
  labels       = local.labels
  tracing      = local.full

  allow_ingress_from_services = each.value.allow_from
  egress_to_services          = each.value.egress_to

  env = merge(
    {
      AWS_ENDPOINT_URL = local.aws_endpoint
      AWS_REGION       = "us-east-1"
      JWT_ISSUER       = "lt-auth"
      JWT_AUDIENCE     = "lt-api"
      JWT_PUBLIC_KEY   = module.security.jwt_public_key_pem
    },
    each.value.queue != "" ? { CONSUMER_QUEUE = each.value.queue } : {},
    local.otlp != "" ? { OTEL_EXPORTER_OTLP_ENDPOINT = local.otlp } : {},
    each.value.extra_env,
  )

  secret_env = concat(
    [{ name = "DATABASE_URL", secret = "${each.key}-db", key = "DATABASE_URL" }],
    each.value.extra_secrets,
  )

  depends_on = [module.security, module.data, module.messaging, module.observability, module.edge]
}
