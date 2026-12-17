# Research: decisiones técnicas

Resuelve las incógnitas del plan. Formato: Decisión / Justificación / Alternativas.

## 1. Orquestador local
- **Decisión**: kind (Kubernetes en Docker), 1 control-plane + 2 workers con etiquetas `topology.kubernetes.io/zone=zone-a|zone-b`; CNI Calico; metrics-server con `--kubelet-insecure-tls`.
- **Justificación**: gratuito, ligero, soportado por provider Terraform, permite simular caída de zona deteniendo el contenedor del nodo y ejecutar HPA real.
- **Alternativas**: minikube (un solo nodo por defecto, zonas menos naturales); k3d (válido, menos documentación del provider); Docker Compose (no permite HPA ni NetworkPolicy).

## 2. Emulación de AWS
- **Decisión**: LocalStack Community (desplegado con Helm) para S3, SNS, SQS y proveedor `aws` de Terraform con endpoints locales.
- **Justificación**: gratuito; Terraform crea buckets, temas, colas y DLQ con el mismo código que usaría AWS.
- **Limitaciones**: IAM no se aplica en la edición Community; WAF, X-Ray, RDS, ElastiCache, EKS/ECS y el authorizer JWT de API Gateway no están disponibles o son de pago, por eso se usan equivalentes (sección siguiente).
- **Alternativas**: MinIO + RabbitMQ (más piezas y sin semántica SNS/SQS); ElasticMQ (solo SQS).

## 3. Borde: WAF y API Gateway
- **Decisión**: ingress-nginx con ModSecurity + OWASP CRS y limitación de tasa (WAF, TLS) → Kong OSS en modo DB-less con plugin `jwt` (RS256) y `rate-limiting` (API Gateway) → servicios.
- **Justificación**: Kong valida firma, emisor (`iss`) y expiración antes de enrutar, y la audiencia (`aud`) con el plugin `post-function` (Lua, corre después de `jwt`) de la edición OSS; el WAF filtra ataques comunes antes. Los roles y `aud` se verifican además en cada servicio con la clave pública (defensa en profundidad).
- **Alternativas**: Traefik + ForwardAuth (requiere servicio propio); Envoy Gateway (más complejo); Kong con Coraza (inmaduro).

## 4. JWT
- **Decisión**: RS256. Terraform genera el par de claves (`tls_private_key`): la privada va a un Secret solo para Auth; la pública a Kong (credencial del consumidor) y a los servicios. Expiración de acceso 15 min.
- **Justificación**: los servicios validan sin conocer el secreto de firma.
- **Nota**: la clave privada queda en el estado local de Terraform (excluido de git); se documenta como limitación del entorno de curso.
- **Alternativas**: HS256 (secreto compartido, menos seguro).

## 5. Datos y caché
- **Decisión**: PostgreSQL 16 oficial en un StatefulSet con PVC, con una base y un usuario por servicio (Auth, User, Product, Order, Payment, Notification); Redis 7 oficial para caché del catálogo.
- **Justificación**: evita los charts de Bitnami, cuyo catálogo gratuito cambió; imágenes oficiales gratuitas. Aislamiento de datos por base/usuario cumple FR-009.
- **Alternativas**: una instancia por servicio (consumo de RAM excesivo); CloudNativePG (más potente, más complejo).

## 6. Mensajería
- **Decisión**: SNS `order-events` y `payment-events` con suscripciones a colas SQS `payment-q`, `order-q`, `notification-q`, cada una con DLQ (`maxReceiveCount = 3`). Idempotencia por `event_id` en tabla `processed_events` de cada consumidor.
- **Justificación**: refleja el patrón del reto y es tolerante a fallos.

## 7. Observabilidad
- **Decisión**: kube-prometheus-stack (Prometheus, Alertmanager, Grafana), Loki + Promtail para logs, Jaeger all-in-one con OTLP para trazas. Alertas como `PrometheusRule` y receptor webhook local que registra la notificación.
- **Justificación**: gratuito y estándar; cubre logs, métricas, trazas, panel y alarmas (FR-020, FR-021).
- **Perfil reducido**: desactiva Loki y Jaeger y limita réplicas, para equipos de 8 GB.

## 8. Secretos y red
- **Decisión**: Secrets de Kubernetes generados por Terraform (`random_password`), un ServiceAccount por servicio, RBAC mínimo y NetworkPolicy de denegación por defecto con reglas explícitas (gateway → servicios, servicios → Postgres/Redis/LocalStack, Prometheus → métricas).
- **Alternativas**: Vault dev (más piezas, modo dev no persistente).

## 9. Lenguaje de los servicios
- **Decisión**: Java 21 + Spring Boot 3.5 (Maven multimódulo), elegido por el usuario. Mensajería con Spring Cloud AWS, esquema con Flyway, logs JSON nativos de Spring Boot, métricas con Micrometer/Prometheus y trazas con el agente OpenTelemetry Java. Imágenes `eclipse-temurin:21-jre-alpine`, usuario no root.
- **Justificación**: poco código, OpenAPI automático, buen ecosistema para pruebas.
- **Alternativas**: Go (imágenes más pequeñas, más código); Node.js.

## 10. Pruebas y análisis
- **Decisión**: `terraform fmt/validate`, tflint, checkov (IaC), trivy (imágenes), JUnit/Maven, Newman (colección Postman), k6 en Docker para carga.
- **Nota**: tfsec está integrado en trivy; se usa checkov y trivy para cumplir la puerta de análisis estático.

## 11. Demostraciones de disponibilidad
- **Decisión**: `docker stop` del nodo worker de `zone-b` y verificación de que la API responde desde `zone-a`; PodDisruptionBudget y `topologySpreadConstraints` por servicio.

## Tabla de equivalencias

| Componente del reto | Equivalente local | Limitación / evidencia alternativa |
|---|---|---|
| VPC, subredes públicas/privadas | Red del clúster + namespaces `edge` (pública) y `apps`/`data` (privadas) con NetworkPolicy | Sin subredes reales; evidencia: políticas de red y prueba de aislamiento |
| Security groups | NetworkPolicy (Calico) | Reglas por pod/namespace, no por interfaz |
| API Gateway | Kong OSS con plugin JWT | Sin cuotas/planes de uso de AWS |
| WAF | ingress-nginx + ModSecurity + OWASP CRS | Conjunto de reglas distinto al de AWS Managed Rules |
| EKS / ECS | kind (Kubernetes) | Sin plano de control gestionado |
| RDS / Aurora | PostgreSQL en StatefulSet | Sin Multi-AZ real; respaldo con `pg_dump` documentado |
| ElastiCache | Redis en Deployment | Sin clúster gestionado |
| S3 | LocalStack S3 | Emulación; bloqueo de acceso público declarado en Terraform |
| SQS / SNS | LocalStack SQS / SNS | Emulación Community |
| CloudWatch Logs/Métricas/Alarmas | Loki + Prometheus + Alertmanager | Otra consola; alarmas equivalentes |
| X-Ray | Jaeger + OpenTelemetry | Equivalente funcional |
| IAM Roles | ServiceAccounts + RBAC | IAM de LocalStack no se aplica en Community |
| Multi-AZ | Nodos en zonas lógicas | Sin fallo real de datacenter; se demuestra apagando un nodo |
| Secrets Manager | Secrets de Kubernetes | Sin rotación automática |
| ECR | Imágenes cargadas en kind (`kind load`) | Análisis con trivy |
