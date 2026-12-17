variable "cluster_name" {
  description = "Nombre del clúster kind."
  type        = string
}

variable "kubeconfig_path" {
  description = "Archivo donde kind escribe el kubeconfig."
  type        = string
}

variable "gateway_host_port" {
  description = "Puerto del anfitrión (127.0.0.1) donde se publica la puerta de entrada HTTPS."
  type        = number
}

variable "gateway_node_port" {
  description = "NodePort del ingress-nginx al que apunta el mapeo de puerto de kind."
  type        = number
  default     = 30443
}

variable "etcd_encryption" {
  description = "Cifra los Secrets de Kubernetes en reposo (etcd) con EncryptionConfiguration."
  type        = bool
  default     = true
}

variable "labels" {
  description = "Etiquetas estándar (proyecto, entorno, propietario)."
  type        = map(string)
}
