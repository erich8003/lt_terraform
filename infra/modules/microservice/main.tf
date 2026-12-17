terraform {
  required_providers {
    helm = { source = "hashicorp/helm" }
  }
}

resource "helm_release" "svc" {
  name      = var.name
  namespace = var.namespace
  chart     = var.chart_path
  wait      = true
  timeout   = 600

  values = [yamlencode({
    name               = var.name
    serviceAccountName = var.name
    image              = { repository = "lt/${var.name}", tag = var.image_tag, pullPolicy = "IfNotPresent" }
    labels             = var.labels
    env                = var.env
    secretEnv          = var.secret_env
    autoscaling = {
      minReplicas      = var.min_replicas
      maxReplicas      = var.max_replicas
      cpuTargetPercent = var.cpu_target
    }
    network = {
      allowIngressFromServices = var.allow_ingress_from_services
      egressToServices         = var.egress_to_services
      tracing                  = var.tracing
    }
  })]
}
