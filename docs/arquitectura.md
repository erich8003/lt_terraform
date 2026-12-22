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
- Cada servicio tiene ≥ 2 réplicas repartidas por zona (`topologySpreadConstraints` de zona obligatorio, `DoNotSchedule`, y balanceado por ReplicaSet con `matchLabelKeys`), `PodDisruptionBudget` y HPA por CPU (2 → 4 réplicas).
- Si cae un nodo de `zone-b`, las réplicas de `zone-a` siguen atendiendo y las demás se reprograman. Medido: 50 de 60 respuestas correctas y una interrupción máxima de 46 s (`docs/evidencias/us3-zona.txt`).
- Límite conocido: PostgreSQL, Redis y LocalStack son una sola instancia; si el nodo que los aloja cae, la API se interrumpe hasta que se reprograman (no hay Multi-AZ real de datos).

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

## Organización interna de cada servicio (hexagonal + SOLID)

Cada microservicio (`services/<svc>/src/main/java/lt/platform/<svc>/`) se organiza en tres zonas con las dependencias apuntando hacia el interior:

```text
adapter/  ──►  application/  ──►  domain/
(entradas y salidas)  (casos de uso + puertos)  (reglas de negocio, Java puro)
```

| Zona | Contenido | Puede importar |
|---|---|---|
| `domain/` | Entidades y reglas de negocio (por ejemplo, el pago se aprueba si el monto ≤ límite) | Solo el JDK |
| `application/` | Un caso de uso por operación (`CreateOrder`, `ProcessPayment`, `Login`...) y los **puertos** (`application/port/`), interfaces pequeñas que el caso de uso necesita | `domain` y `spring-tx` (`@Transactional`) |
| `adapter/in/web` | Controladores REST: traducen HTTP ↔ caso de uso, validan la entrada y mapean errores a códigos HTTP | `application`, `domain`, Spring web |
| `adapter/in/messaging` | Un manejador por tipo de evento (`EventHandler`) y el listener SQS que delega en el `EventDispatcher` | `application`, `common` |
| `adapter/in/config` | Ensamblado: crea los casos de uso entregándoles los puertos por constructor | todo |
| `adapter/out/*` | Implementaciones de los puertos: JPA (entidad aparte con `toDomain()`/`fromDomain()` a mano), SNS, HTTP, Redis, S3, BCrypt, JWT | `application`, `domain`, frameworks |

`services/common` queda para lo técnico y transversal (seguridad JWT, manejo de errores, sobre de eventos, `IdempotentHandler`, `EventDispatcher`); no contiene reglas de negocio.

### Cómo se comprueban las reglas de dependencia

```bash
# (a) el dominio no importa frameworks ni capas externas: debe devolver vacío
grep -rEn "import (org\.springframework|jakarta\.persistence|com\.fasterxml|lt\.platform\.[a-z]+\.(application|adapter))" services/*/src/main/java/lt/platform/*/domain
# (b) la aplicación no importa adaptadores: debe devolver vacío
grep -rEn "import lt\.platform\.[a-z]+\.adapter" services/*/src/main/java/lt/platform/*/application
```

### Lista de comprobación SOLID (revisada en los seis servicios)

| Principio | Cómo se cumple | Dónde verlo |
|---|---|---|
| **S** Responsabilidad única | Un caso de uso = una operación; los controladores solo traducen; un manejador = un tipo de evento | `application/*`, `adapter/in/messaging/*Handler` |
| **O** Abierto/cerrado | Un evento nuevo = una clase `EventHandler` nueva; `EventDispatcher` y los demás manejadores no cambian | `common/events/EventDispatcher`, `EventDispatcherTest` |
| **L** Sustitución de Liskov | Las pruebas de casos de uso usan dobles en memoria que cumplen el mismo contrato que los adaptadores reales (la caché caída se comporta como vacía, el almacén de recibos no lanza) | `*UseCasesTest`, `ProcessPaymentTest` |
| **I** Segregación de interfaces | Puertos pequeños por necesidad: `PaymentRepository` (guardar) y `PaymentReader` (consultar), `OrderReader`/`OrderWriter`, `ProfileReader`/`ProfileWriter`... | `application/port/*` |
| **D** Inversión de dependencias | Los casos de uso reciben puertos por constructor; las implementaciones concretas solo se ensamblan en `adapter/in/config` | `adapter/in/config/*Config` |

### Pruebas por zona

| Zona | Tipo de prueba | Infraestructura |
|---|---|---|
| `domain` | Reglas de negocio (`*DomainTest`) | Ninguna |
| `application` | Casos de uso con dobles en memoria (`*UseCasesTest`) | Ninguna |
| `adapter` | `*ApiTest` / `*Test` con Spring, MockMvc y H2 (modo PostgreSQL) | H2 |

Total tras la reescritura: 69 pruebas (antes 31); las de dominio y casos de uso corren en milisegundos.
