# Organización del código y herramientas

Guía para entender el repositorio: qué hay en cada carpeta, cómo está construido cada microservicio por dentro y qué herramienta cumple cada función. Todo corre en local y es gratuito.

## 1. Mapa del repositorio

| Carpeta | Contenido |
|---|---|
| `services/` | Código Java (Maven multimódulo): 6 microservicios, `common`, `alert-webhook` y `queue-exporter`. Incluye el `Dockerfile` único. |
| `infra/modules/` | Módulos Terraform: `cluster`, `security`, `data`, `messaging`, `edge`, `observability`, `microservice`. |
| `infra/envs/local/` | Entorno local: une los módulos (`main.tf`, `variables.tf`, `terraform.tfvars`). |
| `charts/microservice/` | Helm chart genérico; los 6 servicios lo reutilizan con valores distintos. |
| `k8s/` | Manifiestos renderizados (entregable). Se regeneran con `scripts/render-manifests.ps1`. |
| `scripts/` | Automatización: `up.ps1` (despliega), `down.ps1` (destruye), `build-images.ps1`, `open-grafana.ps1`, etc. |
| `tests/` | `api/` (Postman/Newman), `load/` (k6), `static/` (aislamiento, rate limit, resiliencia, logs). |
| `docs/` | Arquitectura, seguridad, endpoints, OpenAPI y `evidencias/`. |
| `specs/` | Especificaciones Spec Kit: 001 (plataforma) y 002 (reescritura hexagonal). |

## 2. Organización interna de cada microservicio

Cada servicio es un módulo Maven con un solo `src`, dividido en paquetes según arquitectura hexagonal (puertos y adaptadores) y principios SOLID.

```
services/order/src/main/java/lt/platform/order/
├── domain/                  Reglas de negocio en Java puro (Order, OrderItem, OrderStatus)
├── application/             Casos de uso (CreateOrder, GetOrder, ApplyPaymentResult…)
│   └── port/                Interfaces que el caso de uso necesita (OrderWriter, ProductCatalog, OrderEvents…)
└── adapter/
    ├── in/web/              Controlador REST
    ├── in/messaging/        Listener SQS + un manejador por tipo de evento
    ├── in/config/           Crea los casos de uso y conecta los puertos
    └── out/                 Implementaciones: JPA, cliente HTTP, publicador SNS…
```

**Regla de dependencias** (se verifica con `grep` sobre los imports, ver [arquitectura.md](arquitectura.md)):

```mermaid
flowchart LR
    IN["adapter/in<br/>REST · SQS · config"] --> APP["application<br/>casos de uso"]
    APP --> DOM["domain<br/>Java puro"]
    APP --> PORT["application/port<br/>interfaces"]
    OUT["adapter/out<br/>JPA · SNS · HTTP · Redis · S3"] -. implementa .-> PORT
```

- `domain` no importa Spring, JPA ni otras capas.
- `application` no importa nada de `adapter`. Solo usa `@Transactional`.
- Las entidades JPA viven en `adapter/out` y se convierten al dominio con `toDomain()` / `fromDomain()`.
- Cada tipo de evento tiene su `EventHandler`; el `EventDispatcher` (en `common`) los despacha sin `switch`.
- `common` aporta lo compartido: seguridad JWT, errores, logs ECS, configuración y el despachador de eventos.

### Responsabilidad de cada servicio

| Servicio | Responsabilidad | Adaptadores de salida |
|---|---|---|
| auth | Registro, login y emisión de JWT (RS256) | PostgreSQL, BCrypt, SNS |
| user | Perfil del usuario | PostgreSQL |
| product | Catálogo; lectura con caché | PostgreSQL, Redis |
| order | Crea órdenes y aplica el resultado del pago | PostgreSQL, HTTP a product, SNS |
| payment | Aprueba o rechaza (límite 10000) | PostgreSQL, SNS |
| notification | Registra avisos y guarda recibos | PostgreSQL, S3 |

Cada servicio tiene su propia base de datos y usuario. Se comunican por eventos (SNS → SQS), salvo `order` → `product`, que consulta precios por HTTP.

## 3. Diagrama funcional de las herramientas

