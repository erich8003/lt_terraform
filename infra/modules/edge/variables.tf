variable "namespace" {
  description = "Namespace del borde (WAF y API Gateway)."
  type        = string
}

variable "jwt_public_key_pem" {
  description = "Clave pública con la que Kong valida la firma RS256."
  type        = string
}

variable "jwt_issuer" {
  type    = string
  default = "lt-auth"
}

variable "jwt_audience" {
  type    = string
  default = "lt-api"
}

variable "gateway_node_port" {
  description = "NodePort HTTPS de ingress-nginx (debe coincidir con el mapeo de kind)."
  type        = number
  default     = 30443
}

variable "replicas" {
  description = "Réplicas del gateway y del WAF."
  type        = number
  default     = 2
}

variable "rate_limit_per_minute" {
  description = "Peticiones por minuto permitidas por cliente en Kong."
  type        = number
  default     = 600
}

variable "rps_limit" {
  description = "Peticiones por segundo por IP en el WAF (ingress-nginx)."
  type        = number
  default     = 50
}

variable "protected_services" {
  description = "Servicios protegidos por JWT y sus rutas base."
  type        = map(list(string))
  default = {
    user         = ["/users"]
    product      = ["/products"]
    order        = ["/orders"]
    payment      = ["/payments"]
    notification = ["/notifications"]
  }
}

variable "labels" {
  type = map(string)
}
