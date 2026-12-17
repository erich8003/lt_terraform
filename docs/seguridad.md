# Seguridad: controles y limitaciones conocidas

## Controles implementados

| Control | Dónde |
|---|---|
| JWT RS256 obligatorio, validado en el borde antes de enrutar | Kong: plugin `jwt` (firma, `iss`, `exp`) + `post-function` (`aud`) — `infra/modules/edge/main.tf` |
| Validación de JWT en cada servicio (defensa en profundidad) | `services/common/.../security/SecurityConfig.java` |
| WAF (OWASP CRS) y límite de tasa | ingress-nginx + ModSecurity; `limit-rps` y 429 |
| Aislamiento de red | NetworkPolicy deny-all + reglas mínimas (Calico) |
| Una base de datos y un usuario por servicio | `infra/modules/data/` |
| Secretos generados por Terraform, nunca en código | `infra/modules/security/` |
| Secrets cifrados en reposo (etcd) | `EncryptionConfiguration` en `infra/modules/cluster/` |
| Contenedores no root, sistema de archivos de solo lectura, sin capacidades | `charts/microservice/templates/deployment.yaml` |
| Logs sin tokens ni contraseñas | formato JSON de Spring Boot sin registrar tokens ni claves; `tests/static/test_log_hygiene.ps1` |
| Bloqueo de acceso público al bucket | `aws_s3_bucket_public_access_block` |

## Limitaciones (entorno de curso local)

- **IAM de LocalStack Community no se aplica.** Se sustituye por ServiceAccounts sin token y NetworkPolicy; no hay políticas IAM efectivas.
- **Sin TLS entre pods.** El TLS termina en el WAF; el tráfico interno va en claro dentro del clúster.
- **Volúmenes sin cifrar.** El PVC de PostgreSQL usa el almacenamiento local del nodo.
- **La clave privada JWT y las contraseñas quedan en el estado local de Terraform** (`terraform.tfstate`, excluido de git). No compartir ese archivo.
- **Certificado TLS autofirmado:** los clientes deben aceptarlo explícitamente.
- **Sin rotación de secretos ni de claves.**
- **Pago y notificación simulados;** no hay pasarela real.
- El plugin `post-function` de Kong (validación de `aud`) debe confirmarse al desplegar: ver README, sección de solución de problemas.

## Análisis estático (checkov) y hallazgos aceptados

`tests/static/run-static.ps1` ejecuta checkov sobre `infra/`. Se corrigieron: cifrado de colas SQS y temas SNS, versionado del bucket, `securityContext` (sin escalada de privilegios, `drop ALL`, seccomp `RuntimeDefault`, no root en Redis y en el receptor de alertas y el exportador de colas), sondas de vida/disponibilidad y sistema de archivos de solo lectura donde es posible. Los hallazgos restantes se aceptan por ser un entorno local de curso:

| Check | Recurso | Justificación |
|---|---|---|
| CKV_AWS_18, 144, 145, CKV2_AWS_61, 62 | Bucket S3 `receipts` | Registro de acceso, replicación entre regiones, KMS, ciclo de vida y notificaciones no aplican: LocalStack Community es un único emulador local sin segundo bucket, región ni KMS. Con AWS real se activarían. |
| CKV_K8S_15 | Pods de infraestructura | Las imágenes `lt/<servicio>:local` se cargan en kind y no existen en un registro; `Always` impediría arrancar. |
| CKV_K8S_35 | Postgres, Redis, db-init | Las contraseñas llegan por variable de entorno desde un Secret; las imágenes oficiales las leen así. |
| CKV_K8S_43 | Imágenes de terceros | Se fijan por etiqueta de versión, no por digest, para poder leerse y actualizarse en el curso. |
