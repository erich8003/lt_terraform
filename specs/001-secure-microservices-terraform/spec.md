# Feature Specification: Arquitectura de microservicios segura con Terraform (local y gratuita)

**Feature Branch**: `001-secure-microservices-terraform`

**Created**: 2026-12-17

**Status**: Draft

**Input**: User description: "Reto 4: Construcción en Terraform de una arquitectura cloud de microservicios segura, escalable y observable en AWS, donde el acceso a los servicios esté protegido mediante autenticación por token JWT. Microservicios mínimos: Auth, User, Product, Order, Payment y Notification. Componentes cloud: VPC, subredes públicas y privadas, API Gateway, WAF, EKS o ECS, RDS/Aurora, S3, Redis/ElastiCache, SQS/SNS o EventBridge, CloudWatch/X-Ray, roles IAM, security groups. Entregables: código Terraform, diagrama, manifiestos K8s o definición ECS, endpoints documentados, colección Postman/Insomnia, README con despliegue y destroy, evidencia de pruebas."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Acceso protegido por token (Priority: P1)

Un cliente de la plataforma se registra e inicia sesión para obtener un token JWT, y lo usa para consumir los servicios. Cualquier petición sin token, con token inválido o expirado es rechazada en la puerta de entrada, antes de llegar a ningún microservicio.

**Why this priority**: Es la condición central del reto (seguridad) y el resto de funciones depende de ella.

**Independent Test**: Con solo el punto de entrada y el servicio de autenticación desplegados, solicitar un token y luego llamar a un endpoint protegido con y sin token; se verifica 200 con token válido y 401 en los demás casos.

**Acceptance Scenarios**:

1. **Given** un usuario registrado, **When** envía credenciales válidas al servicio de autenticación, **Then** recibe un token JWT con expiración definida.
2. **Given** una petición a cualquier ruta protegida sin token, **When** llega al punto de entrada, **Then** se responde 401 y la petición no alcanza ningún microservicio.
3. **Given** un token manipulado o expirado, **When** se usa en una ruta protegida, **Then** se responde 401/403 y queda registrado el intento.
4. **Given** un token válido, **When** se llama a una ruta protegida, **Then** la petición se enruta al microservicio correcto.

---

### User Story 2 - Flujo de negocio de compra entre microservicios (Priority: P2)

Un usuario autenticado consulta productos, crea una orden, se procesa el pago y recibe una notificación. Cada paso lo realiza un microservicio independiente con sus propios datos, y los pasos posteriores a la creación de la orden se coordinan de forma asíncrona.

**Why this priority**: Demuestra la independencia de responsabilidades y la comunicación entre servicios que pide el reto.

**Independent Test**: Ejecutar el flujo completo con la colección de pruebas de API: listar productos → crear orden → pago → notificación registrada; verificar cada resultado.

**Acceptance Scenarios**:

1. **Given** un usuario autenticado, **When** consulta el catálogo, **Then** el servicio de productos devuelve la lista.
2. **Given** un usuario autenticado, **When** crea una orden, **Then** el servicio de órdenes la registra y emite un evento de orden creada.
3. **Given** una orden creada, **When** se recibe el evento, **Then** el servicio de pagos procesa el pago y emite el resultado.
4. **Given** un pago resuelto, **When** se recibe el evento, **Then** el servicio de notificaciones registra/envía la notificación al usuario.
5. **Given** que un servicio consumidor está caído, **When** se emite un evento, **Then** el mensaje se conserva y se reintenta; si sigue fallando pasa a una cola de mensajes fallidos.
6. **Given** el servicio de usuarios, **When** un usuario consulta o actualiza su perfil, **Then** solo accede a sus propios datos.

---

### User Story 3 - Alta disponibilidad y escalabilidad horizontal demostradas (Priority: P3)

Un operador verifica que la plataforma sigue funcionando si una zona de disponibilidad falla y que los servicios aumentan sus réplicas automáticamente bajo carga.

**Why this priority**: Requisitos explícitos del reto, pero dependen de que la plataforma base y los servicios ya funcionen.

