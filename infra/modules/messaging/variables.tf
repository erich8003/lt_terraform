variable "namespace" {
  description = "Namespace donde se despliega LocalStack."
  type        = string
}

variable "tags" {
  description = "Etiquetas estándar (proyecto, entorno, propietario) para todos los recursos."
  type        = map(string)
}

variable "max_receive_count" {
  description = "Intentos de entrega antes de enviar el mensaje a la DLQ."
  type        = number
  default     = 3
}

variable "visibility_timeout_seconds" {
  description = "Tiempo antes de reentregar un mensaje no confirmado."
  type        = number
  default     = 15
}
