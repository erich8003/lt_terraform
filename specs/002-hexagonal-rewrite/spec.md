# Feature Specification: Reescritura hexagonal de los microservicios

**Feature Branch**: `002-hexagonal-rewrite`

**Created**: 2026-12-17

**Status**: Draft

**Input**: User description: "Reescritura de los 6 microservicios Java (Auth, User, Product, Order, Payment, Notification) con arquitectura hexagonal (puertos y adaptadores) y principios SOLID (S, O, L, I, D), sin cambiar la API, los eventos, el esquema de base de datos ni la infraestructura."

## Contexto

La plataforma de la feature 001 ya funciona de punta a punta, pero su código está organizado por capas (controlador → repositorio → entidad), con reglas de negocio mezcladas con detalles de framework y de infraestructura. Esta feature reorganiza el **interior** de los seis servicios para que el negocio sea independiente de cómo se expone, se guarda o se comunica. **No agrega ni cambia funcionalidad visible.**

Las decisiones de diseño ya fueron tomadas por la persona responsable del proyecto: arquitectura hexagonal junto con los cinco principios SOLID, separación estricta entre dominio y persistencia (con traducción explícita entre ambos), dependencias hacia el interior, un manejador por tipo de evento y casos de uso como unidades propias.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - El comportamiento externo no cambia (Priority: P1)

Como consumidor de la plataforma (cliente de la API o servicio que lee eventos), quiero que todo siga funcionando exactamente igual después de la reescritura, para que el cambio interno no me afecte.

**Why this priority**: Una reescritura que rompe el contrato externo no sirve. Es la condición de aceptación de todo lo demás.

**Independent Test**: Con la plataforma redesplegada, ejecutar el flujo completo (registro, login, crear producto como admin, crear orden, pago, notificación) y la colección de pruebas de API; los resultados deben ser idénticos a los previos a la reescritura.

**Acceptance Scenarios**:

1. **Given** la plataforma redesplegada con los servicios reescritos, **When** se ejecuta el flujo registro → login → producto → orden → pago → notificación, **Then** cada paso devuelve los mismos códigos de estado y las mismas estructuras de respuesta que antes.
2. **Given** una orden de monto mayor al límite de aprobación, **When** se procesa, **Then** el pago queda rechazado, la orden pasa a fallo de pago y se genera la notificación de pago rechazado, igual que antes.
3. **Given** un evento ya procesado que se entrega por segunda vez, **When** llega al servicio, **Then** no se duplica ningún efecto (idempotencia preservada).
4. **Given** cualquier petición sin token o con token inválido, **When** llega al gateway, **Then** se responde 401 sin enrutar, como antes.

---

### User Story 2 - El negocio se prueba sin infraestructura (Priority: P2)

Como desarrollador, quiero ejecutar las reglas de negocio de cada servicio en pruebas que no necesiten framework, base de datos ni mensajería, para que las pruebas sean rápidas y señalen directamente la regla que falla.

**Why this priority**: Es el beneficio principal que justifica la reescritura.

**Independent Test**: Ejecutar solo las pruebas de dominio y de casos de uso de un servicio y comprobar que corren sin levantar contexto de aplicación ni base de datos, en segundos.

**Acceptance Scenarios**:

1. **Given** el código del dominio de cualquier servicio, **When** se inspeccionan sus dependencias, **Then** no depende de ningún framework de aplicación, de persistencia ni de mensajería.
2. **Given** un caso de uso, **When** se prueba, **Then** sus dependencias externas (repositorios, publicador de eventos, caché, catálogo, almacén de recibos) se sustituyen por dobles simples, sin infraestructura real.
3. **Given** las reglas de negocio actuales (por ejemplo, límite de aprobación del pago, una orden solo visible a su dueño, credenciales no reveladas en el login fallido), **When** se revisan las pruebas, **Then** cada una tiene una prueba de dominio o de caso de uso que no usa infraestructura.

---

### User Story 3 - Cambiar un detalle técnico sin tocar el negocio (Priority: P2)

Como desarrollador, quiero que reemplazar un detalle técnico (por ejemplo, el mecanismo de caché, el almacenamiento de recibos o el canal de eventos) solo afecte a su adaptador, para poder evolucionar la plataforma sin reescribir reglas de negocio.

**Why this priority**: Demuestra que la separación es real y no solo de carpetas.

**Independent Test**: Sustituir un adaptador por una implementación alternativa (aunque sea en memoria) sin modificar el dominio ni los casos de uso, y comprobar que el servicio sigue pasando sus pruebas.

**Acceptance Scenarios**:

1. **Given** un servicio con su caché o su almacén de recibos detrás de un puerto, **When** se sustituye el adaptador por otro, **Then** ningún archivo de dominio ni de casos de uso cambia.
2. **Given** un tipo de evento nuevo, **When** se agrega soporte, **Then** basta con añadir un manejador para ese tipo, sin modificar los existentes.

---

### User Story 4 - La arquitectura se hace cumplir sola (Priority: P3)

