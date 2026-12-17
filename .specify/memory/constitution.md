<!--
Sync Impact Report
Version change: 2.0.0 → 2.0.1 (PATCH: se aclara que el acceso de administración por `kubectl port-forward` en loopback está permitido)
Historial: 1.0.0 → 2.0.0 (MAJOR: el alcance pasa de "AWS real" a "100 % local y gratuito")
Principios modificados: I (estado local), II (componentes por equivalentes locales), III (EKS/ECS →
  contenedores locales), IV (2 AZ → 2 zonas lógicas/nodos), V (CloudWatch/X-Ray → pila de
  observabilidad local), VI (costos → costo cero y ejecución local), VII (evidencia local).
Secciones añadidas: Principio VIII (Equivalencias locales documentadas).
Secciones eliminadas: ninguna.
TODOs diferidos: ninguno.
-->
# Constitución de lt_terraform — Arquitectura de Microservicios Segura (Terraform, local y gratuita)

## Core Principles

### I. Infraestructura como Código Exclusiva con Terraform
Toda la infraestructura MUST crearse y modificarse únicamente con Terraform; no se permiten
pasos manuales ni scripts que creen recursos fuera de Terraform (los scripts solo pueden
invocar `terraform`, construir imágenes o ejecutar pruebas). El código MUST organizarse en
módulos reutilizables (red, cómputo, datos, mensajería, seguridad, observabilidad) con
variables tipadas y descritas. El estado MUST persistir en un backend local dentro del
proyecto, excluido del control de versiones. Las versiones de Terraform y de providers MUST
fijarse. Justificación: reproducibilidad, auditoría y destrucción limpia.

### II. Seguridad por Defecto (NON-NEGOTIABLE)
Todo acceso a los servicios MUST requerir un token JWT, validado por la puerta de entrada
(API Gateway) antes de enrutar la petición; ninguna ruta de negocio puede ser pública salvo
emisión de token (login/registro). Un firewall de aplicaciones (WAF) MUST proteger el punto
de entrada. Cada servicio MUST usar una identidad propia con mínimo privilegio (sin comodines
`*` salvo justificación escrita). El tráfico entre componentes MUST restringirse con
políticas de red (equivalentes a security groups) de denegación por defecto. Los secretos
MUST gestionarse mediante un gestor de secretos y nunca en código, variables en claro ni
repositorio. El cifrado en tránsito MUST aplicarse entre cliente y puerta de entrada (TLS) y
SHOULD aplicarse entre servicios; los datos sensibles MUST cifrarse en reposo cuando el
componente lo permita. Servicios, base de datos y caché MUST NOT exponerse fuera de la red
privada del clúster; solo la puerta de entrada es accesible desde el anfitrión de forma
permanente. Como única excepción, el acceso de administración (LocalStack durante el
`apply`, paneles de observabilidad) MUST hacerse con `kubectl port-forward` enlazado a
127.0.0.1, temporal y autenticado por el kubeconfig, sin publicar puertos en el clúster.

### III. Microservicios Independientes en Contenedores
Los seis servicios mínimos (Auth, User, Product, Order, Payment, Notification) MUST
ejecutarse en contenedores sobre un orquestador local, cada uno con una única
responsabilidad, su propia imagen, su propio ciclo de despliegue y su propio almacén de datos
o esquema (sin acceso cruzado). La comunicación entre servicios MUST ser por API documentada
o de forma asíncrona mediante colas/temas de mensajería; los flujos Order → Payment →
Notification MUST ser asíncronos y tolerantes a fallos (reintentos, DLQ, idempotencia).

### IV. Alta Disponibilidad y Escalabilidad Horizontal
La plataforma MUST distribuirse en al menos 2 zonas lógicas de disponibilidad (p. ej., nodos
del clúster etiquetados como zonas distintas) con réplicas repartidas entre ellas. Cada
servicio MUST escalar horizontalmente de forma automática (HPA) con métricas definidas y
límites mínimo y máximo. La escalabilidad MUST demostrarse con una prueba de carga cuyo
resultado se archive como evidencia, y la tolerancia a la pérdida de una zona lógica MUST
demostrarse apagando un nodo. Los servicios MUST ser sin estado.

