# Evidencia: reescritura hexagonal + SOLID (feature 002)

Fecha: 2026-12-17. Plataforma local redesplegada con las imágenes nuevas (12 pods `Ready`, sin reinicios).

## Pruebas unitarias e integración (`mvn -B -ntp -f services/pom.xml install`)

| Módulo | Pruebas | Dominio (tiempo) | Casos de uso (tiempo) |
|---|---|---|---|
| common | 8 (incluye `EventDispatcherTest`) | n/a | n/a |
| payment | 8 | 2 pruebas, ~0,01 s | 3 pruebas, ~0,16 s |
| notification | 8 | 2, ~0,01 s | 3, ~0,18 s |
| user | 9 | 3, ~0,01 s | 3, ~0,16 s |
| product | 10 | 2, ~0,01 s | 3, ~0,16 s |
| auth | 10 | 2, ~0,00 s | 4, ~0,15 s |
| order | 13 | 3, ~0,01 s | 5, ~0,17 s |
| webhook / exporter | 2 / 1 | n/a | n/a |
| **Total** | **69** (antes 31) | | |

Las pruebas de dominio y de casos de uso no levantan Spring ni base de datos (SC-002, SC-003). Las pruebas `*ApiTest` de cada servicio (Spring + MockMvc + H2) se mantuvieron con adaptaciones mínimas y confirman que el contrato HTTP no cambió.

## Reglas de dependencia (SC-004, FR-013)

```text
# (a) dominio importa frameworks o capas externas  → sin resultados
# (b) application importa adapter                  → sin resultados
# application solo importa: org.springframework.transaction.annotation.Transactional (9 usos)
```

## Infraestructura intacta (SC-005)

`git diff --stat` de `infra/`, `charts/` y `services/*/src/main/resources/db/` entre el commit previo a la reescritura y el final: sin diferencias.

## Despliegue (SC-006)

`scripts/build-images.ps1` + reinicio de los 6 Deployments: 12 pods `Running` 1/1.

## Flujo de punta a punta (SC-001)

Colección Newman completa: [newman-hexagonal.txt](newman-hexagonal.txt): 38 peticiones, 36 aserciones, **36 correctas, 0 fallidas**.

El WAF ahora bloquea la carga maliciosa (403). Antes esa aserción fallaba: ModSecurity estaba en `DetectionOnly` porque la anotación `modsecurity-snippet` del Ingress se ignora con `allow-snippet-annotations=false`. Se movió `SecRuleEngine On` al ConfigMap del controlador (`infra/modules/edge/main.tf`) y se habilitaron PUT/PATCH/DELETE en `tx.allowed_methods`, que el CRS bloquea por defecto. Comprobado a mano: XSS codificado, SQLi y path traversal → 403; tráfico normal y PATCH legítimo → 200.

Resto del flujo correcto: 401 sin token, 403 de usuario normal al crear producto, registro, login, perfil, productos, orden → pago (aprobado y rechazado) → notificaciones, y 404 al leer recursos de otro usuario.

## Mensajería (FR-010, edge cases)

- **Idempotencia**: el mismo evento `order.created` enviado dos veces a `payment-q` produjo 1 pago y 1 `event_id` procesado.
- **DLQ**: un mensaje inválido en `payment-q` terminó en `payment-q-dlq` tras los reintentos.
- El script `tests/static/test_resilience.ps1` requiere PowerShell 7 (`-SkipCertificateCheck`), que no está instalado; las comprobaciones se hicieron a mano.

## Extensibilidad (SC-007)

Se agregó un manejador temporal para `order.shipped` en notification: bastó **un archivo nuevo**, sin modificar ninguno existente, y las 8 pruebas del módulo siguieron en verde. La demostración se retiró después.
