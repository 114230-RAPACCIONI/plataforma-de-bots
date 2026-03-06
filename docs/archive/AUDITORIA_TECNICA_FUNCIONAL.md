# Auditoría técnica y funcional – Plataforma de Bots

**Fecha:** 4 de marzo de 2026  
**Ámbito:** Backend (plataforma-de-bots) + Frontend (bot-platform-dashboard)  
**Autor:** Auditoría técnica como Software Architect Senior

---

## 1. Resumen ejecutivo

La **Plataforma de Bots** es un sistema de microservicios (Java 17, Spring Boot 3.5.x) con API Gateway, doce microservicios de dominio y un dashboard Angular 19. El backend está en un monorepo Maven; el frontend en un proyecto separado bajo el mismo workspace.

**Fortalezas:** Arquitectura de microservicios clara, gateway único, JWT + API Key, rate limiting, flujo de pago con Mercado Pago, RAG en knowledge-service, auditoría y webhooks. Hay tests unitarios e integración en la mayoría de los servicios.

**Debilidades críticas:** X-Internal-Key opcional en desarrollo permite acceso a endpoints internos sin clave; inconsistencia en manejo de errores (identity sin `MethodArgumentNotValidException`); auditoría con handler muy limitado; falta de eventos asíncronos (todo síncrono REST); PostgreSQL no está en docker-compose; frontend y backend en repos distintos dificultan el deploy unificado.

**Veredicto:** Sistema viable para MVP y uso interno. Para producción comercial o escalabilidad SaaS hace falta endurecer seguridad, unificar manejo de errores, añadir observabilidad (métricas, traces) y definir una estrategia de eventos (event-driven) donde aplique.

---

## 2. Arquitectura actual

### 2.1 Visión general

- **Backend:** Monorepo Maven en `plataforma-de-bots/`. Un POM padre y 13 módulos: 12 servicios ejecutables + 1 librería compartida (`logging-config`).
- **API Gateway:** Spring Cloud Gateway en puerto 8080. Punto de entrada único para el frontend. Rate limiting (Redis o in-memory), CORS, propagación de JWT y resolución de X-API-Key contra api-key-service.
- **Frontend:** Angular 19 en `bot-platform-dashboard/` (proyecto separado). Consume solo el gateway (8080). `apiUrl` y `authApiUrl` apuntan al gateway en desarrollo.
- **Comunicación:** Solo REST síncrona. RestTemplate entre servicios; WebClient en el gateway para validar API Key. No hay mensajería (Kafka/RabbitMQ) ni eventos de dominio publicados.

### 2.2 Microservicios

| Servicio | Puerto | Responsabilidad | BD |
|----------|--------|------------------|-----|
| **api-gateway** | 8080 | Enrutado, CORS, rate limit, X-Internal-Key, validación API Key | Redis (rate limit) |
| **identity-service** | 8081 | Registro, login, JWT, refresh, verify-email, forgot/reset password, organizaciones y miembros | H2/PostgreSQL |
| **notification-service** | 8082 | Emails (verificación, bienvenida, suscripción, pago fallido, límite mensajes) vía SMTP/Thymeleaf | H2 (notification_records) |
| **payment-service** | 8083 | Preferencias Mercado Pago, webhook MP, callback, estado de pago | — |
| **subscription-service** | 8084 | Planes, suscripción actual, upgrade/cancel, uso, facturas, PDF, límites (can-create-bot, can-process-message) | H2/PostgreSQL |
| **api-key-service** | 8085 | CRUD API Keys, validación interna (X-Internal-Key), activar/desactivar | H2/PostgreSQL |
| **bot-catalog-service** | 8086 | CRUD bots, versiones, publicar, activar/desactivar; API interna para runtime | H2/PostgreSQL |
| **bot-runtime-service** | 8087 | Mensajes a bots (OpenAI), conversaciones, RAG vía knowledge-service | H2 (conversation_context, conversation_message) |
| **analytics-service** | 8088 | Uso, analytics por bot, conversaciones recientes (agrega datos de subscription, bot-catalog, bot-runtime) | — (solo lecturas a otros servicios) |
| **webhook-service** | 8089 | CRUD endpoints de webhook, entregas, retry; dispatch interno desde otros servicios | H2/PostgreSQL |
| **audit-service** | 8090 | Ingesta de eventos (interno), listado y export (CSV/PDF/Excel) por usuario | H2/PostgreSQL |
| **knowledge-service** | 8091 | Chunks por bot, búsqueda interna para RAG, embeddings (OpenAI) | H2/PostgreSQL |

