# Análisis y planificación – Módulo CRM en la Plataforma de Bots

**Fecha:** 4 de marzo de 2026  
**Objetivo:** Identificar en la documentación existente información relacionada con CRM, integraciones y datos de cliente, y proponer una arquitectura y roadmap para implementar un módulo CRM donde los bots puedan interactuar con sistemas de negocio externos.

---

## 1. Información en la documentación relacionada con conceptos CRM

### 1.1 Lo que existe hoy (evidencia en docs y código)

| Concepto | Dónde aparece | Detalle |
|----------|---------------|---------|
| **Conversaciones** | ARCHITECTURE, auditorías, bot-runtime | `bot-runtime-service` persiste **ConversationContext** (sessionId, botId, userId, startTime, lastActivity, state, contextVariables) y **Message** (content, role USER/ASSISTANT/SYSTEM, sender, timestamp, metadata). Tablas: `conversation_context`, `conversation_message`. |
| **Contactos / usuarios finales** | Implícito | No existe entidad "Contact" ni "Lead". El **userId** en conversaciones es el **usuario de la plataforma** (owner del bot). El "usuario final" que chatea con el bot se identifica por **sessionId**; no hay modelo de contacto/lead persistido. |
| **Integraciones externas** | EVOLUCION_ESTRATEGICA, PROMPT_IMPLEMENTACIONES, webhook-service | **Webhooks salientes**: el cliente configura URLs y eventos (message_processed, conversation_closed, limit_reached, plan_upgraded, payment_failed, bot_published, bot_version_rollback). Payload enviado con firma HMAC. Pensado para "integración con CRM, ticketing y ERP" (EVOLUCION_ESTRATEGICA). |
| **Canales / mensajería** | EVOLUCION_ESTRATEGICA, PLAN DE EVOLUCIÓN | Documentado como **futuro**: WhatsApp, Telegram, Discord, Slack, webchat. Modelo propuesto: `channel_connections` (user_id, channel_type, external_id, config), y en conversaciones agregar `channel_type`, `channel_conversation_id`. Hoy solo API. |
| **Datos de cliente** | identity-service, subscription | **User** (identity): registro, email, organizaciones. **Organizaciones y miembros** (identity). **Subscription**, **Usage**, **Invoice** por usuario. No hay "contacto del chatbot" ni "lead" como entidad. |
| **Eventos y notificaciones** | notification-service, webhook-service | Emails transaccionales (verificación, bienvenida, pago, límites). Webhooks para eventos de negocio. No hay "eventos de contacto" ni pipeline de leads. |
| **Auditoría** | audit-service | Eventos de acciones (create_bot, login, etc.) por usuario de la plataforma. No hay auditoría de "interacción con contacto" ni historial unificado por conversación/lead. |
| **Analytics** | analytics-service | Agrega datos de subscription, bot-catalog, bot-runtime. Expone **conversaciones recientes** vía `GET /api/internal/conversations` (bot-runtime) y endpoint público de analytics. Sin métricas de "contactos", "leads" ni "embudo". |

### 1.2 Referencias explícitas a CRM en la documentación

- **EVOLUCION_ESTRATEGICA_PRODUCTO.md:**  
  - "Webhooks salientes para clientes" → "Integraciones con **CRM**, ticketing y ERP".  
  - "Webhooks para integración" → "Integrar con **CRM**, ERP o ticketing requiere que el cliente sondee o no tiene eventos en tiempo real" (hoy resuelto con webhooks).  
  - Módulo sugerido en dashboard: "**Integraciones** – Listado de integraciones disponibles (ej. Zapier, webhook, **CRM**) con Conectar y estado."

- **PLAN DE EVOLUCIÓN v1.0.md:**  
  - Templates de bots: "generación de **leads**" como caso de uso.

