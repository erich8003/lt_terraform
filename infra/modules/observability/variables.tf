variable "namespace" {
  type = string
}

variable "profile" {
  description = "'full' despliega Loki y Jaeger; 'reduced' los omite (equipos de 8 GB)."
  type        = string
  default     = "full"
}

variable "grafana_password" {
  type      = string
  sensitive = true
}

variable "thresholds" {
  description = "Umbrales de alarmas (FR-021)."
  type = object({
    error_rate_percent = number
    latency_p95_sec    = number
    cpu_percent        = number
    memory_percent     = number
    queue_depth        = number
    dlq_messages       = number
  })
}

variable "localstack_endpoint" {
  description = "Endpoint de LocalStack dentro del clúster (para el exportador de colas)."
  type        = string
}

variable "labels" {
  type = map(string)
}

variable "image_tag" {
  description = "Etiqueta de las imágenes locales del receptor de alertas y del exportador de colas"
  type        = string
  default     = "local"
}
