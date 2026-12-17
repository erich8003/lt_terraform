terraform {
  required_providers {
    kind       = { source = "tehcyx/kind" }
    kubernetes = { source = "hashicorp/kubernetes" }
    helm       = { source = "hashicorp/helm" }
    random     = { source = "hashicorp/random" }
    local      = { source = "hashicorp/local" }
  }
}

# --- Cifrado de Secrets en reposo (etcd) -----------------------------------------------------
resource "random_id" "etcd_key" {
  byte_length = 32
}

resource "local_sensitive_file" "encryption_config" {
  count    = var.etcd_encryption ? 1 : 0
  filename = "${path.root}/.generated/encryption-config.yaml"
  content = yamlencode({
    apiVersion = "apiserver.config.k8s.io/v1"
    kind       = "EncryptionConfiguration"
    resources = [{
      resources = ["secrets"]
      providers = [
        { aescbc = { keys = [{ name = "key1", secret = random_id.etcd_key.b64_std }] } },
        { identity = {} },
      ]
    }]
  })
  file_permission = "0600"
}

locals {
  # Parches kubeadm: etiquetas de zona por nodo y, opcionalmente, cifrado de etcd.
  control_plane_patches = concat(
    [yamlencode({
      kind = "InitConfiguration"
      nodeRegistration = {
        kubeletExtraArgs = { "node-labels" = "ingress-ready=true,topology.kubernetes.io/zone=zone-a" }
      }
    })],
    var.etcd_encryption ? [yamlencode({
      kind = "ClusterConfiguration"
      apiServer = {
        extraArgs = { "encryption-provider-config" = "/etc/kubernetes/enc/encryption-config.yaml" }
        extraVolumes = [{
          name      = "enc"
          hostPath  = "/etc/kubernetes/enc"
          mountPath = "/etc/kubernetes/enc"
          readOnly  = true
          pathType  = "DirectoryOrCreate"
        }]
      }
    })] : []
  )

  worker_patch = { for z in ["zone-a", "zone-b"] : z => yamlencode({
    kind = "JoinConfiguration"
    nodeRegistration = {
      kubeletExtraArgs = { "node-labels" = "topology.kubernetes.io/zone=${z}" }
    }
  }) }
}

# --- Clúster kind: 1 control-plane + 2 workers en 2 zonas lógicas ----------------------------
resource "kind_cluster" "this" {
  name            = var.cluster_name
  kubeconfig_path = var.kubeconfig_path
  # Sin CNI por defecto el nodo no queda Ready hasta instalar Calico (se espera con Helm).
  wait_for_ready = false

  kind_config {
    kind        = "Cluster"
    api_version = "kind.x-k8s.io/v1alpha4"

    networking {
      disable_default_cni = true
      pod_subnet          = "192.168.0.0/16"
    }

    node {
      role                   = "control-plane"
      kubeadm_config_patches = local.control_plane_patches

      # Único puerto publicado en el anfitrión: la puerta de entrada (solo loopback).
      extra_port_mappings {
        container_port = var.gateway_node_port
        host_port      = var.gateway_host_port
        listen_address = "127.0.0.1"
        protocol       = "TCP"
      }

      dynamic "extra_mounts" {
        for_each = var.etcd_encryption ? [1] : []
        content {
          host_path      = abspath(local_sensitive_file.encryption_config[0].filename)
          container_path = "/etc/kubernetes/enc/encryption-config.yaml"
        }
      }
    }

    node {
      role                   = "worker"
      kubeadm_config_patches = [local.worker_patch["zone-a"]]
    }

    node {
      role                   = "worker"
      kubeadm_config_patches = [local.worker_patch["zone-b"]]
    }
  }
}

# --- CNI con soporte de NetworkPolicy (kindnet no las aplica) --------------------------------
resource "helm_release" "calico" {
  name             = "calico"
  namespace        = "tigera-operator"
  create_namespace = true
  repository       = "https://docs.tigera.io/calico/charts"
  chart            = "tigera-operator"
  version          = "v3.28.2"
  wait             = true
  timeout          = 900

  values = [yamlencode({
    installation = {
      enabled = true
      calicoNetwork = {
        ipPools = [{ cidr = "192.168.0.0/16", encapsulation = "VXLAN", natOutgoing = "Enabled" }]
      }
    }
  })]

  depends_on = [kind_cluster.this]
}

# --- Métricas para el HPA ---------------------------------------------------------------------
resource "helm_release" "metrics_server" {
  name       = "metrics-server"
  namespace  = "kube-system"
  repository = "https://kubernetes-sigs.github.io/metrics-server/"
  chart      = "metrics-server"
  version    = "3.12.1"
  wait       = true
  timeout    = 600

  values = [yamlencode({
    args = ["--kubelet-insecure-tls", "--kubelet-preferred-address-types=InternalIP"]
  })]

  depends_on = [helm_release.calico]
}

# --- Namespaces (redes lógicas pública / privadas) --------------------------------------------
resource "kubernetes_namespace_v1" "ns" {
  for_each = toset(["edge", "apps", "data", "observability", "messaging"])

  metadata {
    name   = each.key
    labels = merge(var.labels, { "app.kubernetes.io/part-of" = var.labels["proyecto"] })
  }

  depends_on = [helm_release.calico]
}
