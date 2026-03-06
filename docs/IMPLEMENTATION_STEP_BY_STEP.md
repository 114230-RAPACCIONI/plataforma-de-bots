# Paso a paso — Funcionalidades faltantes y cobertura

**Objetivo:** Implementar solo lo que falta, reutilizando la estructura existente. Respetar responsabilidad de capas (Controller → Service → Domain/Repository) y mantener **cobertura ≥80%** en servicios críticos.

**Referencia de estado:** `IMPLEMENTATION_REPORT.md` (Phases 1–4 completadas).

---

## 1. Lo que ya está hecho (no reimplementar)

| Área | Estado | Dónde |
|------|--------|-------|
| Docker Compose | crm-service y automation-service incluidos | `docker-compose.yml` |
| Rate limit Redis | Opcional con `RATE_LIMIT_USE_REDIS=true` | api-gateway: `RateLimitRedisConfig`, `RedisRateLimitService` |
| OpenAPI / Swagger | Por servicio (springdoc), `/swagger-ui`, `/v3/api-docs` | Cada microservicio: `SecurityConfig` permite rutas, `@Operation` en controllers |
| CRM contactos/leads | Contact con `metadata` (JSON), Lead con `metadata` | crm-service: `Contact`, `Lead` |
| Inbox | Lista + detalle de mensajes por conversación | analytics + bot-runtime: `/api/analytics/conversations`, `.../conversations/{sessionId}/messages` |
| Analytics intents/latencia | IntentStats, UsageAggregate.totalLatencyMs, BotAnalyticsDTO | analytics-service |
| Webhooks + integraciones | CRUD, entregas, retry, Zapier | webhook-service |
| Event-driven | RabbitMQ, PlatformEventEnvelope, consumidores | platform-events, todos los servicios con listener |
| Error estándar | code, message, timestamp, path | GlobalExceptionHandler en identity, subscription, payment, webhook, audit |
| Tests de integración | Por servicio (MockMvc, contexto Spring) | `*IntegrationTest.java` en cada módulo |

---

## 2. Prioridad 1 — Cobertura de tests ≥80%

Varios servicios tienen mínimo JaCoCo por debajo de 80%. Subir cobertura **antes** de añadir features nuevas.

### 2.1 Umbrales actuales (referencia)

| Servicio | Mínimo actual | Objetivo |
|----------|----------------|----------|
| subscription-service | 0.43 | 0.80 |
| bot-runtime-service | 0.50 | 0.80 |
| payment-service | 0.50 | 0.80 |
| audit-service | 0.50 | 0.80 |
| webhook-service | 0.50 | 0.80 |
| bot-catalog-service | 0.50 | 0.80 |
| notification-service | 0.50 | 0.80 |
| identity-service, api-gateway, api-key-service | 0.80 | 0.80 (mantener) |

### 2.2 Pasos (por servicio)

1. **Identificar huecos:** Ejecutar `mvn verify -pl <servicio>` y abrir `target/site/jacoco/index.html`. Ver qué paquetes/clases están por debajo del 80%.
2. **Regla de capas:**  
   - **Controller:** tests con `@WebMvcTest` o integración con `MockMvc`; mockear servicios.  
   - **Service:** tests unitarios con mocks de repositorios y clientes (Given/When/Then).  
   - **Repository:** tests con `@DataJpaTest` o integración con H2 si hace falta.
3. **Estructura Given/When/Then:** En cada test: Given (datos y mocks), When (llamada al método/flujo), Then (aserciones).
4. **Subir mínimo en `pom.xml`:** En el plugin `jacoco:check`, cambiar `<minimum>` a `0.80` para ese servicio.
5. **Repetir** hasta que `mvn verify -pl <servicio>` pase.

**Orden sugerido:** subscription-service (crítico para facturación) → payment-service → bot-runtime-service → resto.

---

## 3. Prioridad 2 — Test E2E flujo crítico (opcional)

**Objetivo:** Un test (o suite) que valide: registro → login → crear bot → enviar mensaje vía gateway.

### 3.1 Opción A — Test contra gateway + servicios reales