**Independent Test**: Ejecutar una prueba de carga y observar el aumento de réplicas; simular la pérdida de una zona y comprobar que el servicio responde.

**Acceptance Scenarios**:

1. **Given** servicios desplegados en al menos 2 zonas de disponibilidad, **When** se detiene una zona, **Then** la API continúa respondiendo desde la otra.
2. **Given** una carga creciente sobre un servicio, **When** se supera el umbral definido, **Then** el número de réplicas aumenta automáticamente y disminuye al terminar la carga.
3. **Given** la prueba de carga, **When** finaliza, **Then** queda archivada evidencia (métricas y salidas) del escalado.

---

### User Story 4 - Observabilidad y alarmas (Priority: P3)

Un operador consulta logs, métricas y trazas de cada servicio y recibe alertas cuando algo se degrada.

**Why this priority**: Requisito del reto; permite operar y validar las demás historias.

**Independent Test**: Generar tráfico y errores controlados, y comprobar que aparecen logs, métricas, trazas y que una alarma se dispara y notifica.

**Acceptance Scenarios**:

1. **Given** tráfico en la plataforma, **When** el operador abre el panel operativo, **Then** ve métricas de cada servicio.
2. **Given** una petición que atraviesa varios servicios, **When** se revisa la traza, **Then** se ve el recorrido completo.
3. **Given** una condición de error o saturación, **When** se supera el umbral, **Then** se dispara una alarma y se envía una notificación al operador.
4. **Given** los logs, **When** se inspeccionan, **Then** no contienen tokens, contraseñas ni datos de pago.

---

### User Story 5 - Despliegue y destrucción reproducibles con documentación (Priority: P2)

Un estudiante o evaluador sigue la guía para desplegar toda la plataforma desde cero en su propio PC, sin costo ni cuenta de nube, la prueba, y luego la destruye sin dejar recursos residuales.

**Why this priority**: Sin despliegue reproducible no es posible evaluar ninguna otra historia.

**Independent Test**: En un PC limpio con los prerrequisitos gratuitos documentados, seguir el README de principio a fin; comprobar que todo se crea, funciona y que tras el destroy no quedan contenedores, volúmenes ni estado.

**Acceptance Scenarios**:

1. **Given** un PC limpio y los prerrequisitos gratuitos documentados, **When** se siguen los pasos del README, **Then** la plataforma completa queda operativa sin pasos manuales adicionales.
2. **Given** la plataforma desplegada, **When** se ejecuta el destroy documentado, **Then** todos los recursos locales (contenedores, clúster, volúmenes, estado) se eliminan.
4. **Given** que algunos componentes de nube se reemplazan por equivalentes locales, **When** se revisa la documentación, **Then** existe una tabla de equivalencias con sus limitaciones y la evidencia alternativa.
3. **Given** el repositorio, **When** se revisan los entregables, **Then** existen diagrama, endpoints documentados, colección Postman/Insomnia y evidencia de pruebas.

---

### Edge Cases

