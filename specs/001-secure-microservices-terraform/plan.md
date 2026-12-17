# Implementation Plan: Arquitectura de microservicios segura con Terraform (local y gratuita)

**Branch**: `001-secure-microservices-terraform` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-secure-microservices-terraform/spec.md`

## Summary

Se despliega, con Terraform y en el PC del estudiante, un clúster Kubernetes local (kind, 3 nodos repartidos en 2 zonas lógicas) con seis microservicios en contenedores (Auth, User, Product, Order, Payment, Notification). El tráfico entra por un WAF (ingress-nginx + ModSecurity/OWASP CRS) y un API Gateway (Kong OSS) que valida el JWT RS256 antes de enrutar. Los servicios usan PostgreSQL (una base por servicio), Redis, un S3 emulado y SNS/SQS emulados con LocalStack Community, y se comunican de forma asíncrona (Order → Payment → Notification) con reintentos, DLQ e idempotencia. La observabilidad usa Prometheus, Alertmanager, Grafana, Loki y Jaeger. Todo es software gratuito; las diferencias con AWS se documentan en una tabla de equivalencias (ver [research.md](research.md)).

## Technical Context

**Language/Version**: Java 21 LTS + Spring Boot 3.5 (microservicios, Maven multimódulo), HCL / Terraform ≥ 1.9 (infraestructura), PowerShell (scripts auxiliares)

**Primary Dependencies**: Spring Web/Security (resource server JWT), Spring Data JPA + Flyway + PostgreSQL, Spring Cloud AWS 3.4 (SNS/SQS/S3 hacia LocalStack), Micrometer + Prometheus, agente OpenTelemetry Java (trazas OTLP); providers Terraform: `tehcyx/kind`, `hashicorp/kubernetes`, `hashicorp/helm`, `hashicorp/aws` (apuntando a LocalStack), `hashicorp/tls`, `hashicorp/random`

**Storage**: PostgreSQL 16 (un StatefulSet, una base y un usuario por servicio), Redis 7 (caché), S3 emulado (LocalStack) para comprobantes

**Testing**: JUnit 5 + Spring Boot Test + H2 (unitarias y contrato por servicio), colección Postman/Newman (API end-to-end), k6 (carga/escalado), `terraform validate`/`fmt`, tflint, checkov, trivy

**Target Platform**: Windows 11 con Docker Desktop (WSL2); también válido en Linux/macOS

**Project Type**: Infraestructura como código + microservicios (monorepo)

**Performance Goals**: flujo de compra completo < 1 min (SC-002); el HPA de un servicio pasa de 2 a 4 réplicas bajo carga con k6 (SC-004)

**Constraints**: solo software gratuito, sin cuentas de nube; despliegue < 30 min; PC recomendado 6 CPU / 16 GB RAM / 30 GB de disco, con perfil reducido para 8 GB (sin Loki ni Jaeger, 1 réplica base)

**Scale/Scope**: 6 microservicios, ~12 endpoints públicos, 3 nodos kind, un entorno `local`

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Estado | Cómo se cumple |
|-----------|--------|----------------|
| I. Terraform exclusivo | Pasa | Todo recurso (clúster, charts, manifiestos, colas, buckets) lo crea Terraform; los scripts solo construyen imágenes y llaman a `terraform`. Estado local en `infra/envs/local`, fuera de git. |
| II. Seguridad por defecto | Pasa con limitaciones documentadas | JWT validado en Kong; WAF con CRS; Calico aplica NetworkPolicy de denegación por defecto; Secrets de Kubernetes generados por Terraform; TLS en el borde. Limitación: TLS entre pods y cifrado de volúmenes no se implementan (SHOULD / "cuando el componente lo permita"); IAM en LocalStack Community no se aplica (se usa RBAC y ServiceAccounts por servicio). |
| III. Microservicios independientes | Pasa | 6 imágenes, 6 releases Helm, base y usuario propios, eventos SNS/SQS. |
| IV. HA y escalabilidad | Pasa | Nodos `zone-a`/`zone-b` con `topologySpreadConstraints`, HPA + metrics-server, prueba k6 y prueba de caída de nodo. |
| V. Observabilidad | Pasa | Prometheus, Alertmanager (receptor webhook), Grafana, Loki, Jaeger; logs JSON sin datos sensibles. |
| VI. Local, gratuito y reproducible | Pasa | Todo OSS; `make`/scripts `up` y `down`; perfil reducido. |
| VII. Entregables | Pasa | Ver estructura y [quickstart.md](quickstart.md). |
| VIII. Equivalencias locales | Pasa | Tabla en [research.md](research.md#tabla-de-equivalencias). |

Resultado: sin violaciones bloqueantes. Re-evaluación tras el diseño (Fase 1): sin cambios; la única complejidad añadida (doble salto WAF → Gateway) se justifica abajo.

## Project Structure

### Documentation (this feature)

```text
specs/001-secure-microservices-terraform/
├── plan.md              # Este archivo
├── research.md          # Fase 0: decisiones y tabla de equivalencias
├── data-model.md        # Fase 1: entidades, tablas y eventos
├── quickstart.md        # Fase 1: guía de validación
├── contracts/
│   ├── openapi.yaml     # Endpoints públicos (vía gateway)
│   └── events.md        # Contratos de eventos SNS/SQS
└── tasks.md             # Fase 2 (/speckit-tasks)
```

### Source Code (repository root)

```text
infra/
├── envs/local/                 # Raíz de Terraform (main.tf, variables.tf, terraform.tfvars)
└── modules/
    ├── cluster/                # kind (3 nodos, zonas), Calico, metrics-server
    ├── edge/                   # ingress-nginx + ModSecurity/CRS, Kong, TLS, plugin JWT
    ├── data/                   # PostgreSQL, Redis, init de bases/usuarios
    ├── messaging/              # LocalStack + SNS, SQS, DLQ, S3 (provider aws)
    ├── security/               # Secrets, ServiceAccounts, RBAC, NetworkPolicies, claves JWT
    ├── observability/          # Prometheus, Alertmanager, Grafana, Loki, Jaeger, reglas
    └── microservice/           # Release Helm reutilizable por servicio (HPA, probes, spread)
