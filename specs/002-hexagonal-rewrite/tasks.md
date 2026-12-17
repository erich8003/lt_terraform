---

description: "Tareas de la reescritura hexagonal + SOLID"
---

# Tasks: Reescritura hexagonal de los microservicios

**Input**: [spec.md](spec.md), [plan.md](plan.md), [quickstart.md](quickstart.md)

**Tests**: se incluyen (la spec exige pruebas de dominio y de casos de uso sin infraestructura, FR-011).

**Regla de oro**: tras cada servicio, `mvn -B -ntp -f services/pom.xml test` debe quedar verde antes de pasar al siguiente. API, eventos, esquema (Flyway) e infraestructura NO se tocan.

**Estructura por servicio** (ejemplo `<svc>` en `services/<svc>/src/main/java/lt/platform/<svc>/`): `domain/`, `application/` (casos de uso) + `application/port/`, `adapter/in/web/`, `adapter/in/messaging/`, `adapter/out/persistence/`, y los demás adaptadores de salida (`http`, `events`, `cache`, `storage`) según el servicio.

## Phase 1: Setup

- [X] T001 Ejecutar `mvn -B -ntp -f services/pom.xml test` y registrar la línea base (31 pruebas verdes) en `specs/002-hexagonal-rewrite/quickstart.md`
- [X] T002 Verificar con `kubectl` que la plataforma de la feature 001 está operativa y repetir el flujo de punta a punta para tener la referencia de códigos y cuerpos (registro → login → producto → orden → pago → notificación)

## Phase 2: Foundational (bloquea las migraciones por servicio)

- [X] T003 Crear en `services/common/src/main/java/lt/platform/common/events/` la interfaz `EventHandler` (`String type()` y `void handle(EventEnvelope e)`) y la clase `EventDispatcher` que recibe `List<EventHandler>`, los indexa por tipo y despacha sin `switch` (tipo desconocido: se registra y se ignora, igual que hoy)
- [X] T004 [P] Prueba `services/common/src/test/java/lt/platform/common/events/EventDispatcherTest.java`: despacha al manejador correcto, ignora tipos desconocidos, no necesita Spring
- [X] T005 Documentar en `docs/arquitectura.md` la organización por paquetes (domain / application / adapter), las reglas de dependencia y la lista de comprobación SOLID (FR-014)

**Checkpoint**: `mvn test` verde con `common` actualizado

## Phase 3: User Story 2 y 3 — Reescritura servicio por servicio (Priority: P2)

**Meta**: dominio puro, casos de uso con puertos pequeños, adaptadores que solo traducen, un manejador por evento; pruebas de dominio y de casos de uso sin Spring.

### 3.1 payment (fija el patrón)

- [X] T006 [US2] Crear `payment/domain/Payment.java` (POJO con la regla de aprobación: monto ≤ límite) y `PaymentStatus` en `services/payment/src/main/java/lt/platform/payment/domain/`
- [X] T007 [P] [US2] Crear puertos en `payment/application/port/`: `PaymentRepository` (guardar, buscar por orden) y `PaymentEvents` (publicar `payment.processed`)
- [X] T008 [US2] Crear casos de uso en `payment/application/`: `ProcessPayment` (idempotente por orden, aplica la regla, guarda, publica) y `GetPayment`; `@Transactional` solo aquí
- [X] T009 [US2] Mover la entidad JPA a `payment/adapter/out/persistence/PaymentEntity.java` + `JpaPaymentRepository` y el adaptador `PaymentPersistenceAdapter` con `toDomain()`/`fromDomain()` a mano
- [X] T010 [US2] Crear adaptador de eventos `payment/adapter/out/events/SnsPaymentEvents.java` (usa `EventPublisher` de common)
- [X] T011 [US2] Crear `payment/adapter/in/messaging/OrderCreatedHandler.java` (implementa `EventHandler`, tipo `order.created`) y el listener SQS que delega en `EventDispatcher` + `IdempotentHandler`
- [X] T012 [US2] Mover el controlador a `payment/adapter/in/web/PaymentController.java` (solo traduce HTTP ↔ `GetPayment`; misma ruta y mismo JSON)
- [X] T013 [P] [US2] Pruebas sin Spring: `payment/domain/PaymentDomainTest.java` (aprobada/rechazada en el límite) y `payment/application/ProcessPaymentTest.java` con dobles en memoria de los puertos (incluye idempotencia)
- [X] T014 [US2] Eliminar las clases antiguas de `payment/` (`Payment`, `PaymentRepository`, `OrderEventsListener`, controlador antiguo), adaptar `PaymentTest` existente a la nueva ubicación y ejecutar `mvn test` del módulo