**Conclusión:** La documentación **no describe un CRM interno** ni entidades Contact/Lead. Describe **webhooks e integraciones externas** para que un CRM/ticketing externo consuma eventos. El modelo actual es "bot ↔ usuario de la plataforma (por API Key)" y "conversación por sessionId"; no hay capa de "contacto/lead del negocio".

---

## 2. Integraciones mencionadas o implícitas

### 2.1 Implementadas

| Integración | Servicio | Uso |
|-------------|----------|-----|
| **Webhooks salientes** | webhook-service | El cliente registra URL + eventos; la plataforma envía POST con payload (eventType, data, timestamp) y X-Webhook-Signature. Eventos: message_processed, conversation_closed, limit_reached, plan_upgraded, payment_failed, bot_published, bot_version_rollback. |
| **Mercado Pago** | payment-service | Preferencias de pago, webhook de notificación, callback. |
| **OpenAI** | bot-runtime, knowledge-service | Detección de intención, RAG (embeddings, búsqueda). |
| **SMTP** | notification-service | Emails transaccionales. |

### 2.2 Mencionadas como futuras o deseadas

- **Canales:** WhatsApp, Telegram, Discord, Slack, webchat (EVOLUCION_ESTRATEGICA, PLAN DE EVOLUCIÓN).  
- **Integraciones preconstruidas:** "Salesforce, Zapier, CRM" como marketplace/plugins (EVOLUCION_ESTRATEGICA).  
- **CRM/ticketing/ERP:** Como consumidores de webhooks; no como módulo interno documentado.

No hay en la documentación: integraciones concretas con un CRM específico (Salesforce, HubSpot, etc.), ni con helpdesk (Zendesk, Freshdesk), ni con ecommerce o scheduling. La base para integrar es **webhooks + eventual API saliente** desde un futuro módulo CRM.

---

## 3. Modelos de datos que podrían existir o ampliarse para CRM

### 3.1 Existentes (reutilizables)

| Entidad | Servicio | Campos relevantes para CRM |
|---------|----------|----------------------------|
| **ConversationContext** | bot-runtime | sessionId, botId, userId (owner), startTime, lastActivity, state, contextVariables (map flexible). |
| **Message** | bot-runtime | conversationContext, content, role, sender, timestamp, metadata. |
| **WebhookEndpoint** | webhook-service | userId, url, secret, events[], active. |
| **WebhookDelivery** | webhook-service | endpointId, eventType, payload, status, responseCode, retryCount. |
| **User** | identity-service | Usuario de la plataforma (owner de bots). |
| **Organization / members** | identity-service | Multi-usuario; podría asociarse "cuenta CRM" por organización. |

### 3.2 No existen hoy (candidatos para CRM)

| Entidad | Propósito |
|---------|-----------|
| **Contact** | Identificador estable del "usuario final" que habla con el bot (por canal: email, phone, external_id de canal). Permitiría unificar conversaciones por contacto y enviar datos a CRMs externos. |
| **Lead** | Subclase o estado de Contact: contacto con intención de venta/soporte; atributos (origen, etapa, asignado, puntuación). |
| **Company / Account** | Entidad opcional para B2B: agrupar contactos bajo una cuenta. |
| **Conversation (visión CRM)** | Podría ser una vista o agregado sobre ConversationContext + Message con metadatos de negocio: canal, contacto_id, estado (open/closed), etiquetas, asignado. |
| **Activity / Timeline** | Eventos por contacto (mensaje, webhook enviado, etapa cambiada) para historial y sincronización con CRM externo. |
| **IntegrationConfig** | Por bot u organización: tipo (webhook, zapier, salesforce), credenciales o URL, mapeo de eventos/contactos. |

---

## 4. Servicios de la arquitectura actual que interactuarían con el CRM

### 4.1 Interacción directa

