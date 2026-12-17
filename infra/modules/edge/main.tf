terraform {
  required_providers {
    helm       = { source = "hashicorp/helm" }
    kubernetes = { source = "hashicorp/kubernetes" }
    tls        = { source = "hashicorp/tls" }
  }
}

# --- Certificado TLS autofirmado para https://localhost:<puerto> -------------------------------
resource "tls_private_key" "gateway" {
  algorithm = "RSA"
  rsa_bits  = 2048
}

resource "tls_self_signed_cert" "gateway" {
  private_key_pem       = tls_private_key.gateway.private_key_pem
  validity_period_hours = 24 * 365
  allowed_uses          = ["key_encipherment", "digital_signature", "server_auth"]
  dns_names             = ["localhost"]
  ip_addresses          = ["127.0.0.1"]

  subject {
    common_name  = "localhost"
    organization = "lt-microservices (local)"
  }
}

resource "kubernetes_secret_v1" "tls" {
  metadata {
    name      = "gateway-tls"
    namespace = var.namespace
    labels    = var.labels
  }
  type = "kubernetes.io/tls"
  data = {
    "tls.crt" = tls_self_signed_cert.gateway.cert_pem
    "tls.key" = tls_private_key.gateway.private_key_pem
  }
}

# --- API Gateway: Kong OSS (DB-less) valida el JWT ANTES de enrutar ---------------------------
locals {
  # Verifica la audiencia sobre un token ya validado por el plugin jwt (que corre antes que
  # post-function). La firma, el emisor (clave del consumidor = claim iss) y exp los valida jwt.
  aud_check_lua = <<-LUA
    local header = kong.request.get_header("authorization") or ""
    local token = header:match("^[Bb]earer%s+(.+)$")
    local payload_b64 = token and token:match("^[^.]+%.([^.]+)%.")
    local function deny()
      return kong.response.exit(401, { message = "Token inválido o expirado" })
    end
    if not payload_b64 then return deny() end
    payload_b64 = payload_b64:gsub("-", "+"):gsub("_", "/")
    payload_b64 = payload_b64 .. string.rep("=", (4 - #payload_b64 % 4) % 4)
    local payload = ngx.decode_base64(payload_b64)
    if not payload then return deny() end
    -- Sin cjson (el sandbox de Kong no lo permite): búsqueda literal sobre el payload ya autenticado
    local aud_ok = payload:find('"aud":"${var.jwt_audience}"', 1, true)
      or payload:find('"aud":["${var.jwt_audience}"', 1, true)
    local iss_ok = payload:find('"iss":"${var.jwt_issuer}"', 1, true)
    if not (aud_ok and iss_ok) then return deny() end
  LUA

  kong_config = {
    _format_version = "3.0"

    consumers = [{
      username = "lt-auth"
      jwt_secrets = [{
        key            = var.jwt_issuer # el plugin jwt compara esta clave con el claim iss
        algorithm      = "RS256"
        rsa_public_key = var.jwt_public_key_pem
      }]
    }]

    plugins = [{
      name   = "rate-limiting"
      config = { minute = var.rate_limit_per_minute, policy = "local", fault_tolerant = true }
    }]

    services = concat(
      [{
        name = "auth"
        url  = "http://auth.apps.svc.cluster.local:8000"
        routes = [{
          name       = "auth-public"
          paths      = ["/auth/register", "/auth/login"]
          strip_path = false
        }]
      }],
      [for svc, paths in var.protected_services : {
        name = svc
        url  = "http://${svc}.apps.svc.cluster.local:8000"
        routes = [{
          name       = "${svc}-protected"
          paths      = paths
          strip_path = false
        }]
        plugins = [
          { name = "jwt", config = { key_claim_name = "iss", claims_to_verify = ["exp"] } },
          { name = "post-function", config = { access = [local.aud_check_lua] } },
        ]
      }]
    )
  }
}

resource "helm_release" "kong" {
  name       = "kong"
  namespace  = var.namespace
  repository = "https://charts.konghq.com"
  chart      = "kong"
  version    = "2.43.0"
  wait       = true
  timeout    = 600

  values = [yamlencode({
    fullnameOverride  = "kong"
    replicaCount      = var.replicas
    ingressController = { enabled = false }
    env = {
      database               = "off"
      nginx_worker_processes = "1"
    }
    dblessConfig = { config = yamlencode(local.kong_config) }
    proxy        = { type = "ClusterIP" }
    resources = {
      requests = { cpu = "100m", memory = "256Mi" }
      limits   = { cpu = "500m", memory = "512Mi" }
    }
  })]
}

# --- WAF: ingress-nginx + ModSecurity + OWASP CRS, TLS y límite de tasa -------------------------
resource "helm_release" "ingress_nginx" {
  name       = "ingress-nginx"
  namespace  = var.namespace
  repository = "https://kubernetes.github.io/ingress-nginx"
  chart      = "ingress-nginx"
  version    = "4.11.3"
  wait       = true
  timeout    = 600

  values = [yamlencode({
    controller = {
      replicaCount         = var.replicas
      ingressClassResource = { default = true }
      admissionWebhooks    = { enabled = false }
      service = {
        type      = "NodePort"
        nodePorts = { https = var.gateway_node_port }
      }
      config = {
        "enable-modsecurity"           = "true"
        "enable-owasp-modsecurity-crs" = "true"
        "limit-req-status-code"        = "429"
        # Con allow-snippet-annotations=false la anotación del Ingress se ignora;
        # sin esto el motor queda en DetectionOnly (detecta pero no bloquea).
        # La API usa PUT/PATCH/DELETE: el CRS solo permite GET HEAD POST OPTIONS por defecto.
        # Sin comillas simples: el valor va dentro de modsecurity_rules '...' de nginx.
        "modsecurity-snippet" = "SecRuleEngine On\nSecRequestBodyAccess On\nSecAction \"id:900200,phase:1,nolog,pass,t:none,setvar:tx.allowed_methods=GET HEAD POST OPTIONS PUT PATCH DELETE\""
      }
      extraArgs = { "default-ssl-certificate" = "${var.namespace}/gateway-tls" }
      resources = {
        requests = { cpu = "100m", memory = "128Mi" }
        limits   = { cpu = "500m", memory = "512Mi" }
      }
    }
  })]

  depends_on = [kubernetes_secret_v1.tls]
}

resource "kubernetes_ingress_v1" "gateway" {
  metadata {
    name      = "gateway"
    namespace = var.namespace
    labels    = var.labels
    annotations = {
      "nginx.ingress.kubernetes.io/enable-modsecurity"      = "true"
      "nginx.ingress.kubernetes.io/enable-owasp-core-rules" = "true"
      "nginx.ingress.kubernetes.io/limit-rps"               = tostring(var.rps_limit)
      "nginx.ingress.kubernetes.io/ssl-redirect"            = "true"
      "nginx.ingress.kubernetes.io/backend-protocol"        = "HTTP"
    }
  }
  spec {
    ingress_class_name = "nginx"
    tls {
      secret_name = kubernetes_secret_v1.tls.metadata[0].name
    }
    rule {
      http {
        path {
          path      = "/"
          path_type = "Prefix"
          backend {
            service {
              name = "kong-proxy"
              port {
                number = 80
              }
            }
          }
        }
      }
    }
  }

  depends_on = [helm_release.ingress_nginx, helm_release.kong]
}