### 3.2 notification

- [X] T015 [US2] Crear `notification/domain/Notification.java` y `NotificationType` en `services/notification/src/main/java/lt/platform/notification/domain/`
- [X] T016 [P] [US2] Puertos en `notification/application/port/`: `NotificationRepository` y `ReceiptStorage`
- [X] T017 [US2] Casos de uso en `notification/application/`: `RegisterNotification` (por evento: creada, pago aprobado/rechazado; guarda recibo si aplica, tolerando fallo del almacén) y `ListNotifications`
- [X] T018 [US2] Adaptadores de salida: `notification/adapter/out/persistence/` (entidad JPA + mapeo a mano) y `notification/adapter/out/storage/S3ReceiptStorage.java`
- [X] T019 [US2] Un manejador por evento en `notification/adapter/in/messaging/` (`OrderCreatedHandler`, `PaymentProcessedHandler`, etc.) y listener que delega en `EventDispatcher`; eliminar `EventsListener` con su `switch`
- [X] T020 [US2] Mover `NotificationController` a `notification/adapter/in/web/` (misma ruta y JSON)
- [X] T021 [P] [US2] Pruebas sin Spring (`NotificationDomainTest`, `RegisterNotificationTest`) de dominio y de `RegisterNotification` (incluye fallo del almacén de recibos); adaptar `NotificationTest` y ejecutar `mvn test` del módulo

### 3.3 user

- [X] T022 [US2] Crear `user/domain/Profile.java` en `services/user/src/main/java/lt/platform/user/domain/` (con la regla de actualización de nombre y teléfono)
- [X] T023 [P] [US2] Puerto `user/application/port/ProfileRepository` y casos de uso `GetMyProfile`, `UpdateMyProfile`, `CreateProfileOnRegistration` (idempotente)
- [X] T024 [US2] Adaptadores: `user/adapter/out/persistence/` (entidad JPA + mapeo), `user/adapter/in/messaging/UserRegisteredHandler.java` + listener, `user/adapter/in/web/ProfileController.java` (mismas rutas y JSON)
- [X] T025 [P] [US2] Pruebas sin Spring de dominio y casos de uso; adaptar `UserApiTest`; eliminar clases antiguas; `mvn test` del módulo

### 3.4 product

- [X] T026 [US2] Crear `product/domain/Product.java` en `services/product/src/main/java/lt/platform/product/domain/`
- [X] T027 [P] [US2] Puertos en `product/application/port/`: `ProductRepository` y `ProductCache`; casos de uso `ListProducts` (cache-aside con degradación), `GetProduct`, `CreateProduct`
- [X] T028 [US2] Adaptadores: `product/adapter/out/persistence/` (entidad JPA + mapeo), `product/adapter/out/cache/RedisProductCache.java`, `product/adapter/in/web/ProductController.java` (rol `admin` para crear se conserva con `@PreAuthorize` en el adaptador web)
- [X] T029 [P] [US2] Pruebas sin Spring: casos de uso con caché en memoria y caché que falla (degrada); adaptar `ProductApiTest`; eliminar clases antiguas; `mvn test` del módulo

### 3.5 auth

- [X] T030 [US2] Crear `auth/domain/Credential.java` en `services/auth/src/main/java/lt/platform/auth/domain/`
- [X] T031 [P] [US2] Puertos en `auth/application/port/`: `CredentialRepository`, `PasswordHasher`, `TokenIssuer`, `UserEvents`; casos de uso `RegisterUser` (409 duplicado, publica `user.registered`) y `Login` (mensaje genérico ante fallo)
- [X] T032 [US2] Adaptadores: `auth/adapter/out/persistence/` (entidad JPA + mapeo), `auth/adapter/out/security/BCryptPasswordHasher.java` y `JwtTokenIssuer.java` (RS256, iss `lt-auth`, aud `lt-api`, 900 s), `auth/adapter/out/events/SnsUserEvents.java`
- [X] T033 [US2] Mover `AuthController` y DTO a `auth/adapter/in/web/` y la siembra del admin a `auth/adapter/in/config/` (mismas rutas y JSON)
- [X] T034 [P] [US2] Pruebas sin Spring de `RegisterUser` y `Login` con dobles (duplicado, credencial inválida sin revelar cuál campo falló); adaptar `AuthApiTest`; eliminar clases antiguas; `mvn test` del módulo

### 3.6 order