```mermaid
flowchart TB
    CLI["Cliente<br/>Postman / curl / Newman"] -->|HTTPS 8443| WAF

    subgraph KIND["Clúster kind · 1 control-plane + 2 workers (zone-a / zone-b) · Calico"]
        subgraph EDGE["Borde (namespace edge)"]
            WAF["ingress-nginx<br/>+ ModSecurity / OWASP CRS<br/>(WAF, TLS, límite de tasa)"]
            KONG["Kong OSS DB-less<br/>valida JWT, aud e iss"]
            WAF --> KONG
        end

        subgraph APPS["Aplicaciones (namespace apps) · Java 21 + Spring Boot 3.5 · 2 réplicas c/u"]
            AUTH[auth]
            USER[user]
            PROD[product]
            ORD[order]
            PAY[payment]
            NOTI[notification]
        end
        KONG --> AUTH & USER & PROD & ORD & PAY & NOTI

        subgraph DATA["Datos"]
            PG[("PostgreSQL 16<br/>una BD por servicio")]
            RED[("Redis<br/>caché de productos")]
        end

        subgraph MSG["LocalStack 4.14.0 (simula AWS)"]
            SNS["SNS<br/>temas"]
            SQS["SQS + DLQ"]
            S3["S3<br/>recibos"]
        end

        subgraph OBS["Observabilidad"]
            PROM["Prometheus + Alertmanager"]
            GRAF["Grafana"]
            LOKI["Loki<br/>logs"]
            JAEG["Jaeger<br/>trazas (OTel agent)"]
            EXP["queue-exporter<br/>alert-webhook"]
        end
    end

    AUTH & USER & PROD & ORD & PAY & NOTI --> PG
    PROD --> RED
    AUTH & ORD & PAY --> SNS --> SQS --> USER & ORD & PAY & NOTI
    NOTI --> S3
    APPS -. métricas .-> PROM --> GRAF
    APPS -. logs ECS JSON .-> LOKI --> GRAF
    APPS -. trazas .-> JAEG
    EXP --> PROM

    subgraph TOOLS["Herramientas de construcción y despliegue (en tu PC)"]
        TF["Terraform<br/>módulos en infra/"]
        HELM["Helm<br/>charts/microservice"]
        MVN["Maven + Docker<br/>build de imágenes"]
        TEST["Newman · k6 · tests/static"]
    end
    MVN -->|imágenes| KIND
    TF -->|crea| KIND
    TF --> HELM -->|despliega| APPS
    TEST -->|prueba| CLI
```

### Herramienta por función

| Función | Herramienta | Dónde se configura |
|---|---|---|
| Infraestructura como código | Terraform (providers kind, helm, kubernetes, aws) | `infra/` |
| «Nube» local | kind (Kubernetes en Docker) + Calico | `infra/modules/cluster` |
| WAF, TLS y límite de tasa | ingress-nginx + ModSecurity / OWASP CRS | `infra/modules/edge` |
| API Gateway y JWT | Kong OSS (plugin `jwt` + `post-function` para `aud`/`iss`) | `infra/modules/edge` |
| Despliegue de apps | Helm | `charts/microservice`, `infra/modules/microservice` |
| Base de datos y caché | PostgreSQL 16, Redis | `infra/modules/data` |
| Mensajería y almacenamiento | LocalStack (SNS, SQS, S3) | `infra/modules/messaging` |
| Seguridad | NetworkPolicies, secretos de Kubernetes, llaves JWT | `infra/modules/security` |
| Métricas y alarmas | Micrometer, Prometheus, Alertmanager, Grafana | `infra/modules/observability` |
| Logs y trazas | ECS JSON + Loki; OpenTelemetry agent 2.34.0 + Jaeger | `infra/modules/observability` |
| Lenguaje y frameworks | Java 21, Spring Boot 3.5.16, Spring Data JPA, Flyway, Spring Cloud AWS 3.4.2 | `services/` |
| Pruebas | JUnit (69 pruebas), Newman, k6, scripts PowerShell | `services/*/src/test`, `tests/` |

## 4. Orden de despliegue (`scripts/up.ps1`)

1. Construir imágenes (Maven + Docker).
2. Crear el clúster kind con Terraform.
3. Cargar las imágenes en kind.
4. Instalar CNI, namespaces y LocalStack.
5. Abrir un port-forward temporal a LocalStack y aplicar el resto (datos, borde, observabilidad, servicios).

Para destruir todo: `scripts/down.ps1`.