| Servicio | Interacción con CRM |
|----------|---------------------|
| **bot-runtime-service** | Origen de conversaciones y mensajes. Debería: (1) identificar o crear **Contact** por canal/sessionId; (2) emitir eventos enriquecidos (contact_id, conversation_id) hacia webhook o cola; (3) recibir contexto de CRM (ej. datos de contacto) si se implementa API o integración bidireccional. |
| **webhook-service** | Ya envía eventos a URLs del cliente. Para CRM: ampliar payload con contact_id, conversation_id, canal; opcionalmente "integration adapters" que transformen eventos a formato Salesforce/HubSpot/Zapier. |
| **identity-service** | Usuarios y organizaciones. El CRM podría estar asociado a **organizationId** (facturación, permisos, integraciones por org). |
| **analytics-service** | Hoy agrega uso y conversaciones recientes. Para CRM: métricas por contacto/lead, embudo, conversiones; podría consumir datos de un futuro **crm-service** o de bot-runtime ampliado. |

### 4.2 Interacción indirecta

| Servicio | Relación |
|----------|----------|
| **subscription-service** | Límites y planes; feature flags (ej. "CRM básico" en plan STARTER, "Integraciones CRM" en PROFESSIONAL). |
| **api-key-service** | Las llamadas a `/api/bot/message` pueden llevar identificador de contacto/canal para que el CRM asocie conversaciones. |
| **audit-service** | Registrar acciones del módulo CRM (crear contacto, actualizar lead, enviar a integración). |
| **notification-service** | Notificaciones a equipos (ej. "nuevo lead", "conversación escalada"). |

---

## 5. Nuevos microservicios o módulos necesarios

### 5.1 Opción A: Módulo CRM dentro de un servicio existente

- **Ampliar bot-runtime-service** con:  
  - Entidades Contact, Lead (o solo Contact con tipo/estado).  
  - Repositorio y servicio de Contact/Conversation.  
  - Al procesar mensaje: resolver o crear Contact por (botId, channel, externalId/sessionId); asociar ConversationContext a contactId.  
- **Ampliar webhook-service** con:  
  - Payload estándar que incluya contact_id, conversation_id, channel.  
  - Opcional: adaptadores por tipo de integración (webhook genérico, Zapier, etc.).  

**Pros:** Menos servicios, menos red. **Contras:** bot-runtime se vuelve más pesado; mezcla runtime de IA con dominio CRM.

### 5.2 Opción B: Microservicio CRM dedicado (recomendado para claridad)

- **crm-service (nuevo)**  
  - **Responsabilidad:** Contactos, leads, conversaciones (vista CRM), actividades, integraciones configuradas (webhook, adaptadores).  
  - **Persistencia:** contact, lead, conversation_snapshot, activity, integration_config.  
  - **API:** CRUD contact/lead; listar conversaciones por contact; historial de actividades; configuración de integraciones (URL, tipo, mapeo).  
  - **Comunicación:**  
    - bot-runtime llama a crm-service (interno): "getOrCreateContact(botId, channel, externalId)" y "linkConversation(conversationId, contactId)".  
    - crm-service consume eventos (vía cola o REST) de bot-runtime y webhook-service para construir actividad y disparar integraciones externas.  
- **webhook-service** (existente): Recibe de crm-service o bot-runtime payload enriquecido (contact_id, conversation_id) y entrega a URLs del cliente.  
- **analytics-service:** Consulta a crm-service para informes de leads/contactos/embudo.

**Ventaja:** Separación clara; CRM puede crecer (pipelines, etapas, asignación) sin tocar el core del bot. Respeta arquitectura en capas (controller → service → repository; clientes para bot-runtime, webhook, identity).

### 5.3 Opción C: Solo "CRM ligero" (MVP)

- Sin nuevo microservicio.  
- **bot-runtime:** Añadir en **ConversationContext** (o en contextVariables) campos opcionales: `external_contact_id`, `channel`, `contact_email`, `contact_phone` (si el canal lo proporciona).  
- **webhook-service:** Incluir en el payload de `message_processed` y `conversation_closed` los campos anteriores + sessionId, botId, userId.  
- El **cliente** (CRM externo, Zapier, etc.) interpreta sessionId o external_contact_id como "contacto" y arma su propio modelo.  