### 2.3 Rutas del API Gateway

Todas bajo prefijo `/api/`:

- `/api/auth/**` → identity-service  
- `/api/subscriptions/**` → subscription-service  
- `/api/payments/**` → payment-service  
- `/api/user/bots/**` → bot-catalog-service  
- `/api/user/api-keys/**` → api-key-service  
- `/api/bot/message`, `/api/bot/health` → bot-runtime-service  
- `/api/analytics/**` → analytics-service  
- `/api/internal/on-user-registered` → identity-service (post-registro con JWT)  
- `/api/webhooks/**` → webhook-service  
- `/api/audit/**`, `/api/internal/audit/**` → audit-service  
- `/api/knowledge/**`, `/api/internal/knowledge/**` → knowledge-service  

**No expuestas por el gateway (solo llamadas servicio a servicio por URL directa):**

- `/api/notifications/**` (notification-service): solo identity, subscription, etc.  
- `/api/internal/*` de subscription, payment, api-key, bot-catalog, webhook (on-payment-approved, validate, bots, dispatch, etc.): cada servicio conoce la URL del otro vía env.

### 2.4 Comunicación entre servicios

- **RestTemplate** en la mayoría de los servicios (subscription, payment, identity, bot-catalog, bot-runtime, knowledge, webhook, api-key, audit).  
- **WebClient** solo en api-gateway para validar API Key contra api-key-service.  
- **Autenticación interna:** header `X-Internal-Key` (compartido). Si está vacío en configuración, varios servicios aceptan cualquier llamada interna (ver Riesgos).  
- No hay Feign ni cliente declarativo; no hay colas ni eventos de dominio.

### 2.5 Bases de datos

- **Redis:** solo en docker-compose, para rate limit del gateway.  
- **PostgreSQL:** referenciado en varios `pom.xml` y propiedades de producción; **no hay contenedor en docker-compose**. En desarrollo se usa H2 (memoria o archivo).  
- Cada servicio que persiste tiene su propio esquema (users, subscriptions, bots, api_keys, audit_events, webhook_endpoints, knowledge_chunks, etc.). No hay base compartida.

### 2.6 Seguridad

- **JWT:** identity-service emite access + refresh. Los servicios que necesitan usuario leen el token (filtros que extraen userId y lo ponen en contexto).  
- **X-Internal-Key:** validación en endpoints `/api/internal/*`. Si `app.internal.key` está vacío, en varios servicios se considera “válido” (no se exige clave).  
- **API Key:** el gateway valida X-API-Key contra api-key-service y añade X-User-Id y X-Bot-Id al request.  
- **CORS:** configurado en gateway y en cada servicio (orígenes desde env, por defecto localhost:4200, 3000, 5173).  
- **Rate limiting:** en gateway; ventana 60 s; límites para login/register y para /api/bot/message; clave por IP o por API Key.

### 2.7 Manejo de errores (backend)

- **GlobalExceptionHandler** con `@RestControllerAdvice` en todos los servicios.  
- **Inconsistencias:**  
  - **identity-service:** no maneja `MethodArgumentNotValidException`; fallos de validación (@Valid) devuelven el formato por defecto de Spring.  
  - **audit-service:** solo maneja `IllegalArgumentException`; el resto cae en respuestas genéricas de Spring.  
  - **bot-catalog, api-key, notification, bot-runtime:** manejan validación, IllegalArgument, IllegalState, Security, Exception genérica con cuerpo unificado (código, message, timestamp).  
- No hay contrato común de error (p. ej. RFC 7807) entre servicios.

### 2.8 Logging

