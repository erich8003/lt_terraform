# Quickstart: validación de extremo a extremo

Guía de validación local. Los comandos exactos se concretan al implementar (`tasks.md`); aquí se define el resultado esperado.

## Prerrequisitos (todo gratuito)
- Windows 11 con Docker Desktop (WSL2); 6 CPU, 16 GB RAM y 30 GB de disco recomendados (perfil reducido para 8 GB).
- Terraform ≥ 1.9, kubectl, kind, JDK 21, Maven 3.9, Node.js (para Newman), tflint, checkov, trivy.

## 1. Verificaciones estáticas
`terraform fmt -check`, `terraform validate`, `tflint`, `checkov -d infra`, `trivy image` sobre cada imagen.
**Esperado**: sin hallazgos críticos ni altos sin justificar (SC-007).

## 2. Despliegue
1. Construir imágenes y cargarlas en kind (`scripts/build-images.ps1`).
2. `scripts/up.ps1` (ejecuta `terraform init` y `apply` en dos etapas, con un port-forward temporal a LocalStack).
3. Esperar a que todos los pods estén `Ready`.
**Esperado**: plataforma operativa en menos de 30 min (SC-006); nodos en `zone-a` y `zone-b`.

## 3. Seguridad de acceso (Historia 1)
- `GET https://localhost:8443/products` sin token → **401**, y no hay registro en los logs de Product (SC-001).
- Token manipulado o expirado → **401**.
- `POST /auth/login` → token; `GET /products` con token → **200**.
- Petición con carga maliciosa (p. ej. `?q=<script>`) → bloqueada por el WAF (**403**).

## 4. Flujo de compra (Historia 2)
Ejecutar la colección `tests/api` con Newman: registro → login → crear producto (admin) → crear orden → consultar orden `PAID` → ver pago → ver notificaciones.
**Esperado**: flujo completo en < 1 min (SC-002). Con una orden de total > 10000 la orden pasa a `PAYMENT_FAILED`.

## 5. Mensajería resiliente
Escalar Payment a 0 réplicas, crear una orden y volver a escalar: la orden se procesa al recuperarse. Forzar fallos repetidos: el mensaje llega a la DLQ y se dispara la alarma.

## 6. Escalabilidad y disponibilidad (Historia 3)
- `k6 run tests/load/orders.js`: el HPA de Order pasa de 2 a 4 réplicas y vuelve a 2 al terminar (SC-004).
- `docker stop` del nodo de `zone-b`: la API sigue respondiendo desde `zone-a` en < 2 min (SC-003).

## 7. Observabilidad (Historia 4)
- Grafana (`scripts/open-grafana.ps1`, port-forward a 127.0.0.1:3000): panel con métricas por servicio.
- Jaeger (`scripts/open-jaeger.ps1`): traza que cruza Gateway → Order → mensajería → Payment.
- Provocar errores 5xx o saturación: alarma en Alertmanager y registro en el receptor webhook en < 5 min (SC-005).
- Buscar en Loki tokens o contraseñas: no deben aparecer.

## 8. Destroy
`terraform destroy` y `scripts/down.ps1`.
**Esperado**: sin contenedores, clúster, volúmenes ni estado residual (SC-006).

## Referencias
[contracts/openapi.yaml](contracts/openapi.yaml) · [contracts/events.md](contracts/events.md) · [data-model.md](data-model.md) · [research.md](research.md)
