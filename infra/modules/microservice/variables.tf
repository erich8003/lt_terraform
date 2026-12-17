variable "name" {
  description = "Nombre del servicio (también nombre del Service y del ServiceAccount)."
  type        = string
}

variable "namespace" {
  type = string
}

variable "chart_path" {
  description = "Ruta del chart Helm genérico."
  type        = string
}

variable "image_tag" {
  type    = string
  default = "local"
}

variable "min_replicas" {
  type    = number
  default = 2
}

variable "max_replicas" {
  type    = number
  default = 4
}

variable "cpu_target" {
  type    = number
  default = 60
}

variable "env" {
  description = "Variables de entorno no secretas."
  type        = map(string)
  default     = {}
}

variable "secret_env" {
  description = "Variables que vienen de Secrets: { name, secret, key }."
  type        = list(object({ name = string, secret = string, key = string }))
  default     = []
}

variable "allow_ingress_from_services" {
  type    = list(string)
  default = []
}

variable "egress_to_services" {
  type    = list(string)
  default = []
}

variable "tracing" {
  description = "Permite el tráfico OTLP hacia Jaeger (solo perfil full)."
  type        = bool
  default     = true
}

variable "labels" {
  type = map(string)
}
