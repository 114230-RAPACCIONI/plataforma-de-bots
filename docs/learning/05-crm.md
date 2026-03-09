# 5. Qué es un CRM (y el crm-service en este proyecto)

## Concepto

**CRM** (Customer Relationship Management) es un concepto de negocio y de software para **gestionar la relación con los clientes**: contactos, historial de interacciones, oportunidades, leads, etc. En una plataforma de bots, el CRM permite **identificar y unificar** a una misma persona que interactúa por distintos canales (API, WhatsApp, Telegram) y **vincular** esas interacciones (conversaciones) a un contacto para soporte, ventas o automatización.

---

## Qué es

- **Contacto (Contact):** Representación de una persona o entidad con la que la plataforma interactúa. Tiene identificadores en distintos canales (email, teléfono, id externo de WhatsApp, etc.).
- **Identificador por canal (ContactIdentifier):** Un canal (api, whatsapp, telegram) y un valor (ej. número de WhatsApp, userId de la API) que identifica al mismo contacto en ese canal.
- **Conversación enlazada:** Una conversación del bot (identificada por `conversationContextId` del bot-runtime) asociada a un contacto. Así el CRM “sabe” qué conversaciones pertenecen a qué contacto.
- **Lead:** En muchos CRMs, un lead es un contacto potencial o en proceso de conversión; en este proyecto el crm-service puede tener entidades tipo Lead para automatización (create_lead).

En este proyecto, **crm-service** no es un CRM completo de ventas; es el **módulo de contactos e identidad unificada** para la plataforma: quién habla con el bot, desde qué canal, y qué conversaciones tiene.

---

## Cómo funciona en teoría

1. **Creación de contacto:** Cuando aparece una nueva interacción (ej. primera vez que alguien escribe por WhatsApp o por API), el sistema crea o recupera un **contacto** y le asocia un **identificador** (canal + valor).
2. **Unificación:** Si la misma persona escribe por API (userId) y por WhatsApp (número), se pueden vincular ambos identificadores al mismo contacto (según reglas de negocio o datos que envíe el canal).
3. **Enlace con conversaciones:** Cada conversación del bot (sessionId / conversationContextId) se enlaza al contacto; así el historial de mensajes queda asociado a una identidad.
4. **Uso posterior:** Automatización (reglas que reaccionan a “contact.linked”), webhooks (enriquecer payload con contact_id), analytics o soporte pueden usar el contacto y sus conversaciones.

---

## Por qué se usa en arquitectura moderna

- **Un solo lugar** para “quién es el usuario” más allá del canal: el mismo contacto puede tener identificadores de API, WhatsApp, Telegram.
- **Contexto para automatización:** Las reglas (automation-service) pueden dispararse cuando se enlaza un contacto o una conversación y ejecutar acciones (crear lead, enviar email).
- **Integración con sistemas externos:** Los webhooks pueden enviar `contact_id` a sistemas de ventas o soporte (Salesforce, HubSpot, etc.).
- **Privacidad y cumplimiento:** Centralizar datos de contacto facilita exportar o borrar lo que pide un usuario (GDPR, etc.).

---

## Cómo lo implementa este proyecto

- **Responsabilidad:** crm-service es dueño de las entidades **Contact**, **ContactIdentifier**, **ContactConversation** (y opcionalmente **Lead**). No procesa mensajes ni tiene contexto de conversación; solo resuelve “¿quién es?” y “¿qué conversaciones tiene?”.
- **Creación/enlace:** Cuando el bot-runtime crea o reutiliza un contexto de conversación, publica el evento **conversation.created** (o lo envía por HTTP si no hay RabbitMQ) con payload: userId, botId, conversationContextId, channel, externalContactId. **crm-service** consume ese evento (cola `crm.conversations`): llama a `getOrCreateContact` (por userId, botId, channel, externalContactId) y **linkConversation** (asocia la conversación al contacto). Tras enlazar, puede publicar **contact.linked** para que automation-service ejecute reglas.
- **Idempotencia:** Si el mismo evento llega varias veces (ej. conversation.created en cada mensaje), getOrCreateContact + linkConversation son idempotentes: no se duplican contactos ni enlaces.
- **API:** El crm-service expone endpoints REST (JWT) para que el dashboard o otros servicios consulten contactos, identificadores y conversaciones enlazadas. Webhook-service puede enriquecer el payload de entregas (message_processed) con datos de contacto vía un cliente CRM (contact_id, etc.) para que el receptor del webhook sepa a qué contacto pertenece la conversación.
- **No duplica conversaciones:** No guarda el contenido de los mensajes; solo el id de la conversación (conversationContextId) y su enlace al contacto. El contenido vive en bot-runtime.

---

## Ejemplo simple

1. Usuario escribe por primera vez al bot (canal API, sessionId = "sess-123"). Bot-runtime crea un ConversationContext y publica **conversation.created** con `userId=1`, `botId=bot-1`, `conversationContextId=ctx-456`, `channel=api`, `externalContactId=sess-123`.
2. crm-service consume el evento: busca o crea un Contact para userId=1, botId=bot-1, channel=api, externalContactId=sess-123; luego crea el enlace ContactConversation(contactId, conversationContextId=ctx-456).
3. crm-service publica **contact.linked** con contactId y datos del contacto.
4. automation-service tiene una regla “cuando contact.linked, enviar webhook a Zapier”. Esa regla se ejecuta y envía el contact_id a Zapier.
5. En una entrega webhook de “message_processed”, webhook-service puede pedir a crm-service el contact_id para esa conversación y añadirlo al payload que se envía al URL del usuario.

---

## Problemas que resuelve

- **Identidad unificada:** Un mismo contacto con múltiples canales (API, WhatsApp, etc.) en un solo lugar.
- **Trazabilidad:** Saber qué conversaciones pertenecen a qué contacto para soporte o analytics.
- **Automatización:** Reglas que reaccionan a “contacto enlazado” o “conversación creada” sin que bot-runtime conozca la lógica de CRM ni de automation.
- **Integraciones:** Dar a sistemas externos un `contact_id` estable en lugar de solo sessionId o userId.

---

## Alternativas posibles

- **Sin CRM:** Usar solo userId y sessionId; no hay unificación por canal ni entidad “contacto”.
- **CRM externo:** Integrar con Salesforce/HubSpot y enviarles datos por webhook; el “CRM” de la plataforma sería mínimo (solo enlace conversación → id externo).
- **Contacto dentro de identity:** Gestionar “contactos” en identity-service; se mezclaría identidad de login (User) con identidad de conversación (Contact), que pueden ser distintos (un mismo User puede tener varios Contact si hay varios bots/canales).

---

## Resumen para entrevista técnica

- **CRM** en este proyecto = módulo de **contactos e identidad unificada** por canal (api, whatsapp, telegram) y enlace de **conversaciones** del bot a esos contactos.
- **crm-service** posee Contact, ContactIdentifier, ContactConversation (y Lead). Consume **conversation.created** (de bot-runtime), hace getOrCreateContact + linkConversation y publica **contact.linked**.
- **Uso:** automation-service reacciona a contact.linked; webhook-service puede enriquecer entregas con contact_id consultando al CRM.
- No almacena mensajes; solo metadatos de contacto y el id de la conversación (conversationContextId) del bot-runtime.
