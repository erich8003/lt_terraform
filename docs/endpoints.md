# Endpoints

Contrato completo: [openapi.yaml](openapi.yaml). Base: `https://localhost:8443` (certificado autofirmado: usar `-k` en curl o desactivar la verificación SSL en Postman). Salvo `/auth/register` y `/auth/login`, todas las rutas exigen `Authorization: Bearer <JWT>`; sin token o con token inválido el gateway responde **401** sin enrutar.

| Método | Ruta | Servicio | Auth | Descripción |
|---|---|---|---|---|
| POST | `/auth/register` | Auth | No | Registra un usuario (201, 409 duplicado, 422 datos inválidos) |
| POST | `/auth/login` | Auth | No | Devuelve el JWT (15 min) |
| GET | `/users/me` | User | JWT | Mi perfil |
| PATCH | `/users/me` | User | JWT | Actualiza nombre o teléfono |
| GET | `/products` | Product | JWT | Catálogo (con caché Redis) |
| POST | `/products` | Product | JWT `admin` | Crea producto |
| GET | `/products/{id}` | Product | JWT | Detalle |
| POST | `/orders` | Order | JWT | Crea una orden (202); dispara pago y notificación |
| GET | `/orders` | Order | JWT | Mis órdenes |
| GET | `/orders/{id}` | Order | JWT | Estado: `CREATED`, `PAID`, `PAYMENT_FAILED` |
| GET | `/payments/{orderId}` | Payment | JWT | Pago de una de mis órdenes |
| GET | `/notifications` | Notification | JWT | Mis notificaciones |

## Ejemplos

```bash
BASE=https://localhost:8443
# 1. Registrar y obtener token
curl -sk -X POST $BASE/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"ana@example.com","password":"Clave-segura-123","full_name":"Ana"}'
TOKEN=$(curl -sk -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"ana@example.com","password":"Clave-segura-123"}' | sed -E 's/.*"access_token":"([^"]+)".*/\1/')

# 2. Sin token -> 401
curl -sk -o /dev/null -w '%{http_code}\n' $BASE/products

# 3. Con token -> 200
curl -sk $BASE/products -H "Authorization: Bearer $TOKEN"

# 4. Crear una orden (necesita un producto existente)
curl -sk -X POST $BASE/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"items":[{"product_id":"<id>","quantity":2}]}'
```

El administrador de demostración es `admin@lt.local`; su contraseña se obtiene con `terraform -chdir=infra/envs/local output -raw admin_password`. Solo el admin puede crear productos.

## Reglas de negocio simuladas

- El pago es simulado: se **aprueba** si el total de la orden es ≤ 10000 y se **rechaza** si lo supera (`PAYMENT_FAILED`).
- No se reserva stock al crear la orden.