### V. Observabilidad Completa
Cada servicio MUST emitir logs estructurados centralizados, métricas y trazas distribuidas
mediante una pila de observabilidad local gratuita. MUST existir alarmas con notificación al
operador al menos para errores 5xx, latencia, CPU/memoria, salud de la base de datos,
profundidad de colas y cola de fallidos, y un panel operativo. Los logs MUST NOT contener
tokens, contraseñas ni datos de pago.

### VI. Local, Gratuito y Reproducible
Toda la solución MUST ejecutarse en el PC del estudiante usando exclusivamente software
gratuito y sin cuentas de nube ni recursos de pago. MUST documentarse los requisitos mínimos
(CPU, RAM, disco, sistema operativo) y los tamaños por defecto MUST ser mínimos. El
despliegue y el destroy MUST ser reproducibles con una guía paso a paso, y el destroy MUST
eliminar contenedores, clústeres, volúmenes y estado sin residuos. La configuración MUST
parametrizarse por variables sin valores quemados, y los recursos MUST llevar etiquetas
estándar (proyecto, entorno, propietario).

### VII. Entregables Verificables
El proyecto MUST producir: código Terraform, diagrama de arquitectura, manifiestos
Kubernetes, endpoints documentados (OpenAPI), colección Postman o Insomnia, README con
despliegue y destroy, y evidencia de pruebas ejecutadas localmente. Una afirmación de
cumplimiento sin evidencia (salida de comandos, capturas o reportes) no se considera
cumplida.

### VIII. Equivalencias Locales Documentadas
El reto nombra componentes de AWS (VPC, subredes, API Gateway, WAF, EKS/ECS, RDS/Aurora, S3,
ElastiCache, SQS/SNS/EventBridge, CloudWatch/X-Ray, IAM, security groups). Cada uno MUST tener
un equivalente local gratuito, o su emulación, registrado en una tabla de equivalencias
(componente requerido → herramienta local → limitaciones) mantenida en el plan y en el
README. Cuando una emulación sea parcial, MUST declararse la limitación y la evidencia
alternativa. No se admiten componentes de pago ni cuentas de nube para cubrir una equivalencia.

## Restricciones Técnicas y de Seguridad

- Entorno: PC del estudiante (Windows 11) con Docker y herramientas gratuitas; sin nube.
- Autenticación: JWT firmado (el Auth Service emite; la puerta de entrada valida firma,
  emisor, audiencia y expiración); claves gestionadas fuera del código.
- Cada servicio MUST exponer un endpoint de salud usado en probes y health checks.
- Las imágenes MUST construirse localmente y analizarse en busca de vulnerabilidades con una
  herramienta gratuita.
- Solo la puerta de entrada (con WAF) es accesible desde el anfitrión.
- Idioma de la documentación: español.

## Flujo de Desarrollo y Puertas de Calidad

- Antes de desplegar, MUST pasar: `terraform fmt -check`, `terraform validate`, `tflint`,
  análisis de seguridad (`tfsec` o `checkov`) y `terraform plan` revisado.
- Las pruebas de API MUST cubrir: rechazo sin token (401), rechazo con token inválido o
  expirado, acceso con token válido y los flujos principales entre servicios.
- Los cambios MUST seguir el flujo Spec Kit (spec → plan → tareas → implementación).
- La evidencia de pruebas MUST guardarse en el repositorio (carpeta de evidencias).

## Governance

Esta constitución prevalece sobre otras prácticas del proyecto. Las enmiendas MUST
documentarse, justificarse y reflejarse en un nuevo número de versión. El versionado sigue
semver: MAJOR para eliminaciones o redefiniciones incompatibles de principios, MINOR para
nuevos principios o ampliación material, PATCH para aclaraciones. Toda revisión de cambios
MUST verificar el cumplimiento de estos principios; cualquier desviación MUST justificarse
por escrito en la sección de complejidad del plan correspondiente.

**Version**: 2.0.1 | **Ratified**: 2026-12-17 | **Last Amended**: 2026-12-17
