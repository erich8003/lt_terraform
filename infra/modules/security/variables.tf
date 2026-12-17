variable "services" {
  description = "Nombres de los microservicios."
  type        = list(string)
}

variable "labels" {
  description = "Etiquetas estándar."
  type        = map(string)
}

variable "admin_email" {
  description = "Correo del usuario administrador de demostración."
  type        = string
}

variable "namespaces" {
  description = "Mapa de namespaces creados por el módulo cluster (fuerza dependencia)."
  type        = map(string)
}