- Token con firma válida pero de otro emisor o con audiencia incorrecta.
- Token expirado durante una operación larga o reloj desincronizado.
- Ráfaga de peticiones que supera el límite permitido (debe limitarse/bloquearse en la puerta de entrada).
- Petición con patrones maliciosos comunes (inyección, XSS): bloqueada por el firewall de aplicaciones.
- Servicio de pagos o notificaciones no disponible: el mensaje no se pierde y se reintenta.
- Mensaje duplicado entregado más de una vez: el procesamiento debe ser idempotente.
- Pérdida de una zona lógica (nodo) o reinicio de la base de datos.
- Destroy con almacenamiento de objetos o volúmenes con datos.
- PC sin recursos suficientes: la guía indica los mínimos y un perfil reducido.
- Un servicio intenta acceder a datos o secretos de otro servicio: debe ser denegado.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Toda la infraestructura MUST crearse, modificarse y destruirse exclusivamente mediante Terraform, sin pasos manuales.
- **FR-002**: El sistema MUST incluir los servicios Auth, User, Product, Order, Payment y Notification, cada uno ejecutándose en contenedores y con una única responsabilidad.
- **FR-003**: El servicio Auth MUST registrar usuarios, autenticarlos y emitir tokens JWT con expiración.
- **FR-004**: El punto de entrada (API Gateway) MUST validar el token JWT (firma, emisor, audiencia, expiración) antes de enrutar cualquier petición a rutas protegidas.
- **FR-005**: Las peticiones sin token o con token inválido MUST rechazarse con 401/403 sin alcanzar los microservicios.
- **FR-006**: Solo el punto de entrada protegido por un firewall de aplicaciones (WAF) MUST ser accesible desde el anfitrión; los microservicios, la base de datos y la caché MUST residir en una red privada no expuesta.
- **FR-007**: El WAF MUST aplicar reglas gestionadas contra ataques comunes y limitación de tasa.
- **FR-008**: El servicio User MUST gestionar perfiles; Product, el catálogo; Order, las órdenes; Payment, los pagos; y Notification, los avisos al usuario.
- **FR-009**: Cada microservicio MUST tener su propio almacén de datos o esquema, sin acceso directo a los datos de otro servicio.
- **FR-010**: La comunicación Order → Payment → Notification MUST ser asíncrona mediante colas/temas de mensajería, con reintentos y cola de mensajes fallidos, y procesamiento idempotente.
- **FR-011**: El sistema MUST usar una base de datos relacional aprovisionada por Terraform, con persistencia en volumen y respaldo/restauración documentados.
- **FR-012**: El sistema MUST incluir una caché en memoria para datos de acceso frecuente (p. ej., catálogo o sesiones).
- **FR-013**: El sistema MUST incluir almacenamiento de objetos (compatible con S3) para archivos (p. ej., comprobantes), sin acceso público.
- **FR-014**: La plataforma MUST distribuirse en al menos 2 zonas lógicas (nodos del clúster etiquetados como zonas distintas), con redes pública y privada diferenciadas y réplicas repartidas entre zonas.
- **FR-015**: Cada microservicio MUST escalar horizontalmente de forma automática según carga, con límites mínimo y máximo configurables.
- **FR-016**: Los secretos (claves de firma, credenciales de base de datos) MUST almacenarse en un gestor de secretos del entorno y no aparecer en código, variables en claro ni salidas.
- **FR-017**: Cada servicio MUST usar una identidad propia con mínimo privilegio, y las políticas de red MUST denegar por defecto y permitir solo el tráfico estrictamente necesario.
- **FR-018**: El acceso desde el cliente MUST usar TLS y los datos sensibles MUST protegerse (contraseñas con hash, secretos cifrados) en reposo.
- **FR-019**: Cada servicio MUST exponer un endpoint de salud usado para verificar su estado.
- **FR-020**: El sistema MUST centralizar logs estructurados, publicar métricas, generar trazas distribuidas y contar con un panel operativo.
- **FR-021**: El sistema MUST definir alarmas con notificación al operador para errores del servidor, latencia, uso de CPU/memoria, salud de la base de datos y acumulación de mensajes (incluida la cola de fallidos).
- **FR-022**: Los logs MUST NOT contener tokens, contraseñas ni datos de pago.
- **FR-023**: Todos los recursos MUST llevar etiquetas estándar (proyecto, entorno, propietario) y la configuración MUST parametrizarse por entorno.
- **FR-024**: Las imágenes de contenedor MUST almacenarse cargadas localmente en el clúster y analizadas en busca de vulnerabilidades con una herramienta gratuita.
- **FR-025**: El proyecto MUST entregar: código Terraform, diagrama de arquitectura, manifiestos Kubernetes, endpoints documentados, colección Postman/Insomnia, README con despliegue y destroy, y evidencia de pruebas, todo en español.
- **FR-026**: El proyecto MUST incluir pruebas de validación: formato y validación de Terraform, análisis estático de seguridad, pruebas de API (con/sin token, flujo de compra) y prueba de carga que demuestre el escalado.
- **FR-027**: Toda la solución MUST ejecutarse en el PC del estudiante usando solo software gratuito, sin cuentas de nube ni costos.
- **FR-028**: El proyecto MUST incluir una tabla de equivalencias entre los componentes del reto (VPC, API Gateway, WAF, EKS/ECS, RDS, S3, ElastiCache, SQS/SNS, CloudWatch/X-Ray, IAM, security groups) y su equivalente local, con limitaciones declaradas.
- **FR-029**: La guía MUST indicar prerrequisitos con versiones, requisitos mínimos de CPU/RAM/disco y un perfil reducido para equipos modestos.
- **FR-030**: El destroy MUST eliminar contenedores, clúster, volúmenes y estado local sin residuos.
- **FR-031**: La colección Postman/Insomnia MUST usar una variable de URL base para la puerta de entrada local.

