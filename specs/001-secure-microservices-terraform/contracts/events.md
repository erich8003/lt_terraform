# Contratos de eventos

Mensajería con SNS (temas) y SQS (colas) emulados. Cada cola tiene una DLQ (`maxReceiveCount = 3`). Los consumidores son idempotentes por `event_id`.

## Sobre común

```json
{ "event_id": "uuid", "type": "string", "occurred_at": "ISO-8601", "data": { } }
```

## Temas y suscripciones

| Tema SNS | Publica | Colas suscritas (consumidor) |
|---|---|---|
| `user-events` | Auth | `user-q` (User) |
| `order-events` | Order | `payment-q` (Payment), `notification-q` (Notification) |
| `payment-events` | Payment | `order-q` (Order), `notification-q` (Notification) |

## Eventos

### `user.registered` (Auth → User)
`data`: `{ "user_id", "email", "full_name" }`. User crea el perfil.

### `order.created` (Order → Payment, Notification)
`data`: `{ "order_id", "user_id", "total" }`. Payment procesa el pago; Notification registra `ORDER_CREATED`.

### `payment.processed` (Payment → Order, Notification)
`data`: `{ "order_id", "user_id", "amount", "status": "APPROVED" | "DECLINED" }`. Order pasa a `PAID` o `PAYMENT_FAILED`; Notification registra `PAYMENT_APPROVED` o `PAYMENT_DECLINED`.

## Garantías
- Entrega al menos una vez; duplicados descartados con la tabla `processed_events`.
- Mensajes que fallan 3 veces van a la DLQ y disparan la alarma de cola de fallidos.