- [ ] T035 [US2] Crear `order/domain/` en `services/order/src/main/java/lt/platform/order/domain/`: `Order`, `OrderItem`, `OrderStatus` (cálculo del total, transiciones PAID / PAYMENT_FAILED)
- [ ] T036 [P] [US2] Puertos en `order/application/port/`: `OrderRepository`, `ProductCatalog`, `OrderEvents`; casos de uso `CreateOrder` (consulta precios, calcula total, guarda, publica), `GetOrder` (404 si es de otro usuario), `ListOrders`, `MarkOrderPaid`, `MarkOrderPaymentFailed`
- [ ] T037 [US2] Adaptadores: `order/adapter/out/persistence/` (entidades JPA con `@JoinColumn(name="order_id", nullable=false)` + mapeo a mano), `order/adapter/out/http/ProductCatalogClient.java` (reenvía el JWT), `order/adapter/out/events/SnsOrderEvents.java`
- [ ] T038 [US2] Un manejador por evento en `order/adapter/in/messaging/` (`PaymentApprovedHandler`, `PaymentDeclinedHandler`) y listener que delega en `EventDispatcher`; `order/adapter/in/web/OrderController.java` (mismas rutas, 202 al crear y mismo JSON)
- [ ] T039 [P] [US2] Pruebas sin Spring de dominio (total, transiciones) y `CreateOrder` con dobles; adaptar `OrderApiTest`; eliminar clases antiguas; `mvn test` del módulo

**Checkpoint**: los seis servicios reescritos y `mvn -B -ntp -f services/pom.xml test` verde

## Phase 4: User Story 1 — Comportamiento externo idéntico (Priority: P1)

**Prueba independiente**: flujo de punta a punta con los servicios reescritos redesplegados.

- [ ] T040 [US1] Comprobar las reglas de dependencia (FR-013, SC-004) con `grep` sobre los imports: (a) `domain` no importa `org.springframework`, `jakarta.persistence`, `com.fasterxml`, ni `lt.platform.<svc>.application` / `.adapter`; (b) `application` no importa `lt.platform.<svc>.adapter`. Ambas búsquedas deben devolver vacío
- [ ] T041 [US1] Comprobar que no cambió nada de infraestructura ni de migraciones: sin diferencias en `infra/`, `charts/` y `services/*/src/main/resources/db/migration/` (`git diff --stat` contra el commit previo a la reescritura) (SC-005)
- [ ] T042 [US1] Reconstruir imágenes con `scripts/build-images.ps1` y redesplegar con `scripts/up.ps1`; confirmar los 12 pods `Ready` sin reinicios inesperados (SC-006)
- [ ] T043 [US1] Repetir el flujo de punta a punta de T002 y ejecutar la colección Newman de `tests/api`; comparar códigos y cuerpos con la línea base (401 sin token, 403 de usuario normal al crear producto, orden → pago → notificación, pago rechazado sobre el límite) y exigir 0 diferencias (SC-001)
- [ ] T044 [US1] Probar idempotencia (reentregar un evento ya procesado: sin duplicados) y mensajes inválidos (un mensaje mal formado termina en la cola de mensajes fallidos tras 3 intentos)

## Phase 5: User Story 3 y 4 — Extensión y SOLID (Priority: P2)

- [ ] T045 [US3] Demostrar SC-007: agregar un manejador de ejemplo en un servicio sin modificar archivos existentes (solo el archivo nuevo) y verificar con `git status` antes de descartarlo
- [ ] T046 [US3] Demostrar sustitución: ejecutar un caso de uso con el adaptador real y con el doble en memoria (ya cubierto por las pruebas de T013, T021, T027) y dejar constancia en `docs/arquitectura.md`
- [ ] T047 [US4] Revisar los seis servicios contra la lista de comprobación SOLID (S, O, L, I, D) y registrar el resultado en `docs/arquitectura.md` (SC-008)

## Phase 6: Cierre

- [ ] T048 Actualizar `README.md` (estructura de `services/`, cómo correr las pruebas) y `docs/evidencias/` con la salida de `mvn test` (incluido el tiempo de las pruebas de dominio y casos de uso por módulo, SC-003) y del flujo de punta a punta
- [ ] T049 Ejecutar `quickstart.md` completo de principio a fin y confirmar SC-001 a SC-008

## Dependencias

- Phase 1 → Phase 2 → Phase 3 (en el orden payment → notification → user → product → auth → order) → Phase 4 → Phase 5 → Phase 6.
- Dentro de cada servicio: dominio → puertos y casos de uso → adaptadores → pruebas → limpieza.
- Los servicios son independientes entre sí; el orden fija el patrón con el más pequeño primero y deja los más grandes al final.

## Estrategia

MVP = payment migrado (T006–T014): valida el patrón completo con el servicio más pequeño. Luego se replica en los demás, un servicio por vez con pruebas verdes en cada paso, y al final un solo redespliegue (Phase 4).
