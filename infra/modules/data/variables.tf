variable "namespace" {
  description = "Namespace de datos."
  type        = string
}

variable "services" {
  description = "Servicios que necesitan una base de datos propia."
  type        = list(string)
}

variable "db_passwords" {
  description = "Contraseña de base de datos por servicio."
  type        = map(string)
  sensitive   = true
}

variable "postgres_admin_password" {
  type      = string
  sensitive = true
}

variable "redis_password" {
  type      = string
  sensitive = true
}

variable "storage_size" {
  description = "Tamaño del volumen de PostgreSQL."
  type        = string
  default     = "2Gi"
}

variable "labels" {
  type = map(string)
}
