variable "project" {
  description = "Nombre del proyecto (etiqueta estándar)."
  type        = string
  default     = "lt-microservices"
}

variable "environment" {
  description = "Entorno (etiqueta estándar)."
  type        = string
  default     = "local"
}

variable "owner" {
  description = "Propietario (etiqueta estándar)."
  type        = string
  default     = "estudiante"
}

variable "profile" {
  description = "Perfil de recursos: 'full' (16 GB) o 'reduced' (8 GB, sin Loki ni Jaeger)."
  type        = string
  default     = "full"
  validation {
    condition     = contains(["full", "reduced"], var.profile)
    error_message = "El perfil debe ser 'full' o 'reduced'."
  }
}

variable "cluster_name" {
  description = "Nombre del clúster kind."
  type        = string
  default     = "lt-microservices"
}

variable "kubeconfig_path" {
  description = "Archivo donde se escribe el kubeconfig del clúster kind."
  type        = string
  default     = "./kubeconfig"
}

variable "gateway_host_port" {
  description = "Puerto del anfitrión donde se publica la puerta de entrada (HTTPS)."
  type        = number
  default     = 8443
}

variable "localstack_endpoint" {
  description = "Endpoint de LocalStack visto desde el anfitrión (port-forward temporal)."
  type        = string
  default     = "http://127.0.0.1:4566"
}

variable "image_tag" {
  description = "Etiqueta de las imágenes de los microservicios cargadas en kind."
  type        = string
  default     = "local"
}

variable "min_replicas" {
  description = "Réplicas mínimas por servicio (HPA)."
  type        = number
  default     = 2
}

variable "max_replicas" {
  description = "Réplicas máximas por servicio (HPA)."
  type        = number
  default     = 4
}

variable "hpa_cpu_target" {
  description = "Porcentaje de CPU objetivo del HPA."
  type        = number
  default     = 60
}

variable "admin_email" {
  description = "Correo del usuario administrador de demostración."
  type        = string
  default     = "admin@lt.local"
}

variable "alert_thresholds" {
  description = "Umbrales de las alarmas (FR-021)."
  type = object({
    error_rate_percent = number
    latency_p95_sec    = number
    cpu_percent        = number
    memory_percent     = number
    queue_depth        = number
    dlq_messages       = number
  })
  default = {
    error_rate_percent = 5
    latency_p95_sec    = 1
    cpu_percent        = 80
    memory_percent     = 80
    queue_depth        = 100
    dlq_messages       = 1
  }
}