1. Crear módulo o clase `e2e` (o dentro de api-gateway) que arranque gateway + identity + subscription + bot-catalog + bot-runtime (con perfiles test, H2).
2. Flujo:  
   - POST /api/auth/register → guardar token.  
   - POST /api/auth/login (o usar token de register).  
   - POST /api/user/bots (JWT) → crear bot, guardar botId.  
   - POST /api/user/api-keys (JWT) → crear API Key, guardar key.  
   - POST /api/bot/message con X-API-Key y body (botId, userId, message, sessionId).  
3. Aserciones: respuesta 200, body con success y message.

**Capas:** El test es “fuera” de los servicios; solo llama HTTP al gateway. No mezclar lógica de negocio en el test.

### 3.2 Opción B — Test de integración “encadenado” en un solo servicio

Menos realista: en identity-service un test que simule registro y luego llame a subscription (mock o Testcontainers). Documentar en `TESTING.md` que el E2E completo se hace manualmente o con herramienta externa (Postman, etc.).

---

## 4. Prioridad 3 — Phase 5 (avanzado)

Solo después de tener cobertura ≥80% en servicios críticos y, si se desea, E2E básico.

### 4.1 Roles y permisos (RBAC)

**Estado actual:** No hay roles. Todo se filtra por `userId` (JWT). Organizaciones existen pero sin roles por recurso.

**Pasos (respetando capas):**

1. **Domain (identity-service):** Definir enum `Role` (ej. `ADMIN`, `MEMBER`, `VIEWER`) y relación OrganizationMember → role. Migración o `ddl-auto=update`: columna `role` en tabla de miembros.
2. **Application:** Servicio que resuelva “qué puede hacer este usuario en este recurso” (ej. `PermissionService.canEditBot(userId, botId)`). Lógica en capa de aplicación, no en controller.
3. **Controller:** Antes de operaciones sensibles (eliminar bot, cambiar plan, etc.), llamar al servicio de permisos; si no permite → 403.
4. **Tests:** Unit tests del PermissionService (Given usuario X con rol Y en org Z, When canEditBot, Then true/false). Tests de controller que devuelven 403 cuando el rol no permite la acción.
5. **Cobertura:** Mantener ≥80% en los nuevos paquetes.

### 4.2 Multi-canal (WhatsApp, Telegram, etc.)

**Estado actual:** Solo canal “api” en payloads. No hay adaptadores por canal.

**Diseño detallado:** Ver **[CHANNEL_INTEGRATION_ARCHITECTURE.md](CHANNEL_INTEGRATION_ARCHITECTURE.md)** — arquitectura completa, DTOs, flujos, modelo de datos y roadmap. El § 7 describe el producto "persona sin código" que se implementa con esta capa.

**Pasos (resumen):**

1. **Domain (bot-runtime o nuevo módulo):** Definir “canal” como concepto (enum o entidad). Un mensaje entrante puede venir de API, WhatsApp, Telegram, etc.
2. **Infraestructura:** Adaptadores (ej. `WhatsAppAdapter`) que reciban webhooks de WhatsApp, normalicen a un DTO común (sessionId, userId, botId, content) y llamen al mismo flujo que usa hoy POST /api/bot/message (o un servicio interno de procesamiento).
3. **Controller/Capa de entrada:** Mantener POST /api/bot/message como entrada API. Los adaptadores de canal invocan la **misma lógica de negocio** (MessageService / BotOrchestrator) sin duplicar reglas.
4. **Tests:** Unit tests de cada adaptador (Given payload WhatsApp, When normalize, Then DTO esperado). Tests del orquestador con canal “whatsapp” en metadata.
5. **Cobertura:** ≥80% en adaptadores y en flujo compartido.

### 4.3 Marketplace de integraciones

**Estado actual:** Webhooks genéricos + integraciones (Zapier) en webhook-service. No hay “catálogo” de integraciones preconfiguradas.

**Pasos:**