Como responsable del proyecto, quiero que las reglas de dependencia de la arquitectura se verifiquen automáticamente, para que no se degraden con el tiempo.

**Why this priority**: Sin verificación automática la separación se erosiona; pero la reescritura entrega valor aun sin ella.

**Independent Test**: Introducir deliberadamente una dependencia prohibida (dominio → framework) y comprobar que la verificación falla.

**Acceptance Scenarios**:

1. **Given** una dependencia del dominio hacia infraestructura, **When** se ejecuta la verificación de arquitectura, **Then** falla indicando la regla violada.
2. **Given** el código final, **When** se ejecuta la verificación, **Then** pasa sin excepciones.

---

### User Story 5 - El diseño cumple los principios SOLID (Priority: P2)

Como responsable del proyecto, quiero que el código de los seis servicios cumpla los cinco principios SOLID de forma comprobable, para que sea fácil de entender, extender y probar.

**Why this priority**: SOLID es parte de la decisión original junto con la arquitectura hexagonal; ambos se verifican juntos.

**Independent Test**: Revisar un servicio contra una lista de comprobación por principio (una razón de cambio por clase, extensión sin modificación, sustitución de adaptadores, puertos pequeños, dependencias hacia abstracciones) y ejecutar las pruebas con dobles de cada puerto.

**Acceptance Scenarios**:

1. **Given** cualquier clase de caso de uso, **When** se describe su propósito, **Then** se explica con una sola frase y una sola razón de cambio (S).
2. **Given** un nuevo tipo de evento, **When** se agrega su manejador, **Then** no se modifica ningún manejador ni caso de uso existente (O).
3. **Given** un puerto con una implementación real y una en memoria, **When** se intercambian, **Then** las pruebas del caso de uso pasan con ambas sin cambios (L).
4. **Given** un caso de uso, **When** se revisan los puertos que recibe, **Then** cada puerto solo expone las operaciones que ese caso de uso utiliza (I).
5. **Given** el código de dominio y de aplicación, **When** se revisan sus dependencias, **Then** apuntan solo a abstracciones; las implementaciones concretas se ensamblan fuera de ellos (D).

### Edge Cases

- Un servicio tiene lógica que hoy vive en el controlador o en el listener (por ejemplo, decidir la aprobación de un pago): debe pasar al dominio o a un caso de uso, no quedar en el adaptador.
- Si la traducción entre el modelo de dominio y el de persistencia pierde un campo, los datos ya guardados dejarían de leerse: el esquema existente debe seguir siendo compatible sin migraciones nuevas.
- Un evento mal formado o de tipo desconocido no debe tumbar el consumidor; el comportamiento actual (reintentos y cola de mensajes fallidos) se conserva.
- Si la caché o el almacén de recibos fallan, el servicio sigue degradando con gracia como hoy.
- Las pruebas existentes que dependían de detalles internos (clases, nombres de paquetes) pueden necesitar adaptarse; su intención se conserva, no se eliminan.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Los seis servicios (Auth, User, Product, Order, Payment, Notification) MUST organizarse en tres zonas separadas: dominio (reglas de negocio), aplicación (casos de uso y puertos) y adaptadores (entrada y salida).
- **FR-002**: El dominio MUST NOT depender de ningún framework de aplicación, de persistencia, de seguridad, de mensajería ni de red.
- **FR-003**: El modelo de dominio MUST ser independiente del modelo de persistencia; la traducción entre ambos MUST ser explícita y estar aislada en el adaptador de persistencia.
- **FR-004**: Cada interacción con el exterior (guardar y leer datos, publicar eventos, consultar el catálogo de productos de otro servicio, caché, almacén de recibos) MUST definirse como un puerto del lado de la aplicación y ser implementada por un adaptador.
- **FR-005**: Cada operación de negocio (por ejemplo, registrar usuario, iniciar sesión, crear producto, crear orden, procesar pago, registrar notificación) MUST ser un caso de uso con una única responsabilidad.
- **FR-006**: Cada tipo de evento consumido MUST tener su propio manejador; el consumidor MUST seleccionar el manejador sin estructuras de decisión por tipo en un único lugar.
- **FR-007**: Los adaptadores de entrada (HTTP y consumo de eventos) MUST limitarse a traducir la petición o el evento a una llamada al caso de uso y la respuesta al formato externo; MUST NOT contener reglas de negocio.
- **FR-008**: La API HTTP (rutas, métodos, cuerpos, códigos de estado, mensajes de error), los eventos publicados y consumidos (tipos, estructura, temas y colas) y el esquema de base de datos MUST permanecer idénticos.
- **FR-009**: La infraestructura (módulos de Terraform, chart, gateway, mensajería, observabilidad) MUST NOT requerir cambios; las imágenes se reconstruyen y se redespliegan con el mismo procedimiento.
- **FR-010**: La idempotencia de los consumidores, la validación del token en cada servicio, la autorización por rol y los límites de seguridad actuales MUST conservarse.
- **FR-011**: Cada servicio MUST tener pruebas de dominio y de casos de uso que se ejecuten sin contexto de aplicación, base de datos ni mensajería, además de pruebas de adaptadores contra la infraestructura simulada que ya se usa.
- **FR-012**: Las 31 pruebas existentes MUST seguir pasando o ser reemplazadas por pruebas de intención equivalente; la cobertura de comportamiento MUST NOT disminuir.
- **FR-013**: Las reglas de dependencia (el dominio no depende de la aplicación ni de los adaptadores; la aplicación no depende de los adaptadores) MUST poder verificarse automáticamente y formar parte de la ejecución de pruebas.
- **FR-014**: La documentación (README, arquitectura, plan y guía de desarrollo) MUST describir la nueva organización de cada servicio, en español.
- **FR-015**: Los módulos de apoyo (webhook de alertas, exportador de métricas de colas) MUST quedar fuera del alcance mientras no contengan lógica de negocio.
- **FR-016** (SOLID — responsabilidad única): cada clase MUST tener una sola razón para cambiar; en particular, los casos de uso hacen una operación de negocio, los adaptadores solo traducen y los manejadores atienden un único tipo de evento.
- **FR-017** (SOLID — abierto/cerrado): agregar un tipo de evento, un canal de salida o una variante de una regla MUST lograrse añadiendo código nuevo, sin modificar casos de uso ni manejadores existentes.
- **FR-018** (SOLID — sustitución de Liskov): toda implementación de un puerto (real, en memoria o de prueba) MUST ser intercambiable sin que los casos de uso lo noten, respetando el mismo contrato (resultados, errores y casos límite).
- **FR-019** (SOLID — segregación de interfaces): los puertos MUST ser pequeños y específicos de lo que cada caso de uso necesita; ningún caso de uso MUST depender de métodos que no usa.
- **FR-020** (SOLID — inversión de dependencias): los casos de uso y el dominio MUST depender de abstracciones (puertos), nunca de implementaciones concretas; las implementaciones se entregan desde el exterior (inyección), y el ensamblado de dependencias queda aislado en la configuración de cada servicio.

