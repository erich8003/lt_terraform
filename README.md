# Plataforma de microservicios segura con Terraform (local y gratuita)

Reto 4: arquitectura de microservicios **segura, escalable y observable**, creada con **Terraform** y ejecutada **en tu propio PC con software gratuito** (sin cuenta de nube ni costo). Los componentes de AWS del reto se sustituyen por equivalentes locales; la tabla está en [docs/arquitectura.md](docs/arquitectura.md#tabla-de-equivalencias-aws--local-gratuito).

| Entregable | Dónde |
|---|---|
| Código Terraform | [infra/](infra/) (módulos: cluster, edge, data, messaging, security, observability, microservice) |
| Diagrama de arquitectura | [docs/arquitectura.md](docs/arquitectura.md) |
| Manifiestos Kubernetes | [charts/microservice/](charts/microservice/) (se despliegan con Terraform) y [k8s/rendered/](k8s/rendered/) (renderizados) |
| Endpoints documentados | [docs/endpoints.md](docs/endpoints.md) y [docs/openapi.yaml](docs/openapi.yaml) |
| Colección Postman | [tests/api/](tests/api/) |
| Evidencia de pruebas | [docs/evidencias/](docs/evidencias/) |
| Especificación y plan | [specs/001-secure-microservices-terraform/](specs/001-secure-microservices-terraform/) |

## Servicios

Auth (registro, login, emite JWT) · User (perfiles) · Product (catálogo con caché) · Order (órdenes) · Payment (pago simulado) · Notification (avisos y comprobantes). Java 21 + Spring Boot 3.5 (Maven multimódulo en `services/`), un contenedor y una base de datos por servicio.

## Requisitos

- **Windows 11** (también sirve Linux/macOS adaptando los scripts) con **Docker Desktop** (WSL2) en ejecución.
- **Recursos recomendados:** 6 CPU, 16 GB de RAM y 30 GB de disco → perfil `full`. Con 8 GB de RAM use el **perfil reducido** (`profile = "reduced"` en `infra/envs/local/terraform.tfvars`, o `scripts/up.ps1 -Profile reduced`): sin Loki ni Jaeger y con menos réplicas.
- **Herramientas gratuitas** (los identificadores de `winget` son ejemplos; verifique con `winget search`):

  ```powershell
  winget install Hashicorp.Terraform Kubernetes.kind Kubernetes.kubectl Helm.Helm
  winget install EclipseAdoptium.Temurin.21.JDK  # Java 21 para compilar los servicios
  # Maven 3.9: descargar el binario de https://maven.apache.org/download.cgi y agregarlo al PATH
  winget install OpenJS.NodeJS.LTS            # luego: npm install -g newman
  winget install Grafana.k6                    # prueba de carga (opcional: se puede usar la imagen Docker)
  pip install checkov                          # análisis de seguridad de Terraform
  winget install AquaSecurity.Trivy            # análisis de imágenes
  winget install TFLint.TFLint                 # lint de Terraform
  ```

  Compruebe todo con `scripts/check-prereqs.ps1`.

## Despliegue

```powershell
# 1. Verificar prerrequisitos
scripts/check-prereqs.ps1

# 2. Desplegar (construye imágenes, crea el clúster kind y aplica Terraform por etapas)
scripts/up.ps1                       # o: scripts/up.ps1 -Profile reduced
```

`up.ps1` hace: construye las imágenes → crea el clúster kind → carga las imágenes → instala CNI y LocalStack → abre un `port-forward` **temporal** a LocalStack (127.0.0.1:4566) y aplica el resto de Terraform. El proceso tarda unos minutos (objetivo: < 30 min en una máquina recomendada).

Al terminar:

- API: `https://localhost:8443` (certificado autofirmado).
- Administrador de demostración: `admin@lt.local`; contraseña: `terraform -chdir=infra/envs/local output -raw admin_password`.
- Grafana: `scripts/open-grafana.ps1` → http://127.0.0.1:3000 (usuario `admin`; contraseña con `terraform -chdir=infra/envs/local output -raw grafana_password`).
- Jaeger: `scripts/open-jaeger.ps1` → http://127.0.0.1:16686.
- Solo el puerto 8443 queda publicado en el anfitrión.

### Prueba rápida

```powershell
curl.exe -sk -o NUL -w "%{http_code}`n" https://localhost:8443/products   # 401: sin token
```

Más ejemplos en [docs/endpoints.md](docs/endpoints.md).

## Pruebas

```powershell
$pw = terraform -chdir=infra/envs/local output -raw admin_password

# API de extremo a extremo (colección Postman con Newman)
newman run tests/api/lt-microservices.postman_collection.json -e tests/api/local.postman_environment.json --insecure --env-var adminPassword=$pw

# Seguridad, red y mensajería
tests/static/test_network_isolation.ps1
tests/static/test_rate_limit.ps1
tests/static/test_resilience.ps1 -AdminPassword $pw
tests/static/test_log_hygiene.ps1 -AdminPassword $pw

# Escalabilidad y alta disponibilidad
tests/load/run-load.ps1 -AdminPassword $pw        # k6: el HPA de Order pasa de 2 a 4 réplicas
tests/load/zone-failure.ps1 -AdminPassword $pw    # detiene el nodo de zone-b

# Calidad estática y pruebas unitarias
tests/static/run-static.ps1
```

Pruebas unitarias de los servicios (no requieren el clúster):

```powershell
mvn -B -ntp -f services/pom.xml test
```

Para usar Postman/Insomnia importe la colección y el entorno de [tests/api/](tests/api/) y desactive la verificación SSL (certificado autofirmado). La contraseña del admin se coloca en la variable `adminPassword` del entorno.

## Observabilidad

- **Métricas:** cada servicio expone `/metrics`; Prometheus las recoge (`ServiceMonitor`). Panel "Plataforma de microservicios" en Grafana.
- **Logs:** JSON estructurado → Loki (perfil `full`); nunca contienen tokens ni contraseñas.
- **Trazas:** OpenTelemetry → Jaeger (perfil `full`).
- **Alarmas** (Alertmanager → receptor local, visible con `kubectl logs -n observability deploy/alert-webhook`): errores 5xx, latencia p95, CPU, memoria, base de datos caída, servicio sin réplicas, cola con muchos mensajes y mensajes en DLQ. Umbrales en `infra/envs/local/variables.tf` (`alert_thresholds`).

## Destroy

```powershell
scripts/down.ps1                 # terraform destroy + elimina clúster, volúmenes, estado y kubeconfig
scripts/down.ps1 -PruneImages    # además borra las imágenes lt/* de Docker
```

Tras el destroy no quedan contenedores, clúster, volúmenes ni estado local.

## Respaldo de la base de datos

```powershell
scripts/backup-db.ps1 -Action backup -Database order_db
scripts/backup-db.ps1 -Action restore -File backups/<archivo>.sql -Database order_db
```

## Estructura

```text
infra/            Terraform (envs/local + módulos)
charts/           Chart Helm genérico de microservicio
services/         common/ + auth, user, product, order, payment, notification (cada uno: domain / application / adapter; ver docs/arquitectura.md)
tests/            api (Postman), load (k6), static (verificaciones)
scripts/          up, down, build-images, check-prereqs, backup-db, ...
docs/             arquitectura, endpoints, seguridad, evidencias
specs/            especificación, plan y tareas (Spec Kit)
```

## Solución de problemas

- **`up.ps1` falla al crear el clúster con el cifrado de etcd:** en `infra/modules/cluster/variables.tf` ponga `etcd_encryption = false` (el montaje de archivos de kind en Windows depende de Docker Desktop) y documente la limitación.
- **Pods en `Pending`/`OOMKilled`:** use el perfil reducido o aumente la memoria de Docker Desktop (WSL2).
- **`terraform validate` reclama versiones de providers/charts:** las versiones de los charts (`calico`, `kong`, `ingress-nginx`, `kube-prometheus-stack`, `loki-stack`, `localstack`) están fijadas en los módulos; actualícelas si el repositorio ya no las publica.
- **Kong rechaza todo con 401 tras un token válido:** el plugin `post-function` valida `aud`; revise `kubectl logs -n edge deploy/kong` y el orden de plugins (`jwt` debe ejecutarse antes).
- **LocalStack no responde durante el `apply`:** compruebe que no haya otro proceso en el puerto 4566 y vuelva a ejecutar `scripts/up.ps1` (es idempotente).

## Costo

**Cero.** Todo el software es gratuito y se ejecuta localmente; no se usa ninguna cuenta de nube.

## Limitaciones

Ver [docs/seguridad.md](docs/seguridad.md) y la tabla de equivalencias: IAM no se aplica en LocalStack Community, no hay TLS entre pods ni Multi-AZ real (se demuestra con nodos en zonas lógicas).
