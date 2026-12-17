# Modelo de datos

Cada servicio tiene su propia base PostgreSQL y usuario; ninguno accede a la base de otro (FR-009). Los identificadores son UUID.

## Auth (`auth_db`)
- **credentials**: `user_id` (PK), `email` (único), `password_hash` (Argon2/bcrypt), `role` (`user` | `admin`), `created_at`.
- Reglas: contraseña mínimo 8 caracteres; el hash nunca se registra en logs.

## User (`user_db`)
- **profiles**: `user_id` (PK), `email`, `full_name`, `phone`, `created_at`, `updated_at`.
- Reglas: un usuario solo lee y modifica su propio perfil (`sub` del JWT = `user_id`). Se crea al recibir el evento `user.registered`.

## Product (`product_db`)
- **products**: `id` (PK), `name`, `description`, `price` (decimal ≥ 0), `stock` (entero ≥ 0), `created_at`.
- Caché Redis: `products:list` y `product:{id}` (TTL 60 s), invalidada al modificar.
- Reglas: solo `admin` crea o modifica productos.

## Order (`order_db`)
- **orders**: `id` (PK), `user_id`, `status`, `total`, `created_at`, `updated_at`.
- **order_items**: `id` (PK), `order_id` (FK), `product_id`, `name_snapshot`, `unit_price`, `quantity`.
- **processed_events**: `event_id` (PK), `processed_at`.
- Estados: `CREATED` → `PAID` | `PAYMENT_FAILED`.
- Reglas: total = suma(precio × cantidad); un usuario solo ve sus órdenes; el precio se toma del catálogo al crear la orden.

## Payment (`payment_db`)
- **payments**: `id` (PK), `order_id` (único), `user_id`, `amount`, `status` (`APPROVED` | `DECLINED`), `created_at`.
- **processed_events**: `event_id` (PK), `processed_at`.
- Reglas: pago simulado; se aprueba si `amount ≤ 10000`, si no se rechaza (permite probar ambos caminos). Un `order_id` solo tiene un pago (idempotencia).

## Notification (`notification_db`)
- **notifications**: `id` (PK), `user_id`, `type` (`ORDER_CREATED` | `PAYMENT_APPROVED` | `PAYMENT_DECLINED`), `message`, `order_id`, `created_at`.
- **processed_events**: `event_id` (PK), `processed_at`.
- Reglas: se registra la notificación y, opcionalmente, se guarda un comprobante en el bucket S3 `receipts` (`{order_id}.json`).

## Eventos
Ver [contracts/events.md](contracts/events.md). Todo evento incluye `event_id`, `type`, `occurred_at` y `data`.

## Transiciones de estado de una orden

```text
POST /orders → CREATED ──(payment.processed APPROVED)──→ PAID
                  └──────(payment.processed DECLINED)──→ PAYMENT_FAILED
```