- Módulo **logging-config** (Logback, correlation-id, opción JSON con logstash-logback-encoder).  
- Dependencia en todos los microservicios. Formato y MDC coherentes; no se ha verificado si en producción se usa JSON y si correlation-id se propaga entre llamadas HTTP.

### 2.9 Testing (backend)

- Tests unitarios y de integración en todos los servicios (controllers, services, clients, exception handlers).  
- Uso de JUnit 5, Mockito, MockMvc.  
- **Dockerfile** ejecuta `mvn install ... -DskipTests`; los tests no se ejecutan en la imagen.  
- No hay evidencia de tests E2E ni de contrato (Pact) entre servicios.

### 2.10 Docker y despliegue

- **Un solo Dockerfile** en raíz; build con `--build-arg SERVICE_NAME=<módulo>`.  
- **docker-compose.yml** levanta los 12 servicios + Redis. No incluye PostgreSQL ni el frontend.  
- Healthchecks con `wget` contra `/actuator/health`.  
- Dependencias entre servicios con `depends_on` y `condition: service_healthy` donde aplica.

---

## 3. Frontend (bot-platform-dashboard)

### 3.1 Stack y estructura

- **Angular 19**, standalone components, lazy loading por rutas.  
- **Servicios:** api.service (HTTP con baseUrl = gateway), auth.service (authApiUrl = gateway), auth.interceptor (Bearer, refresh en 401), y servicios por dominio (bot, subscription, analytics, audit, api-key, webhook, knowledge, organization).  
- **Rutas:** landing, login, register, forgot/reset password; bajo layout autenticado: dashboard, bots (list, new, detail, config), api-keys, subscription, analytics, organizations, billing (invoices), usage, webhooks, audit, settings (account, security).  
- **Guards:** authGuard y guestGuard.  
- **Estado:** no hay NgRx ni store global; estado en servicios y localStorage (tokens).

### 3.2 Integración con backend

- Todas las llamadas pasan por el gateway (8080).  
- Api.service inyecta Bearer desde localStorage; auth.interceptor añade token y hace refresh en 401 (excepto login/register/refresh).  
- Errores: 403/429/5xx se muestran con NotificationService (toast/warning); 401 tras fallo de refresh provoca logout y redirección a login.  
- **Discrepancia:** bot.service usa `patch` para activar bot (`/api/user/bots/${botId}/active`); el backend tiene PATCH y está alineado. api-key.service en frontend también usa patch para active; backend tiene PATCH; correcto.

### 3.3 Validaciones y UX

- Validaciones de formularios con Angular (required, email, etc.).  
- Manejo de error genérico: `error.error?.error || status + message`; no hay mapeo por código de error del backend.  
- No se detectan inconsistencias graves de flujo; el flujo de registro (register → on-user-registered vía apiUrl) está cubierto.

### 3.4 Lo que no está en este repo

- El frontend está en **otro proyecto** (bot-platform-dashboard). Deploy unificado (backend + frontend) requiere orquestación externa o incluir el front en el mismo pipeline/repo.

---

## 4. Estado funcional real

### 4.1 Funcionalidades completas (100 %)

- Registro e inicio de sesión (JWT, refresh).  
- Verificación de email y reenvío; forgot/reset password.  
- Post-registro: creación de suscripción inicial y envío de email de verificación (identity → subscription + notification).  
- Organizaciones y miembros (identity).  
- CRUD de bots y versiones; publicar versión; activar/desactivar bot.  
- CRUD de API Keys; activar/desactivar; validación en gateway.  
- Suscripciones: planes, current, subscribe, upgrade, cancel, usage, facturas y PDF.  
- Pagos: preferencia Mercado Pago, webhook, callback, estado de pago; activación de suscripción tras pago aprobado.  
- Mensaje a bot (bot-runtime con OpenAI, RAG con knowledge-service).  
- Límites: can-create-bot, can-process-message, record-message (subscription).  
- Webhooks: CRUD endpoints, entregas, retry.  
- Auditoría: ingesta desde otros servicios, listado y export (CSV/PDF/Excel).  
- Analytics: uso, por bot, conversaciones.  
- Knowledge: chunks por bot (CRUD); búsqueda interna para RAG.  
- Dashboard: todas las pantallas listadas en rutas tienen servicio y backend asociado.

