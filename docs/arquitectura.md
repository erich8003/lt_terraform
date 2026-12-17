# Arquitectura

Plataforma de microservicios segura, escalable y observable, construida con Terraform y ejecutada **100 % en el PC del estudiante con software gratuito** (kind + LocalStack Community). Las decisiones están en [research.md](../specs/001-secure-microservices-terraform/research.md).

## Glosario

- **Puerta de entrada** = el conjunto WAF + API Gateway (único punto accesible desde el anfitrión, `https://localhost:8443`).
- **API Gateway** = Kong OSS. **WAF** = ingress-nginx con ModSecurity y OWASP CRS.
- **Zona lógica** = nodo del clúster etiquetado `topology.kubernetes.io/zone` (`zone-a`, `zone-b`).

## Diagrama

```mermaid
flowchart LR
  client([Cliente<br/>Postman / curl]) -->|HTTPS 8443| waf

  subgraph edge["namespace edge (red pública)"]
    waf["WAF<br/>ingress-nginx + ModSecurity + OWASP CRS<br/>TLS + límite de tasa"]
    gw["API Gateway<br/>Kong OSS<br/>valida JWT RS256 antes de enrutar"]
    waf --> gw
  end

  subgraph apps["namespace apps (red privada) — réplicas repartidas en zone-a y zone-b"]
    auth["Auth"]
    user["User"]
    product["Product"]
    order["Order"]
    payment["Payment"]
    notif["Notification"]
  end

  gw -->|/auth/register, /auth/login<br/>(sin token)| auth
  gw -->|/users| user
  gw -->|/products| product
  gw -->|/orders| order
  gw -->|/payments| payment
  gw -->|/notifications| notif
  order -->|JWT reenviado| product

  subgraph data["namespace data (red privada)"]
    pg[("PostgreSQL 16<br/>una base por servicio")]
    redis[("Redis 7<br/>caché del catálogo")]
  end
  auth --> pg
  user --> pg
  product --> pg
  product --> redis
  order --> pg
  payment --> pg
  notif --> pg

  subgraph msg["namespace messaging — LocalStack Community"]
    sns{{"SNS: user-events<br/>order-events<br/>payment-events"}}
    sqs[["SQS: user-q, order-q,<br/>payment-q, notification-q<br/>+ DLQ (3 intentos)"]]
    s3[("S3: receipts")]
    sns --> sqs
  end
  auth -.->|user.registered| sns
  order -.->|order.created| sns
  payment -.->|payment.processed| sns
  sqs -.-> user
  sqs -.-> payment
  sqs -.-> order
  sqs -.-> notif
  notif --> s3

  subgraph obs["namespace observability"]
    prom["Prometheus + Alertmanager"]
    graf["Grafana"]
    loki["Loki + Promtail"]
    jaeger["Jaeger (OTLP)"]
    hook["Receptor de alertas"]
    prom --> graf
    loki --> graf
    prom -->|alarmas| hook
  end
  apps -. métricas /metrics .-> prom
  apps -. logs JSON .-> loki
  apps -. trazas OTLP .-> jaeger
```

## Mensajería (flujo de compra)

1. `POST /orders` → Order guarda la orden `CREATED` y publica `order.created` en SNS.
2. SQS entrega el evento a Payment (`payment-q`) y a Notification (`notification-q`).
3. Payment aprueba si el monto es ≤ 10000 (si no, rechaza) y publica `payment.processed`.
4. Order (`order-q`) pasa la orden a `PAID` o `PAYMENT_FAILED`; Notification registra los avisos y guarda el comprobante en S3.
5. Un mensaje que falla 3 veces va a la DLQ y dispara la alarma `MensajesEnDLQ`.

## Seguridad

- **Borde:** WAF (ModSecurity + OWASP CRS, límite de tasa) → Kong valida firma, emisor (`iss`) y expiración con el plugin `jwt` y la audiencia (`aud`) con `post-function`. Las rutas `/auth/register` y `/auth/login` son las únicas públicas.
- **Defensa en profundidad:** cada servicio vuelve a validar el JWT (firma, `iss`, `aud`, `exp`) con la clave pública y comprueba el rol cuando hace falta.
- **Red:** NetworkPolicy de denegación por defecto (Calico) en `apps` y `data`; solo Kong llega a los servicios; solo `apps` llega a Postgres/Redis/LocalStack.
- **Datos:** una base y un usuario por servicio; contraseñas generadas por Terraform; Secrets de Kubernetes cifrados en etcd.
- **Contenedores:** usuario no root, sistema de archivos de solo lectura, sin capacidades, `seccomp` por defecto.
- **Acceso desde el anfitrión:** solo `8443`. LocalStack, Grafana y Jaeger se abren con `kubectl port-forward` temporal a 127.0.0.1.

## Alta disponibilidad y escalado

- 3 nodos kind: 1 control-plane + 2 workers en `zone-a` y `zone-b`.
- Cada servicio tiene ≥ 2 réplicas repartidas por zona (`topologySpreadConstraints`), `PodDisruptionBudget` y HPA por CPU (2 → 4 réplicas).
- Si cae un nodo de `zone-b`, las réplicas de `zone-a` siguen atendiendo y las demás se reprograman.

## Tabla de equivalencias (AWS → local gratuito)

| Componente del reto | Equivalente local | Limitación / evidencia alternativa |
|---|---|---|
| VPC, subredes públicas/privadas | Red del clúster + namespaces `edge` (pública) y `apps`/`data` (privadas) con NetworkPolicy | Sin subredes reales; evidencia: políticas de red y `tests/static/test_network_isolation.ps1` |
| Security groups | NetworkPolicy (Calico) | Reglas por pod/namespace, no por interfaz |
| API Gateway | Kong OSS con plugin JWT | Sin cuotas/planes de uso de AWS |
| WAF | ingress-nginx + ModSecurity + OWASP CRS | Conjunto de reglas distinto al de AWS Managed Rules |
| EKS / ECS | kind (Kubernetes) | Sin plano de control gestionado |
| RDS / Aurora | PostgreSQL en StatefulSet | Sin Multi-AZ real; respaldo con `scripts/backup-db.ps1` |
| ElastiCache | Redis en Deployment | Sin clúster gestionado |
| S3 | LocalStack S3 | Emulación; bloqueo de acceso público declarado en Terraform |
| SQS / SNS | LocalStack SQS / SNS | Emulación Community |
| CloudWatch Logs/Métricas/Alarmas | Loki + Prometheus + Alertmanager | Otra consola; alarmas equivalentes |
| X-Ray | Jaeger + OpenTelemetry | Equivalente funcional |
| IAM Roles | ServiceAccounts sin token + RBAC mínimo (ninguno) | IAM de LocalStack Community no se aplica |
| Multi-AZ | Nodos en zonas lógicas | Sin fallo real de datacenter; se demuestra apagando un nodo |
| Secrets Manager | Secrets de Kubernetes (cifrados en etcd) | Sin rotación automática |
| ECR | Imágenes cargadas en kind (`kind load`) | Análisis con trivy |