**Pros:** Rápido, sin nueva BD. **Contras:** No hay modelo de Contact/Lead ni historial unificado en la plataforma; todo depende del sistema externo.

---

## 6. Puntos de integración con servicios existentes

- **bot-runtime ↔ CRM:**  
  - Llamada interna: getOrCreateContact / linkConversation al finalizar o iniciar conversación.  
  - Eventos: al procesar mensaje o cerrar conversación, publicar evento (propio o vía webhook-service) con contact_id, conversation_id, canal, resumen.  

- **webhook-service ↔ CRM:**  
  - Payload enriquecido: contact_id, conversation_id, channel, botId, userId (owner).  
  - Opcional: crm-service registra "integraciones" y webhook-service consulta a crm-service para decidir a qué URLs y con qué formato enviar (por ejemplo por tipo de integración).  

- **identity-service ↔ CRM:**  
  - organizationId y userId para permisos y scope (contactos/leads por organización).  

- **analytics-service ↔ CRM:**  
  - Lectura de agregados: contactos nuevos, conversaciones por periodo, eventos por lead (si se implementa lead).  

- **audit-service:**  
  - Eventos de auditoría para acciones CRM (crear/actualizar contacto, enviar a integración).  

- **subscription-service:**  
  - Límites o feature flags por plan (ej. "máximo N contactos", "integraciones CRM solo en plan X").  

Todos los puntos deben usar **X-Internal-Key** y contratos REST o eventos; sin lógica de negocio en controllers.

---

## 7. Roadmap sugerido – MVP del módulo CRM

### Fase 0 – Preparación (sin código CRM aún)

- Definir contrato de payload de webhooks (contact_id, conversation_id, channel) y documentarlo.  
- Opcional: añadir en **ConversationContext** o en el request de `/api/bot/message` campos opcionales: `channel`, `external_contact_id`, `contact_email`, `contact_phone` para que el cliente pueda enviar identificadores de su sistema.  
- Incluir estos campos en el payload que **webhook-service** envía en `message_processed` y `conversation_closed`.  

**Entregable:** Webhooks con más contexto para que un CRM externo asocie conversaciones a contactos.

### Fase 1 – CRM mínimo (Contact + conversaciones)

1. **Nuevo módulo crm-service** (o submódulo en monorepo) con arquitectura en capas:  
   - **Controller:** Solo HTTP (REST).  
   - **Service:** Lógica de negocio (getOrCreateContact, listConversationsByContact, etc.).  
   - **Repository:** Persistencia Contact, y opcionalmente snapshot de conversación.  
   - **Client:** Llamadas a bot-runtime (obtener conversaciones) y/o consumo de eventos.  
   - **DTOs / Entities:** Separación clara.  

2. **Modelo de datos mínimo:**  
   - **Contact:** id, organization_id o user_id (owner), bot_id, channel, external_id, email, phone, display_name, created_at, updated_at.  
   - Índice único (bot_id, channel, external_id) para getOrCreate.  

3. **Integración bot-runtime ↔ crm-service:**  
   - En cada mensaje (o al iniciar conversación): llamada interna getOrCreateContact(botId, channel, sessionId o externalId).  
   - Asociar conversation_context a contact_id (nueva columna en bot-runtime o tabla en crm-service conversation_snapshot).  

4. **API interna y pública:**  
   - GET /api/internal/crm/contacts?userId=&botId= (para analytics y dashboard).  
   - GET /api/crm/contacts (JWT) para el dashboard.  
   - GET /api/crm/contacts/{id}/conversations (conversaciones asociadas).  

5. **Webhooks:** Payload con contact_id, conversation_id, channel en message_processed y conversation_closed.  