### 4.2 Funcionalidades incompletas o parciales

- **Auditoría:** el handler de excepciones del audit-service es mínimo; cualquier otra excepción no tiene respuesta unificada.  
- **Identity:** validación de DTOs (@Valid) sin handler específico; mensajes de error de validación no unificados con el resto de la plataforma.  
- **Payment:** si Mercado Pago no está configurado (sin token), el frontend puede recibir 503; el flujo de “elegir plan y pagar” depende de env de producción.  
- **Notification:** modo “console” solo registra en log; no hay panel para ver historial de notificaciones enviadas en el dashboard.

### 4.3 Pensadas pero no terminadas / sin uso claro

- **Versionado de API:** no hay prefijo /v1/ en rutas; no hay estrategia de versionado documentada.  
- **Webhooks de Mercado Pago:** el payment-service recibe el webhook; la URL debe configurarse en MP y ser accesible (en dev suele requerir tunnel).  
- **OpenAPI/Swagger:** hay anotaciones en controllers; no se ha comprobado si el gateway o cada servicio exponen /v3/api-docs o swagger-ui de forma centralizada.

### 4.4 Endpoints que existen y uso

- **Notification-service** (`/api/notifications/*`): no está en el gateway; solo lo usan otros servicios. Correcto.  
- **Internal:** subscription (on-payment-approved, create-initial), payment (no expone internal al gateway), api-key (validate), bot-catalog (bots, active, config, by-user), webhook (dispatch), audit (events): todos son llamados por otros servicios por URL directa.  
- **Organizations:** bajo `/api/auth/organizations`; el gateway enruta con `/api/auth/**`. El frontend usa organization.service contra ese path. Correcto.

### 4.5 Lógica crítica en frontend vs backend

- **Elegir plan y redirección a pago:** el frontend llama a create-preference y redirige a la URL de Mercado Pago; el backend crea la preferencia y valida usuario. Correcto.  
- **Límites (can-create-bot, can-process-message):** el backend los expone y el bot-runtime/subscription los usan; el frontend podría ocultar acciones según respuesta, pero la decisión fuerte está en backend. Aceptable.  
- **Refresh de token:** el interceptor hace refresh en 401; si falla, logout. Lógica adecuada en frontend para UX; la autoridad sigue en identity-service.

---

## 5. Problemas técnicos detectados

### 5.1 Seguridad

- **X-Internal-Key en blanco:** En subscription, identity (internal), payment, api-key, bot-catalog, webhook, audit, etc., si `app.internal.key` (o equivalente) está vacío, `isValidKey` devuelve true. En producción, si no se define INTERNAL_KEY, cualquier cliente que alcance el puerto del servicio podría llamar a endpoints internos.  
- **Secrets en env:** JWT_SECRET, INTERNAL_KEY, MERCADOPAGO_ACCESS_TOKEN se inyectan por variable de entorno. Correcto; asegurar que en producción no haya valores por defecto débiles (p. ej. devJwtSecretKey...).  
- **CORS:** Configuración por lista de orígenes; en producción debe restringirse a los dominios del frontend.

### 5.2 Arquitectura y acoplamiento

- **Acoplamiento síncrono:** Todos los flujos son request/response. Si subscription o notification caen, el registro o el post-pago pueden fallar. No hay cola de “eventos de usuario registrado” o “pago aprobado” para reintentos y desacoplamiento.  
- **Duplicación de clientes:** Varios servicios tienen su propio “AuditClient”, “SubscriptionClient”, etc., con RestTemplate y lógica similar. No hay librería compartida de clientes (salvo que se considere excesivo para el tamaño actual).  
- **Gateway como punto único:** Correcto para el frontend; pero si el gateway cae, toda la UI deja de funcionar. No hay fallback ni múltiples réplicas documentadas en el compose.

### 5.3 Consistencia y calidad

