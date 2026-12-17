# Implementation Plan: Reescritura hexagonal de los microservicios

**Branch**: `002-hexagonal-rewrite` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

## Summary

Reorganizar el interior de los seis servicios Java en tres paquetes (dominio, aplicación, adaptadores) sin cambiar API, eventos, esquema ni infraestructura. Decisiones del usuario: un módulo Maven por servicio, mapeo a mano entre dominio y entidades JPA, `@Transactional` de Spring en los casos de uso, sin herramientas adicionales de verificación (revisión de imports).

## Technical Context

**Language/Version**: Java 21, Spring Boot 3.5.16 (sin cambios, feature 001)
**Primary Dependencies**: las mismas; no se agrega ninguna
**Storage**: PostgreSQL + Flyway (esquema intacto)
**Testing**: JUnit 5 + Mockito; pruebas de dominio y casos de uso sin Spring; pruebas de adaptadores con H2/MockMvc como hoy
**Target Platform**: kind local (sin cambios)
**Project Type**: 6 microservicios en un Maven multimódulo
**Constraints**: API, eventos, migraciones e infraestructura idénticos (FR-008, FR-009)
**Scale/Scope**: ~1.700 líneas de Java en 6 servicios

## Constitution Check

| Principio | Estado |
|---|---|
| I. Terraform exclusivo | Sin cambios de infraestructura: cumple |
| II. Seguridad por defecto | Validación JWT y roles se conservan (FR-010): cumple |
| III. Microservicios independientes | Cada servicio mantiene sus datos y su código; nada de negocio compartido: cumple |

Sin violaciones.

## Estructura (por servicio, ejemplo `order`)

```text
services/order/src/main/java/lt/platform/order/
├── domain/          # Order, OrderItem, OrderStatus: Java puro, sin imports de Spring/JPA/Jackson
├── application/     # casos de uso (CreateOrder, GetOrder, ListOrders, MarkPaid...) y puertos
│   └── port/        # OrderRepository, ProductCatalog, EventPublisher (interfaces pequeñas)
└── adapter/
    ├── in/web/      # OrderController + DTO (records con validación)
    ├── in/messaging/# un manejador por tipo de evento (PaymentProcessedHandler...)
    ├── in/config/   # arranque propio del servicio (p. ej. siembra del admin en auth)
    └── out/         # persistence (entidad JPA + mapeo toDomain/fromDomain), http (ProductClient), events (SNS)
```

`common` sigue siendo solo técnico (seguridad, errores, sobre de eventos, idempotencia). El puerto `EventPublisher` y la idempotencia se quedan ahí.

## Reglas

- **Dominio**: sin `import org.springframework`, `jakarta.persistence`, `com.fasterxml`; solo JDK. Comprobable con `grep`.
- **Aplicación**: depende del dominio y de los puertos; puede usar `@Transactional` y `@Service`.
- **Adaptadores**: traducen; sin reglas de negocio. Una entidad JPA por agregado, con `toDomain()` / `fromDomain()` a mano.
- **Eventos**: un manejador por tipo (interfaz `EventHandler` con `type()`), y un despachador que los busca en un mapa; sin `switch`.
- **SOLID**: S (un caso de uso = una operación), O (nuevo evento = nuevo manejador), L (los puertos se prueban con dobles en memoria), I (puertos pequeños por caso de uso), D (los casos de uso reciben puertos por constructor).

## Orden de migración (un servicio a la vez, pruebas verdes en cada paso)

1. **payment** (el más pequeño; fija el patrón: dominio con la regla de aprobación, manejador de evento).
2. **notification**, **user**, **product** (cada uno con su particularidad: S3, perfil por evento, caché Redis).
3. **auth**, **order** (los más grandes: tokens/BCrypt y llamada HTTP a producto).
4. Reconstruir imágenes, redesplegar y repetir el flujo de punta a punta.

## Documentación

Actualizar README y `docs/arquitectura.md` con la organización por paquetes y una lista de comprobación SOLID. No hay cambios en `contracts/` ni en el modelo de datos de la feature 001 (por eso no se generan `data-model.md` ni `contracts/` nuevos).

## Reglas de negocio por servicio (base de SC-002)

Cada regla tiene al menos una prueba sin infraestructura (dominio o caso de uso):

| Servicio | Reglas |
|---|---|
| auth | Registro con correo duplicado da 409; el login fallido devuelve un mensaje genérico (no revela si falló el correo o la clave); el token dura 900 s, emisor `lt-auth`, audiencia `lt-api`; registrar publica `user.registered` |
| user | Un perfil por usuario creado a partir de `user.registered` (idempotente); solo se actualizan nombre y teléfono |
| product | Solo el rol `admin` crea productos; el listado usa caché y sigue funcionando si la caché falla |
| order | El total es la suma de precio × cantidad con el precio vigente del catálogo; una orden ajena responde 404; `payment.processed` aprobado → pagada, rechazado → fallo de pago |
| payment | Aprobado si el monto ≤ límite (10.000), rechazado si lo supera; un solo pago por orden; publica `payment.processed` |
| notification | Se registra una notificación por evento (orden creada, pago aprobado, pago rechazado); un fallo al guardar el recibo no impide registrar la notificación |