### Key Entities

- **Usuario**: persona que se registra, autentica y tiene un perfil; identificador, correo, credenciales (protegidas) y rol.
- **Token de acceso**: credencial con emisor, audiencia, identidad del usuario, roles y expiración.
- **Producto**: ítem del catálogo con nombre, precio y disponibilidad.
- **Orden**: pedido de un usuario con ítems, total y estado (creada, pagada, fallida, etc.).
- **Pago**: intento de cobro asociado a una orden, con monto y resultado.
- **Notificación**: aviso enviado a un usuario sobre un evento (orden creada, pago resuelto).
- **Evento**: mensaje asíncrono entre servicios (orden creada, pago procesado) con identificador para idempotencia.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El 100 % de las peticiones sin token o con token inválido a rutas protegidas son rechazadas en la puerta de entrada, y 0 de ellas llegan a un microservicio (verificable en logs y pruebas).
- **SC-002**: Un usuario completa el flujo registro → login → ver productos → crear orden → pago → notificación en menos de 1 minuto, con todas las etapas verificables.
- **SC-003**: Con una zona lógica (nodo) fuera de servicio, la plataforma sigue atendiendo peticiones con una interrupción menor a 2 minutos.
- **SC-004**: Bajo una prueba de carga, al menos un servicio aumenta sus réplicas automáticamente (mínimo de 2 a 4) y las reduce al cesar la carga, con evidencia archivada.
- **SC-005**: Una condición de error provocada dispara una alarma y notifica al operador en menos de 5 minutos.
- **SC-006**: Un estudiante despliega la plataforma completa en su PC siguiendo solo el README, en menos de 30 minutos y sin pasos manuales no documentados; el costo total es cero y tras el destroy no quedan contenedores, volúmenes ni estado.
- **SC-007**: Las verificaciones estáticas (formato, validación, análisis de seguridad) pasan sin hallazgos críticos ni altos sin justificar.
- **SC-008**: Los 7 entregables solicitados existen y cada endpoint expuesto está documentado y cubierto por la colección de pruebas.

## Assumptions

- Por ser un ejercicio de curso, todo se ejecuta en el PC del estudiante (Windows 11 con Docker y WSL2), solo con software gratuito; no se requiere evidencia en la nube ni cuenta de AWS.
- Los componentes de AWS del reto se sustituyen por equivalentes locales o emulaciones gratuitas, cuya elección concreta se decide en el plan; las limitaciones se documentan.
- El orquestador local es Kubernetes ligero, por lo que se entregan manifiestos Kubernetes (no definiciones ECS).
- Los microservicios implementan lógica de negocio mínima (CRUD y flujo de compra) con un proceso de pago simulado; no se integra una pasarela de pago real.
- La notificación puede ser un registro y un correo/aviso simulado (sin proveedor externo de pago).
- No hay interfaz web de usuario final; el consumo es por API (Postman/Insomnia).
- Se usa un solo entorno de demostración, aunque la configuración es parametrizable para más.
- No se usa dominio propio; la puerta de entrada se expone en una dirección local.
- El lenguaje de implementación de los microservicios se define en el plan.