- **Manejo de errores:** Diferente entre identity (sin MethodArgumentNotValidException), audit (solo IllegalArgumentException) y el resto. Dificulta que el frontend muestre mensajes coherentes.  
- **Validación:** Algunos DTOs con @Valid; en identity los errores de validación no se traducen a un formato estándar.  
- **Código muerto:** No se ha hecho un barrido exhaustivo; en general los controllers y servicios están usados.  
- **Concurrencia:** No se han revisado condiciones de carrera en suscripciones (p. ej. doble activación por doble webhook); subscription tiene UsageIdempotencyRecord para idempotencia de uso.

### 5.4 Escalabilidad y observabilidad

- **Escalabilidad:** RestTemplate por request; sin connection pooling documentado. Varios servicios podrían escalar horizontalmente si la BD lo permite; el gateway con Redis permite rate limit distribuido.  
- **Observabilidad:** No hay métricas (Prometheus) ni tracing (Sleuth/Zipkin) visibles en el código. Logs con correlation-id están preparados; falta integración con un stack de monitoreo.  
- **Health:** Actuator health en todos; el compose usa healthchecks. No hay readiness/liveness diferenciados en todos los servicios (notification tiene liveness).

### 5.5 Despliegue y entorno

- **PostgreSQL:** No está en docker-compose; producción asume BD externa. Documentar y automatizar migraciones (Flyway/Liquibase) si no están.  
- **Tests en Docker:** El Dockerfile hace `-DskipTests`; la imagen no garantiza que los tests pasen. Ideal ejecutar tests en CI antes del build de imagen.

---

## 6. Riesgos

| Riesgo | Impacto | Probabilidad | Mitigación sugerida |
|--------|--------|--------------|---------------------|
| INTERNAL_KEY vacío en producción | Alto | Media | Exigir clave en perfil prod; rechazar requests internos si falta. |
| Caída del gateway | Alto | Baja | Réplicas, healthchecks y orquestador que reinicie. |
| Falta de idempotencia en webhooks MP | Medio | Media | Validar idempotencia por id de notificación MP; ya existe lógica de external_ref. |
| Errores de validación inconsistentes | Bajo | Alta | Unificar GlobalExceptionHandler y formato de error (p. ej. RFC 7807). |
| Sin métricas/tracing en producción | Medio | Alta | Añadir métricas y tracing; alertas básicas. |
| Frontend y backend en repos distintos | Bajo | Media | Un solo pipeline que buildee ambos y despliegue de forma coordinada. |

---

## 7. Propuestas de mejora

### 7.1 Mejoras técnicas

- **Seguridad:**  
  - En perfil de producción, no aceptar requests a `/api/internal/*` si X-Internal-Key está vacío o no coincide.  
  - Revisar valores por defecto de JWT e INTERNAL_KEY en docker-compose/env.example; no usar claves de dev en prod.

- **Manejo de errores:**  
  - Introducir un DTO estándar de error (código, message, timestamp, opcionalmente path/fields).  
  - En identity-service añadir @ExceptionHandler para MethodArgumentNotValidException.  
  - En audit-service ampliar el GlobalExceptionHandler (IllegalStateException, Exception genérica) como en bot-catalog.

- **Comunicación entre microservicios:**  
  - Valorar Feign o WebClient con beans compartidos para reducir duplicación de clientes.  
  - Para flujos “post-registro” y “pago aprobado”, valorar un bus de eventos (Kafka/RabbitMQ) para desacoplar y permitir reintentos sin bloquear al usuario.

- **Observabilidad:**  
  - Logs estructurados (JSON) en producción y correlación de peticiones (correlation-id en headers y MDC).  
  - Métricas (Prometheus) y tracing (Sleuth/Zipkin o OpenTelemetry).  
  - Dashboards y alertas básicas (errores 5xx, latencia, disponibilidad del gateway).

- **Testing:**  
  - Ejecutar tests en CI antes del build de imagen; no usar -DskipTests en el pipeline principal.  
  - Tests E2E mínimos (p. ej. registro → login → crear bot) con backend levantado.  
  - Opcional: tests de contrato (Pact) entre gateway y servicios críticos.