### Key Entities

- **Servicio**: unidad desplegable con responsabilidad propia; se compone de dominio, aplicación y adaptadores.
- **Dominio**: reglas y conceptos del negocio de un servicio (credencial, perfil, producto, orden, pago, notificación) sin dependencias técnicas.
- **Caso de uso**: operación de negocio única, con entrada y salida definidas, que orquesta el dominio mediante puertos.
- **Puerto**: contrato que la aplicación necesita del exterior (persistir, publicar, consultar, cachear, almacenar).
- **Adaptador**: implementación de un puerto o punto de entrada (HTTP, eventos) que traduce entre el mundo exterior y la aplicación.
- **Manejador de evento**: unidad que atiende exactamente un tipo de evento.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El flujo completo de punta a punta y la colección de pruebas de API dan resultados idénticos a los previos a la reescritura (0 diferencias de código de estado o estructura).
- **SC-002**: 100% de las reglas de negocio listadas por servicio tienen al menos una prueba que corre sin infraestructura.
- **SC-003**: Las pruebas de dominio y de casos de uso de un servicio se ejecutan en menos de 5 segundos, sin levantar contexto de aplicación.
- **SC-004**: 0 dependencias del dominio hacia frameworks o infraestructura, comprobado automáticamente en cada ejecución de pruebas.
- **SC-005**: 0 cambios en rutas, esquemas de eventos, migraciones de base de datos y código de infraestructura respecto de la feature 001.
- **SC-006**: Los seis servicios reconstruidos y redesplegados quedan listos y atendiendo tráfico, sin reinicios inesperados, tras el despliegue.
- **SC-007**: Agregar el soporte para un tipo de evento nuevo en un servicio de prueba requiere agregar archivos, sin modificar los existentes (salvo el registro del manejador, si lo hubiera).
- **SC-008**: Una revisión por principio (S, O, L, I, D) de los seis servicios no encuentra incumplimientos; los comprobables automáticamente (dependencias hacia abstracciones) se verifican en cada ejecución de pruebas, y el resto queda registrado en una lista de comprobación en la documentación.

## Assumptions

- El destinatario principal de esta feature es el equipo de desarrollo; el "usuario" de las historias es quien mantiene el código, además de los consumidores externos que no deben notar cambios.
- Se reutiliza la pila tecnológica ya decidida en la feature 001; no se agregan tecnologías nuevas sin consultarlo (la herramienta para verificar las reglas de arquitectura se decidirá en la planificación, con opciones).
- Los seis servicios se reescriben todos; el orden de migración se define en el plan, con un servicio a la vez y la red de pruebas existente verde en cada paso.
- El módulo compartido `common` sigue existiendo para lo que es técnico y transversal; lo que sea de negocio no se comparte entre servicios.
- No hay datos productivos que migrar: el entorno es local y reproducible.
- La plataforma de la feature 001 está desplegada y operativa como línea base de comparación.
