---
description: "Lista de tareas: arquitectura de microservicios segura con Terraform (local y gratuita)"
---

# Tasks: Arquitectura de microservicios segura con Terraform (local y gratuita)

**Input**: Documentos de diseño en `/specs/001-secure-microservices-terraform/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/ (openapi.yaml, events.md), quickstart.md

> **Nota (2026-12-17)**: el código de los servicios se reescribió de Python/FastAPI a Java 21 + Spring Boot 3.5 por decisión del usuario. Las rutas `services/<servicio>/app/*.py` y `services/common/common/*.py` de las tareas ya marcadas [X] corresponden ahora al módulo Maven `services/<servicio>/src/main/java/lt/platform/<servicio>/` y a `services/common/`.

**Tests**: El spec los exige (FR-026): pruebas unitarias/contrato por servicio (JUnit/Maven), API end-to-end (Newman), carga (k6) y análisis estático (checkov, trivy).

**Organization**: Tareas agrupadas por historia de usuario. Rutas relativas a la raíz del repositorio. Las citas `data-model.md Entidad.campo` indican la definición canónica de las restricciones del campo.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: se puede ejecutar en paralelo (archivos distintos, sin dependencias pendientes)
- **[Story]**: US1 acceso con JWT · US2 flujo de compra · US3 alta disponibilidad y escalado · US4 observabilidad · US5 despliegue, destroy y documentación

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Estructura del proyecto y herramientas

- [X] T001 Crear la estructura de directorios de plan.md (`infra/envs/local`, `infra/modules/{cluster,edge,data,messaging,security,observability,microservice}`, `charts/microservice`, `k8s/rendered`, `services/{auth,user,product,order,payment,notification,common}`, `tests/{api,load,static}`, `docs/evidencias`, `scripts`)
- [X] T002 [P] Crear `.gitignore` que excluya `*.tfstate*`, `.terraform/`, `*.tfvars` con secretos, `.venv/`, `__pycache__/` y claves generadas
- [X] T003 [P] Crear `infra/envs/local/versions.tf` con Terraform ≥ 1.9 y providers fijados (`tehcyx/kind`, `hashicorp/kubernetes`, `hashicorp/helm`, `hashicorp/aws`, `hashicorp/tls`, `hashicorp/random`) y backend local
- [X] T004 [P] Crear `infra/envs/local/variables.tf` y `infra/envs/local/terraform.tfvars` con variables tipadas (perfil `full`/`reduced`, réplicas, tamaños, etiquetas estándar proyecto/entorno/propietario)
- [X] T005 [P] Crear `services/common/pyproject.toml` (FastAPI, SQLAlchemy, psycopg, PyJWT, boto3, prometheus-client, OpenTelemetry) y configurar `ruff` y `pytest` en la raíz (`pyproject.toml`)
- [X] T006 [P] Crear `scripts/check-prereqs.ps1` que verifique Docker, Terraform, kubectl, kind, Python, Node/Newman, tflint, checkov, trivy y recursos mínimos (CPU/RAM/disco), indicando el perfil reducido si no alcanzan (FR-029)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Plataforma base que TODA historia necesita

**⚠️ CRITICAL**: Ninguna historia puede comenzar hasta completar esta fase

### Terraform: clúster, datos, mensajería, seguridad

- [X] T007 Crear `infra/modules/cluster/` con kind de 3 nodos (1 control-plane + 2 workers etiquetados `topology.kubernetes.io/zone=zone-a|zone-b`), CNI por defecto deshabilitado, `extraPortMappings` solo para 8443→edge (ningún otro puerto se publica en el anfitrión), `EncryptionConfiguration` de etcd para cifrar Secrets en reposo, instalación de Calico y metrics-server con `--kubelet-insecure-tls`, y namespaces `edge`, `apps`, `data`, `observability`, `messaging`, todos con las etiquetas estándar `proyecto`/`entorno`/`propietario` (FR-023)
- [X] T008 [P] Crear `infra/modules/security/` con Secrets generados por `random_password` (contraseñas de base de datos por servicio y credenciales del usuario admin de demostración), par de claves RSA con `tls_private_key` (privada solo en Secret de Auth; pública en ConfigMap), ServiceAccount por servicio con RBAC mínimo, y NetworkPolicy de denegación por defecto en `apps` y `data`
- [X] T009 [P] Crear `infra/modules/data/` con PostgreSQL 16 en StatefulSet con PVC, job de inicialización que cree una base y un usuario por servicio (`auth_db`, `user_db`, `product_db`, `order_db`, `payment_db`, `notification_db`) con permisos solo sobre su base (FR-009), y Redis 7 en Deployment
- [X] T010 [P] Crear `infra/modules/messaging/` con LocalStack Community (Helm), provider `aws` con endpoints locales, temas SNS `user-events`, `order-events`, `payment-events`, colas SQS `user-q`, `payment-q`, `order-q`, `notification-q` con DLQ (`maxReceiveCount = 3`) y suscripciones de [contracts/events.md](contracts/events.md), bucket S3 `receipts` con `aws_s3_bucket_public_access_block`, y etiquetas estándar `proyecto`/`entorno`/`propietario` en todos los recursos del módulo (FR-023)
- [X] T011 Crear `infra/envs/local/main.tf` que conecte los módulos cluster → security/data/messaging y exponga salidas (URL del gateway, namespaces) en `infra/envs/local/outputs.tf`; como los providers `kubernetes`/`helm`/`aws` dependen del clúster y de LocalStack, `scripts/up.ps1` escribe el kubeconfig en un archivo, abre un `kubectl port-forward` temporal a LocalStack (127.0.0.1:4566) y aplica en dos etapas (`-target` de cluster y messaging, luego el resto), cerrando el port-forward al terminar

### Chart Helm y módulo de microservicio

- [X] T012 [P] Crear `charts/microservice/` (etiquetas estándar `proyecto`/`entorno`/`propietario` en todos los recursos (FR-023), Deployment no root con `readOnlyRootFilesystem`, Service, HPA, PodDisruptionBudget, `topologySpreadConstraints` por zona, probes `/healthz` y `/readyz`, anotaciones de métricas, NetworkPolicy de entrada desde el gateway y salida a Postgres/Redis/LocalStack/Jaeger, ServiceAccount propio)
- [X] T013 Crear `infra/modules/microservice/` que despliegue una release del chart con variables (nombre, imagen, réplicas mín/máx, base de datos, colas, variables de entorno, secretos) y úsala desde `infra/envs/local/main.tf`

### Librería común de servicios

- [X] T014 [P] Crear `services/common/common/jwt_auth.py`: validación RS256 con clave pública (firma, `iss`, `aud`, `exp`) y dependencia FastAPI que exponga `sub` y `role`
- [X] T015 [P] Crear `services/common/common/logging.py`: logs JSON con `trace_id` que NO registren tokens, contraseñas ni datos de pago (FR-022)
- [X] T016 [P] Crear `services/common/common/metrics.py` y `services/common/common/tracing.py`: endpoint `/metrics` (peticiones, latencia, errores) y exportación OTLP a Jaeger que tolere su ausencia (perfil `reduced`) sin afectar al servicio
- [X] T017 [P] Crear `services/common/common/db.py`: sesión SQLAlchemy y creación de tablas al arrancar
- [X] T018 [P] Crear `services/common/common/events.py`: publicación a SNS con el sobre común (`event_id`, `type`, `occurred_at`, `data`) y consumidor SQS con reintentos, idempotencia por `processed_events.event_id` (data-model.md `processed_events.event_id`) y envío a DLQ tras fallos
- [X] T019 [P] Crear `services/common/common/health.py` y `services/common/common/errors.py`: `/healthz`, `/readyz` y respuesta de error uniforme `{ "message": ... }` según [contracts/openapi.yaml](contracts/openapi.yaml)
- [X] T020 [P] Crear `services/common/tests/test_jwt_auth.py` y `services/common/tests/test_events.py` (token válido, expirado, firma inválida, `aud` incorrecto; evento duplicado descartado)
- [X] T021 Crear `services/Dockerfile.base` (`python:3.12-slim`, usuario no root) y `scripts/build-images.ps1` que construya las 6 imágenes y las cargue en kind con `kind load docker-image`

**Checkpoint**: clúster, datos, mensajería, seguridad base, chart y librería común listos

---

## Phase 3: User Story 1 - Acceso protegido por token (Priority: P1) 🎯 MVP

**Goal**: Registro, login con JWT y acceso a rutas protegidas solo con token válido, validado en el borde antes de enrutar.

**Independent Test**: `POST /auth/register` y `/auth/login` → token; `GET /users/me` con token → 200; sin token, token manipulado o expirado → 401 sin llegar al servicio; carga maliciosa → bloqueada por el WAF.

### Tests for User Story 1 ⚠️

> Escribirlas primero y verificar que fallan.

- [X] T022 [P] [US1] Pruebas de contrato de Auth en `services/auth/tests/test_auth_api.py` (registro, duplicado 409, contraseña corta 422, login válido, login inválido 401)
- [X] T023 [P] [US1] Pruebas de contrato de User en `services/user/tests/test_user_api.py` (`GET/PATCH /users/me`, acceso solo al propio perfil, 401 sin token)
- [X] T024 [P] [US1] Carpeta "Seguridad" de la colección en `tests/api/lt-microservices.postman_collection.json` (sin token 401, token manipulado 401, token expirado 401, `aud` o `iss` ajenos 401, token válido 200, carga maliciosa 403; la ráfaga sobre el límite de tasa 429 se prueba en `tests/static/test_rate_limit.ps1`) y entorno `tests/api/local.postman_environment.json` con variable `baseUrl`

### Implementation for User Story 1

- [X] T025 [P] [US1] Crear modelo `credentials` en `services/auth/app/models.py` (data-model.md `credentials.email`, `credentials.password_hash`, `credentials.role`, `credentials.user_id`)
- [X] T026 [P] [US1] Crear modelo `profiles` en `services/user/app/models.py` (data-model.md `profiles.user_id`, `profiles.email`, `profiles.full_name`, `profiles.phone`)
- [X] T027 [US1] Implementar registro, hash de contraseña y login con emisión de JWT RS256 (15 min, `iss`, `aud`, `sub`, `role`) en `services/auth/app/main.py` y `services/auth/app/security.py`, y publicar `user.registered` a `user-events`; al arrancar siembra el usuario admin de demostración con las credenciales del Secret de T008 (depende de T025, T014, T018)
- [X] T028 [US1] Implementar `GET/PATCH /users/me` y consumidor de `user.registered` que cree el perfil en `services/user/app/main.py` (depende de T026, T018)
- [X] T029 [P] [US1] Crear `services/auth/Dockerfile` y `services/user/Dockerfile` a partir de la base (T021)
- [X] T030 [US1] Crear `infra/modules/edge/` con ingress-nginx habilitando ModSecurity + OWASP CRS y limitación de tasa (WAF), certificado TLS autofirmado con el provider `tls`, y exposición en `https://localhost:8443`
- [X] T031 [US1] Añadir a `infra/modules/edge/` Kong OSS en modo DB-less: rutas públicas `/auth/register` y `/auth/login`, resto de rutas con plugin `jwt` (RS256, verificación de `exp` e `iss`) y `rate-limiting`, usando la clave pública de T008, más una validación de `aud` (e `iss`) sobre los claims ya verificados con el plugin `post-function` de Kong OSS, que corre después de `jwt` (FR-004; confirmar el orden de plugins al implementar)
- [X] T032 [US1] Desplegar Auth y User con el módulo de T013 en `infra/envs/local/main.tf` (clave privada solo para Auth, usuarios de base propios, SA propios)
- [X] T033 [US1] Verificar aislamiento: prueba en `tests/static/test_network_isolation.ps1` que confirme que Postgres, Redis y servicios no responden desde fuera del clúster, que solo el gateway llega a `apps`, que las credenciales de un servicio no abren la base de otro (FR-009) y que los puertos 4566, 3000 y 16686 no escuchan en el anfitrión salvo durante un port-forward explícito
- [X] T034 [US1] Ejecutar la carpeta "Seguridad" con Newman y guardar la salida en `docs/evidencias/us1-seguridad.txt`, junto con la verificación en los logs de Auth/User de que las peticiones rechazadas no llegaron a los servicios (SC-001)

**Checkpoint**: US1 funcional y verificable de forma independiente (MVP)

---

## Phase 4: User Story 2 - Flujo de compra entre microservicios (Priority: P2)

**Goal**: Catálogo, orden, pago simulado y notificación, coordinados de forma asíncrona.

**Independent Test**: Colección Newman: crear producto (admin) → listar → crear orden → orden `PAID` → ver pago → ver notificaciones; total > 10000 → `PAYMENT_FAILED`.

### Tests for User Story 2 ⚠️

- [X] T035 [P] [US2] Pruebas de contrato de Product en `services/product/tests/test_product_api.py` (lista con caché, creación solo `admin` 403 para `user`, 404)
- [X] T036 [P] [US2] Pruebas de Order en `services/order/tests/test_order_api.py` (creación 202, validación 422, solo órdenes propias, transición de estado por `payment.processed`)
- [X] T037 [P] [US2] Pruebas de Payment y Notification en `services/payment/tests/test_payment.py` y `services/notification/tests/test_notification.py` (aprobado ≤ 10000, rechazado > 10000, un pago por `order_id`, evento duplicado ignorado)
- [X] T038 [P] [US2] Carpeta "Flujo de compra" en `tests/api/lt-microservices.postman_collection.json` con aserciones por etapa y espera (polling) hasta `PAID`

### Implementation for User Story 2

- [X] T039 [P] [US2] Crear modelo `products` en `services/product/app/models.py` (data-model.md `products.price`, `products.stock`, `products.name`)
- [X] T040 [P] [US2] Crear modelos `orders`, `order_items` y `processed_events` en `services/order/app/models.py` (data-model.md `orders.status`, `orders.total`, `order_items.quantity`, `order_items.unit_price`, `processed_events.event_id`)
- [X] T041 [P] [US2] Crear modelos `payments` y `processed_events` en `services/payment/app/models.py` (data-model.md `payments.status`, `payments.amount`, `payments.order_id`, `processed_events.event_id`)
- [X] T042 [P] [US2] Crear modelos `notifications` y `processed_events` en `services/notification/app/models.py` (data-model.md `notifications.type`, `notifications.order_id`, `processed_events.event_id`)
- [X] T043 [US2] Implementar Product (`GET/POST /products`, `GET /products/{id}`) con caché Redis (TTL 60 s, invalidación al crear) y verificación de rol `admin` en `services/product/app/main.py` (depende de T039)
- [X] T044 [US2] Implementar Order (`POST/GET /orders`, `GET /orders/{id}`): consulta de precios al servicio Product reenviando el JWT del usuario (con NetworkPolicy Order → Product), cálculo de total, publicación de `order.created` y consumidor de `payment.processed` que fije `PAID` o `PAYMENT_FAILED`, en `services/order/app/main.py` (depende de T040, T043)
- [X] T045 [US2] Implementar Payment: consumidor de `order.created`, aprobación si `amount ≤ 10000`, publicación de `payment.processed` y `GET /payments/{orderId}` solo para el dueño, en `services/payment/app/main.py` (depende de T041)
- [X] T046 [US2] Implementar Notification: consumidor de `order.created` y `payment.processed`, registro de la notificación, comprobante JSON en el bucket S3 `receipts` y `GET /notifications`, en `services/notification/app/main.py` (depende de T042)
- [X] T047 [P] [US2] Crear `Dockerfile` de Product, Order, Payment y Notification en `services/{product,order,payment,notification}/Dockerfile`
- [X] T048 [US2] Desplegar los cuatro servicios con el módulo de T013 y añadir sus rutas protegidas en Kong (`infra/modules/edge/`, `infra/envs/local/main.tf`) con NetworkPolicies de Order → Product
- [X] T049 [US2] Prueba de mensajería resiliente en `tests/static/test_resilience.ps1`: escalar Payment a 0, crear orden, recuperar y confirmar `PAID`; forzar fallos y confirmar mensaje en DLQ
- [X] T050 [US2] Ejecutar "Flujo de compra" con Newman y guardar la salida en `docs/evidencias/us2-flujo-compra.txt`

**Checkpoint**: US1 y US2 funcionan; flujo de compra completo en < 1 min (SC-002)

---

## Phase 5: User Story 5 - Despliegue, destroy y documentación reproducibles (Priority: P2)

**Goal**: Un estudiante despliega y destruye todo en su PC con la guía y obtiene todos los entregables.

**Independent Test**: En un PC limpio, seguir el README: `check-prereqs` → `up` → pruebas → `down`; sin residuos.

- [X] T051 [P] [US5] Crear `scripts/up.ps1` (construir imágenes, `terraform init` y `apply` en dos etapas según T011, esperar pods `Ready`, imprimir URL y credenciales de demo) y `scripts/down.ps1` (`terraform destroy`, eliminar clúster kind, volúmenes y estado local; FR-030)
- [X] T052 [P] [US5] Crear `docs/arquitectura.md` con un glosario (puerta de entrada = API Gateway = Kong), el diagrama de arquitectura en Mermaid (borde WAF → Kong → servicios, datos, mensajería, observabilidad, zonas lógicas) y la tabla de equivalencias de [research.md](research.md#tabla-de-equivalencias) con limitaciones
- [X] T053 [P] [US5] Crear `docs/endpoints.md` generado a partir de [contracts/openapi.yaml](contracts/openapi.yaml) con ejemplos `curl` y copiar el contrato a `docs/openapi.yaml`
- [X] T054 [P] [US5] Crear script `scripts/render-manifests.ps1` que ejecute `helm template` por servicio y deje los manifiestos Kubernetes en `k8s/rendered/` (entregable)
- [X] T055 [US5] Completar la colección Postman/Insomnia en `tests/api/` con todas las carpetas (Auth, Usuarios, Productos, Órdenes, Pagos, Notificaciones) y variables `baseUrl` y `token`, y documentar su uso
- [X] T056 [US5] Escribir `README.md` en español: objetivo, requisitos mínimos de CPU/RAM/disco, perfil reducido, instalación de herramientas gratuitas, despliegue, pruebas, destroy, solución de problemas y costo cero (FR-027, FR-029)
- [ ] T057 [US5] Validar la guía en frío: ejecutar `check-prereqs` → `up` → pruebas → `down` y comprobar que no quedan contenedores, volúmenes ni estado; probar también el respaldo y la restauración de PostgreSQL con `scripts/backup-db.ps1` (`pg_dump`/`psql`, FR-011); registrar tiempos y resultado en `docs/evidencias/us5-despliegue-destroy.txt` (SC-006)

**Checkpoint**: Los 7 entregables existen y el ciclo despliegue/destroy es reproducible

---

## Phase 6: User Story 3 - Alta disponibilidad y escalabilidad horizontal (Priority: P3)

**Goal**: Demostrar escalado automático bajo carga y tolerancia a la pérdida de una zona lógica.

**Independent Test**: k6 hace que el HPA de Order pase de 2 a 4 réplicas y vuelva a 2; al detener el nodo de `zone-b` la API sigue respondiendo.

- [X] T058 [P] [US3] Configurar en `infra/envs/local/main.tf` mínimos de 2 réplicas, máximos de 4 y umbral de CPU del HPA por servicio, `topologySpreadConstraints` y PodDisruptionBudget en `charts/microservice/`
- [X] T059 [P] [US3] Crear `tests/load/orders.js` (k6: login, creación de órdenes con carga creciente) y `tests/load/run-load.ps1` que ejecute k6 en Docker y registre réplicas con `kubectl get hpa -w`
- [X] T060 [P] [US3] Crear `tests/load/zone-failure.ps1`: `docker stop` del nodo worker de `zone-b`, sondeo continuo de `/products` y medición de la interrupción (< 2 min), y restauración del nodo
- [X] T061 [US3] Ejecutar ambas pruebas y guardar resultados en `docs/evidencias/us3-escalado.txt` y `docs/evidencias/us3-zona.txt` (SC-003, SC-004)
- [X] T062 [US3] Verificar y documentar que las réplicas quedan repartidas entre `zone-a` y `zone-b` (`kubectl get pods -o wide`) en `docs/evidencias/us3-distribucion.txt`

**Checkpoint**: Escalado y disponibilidad demostrados con evidencia

---

## Phase 7: User Story 4 - Observabilidad y alarmas (Priority: P3)

**Goal**: Logs, métricas, trazas, panel y alarmas con notificación.

**Independent Test**: Generar tráfico y errores; ver métricas en Grafana, traza en Jaeger, logs en Loki y alarma disparada con notificación.

- [X] T063 [US4] Crear `infra/modules/observability/` con kube-prometheus-stack (Prometheus, Alertmanager, Grafana), Loki + Promtail y Jaeger all-in-one con OTLP; perfil `reduced` desactiva Loki y Jaeger; Grafana y Jaeger NO se publican en el anfitrión: se accede con `kubectl port-forward` a demanda (`scripts/open-grafana.ps1`, `scripts/open-jaeger.ps1`, solo 127.0.0.1)
- [X] T064 [P] [US4] Añadir ServiceMonitor por servicio en `charts/microservice/templates/servicemonitor.yaml` y NetworkPolicy que permita a Prometheus leer `/metrics`
- [X] T065 [P] [US4] Crear `infra/modules/observability/rules.tf` con `PrometheusRule` para errores 5xx (> 5 % en 5 min), latencia p95 (> 1 s), CPU/memoria (> 80 %), base de datos caída, profundidad de colas (> 100) y mensajes en DLQ (≥ 1), con umbrales como variables en `infra/envs/local/variables.tf` (FR-021)
- [X] T066 [P] [US4] Crear receptor webhook local en `infra/modules/observability/webhook.tf` (Deployment sencillo que registre cada alerta) y configurarlo en Alertmanager
- [X] T067 [P] [US4] Crear panel Grafana en `infra/modules/observability/dashboards/platform.json` (peticiones, errores, latencia, réplicas, colas por servicio)
- [ ] T068 [US4] Verificar trazas end-to-end Gateway → Order → mensajería → Payment en Jaeger y que los logs en Loki no contengan tokens ni contraseñas (`tests/static/test_log_hygiene.ps1`, FR-022); solo en perfil `full`
- [X] T069 [US4] Provocar un error 5xx y saturación, confirmar la alarma y el registro del webhook en < 5 min y guardar capturas/salidas en `docs/evidencias/us4-observabilidad.txt` (SC-005)

**Checkpoint**: Todas las historias funcionan y son observables

---

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T070 [P] Crear `tests/static/run-static.ps1` que ejecute `terraform fmt -check`, `terraform validate`, `tflint`, `checkov -d infra` y `terraform plan` (revisado) y registre la salida en `docs/evidencias/estatico.txt`
- [ ] T071 [P] Ejecutar `trivy image` sobre las 6 imágenes y `trivy config` sobre `charts/` y `infra/`, corregir hallazgos críticos/altos o justificarlos por escrito en `docs/seguridad.md` (SC-007)
- [X] T072 [P] Documentar en `docs/seguridad.md` las limitaciones conocidas (IAM de LocalStack no aplicado, sin TLS entre pods, volúmenes sin cifrar, clave privada en el estado local)
- [ ] T073 Ejecutar de principio a fin [quickstart.md](quickstart.md) en un despliegue limpio y actualizarlo con los comandos finales
- [ ] T074 Revisión final contra la constitución y SC-001 a SC-008 (todos los entregables presentes, README completo, evidencia archivada)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sin dependencias
- **Foundational (Phase 2)**: depende de Setup; BLOQUEA todas las historias
- **US1 (P1)**: depende de Foundational; MVP
- **US2 (P2)**: depende de Foundational y del borde de US1 (T030, T031) para exponer rutas
- **US5 (P2)**: depende de que existan servicios y pruebas (US1, US2) para validar la guía; sus documentos pueden redactarse antes
- **US3 (P3)** y **US4 (P3)**: dependen de US2 (necesitan el flujo de compra para generar carga y trazas); son independientes entre sí
- **Polish**: depende de las historias deseadas

### Within Each User Story

- Pruebas primero (deben fallar), luego modelos → servicios → endpoints → despliegue → verificación
- Dentro de T007–T011: T007 antes de T008–T010; T011 al final

### Parallel Opportunities

- Setup: T002–T006 en paralelo
- Foundational: T008, T009, T010 (tras T007) en paralelo; T012 y T014–T020 en paralelo
- US1: T022–T024 en paralelo; T025–T026 y T029 en paralelo
- US2: T035–T038 y T039–T042 y T047 en paralelo
- US5: T051–T054 en paralelo
- US3: T058–T060 en paralelo; US3 y US4 pueden ir en paralelo
- Polish: T070–T072 en paralelo

### Parallel Example: User Story 2

```text
Task: "Modelo products en services/product/app/models.py"
Task: "Modelos orders/order_items en services/order/app/models.py"
Task: "Modelos payments en services/payment/app/models.py"
Task: "Modelos notifications en services/notification/app/models.py"
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Phase 1 → Phase 2 (plataforma base)
2. Phase 3: Auth + User + WAF/Kong con JWT
3. **Detenerse y validar**: 401 sin token, 200 con token, WAF bloquea carga maliciosa

### Incremental Delivery

1. Setup + Foundational → base lista
2. US1 → validar (MVP)
3. US2 → flujo de compra completo
4. US5 → README, diagrama, colección y ciclo despliegue/destroy
5. US3 y US4 → escalado, disponibilidad y observabilidad
6. Polish → análisis estático y revisión final

### Notes

- Por memoria del PC, desplegar primero con el perfil `reduced` y activar `full` solo para las demostraciones de US3/US4
- Confirmar las versiones de charts e imágenes al implementar (no se consultaron fuentes externas en el plan)
- Hacer commit tras cada tarea o grupo lógico (el repositorio aún no tiene git)