**Cobertura de tests:** Unit tests en servicios (getOrCreateContact, enlace conversación); integration tests en controllers; mocks de bot-runtime y identity. Objetivo 80–90%.

### Fase 2 – Leads y pipeline básico

- Entidad **Lead** (o estado/rol en Contact): contact_id, stage (nuevo, calificado, etc.), assigned_to, source, score, metadata.  
- CRUD leads y listado por etapa.  
- Eventos webhook o internos: lead_created, lead_stage_changed.  
- Dashboard: vista de pipeline (kanban o lista).  

### Fase 3 – Integraciones dirigidas

- **IntegrationConfig** por organización/bot: tipo (webhook, zapier, salesforce, hubspot), URL o credenciales, mapeo de campos.  
- **webhook-service** o crm-service: al emitir evento, consultar integraciones activas y enviar con formato adaptado (ej. formato HubSpot).  
- Panel de "Integraciones" en el dashboard: conectar CRM externo, webhook, Zapier.  

### Fase 4 – Canales y actividad unificada

- Cuando existan **canales** (WhatsApp, webchat): `channel_type` y `channel_conversation_id` en conversaciones; Contact con canal y external_id del canal.  
- **Activity / Timeline:** cada mensaje, cada evento enviado a integración, cada cambio de etapa → fila en activity. API para historial por contacto/lead.  

---

## 8. Reglas de ingeniería a respetar

- **Controladores:** Solo capa HTTP (validación de entrada, delegación a servicio, construcción de respuesta). Sin lógica de negocio.  
- **Servicios:** Toda la lógica de negocio.  
- **Repositorios:** Solo persistencia.  
- **Clients:** Comunicación con otros microservicios (bot-runtime, identity, webhook).  
- **DTOs:** Modelos de transporte; **Entities:** Modelos de persistencia.  

**Tests:**  
- Unit tests para servicios (Given/When/Then); mocks de repositorios y clients.  
- Integration tests para controllers; cubrir casos límite y fallos.  
- Refactorizar métodos grandes para facilitar tests; usar reflection solo cuando sea necesario para tests de métodos privados.  
- Objetivo: **80–90% de cobertura** en código nuevo.  

---

## 9. Resumen ejecutivo

| Tema | Conclusión |
|------|------------|
| **Información CRM en docs** | Hay **conversaciones** (ConversationContext, Message), **webhooks** para integración externa con CRM/ticketing, y **referencias** a leads e integraciones (Zapier, CRM). No hay descripción de un CRM interno ni entidades Contact/Lead. |
| **Integraciones** | Webhooks salientes implementados; canales (WhatsApp, etc.) y marketplace de integraciones documentados como evolución. |
| **Modelos de datos** | Existen: conversación, mensaje, webhook. Para CRM hacen falta: **Contact** (y opcionalmente Lead), y enriquecimiento de payload de webhooks con contact_id/conversation_id/canal. |
| **Servicios que interactúan** | bot-runtime (origen de conversaciones), webhook-service (entrega a externos), identity (org/user), analytics (métricas). Un **crm-service** nuevo centralizaría contactos, leads e integraciones. |
| **Nuevos módulos** | Recomendado: **crm-service** como microservicio; alternativas: CRM ligero solo vía webhooks enriquecidos (MVP rápido) o lógica CRM dentro de bot-runtime (menos recomendado). |
| **MVP sugerido** | (1) Enriquecer webhooks con contexto contacto/conversación; (2) crm-service con Contact y enlace a conversaciones; (3) API para dashboard y para integraciones; (4) tests y capas bien separadas. |

Este documento sirve como **base de planificación**; no incluye implementación en código. Los siguientes pasos serían: validar con producto el alcance del MVP (solo webhooks enriquecidos vs. crm-service completo), definir esquema de BD y contratos de API, y luego implementar siguiendo las reglas de arquitectura y testing indicadas.