charts/
└── microservice/               # Chart Helm genérico (Deployment, Service, HPA, PDB)
k8s/
└── rendered/                   # Manifiestos renderizados con `helm template` (entregable)
services/
├── auth/  user/  product/  order/  payment/  notification/
│   ├── src/                    # Spring Boot (Java)
│   ├── tests/
│   └── Dockerfile
└── common/                     # Librería compartida mínima (JWT, logging, métricas, eventos)
tests/
├── api/                        # Colección Postman/Newman + entorno local
├── load/                       # Script k6
└── static/                     # Scripts de fmt/validate/tflint/checkov/trivy
docs/
├── arquitectura.md             # Diagrama (Mermaid) y tabla de equivalencias
└── evidencias/                 # Salidas de pruebas
scripts/                        # build-images.ps1, up.ps1, down.ps1
README.md                       # Despliegue, pruebas y destroy
```

**Structure Decision**: Monorepo con `infra/` (Terraform por módulos), `services/` (un directorio por microservicio), un único chart Helm genérico para evitar duplicar manifiestos, y `docs/` + `tests/` para los entregables. Los manifiestos Kubernetes se entregan renderizados desde el chart.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| Doble salto de borde: ingress-nginx (WAF) → Kong (JWT) | Kong OSS no incluye WAF y ingress-nginx no valida JWT de forma nativa; juntos replican el orden WAF → API Gateway del reto | Un solo componente: Kong sin WAF incumple FR-007; ingress-nginx con auth externa obligaría a escribir un servicio de validación propio |
| Calico en lugar del CNI por defecto de kind | kindnet no aplica NetworkPolicy, requisito de FR-017 | Mantener kindnet dejaría la denegación por defecto sin efecto |