- **Docker y deploy:**  
  - Incluir PostgreSQL en docker-compose para desarrollo local o documentar docker-compose.override para BD.  
  - Versionado de API: prefijo /v1/ y documentar política de compatibilidad.  
  - Unificar despliegue de frontend y backend (monorepo o pipeline único).

### 7.2 Mejoras funcionales

- **Panel de notificaciones:** Vista en el dashboard con historial de notificaciones enviadas (si notification_service persiste en notification_records).  
- **Reporting:** Informes de uso por período, exportación para facturación o compliance.  
- **Auditoría:** Filtros avanzados (por recurso, acción, rango de fechas) y retención configurable.  
- **Facturación:** Integración con facturación electrónica o exportación contable si el negocio lo requiere.  
- **Automatizaciones:** Alertas cuando se acerca el límite de mensajes o la suscripción vence; flujos de bienvenida post-pago.  
- **UX:** Mensajes de error traducidos y códigos de error documentados para el frontend; estados de carga y vacío consistentes en listas.

---

## 8. Roadmap técnico y funcional

### 8.1 Clasificación

- **Crítico (rojo):** Imprescindible para producción segura y estable.  
- **Importante (naranja):** Muy recomendable en corto plazo.  
- **Mejora evolutiva (verde):** Mejora continua y escalabilidad.

### 8.2 Fase 1 – Crítico (inmediato)

| Ítem | Descripción |
|------|-------------|
| Exigir X-Internal-Key en producción | En todos los InternalControllers y filtros que validen internal key: si perfil = prod y key vacía o inválida → 401. |
| Eliminar claves por defecto en producción | Asegurar que JWT_SECRET e INTERNAL_KEY no tengan valores de dev cuando NODE_ENV/SPRING_PROFILES=prod. |
| Unificar manejo de errores en identity y audit | Añadir MethodArgumentNotValidException en identity; ampliar handler en audit; formato de error común. |
| Tests en CI | Pipeline que ejecute mvn verify (con tests) antes de construir imágenes. |

### 8.3 Fase 2 – Importante (1–3 meses)

| Ítem | Descripción |
|------|-------------|
| Observabilidad básica | Métricas (Prometheus), health detallado, logs en JSON con correlation-id en prod. |
| PostgreSQL en desarrollo | Opción en docker-compose o compose override para usar Postgres en local. |
| Versionado de API | Introducir /v1/ y documentar en OpenAPI. |
| Idempotencia webhooks MP | Revisar y documentar manejo de notificaciones duplicadas (external_reference, payment_id). |
| Deploy unificado | Un pipeline que buildee backend + frontend y despliegue de forma coordinada. |

### 8.4 Fase 3 – Mejora evolutiva (3–6+ meses)

| Ítem | Descripción |
|------|-------------|
| Event-driven (post-registro, pago) | Cola de eventos para “user.registered” y “payment.approved”; consumidores (subscription, notification) desacoplados. |
| Tracing distribuido | OpenTelemetry o Sleuth/Zipkin para seguir una petición por todos los servicios. |
| Contratos (Pact) | Tests de contrato entre gateway y servicios críticos. |
| Panel de notificaciones y reporting | Ver historial de notificaciones; informes de uso y facturación. |
| Mejoras de auditoría | Filtros, retención, y posible archivo a largo plazo. |

---

## 9. Conclusión

La plataforma tiene una base sólida: microservicios bien delimitados, gateway único, autenticación JWT y por API Key, rate limiting, flujos de pago y suscripción, y un frontend que cubre los casos de uso principales. Los puntos críticos a resolver son la **seguridad de los endpoints internos** (X-Internal-Key obligatoria en producción), la **consistencia del manejo de errores** y la **ejecución de tests en CI**. Con una fase 1 aplicada y una fase 2 de observabilidad y despliegue, el sistema queda en condiciones para producción y para evolucionar hacia una oferta SaaS más escalable y observable.

---

*Documento generado a partir del análisis del código y configuración de los proyectos plataforma-de-bots y bot-platform-dashboard.*