1. **Domain (webhook-service o nuevo):** Entidad o configuración “IntegrationTemplate” (tipo, nombre, parámetros de configuración, URL de documentación).
2. **Application:** Servicio que liste plantillas y que, al “activar” una, cree la configuración concreta (WebhookEndpoint o IntegrationConfig) a partir de la plantilla.
3. **Controller:** GET /api/webhooks/integrations/templates, POST /api/webhooks/integrations/from-template/{id} (o similar). Sin lógica de negocio en el controller.
4. **Tests:** Unit tests del servicio (Given template X, When createFromTemplate, Then endpoint creado con URL/secret correctos). Controller tests con mocks.
5. **Cobertura:** ≥80%.

### 4.4 CRM — Campos personalizados (UI)

**Estado actual:** Contact y Lead tienen `metadata` (JSON). No hay UI para definir “campos personalizados” ni para editarlos de forma guiada.

**Pasos:**

1. **Backend (crm-service):** Opcionalmente, entidad `ContactCustomFieldDefinition` (userId/orgId, name, type, required) para definir esquema. Si no se quiere esquema fijo, seguir usando solo `metadata` y exponer PATCH /api/crm/contacts/{id} con body que incluya `metadata` (map/JSON).
2. **Frontend:** Pantalla “Campos personalizados” donde el usuario defina nombre y tipo; al editar contacto/lead, formulario dinámico que lea esas definiciones y guarde en `metadata`. Llamadas existentes a PATCH /api/crm/contacts/{id} y PATCH /api/crm/leads/{id} con el payload actualizado.
3. **Capas:** La lógica “qué campos tiene este usuario” vive en aplicación; el controller solo recibe DTOs. No poner reglas de negocio en el controller.
4. **Tests:** Backend: unit tests del servicio que arma/valida metadata según definiciones. Frontend: tests de componente que renderiza campos según definición.
5. **Cobertura:** ≥80% en código nuevo.

---

## 5. Resumen de orden recomendado

1. **Cobertura:** Subir JaCoCo a 80% en subscription, payment, bot-runtime y resto de críticos (añadir tests sin tocar lógica de negocio).
2. **E2E (opcional):** Implementar test E2E flujo registro → login → bot → mensaje, o documentar flujo manual en TESTING.md.
3. **Phase 5:** Solo si se prioriza producto avanzado: RBAC → multi-canal → marketplace → CRM custom fields UI. Cada ítem con pasos que respeten capas y tests ≥80%.

---

## 6. Reglas de implementación

- **Controller:** Solo recepción de HTTP, validación de entrada (@Valid), llamada a servicio, mapeo a DTO de respuesta. Sin reglas de negocio.
- **Service (aplicación):** Toda la lógica de negocio. Recibe DTOs o entidades, delega en repositorios y clientes. Fácil de testear con mocks.
- **Repository / Infraestructura:** Persistencia y llamadas externas. Tests con @DataJpaTest o mocks.
- **Tests:** Given/When/Then. Nombre del método que describa el escenario. Cobertura ≥80% en código nuevo y en servicios que se suban de umbral.
- **No duplicar:** Revisar si ya existe un servicio, endpoint o evento que cubra el caso antes de añadir uno nuevo.

---

## 7. Opción de producto: persona que quiere un bot sin programar (WhatsApp, Telegram, etc.)

### 7.1 El escenario

Hoy la plataforma está pensada para **desarrolladores o empresas** que integran el bot vía API (API Key, `POST /api/bot/message`). Pero hay otro perfil:

- **Persona común:** quiere un bot en WhatsApp, Telegram, Instagram o similar.
- **No quiere programar:** no va a escribir código ni consumir una API.
- **Quiere “conectar y listo”:** elegir un canal, seguir unos pasos en el dashboard y que su bot atienda por ese canal.

La pregunta es: **¿puede esa persona obtener un bot fácil de usar en esos canales sin codear?**

**Sí, es posible.** Implica ofrecer un flujo **no-code / low-code** en el dashboard y una capa de **conectores de canal** que reutilice la misma lógica del bot que ya existe.

---

### 7.2 Diferencia con el uso actual

| Aspecto | Uso actual (desarrollador) | Uso deseado (persona sin código) |
|--------|-----------------------------|-----------------------------------|
| Quién | Dev o empresa que integra | Persona que solo quiere un bot en un canal |
| Cómo consume el bot | API Key + `POST /api/bot/message` desde su app | Usuarios le escriben por WhatsApp / Telegram / Instagram |
| Configuración | Crear bot en dashboard, sacar API Key, codear | Crear bot en dashboard, “Conectar a WhatsApp” (o otro canal), seguir wizard |
| Entrada de mensajes | Su sistema envía cada mensaje a nuestra API | WhatsApp/Telegram/Instagram envían el mensaje a nosotros (webhook) |
| Salida | Nuestra API devuelve la respuesta; su sistema la muestra | Nosotros enviamos la respuesta por WhatsApp/Telegram/Instagram |

La **lógica del bot** (intención, respuestas, RAG, límites) es la misma; solo cambia **quién envía el mensaje** (nuestra API vs. el canal) y **cómo se entrega la respuesta** (nuestra API vs. la API del canal).

---

### 7.3 Cómo podría funcionar (producto)

1. **En el dashboard**
   - El usuario ya tiene “Mis Bots” y crea/edita un bot (nombre, prompt, etc.).
   - Nueva sección: **“Canales”** o **“Conectar a…”** con opciones: WhatsApp, Telegram, Instagram, etc.
   - Por cada canal, un **wizard sin código**, por ejemplo:
     - **Telegram:** “Creá un bot con @BotFather, copiá el token y pegarlo aquí”. El sistema guarda la conexión (bot del usuario ↔ bot de Telegram).
     - **WhatsApp:** Depende del proveedor (Meta Cloud API, Twilio, etc.): “Conectá tu número de WhatsApp Business” o “Configurá con nuestro proveedor” y completar pasos (número, webhook URL que les damos).
     - **Instagram:** Similar (Messaging API, aprobación de Meta).
   - El usuario no escribe código; solo completa formularios y conecta cuentas/tokens.

2. **Cuando llega un mensaje por el canal**
   - WhatsApp/Telegram/Instagram envían un webhook a **nuestra** URL (por canal/conexión).
   - Nosotros: identificamos qué bot de nuestra plataforma está vinculado a esa conexión, extraemos remitente + mensaje, y llamamos **al mismo flujo que hoy** (por ejemplo `BotOrchestrator.processMessage` con `channel=whatsapp`, `sessionId=id-del-usuario-en-ese-canal`).
   - La respuesta que genera el bot se envía de vuelta por la API del canal (WhatsApp, Telegram, etc.) al usuario final.

3. **Facturación y límites**
   - Siguen igual: mismo usuario, misma suscripción, mismos límites de mensajes. Un mensaje por WhatsApp cuenta igual que uno por API.

Así, **una persona común puede tener “su bot en WhatsApp” (o Telegram, etc.) sin programar**: solo crea el bot, conecta el canal en el dashboard y los contactos le escriben por ese canal.

---

### 7.4 Diseño técnico y arquitectura (para cuando se implemente)

**Arquitectura completa:** Ver **[CHANNEL_INTEGRATION_ARCHITECTURE.md](CHANNEL_INTEGRATION_ARCHITECTURE.md)** — Feature #7: No-Code Bots for Messaging Channels.

Ese documento incluye:

- Análisis de la arquitectura actual y componentes reutilizables
- Diseño de la capa de integración (channel-service, puerto 8094)
- DTO universal de mensaje (BotMessageRequest) y mapeos por canal.
- Modelo de conexión de canal (ChannelConnection, credenciales cifradas)
- Flujo completo inbound (webhook → normalizar → bot-runtime → outbound)
- Integración con CRM, automation y subscription
- Seguridad, UX del dashboard, observabilidad y testing
- Roadmap de implementación: Telegram → Web chat → WhatsApp → Instagram

Implementar cuando se priorice la Phase 5 (tras cobertura ≥80% y, si aplica, E2E). Se integra con la **multi-canal** del § 4.2.
