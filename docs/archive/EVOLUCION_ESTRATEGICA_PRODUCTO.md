# Evolución Estratégica del Producto – Bot Platform API

Documento de estrategia de producto y evolución técnica para posicionar **Bot Platform API** como plataforma SaaS B2B competitiva y preparada para enterprise.  
Audiencia: CTO, Product, inversores y equipos de desarrollo.

---

## PARTE 1 – Análisis de brecha (Gap Analysis)

### 1.1 ¿Qué tienen hoy las plataformas modernas de bots con IA que esta no tiene?

| Capacidad | Estado actual | Referencia (Intercom, ManyChat, OpenAI Platform, etc.) |
|-----------|----------------|--------------------------------------------------------|
| **Canales múltiples** | Solo API; un único punto de integración | WhatsApp, webchat, Messenger, Slack, email como canales nativos. El cliente elige canal sin cambiar lógica del bot. |
| **Conocimiento propio del bot** | Solo prompt + contexto de conversación; sin documentos ni FAQs | RAG: subida de PDFs/URLs/FAQs, embedding, búsqueda semántica. Respuestas ancladas a la base de conocimiento. |
| **Flujos visuales / no-code** | Configuración por formulario (prompt, modelo, temperatura); sin flujos condicionales | Builder de flujos: nodos, condiciones, respuestas predefinidas, handoff a humano. Reducción de dependencia de “solo IA”. |
| **Versionado y despliegue** | Un solo “estado” del bot; cambios en vivo | Versiones de bot (draft / published), rollback, A/B de prompts o variantes. |
| **Webhooks salientes** | No existe | Eventos (mensaje recibido, conversación cerrada, límite alcanzado) enviados a URL del cliente para integración con CRM/ticketing. |
| **Roles y equipos** | Un usuario = una cuenta; sin organización ni equipos | Organización/Workspace; invitación de miembros; roles (admin, editor, viewer); facturación por organización. |
| **Facturación y uso** | Plan fijo + límites de mensajes/bots; sin factura detallada | Facturas descargables, historial de pagos, uso detallado por periodo (mensajes por bot, por API key). Usage-based como opción. |
| **Auditoría y compliance** | Sin registro de quién hizo qué | Audit log de acciones (crear bot, cambiar plan, rotar API key, exportar datos). |
| **SLA y estado del servicio** | Sin compromiso ni visibilidad | Página de estado, SLA por plan (uptime, latencia), notificaciones de incidentes. |
| **Marketplace / plugins** | No hay extensibilidad | Integraciones preconstruidas (Salesforce, Zapier, CRM), plugins o acciones custom. |

**Resumen:** La plataforma hoy es un **runtime de IA + API + dashboard básico**. Le falta capa de **producto** (canales, conocimiento, flujos), **organización** (teams, RBAC), **visibilidad** (facturación, uso, auditoría) y **confianza** (SLA, estado, compliance).

---

### 1.2 ¿Qué funcionalidades son estándar en SaaS B2B y acá faltan?

| Estándar B2B | Estado | Impacto |
|--------------|--------|---------|
| **Organización / Workspace** | No existe; todo es “usuario individual” | Empresas no pueden compartir bots, API keys y facturación en una sola cuenta. Frena ventas B2B. |
| **Roles y permisos (RBAC)** | No hay roles; un usuario tiene acceso total a su cuenta | No se puede dar acceso “solo lectura” o “solo este bot”; imposible cumplir políticas de seguridad enterprise. |
| **Facturación clara** | Solo checkout Mercado Pago; sin historial ni facturas | Clientes B2B exigen facturas, NIF/CUIT y historial de pagos para contabilidad y auditoría. |
| **Uso y límites visibles** | Uso del mes y %; sin desglose por bot/API key ni histórico | No se puede explicar “quién consumió qué”; difícil optimizar planes y detectar abusos. |
| **Webhooks para integración** | No hay | Integrar con CRM, ERP o ticketing requiere que el cliente sondee o no tiene eventos en tiempo real. |
| **Centro de ayuda / documentación in-app** | No hay | Onboarding y soporte dependen de docs externas; mayor fricción y tickets. |
| **Estado del sistema** | No hay | En un fallo, el cliente no sabe si es su integración o la plataforma. |
| **Notificaciones de producto** | Solo emails transaccionales (verificación, pago) | Sin avisos de “límite al 80%”, “nueva funcionalidad”, “mantenimiento programado”. |
| **Exportación de datos** | No hay | RGPD y políticas enterprise suelen requerir “exportar mis datos”. |
| **SSO / SAML** | Solo email + contraseña | Empresas grandes exigen SSO (Google Workspace, Azure AD, Okta). |

---

### 1.3 ¿Qué cosas impiden escalar a nivel enterprise?

- **Sin organización ni equipos:** Un banco o fintech necesita una “cuenta empresa” con muchos bots, varios usuarios con distintos permisos y una sola factura. Hoy solo hay cuentas individuales.
- **Sin auditoría:** No hay registro de “quién creó/eliminó qué bot o API key”. Compliance y seguridad enterprise lo exigen.
- **Sin SLA ni estado:** No hay compromiso de uptime ni página de estado; no se puede vender un tier “enterprise” con garantías.
- **Rate limiting y resiliencia:** Rate limit en memoria en el gateway; sin límites por plan ni por organización. Sin circuit breakers en todos los clientes HTTP ni estrategia clara de degradación.
- **Monolito de identidad:** Un solo identity-service; sin federación ni SSO. Enterprise suele exigir “login con nuestro IdP”.
- **Datos y residencia:** No hay opción de “región” o “datos en X país”; para sectores regulados puede ser bloqueante.
- **Sin feature flags por plan:** No se puede ofrecer “RAG solo en Professional+” o “webhooks solo en Enterprise” de forma limpia.

---

### 1.4 ¿Qué cosas limitan monetización?

- **Planes fijos únicos:** Solo 4 planes con límites fijos (bots, mensajes). No hay uso adicional (overage), ni planes custom, ni usage-based. Se deja dinero en la mesa en clientes que superan el plan o que necesitan algo intermedio.
- **Un solo método de pago / región:** Solo Mercado Pago; sin Stripe ni otros gateways. Limita expansión internacional y clientes que ya pagan con otra herramienta.
- **Sin upsell in-app claro:** No hay “upgrade” guiado cuando se alcanza el límite (ej. “Has llegado al 90% de mensajes”). La monetización depende de que el usuario recuerde ir a suscripción.
- **Sin valoración por valor:** El precio es por “mensajes y bots”, no por “valor” (ej. respuestas con RAG, canales premium, SLA). Dificulta capturar más valor en clientes enterprise.
- **Sin trial guiado ni onboarding de pago:** El trial es “plan FREE para siempre hasta que upgrade”; no hay trial de 14 días de un plan de pago con conversión explícita.

---

## PARTE 2 – Nuevas funcionalidades backend (alto impacto)

---

### 2.1 Organizaciones (Workspaces) y equipos multi-usuario

**Problema que resuelve:** Hoy una “cuenta” = una persona. Las empresas necesitan una entidad (organización) con varios miembros, bots y API keys compartidos, y una facturación única.

**Impacto en negocio:** Habilitador directo de ventas B2B y enterprise; ↑ retención (el churn de una persona no implica pérdida de la cuenta); ↑ expansión (más usuarios por organización).

**Servicios a modificar:** identity-service (entidad Organization, relación User–Organization, invitaciones), subscription-service (suscripción por organizationId o mantener por userId y agregar org), api-key-service y bot-catalog-service (ownership: usuario u organización), payment-service (facturación por organización). Gateway: sin cambios estructurales; rutas siguen por usuario pero el contexto puede ser “en nombre de la org”.

**Nuevos microservicios:** Opcional: `organization-service` para CRUD de organizaciones, miembros e invitaciones; o extender identity-service con módulo Organization.

**Cambios en base de datos:**  
- `organizations` (id, name, slug, created_at, settings_json).  
- `organization_members` (organization_id, user_id, role, invited_at, invited_by).  
- `users`: agregar `default_organization_id` o resolver org por sesión.  
- Bots y API keys: agregar `organization_id` (nullable); si existe, el recurso es de la org y visible por miembros con permiso.

**Complejidad:** Alta.  
**Prioridad:** Alta (bloqueante para B2B serio).

---

### 2.2 Sistema de roles y permisos (RBAC)

**Problema que resuelve:** Hoy cualquier usuario con login tiene acceso total a todos sus bots y API keys. No se puede dar “solo ver analytics” o “solo usar este bot”.

**Impacto en negocio:** Requisito para enterprise y compliance; permite vender planes con “usuarios adicionales” con roles restringidos; ↓ riesgo de fugas o mal uso.

**Servicios a modificar:** identity-service (o organization-service): entidad Role, Permission; asignación rol por recurso o por organización. bot-catalog-service, api-key-service, analytics-service, subscription-service: en cada endpoint validar permisos (ej. “edit_bot”, “view_analytics”, “manage_billing”) además del ownership (usuario u org).

**Nuevos microservicios:** No obligatorio; puede vivir en identity o en un módulo dentro del servicio de organizaciones.

**Cambios en base de datos:**  
- `roles` (id, name, scope: global | organization).  
- `permissions` (id, code, description).  
- `role_permissions` (role_id, permission_id).  
- `user_roles` o `organization_member_roles` (user_id, organization_id, role_id).  
- Opcional: permisos por recurso (bot_id, api_key_id) para granularidad fina.

**Complejidad:** Alta.  
**Prioridad:** Alta (junto con organizaciones).

---

### 2.3 Control de consumo por plan (rate limits y feature flags)

**Problema que resuelve:** Límites hoy son “mensajes/mes” y “cantidad de bots”; no hay límite de requests/minuto por API key ni por plan, ni activación de features por plan.

**Impacto en negocio:** Evita abuso y costos descontrolados de OpenAI; permite vender planes con “más throughput” o “features premium”; base para usage-based billing.

**Servicios a modificar:** subscription-service: modelo de “limits” y “features” por plan (rate_limit_rpm, rate_limit_rpd, features: ["rag", "webhooks", "multi_channel"]). api-gateway: filtro que consulte límites por usuario/org y rechace con 429 si se supera; rate limit distribuido (Redis). bot-runtime-service: respetar feature flags (ej. no ejecutar RAG si el plan no lo tiene).

**Nuevos microservicios:** No; puede haber un “limit-service” o vivir en subscription + gateway.

**Cambios en base de datos:**  
- `subscription_plans`: agregar columnas o JSON (rate_limit_rpm, rate_limit_rpd, features).  
- Redis: contadores por (user_id o api_key_id, ventana) para rate limit en gateway.

**Complejidad:** Media.  
**Prioridad:** Alta (protección de costos y diferenciación de planes).

---

### 2.4 Webhooks salientes para clientes

**Problema que resuelve:** El cliente no puede reaccionar en tiempo real a eventos (mensaje recibido, conversación cerrada, límite alcanzado) sin hacer polling.

**Impacto en negocio:** Integraciones con CRM, ticketing y ERP; ↑ retención y expansión; alineado con Intercom/Zendesk (webhooks como estándar).

**Servicios a modificar:** bot-runtime-service: emitir eventos (mensaje_recibido, conversacion_cerrada, etc.). Nuevo módulo o servicio: entrega de webhooks (cola + reintentos, firma HMAC). notification-service o nuevo `webhook-service`: cola (RabbitMQ/Kafka o DB), worker que hace POST a URL del cliente, retry con backoff, idempotencia por event_id.

**Nuevos microservicios:** `webhook-service` (o módulo dentro de un “integration-service”) que gestione suscripciones a eventos y entrega.

**Cambios en base de datos:**  
- `webhook_endpoints` (id, user_id o organization_id, url, secret, events[], active, created_at).  
- `webhook_deliveries` (id, endpoint_id, event_id, payload, status, response_code, retry_count, next_retry_at).

**Complejidad:** Media-Alta.  
**Prioridad:** Alta (diferenciador y requisito para integraciones).

---

### 2.5 RAG / Conocimiento propio del bot (documentos y FAQs)

**Problema que resuelve:** El bot solo usa prompt y contexto de conversación; no puede responder con base en documentos propios del cliente (manuales, FAQs, PDFs).

**Impacto en negocio:** ↑ valor percibido y retención; permite cobrar más por “bot con conocimiento”; alineado con productos tipo “custom knowledge” (OpenAI, Intercom).

**Servicios a modificar:** bot-catalog-service: entidad o almacenamiento de “documentos” o “knowledge_base” por bot (archivos, URLs, texto). Nuevo componente de embedding + búsqueda (interno o servicio): indexar por bot_id; en cada mensaje, si el bot tiene RAG activo, buscar fragmentos relevantes e inyectarlos en el prompt. bot-runtime-service: orquestar “buscar conocimiento” + “llamar a OpenAI con contexto”.

**Nuevos microservicios:** Opcional `knowledge-service` (embedding, índice vectorial, búsqueda); o módulo dentro de bot-runtime con cliente a un store vectorial (Pinecone, Weaviate, pgvector).

**Cambios en base de datos:**  
- `bot_documents` o `knowledge_chunks` (bot_id, source_type, source_id, content, embedding vector, created_at).  
- Índice vectorial (pgvector o servicio externo).

**Complejidad:** Alta.  
**Prioridad:** Alta (diferenciador de producto).

---

### 2.6 Versionado de bots y A/B testing de prompts

**Problema que resuelve:** Cualquier cambio en el bot es en vivo; no hay rollback ni comparación controlada de variantes.

**Impacto en negocio:** Menos miedo a “romper” el bot; permite optimizar conversión o satisfacción con A/B; requisito para equipos grandes.

**Servicios a modificar:** bot-catalog-service: versiones de bot (draft vs published); snapshot de config (prompt, model, etc.) por versión. bot-runtime-service: recibir “version_id” o usar siempre “published”; opcionalmente asignar tráfico a variantes (A/B) y registrar qué versión respondió. analytics-service: métricas por versión (si hay A/B).

**Nuevos microservicios:** No.

**Cambios en base de datos:**  
- `bot_versions` (id, bot_id, version_number, config_snapshot, status: draft | published, published_at, created_at).  
- `bots`: current_version_id o lógica “última publicada”.

**Complejidad:** Media.  
**Prioridad:** Media (mejora calidad y confianza).

---

### 2.7 Canal conversacional (WhatsApp o Webchat)

**Problema que resuelve:** Hoy la única integración es API; no hay canal “listo para usar” para atención al cliente o ventas en canal que el usuario final ya usa.

**Impacto en negocio:** Amplía mercado (no solo desarrolladores); alineado con ManyChat, Twilio, MessageBird; posible monetización por canal o por mensaje entrante.

**Servicios a modificar:** bot-runtime-service: entrada de mensajes desde “canal” (origen: api | whatsapp | webchat); mismo motor de respuesta. Nuevo adaptador: recibir webhook de WhatsApp Business API (o similar), mapear a mensaje interno, llamar runtime, enviar respuesta al canal. Gateway: rutas para webhooks de proveedor (ej. `/api/channels/whatsapp/webhook`). subscription/limits: considerar “mensajes por canal” si se factura distinto.

**Nuevos microservicios:** `channel-gateway-service` o módulo dentro de bot-runtime: adaptadores por canal (WhatsApp, webchat con WebSocket o polling). Webchat puede ser solo front + API existente.

**Cambios en base de datos:**  
- `channel_connections` (id, user_id o org_id, channel_type, external_id, config, active).  
- Conversaciones: agregar `channel_type` y `channel_conversation_id` para continuidad por canal.

**Complejidad:** Alta.  
**Prioridad:** Alta (expansión de mercado).

---

### 2.8 Facturación avanzada e historial de pagos

**Problema que resuelve:** Solo hay checkout Mercado Pago; no hay facturas descargables, historial ni desglose de consumo para contabilidad.

**Impacto en negocio:** Requisito B2B y enterprise; ↓ fricción en renovaciones y auditorías; posibilidad de facturación por uso (overage o usage-based).

**Servicios a modificar:** payment-service: persistir transacciones e hitos de suscripción; generar “invoice” (PDF o JSON) por ciclo; endpoint de listado de facturas y descarga. subscription-service: ciclos de facturación, fechas de corte. Frontend: sección Facturación (historial, descarga).

**Nuevos microservicios:** Opcional `billing-service` que agregue facturación, invoices y uso; o extender payment-service.

**Cambios en base de datos:**  
- `invoices` (id, user_id o organization_id, period_start, period_end, amount, currency, status, file_path o storage_key, created_at).  
- `payment_transactions` ya parcialmente existente; asegurar que todo pago quede registrado y vinculado a invoice.

**Complejidad:** Media.  
**Prioridad:** Alta (bloqueante B2B).

---

### 2.9 Usage-based billing (overage y métricas facturables)

**Problema que resuelve:** Si un cliente supera el límite de mensajes, hoy se bloquea o se ignora; no hay opción de cobrar por uso adicional.

**Impacto en negocio:** ↑ MRR sin forzar upgrade de plan; captura de valor en picos de uso; alineado con modelos tipo Twilio/OpenAI.

**Servicios a modificar:** subscription-service: concepto de “overage” (precio por mensaje extra, por bot extra); registrar uso detallado por periodo. payment-service: al cierre del ciclo, calcular overage y crear ítem de cobro o factura adicional. analytics-service o subscription: métricas “facturables” (mensajes por bot, por API key) disponibles para billing.

**Nuevos microservicios:** No; extender subscription y payment.

**Cambios en base de datos:**  
- `usage_records` más granulares (user_id, period, bot_id, api_key_id, message_count, etc.) si no existen.  
- `subscription_plans`: overage_unit_price, overage_unit_type (message, bot).  
- `invoices`: line_items (plan, overage_messages, etc.).

**Complejidad:** Media-Alta.  
**Prioridad:** Media (después de facturación básica).

---

### 2.10 Audit log

**Problema que resuelve:** No hay registro de acciones sensibles (crear/editar/eliminar bot, rotar API key, cambiar plan, login desde IP nueva).

**Impacto en negocio:** Necesario para compliance y enterprise; reduce riesgo y permite soporte forense.

**Servicios a modificar:** identity-service (o nuevo audit-service): recibir eventos de todos los servicios (sincrónicos o por cola). Cada servicio que realiza acción auditable: publicar evento (actor_id, action, resource_type, resource_id, metadata, timestamp). Almacenar en BD o en log agregado; exponer API de consulta (filtros por usuario/org, fecha, acción).

**Nuevos microservicios:** `audit-service`: ingestión de eventos, persistencia, API de lectura y (opcional) exportación.

**Cambios en base de datos:**  
- `audit_events` (id, actor_id, organization_id, action, resource_type, resource_id, metadata_json, ip, user_agent, created_at).  
- Índices por actor, org, fecha, resource.

**Complejidad:** Media.  
**Prioridad:** Alta (compliance y enterprise).

---

### 2.11 Event-driven architecture (cola de mensajes)

**Problema que resuelve:** Hoy todo es síncrono HTTP; notificaciones y webhooks dependen de llamadas directas; si un servicio cae, se pierde el evento.

**Impacto en negocio:** Mejor resiliencia y escalabilidad; base para webhooks, audit, y notificaciones asíncronas; desacopla servicios.

**Servicios a modificar:** Introducir cola (RabbitMQ o Kafka). identity-service: en lugar de llamar HTTP a subscription y notification, publicar evento `UserRegistered`. subscription-service, notification-service, webhook-service: suscribirse a eventos y procesar. payment-service: publicar `PaymentApproved`; subscription consume y activa. bot-runtime: opcional publicar `MessageProcessed` para webhooks y analytics.

**Nuevos microservicios:** No obligatorio; cada servicio tiene un consumer. Opcional “event-bridge” que traduzca eventos a webhooks de clientes.

**Cambios en base de datos:** Menos acoplamiento en BD entre servicios; eventos en cola. Audit y webhook_deliveries siguen en sus propias tablas.

**Complejidad:** Alta.  
**Prioridad:** Media (habilitador de webhooks y auditoría escalable).

---

### 2.12 Resumen de prioridades (backend)

| Funcionalidad | Complejidad | Prioridad | Orden sugerido |
|---------------|-------------|-----------|----------------|
| Organizaciones + equipos | Alta | Alta | 1 |
| RBAC | Alta | Alta | 2 (con 1) |
| Rate limits por plan + feature flags | Media | Alta | 3 |
| Webhooks salientes | Media-Alta | Alta | 4 |
| RAG / conocimiento del bot | Alta | Alta | 5 |
| Facturación avanzada + historial | Media | Alta | 6 |
| Audit log | Media | Alta | 7 |
| Canal (WhatsApp / Webchat) | Alta | Alta | 8 |
| Versionado bots + A/B prompts | Media | Media | 9 |
| Usage-based billing | Media-Alta | Media | 10 |
| Event-driven (cola) | Alta | Media | 11 |

---

## PARTE 3 – Secciones faltantes en el dashboard

Objetivo: que el dashboard refleje una **plataforma SaaS profesional que cobra dinero**, no solo un panel de configuración de bots.

### 3.1 Módulos que faltan

| Módulo | Descripción | Justificación |
|--------|-------------|---------------|
| **Organización / Team** | Gestión de la organización (nombre, dominio), invitación de miembros, asignación de roles. | Sin esto no hay venta B2B real. |
| **Facturación** | Historial de pagos, facturas descargables (PDF), método de pago, próxima fecha de cobro. | Estándar en cualquier SaaS de pago. |
| **Uso y límites** | Panel dedicado: uso del mes por bot, por API key, gráfico histórico; barras de límites (mensajes, bots) y aviso al acercarse al tope. | Transparencia y prevención de “sorpresas” al llegar al límite. |
| **Webhooks** | Alta/baja de URLs, selección de eventos, secret para firma, log de entregas (últimas 100) con estado y reintentos. | Necesario si se ofrece el feature. |
| **Integraciones** | Listado de integraciones disponibles (ej. Zapier, webhook, CRM) con “Conectar” y estado. | Producto percibido como plataforma, no solo API. |
| **Registro de actividad (Audit log)** | Tabla filtrable: quién, qué acción, sobre qué recurso, cuándo. Solo lectura para admins/owners. | Compliance y seguridad. |
| **Centro de ayuda** | Enlace a docs, FAQs, estado del sistema, contacto de soporte. Puede ser página estática o iframe. | Reduce fricción y tickets. |
| **Notificaciones (preferencias)** | Preferencias de notificaciones: límite al 80%, mantenimiento, novedades de producto, factura disponible. | Engagement y retención. |

### 3.2 Vistas que faltan

| Vista | Ubicación sugerida | Contenido |
|-------|--------------------|-----------|
| **Perfil de empresa** | Settings > Empresa (o Organization) | Nombre, logo, dominio, dirección fiscal (para facturas). |
| **Miembros del equipo** | Organization > Miembros | Lista de miembros, rol, última actividad; botón “Invitar”; desactivar/eliminar miembro. |
| **Facturas** | Facturación > Historial | Tabla: fecha, concepto, importe, estado, descarga PDF. Filtro por periodo. |
| **Método de pago** | Facturación > Método de pago | Tarjeta actual (últimos 4 dígitos), cambiar tarjeta; en Mercado Pago, redirección a MP para actualizar. |
| **Uso detallado** | Uso > Resumen / Por bot / Por API key | Gráficos y tablas: mensajes por día/semana/mes; desglose por bot y por API key. |
| **Webhooks** | Integraciones > Webhooks | Lista de endpoints, eventos seleccionados, “Probar envío”, log de entregas. |
| **Registro de actividad** | Seguridad o Organization > Registro de actividad | Tabla de eventos auditable con filtros. |
| **Estado del sistema** | Footer o Centro de ayuda | Enlace a página de estado (status page) o mensaje “Todos los sistemas operativos” si no hay página externa. |

### 3.3 Paneles de control que faltan

| Panel | Dónde | Qué muestra |
|-------|--------|-------------|
| **Resumen de uso vs límites** | Dashboard principal | Widgets: mensajes usados / límite del plan; bots activos / límite; “Te quedan X días en el ciclo” y “Upgrade” si se acerca al tope. |
| **Alertas y avisos** | Dashboard o barra superior | Avisos tipo “Has alcanzado el 80% de mensajes”, “Mantenimiento el domingo”, “Nueva función: Webhooks”. |
| **Actividad reciente** | Dashboard | Últimas acciones: “Bot X actualizado”, “Nueva API key creada”, “Factura de enero disponible”. |
| **Estado de suscripción** | Dashboard o Subscription | Estado (Trial, Activa, Past due, Cancelada), próxima facturación, botón “Gestionar suscripción” o “Cancelar”. |

### 3.4 Métricas que faltan

| Métrica | Dónde exponerla | Uso |
|---------|------------------|-----|
| Mensajes por bot (y total) en el periodo | Uso / Analytics | Ver qué bot consume más; soporte a facturación por uso. |
| Mensajes por API key | Uso / API Keys (detalle) | Detección de abuso o uso por canal/integración. |
| Tasa de error / latencia por bot (si se registra) | Analytics por bot | Calidad del servicio. |
| Consumo histórico (mensajes por mes, últimos 6–12 meses) | Uso > Histórico | Tendencias y decisión de upgrade. |
| Entregas de webhook (éxito/fallo/reintentos) | Webhooks > Log | Depuración e integración. |

### 3.5 Configuración avanzada que falta

| Configuración | Ubicación | Descripción |
|---------------|-----------|-------------|
| **Límites y alertas** | Settings o Uso | “Avisarme al 80% de mensajes” (email/in-app); opcional “límite máximo” para no pasar de X mensajes. |
| **Dominio / marca** | Organization o Settings | Dominio de correo o marca para emails (si se permite custom “from”). |
| **Zona horaria e idioma** | Settings > Cuenta | Para facturas y reportes en la zona e idioma del usuario. |
| **API: documentación y ejemplos** | Menú principal o Integraciones | Enlace a Swagger/OpenAPI o docs con ejemplos de llamadas (curl, SDK) por recurso. |

### 3.6 Controles administrativos que faltan

Pensando en un **super-admin** (interno o para “enterprise managed”):

| Control | Quién | Función |
|---------|--------|---------|
| **Listado de organizaciones / cuentas** | Super-admin | Ver todas las cuentas, estado, plan, uso; impersonate o soporte. |
| **Override de límites** | Super-admin | Aumentar temporalmente mensajes o bots para un cliente (sin cambiar plan). |
| **Bloquear cuenta** | Super-admin | Suspender acceso por abuso o impago. |
| **Logs centralizados** | Super-admin / DevOps | Acceso a logs agregados o a errores por servicio (si hay herramienta de observabilidad). |

Hoy el dashboard no tiene rol “admin”; todo es vista de “usuario final”. Para enterprise puede ser un segundo dashboard o un subdominio `admin.platform.com`.

### 3.7 Configuración de cuenta que debería existir

| Sección | Contenido actual | Qué agregar |
|---------|------------------|-------------|
| **Cuenta** | Perfil (nombre, email, etc.) | Empresa (nombre, logo), zona horaria, idioma, preferencias de notificaciones. |
| **Seguridad** | Cambio de contraseña | Sesiones activas (y cerrar otras), historial de inicios de sesión (IP, fecha), 2FA (si se implementa). |
| **API / Desarrolladores** | Solo listado de API keys | Enlace a documentación, ejemplos, webhooks; registro de actividad de uso de API (si existe). |

---

## PARTE 4 – Evolución a enterprise

Qué haría falta para que un **banco, fintech o ecommerce grande** use la plataforma con confianza.

### 4.1 Seguridad

- **SSO / SAML:** Login con IdP del cliente (Azure AD, Okta, Google Workspace). identity-service debe soportar SAML 2.0 o OIDC como IdP externo.
- **2FA (MFA):** Segundo factor (TOTP o email) para cuentas con datos sensibles.
- **Políticas de contraseña:** Longitud mínima, complejidad, rotación (opcional), historial para no reutilizar.
- **Cifrado:** TLS 1.2+ en tránsito; datos sensibles (tokens, secrets) cifrados en reposo (BD, backups).
- **Secrets management:** API keys y secrets en vault (HashiCorp Vault, AWS Secrets Manager) en lugar de variables de entorno planas.
- **Red:** Opción de despliegue en VPC del cliente o red privada; no solo multi-tenant público.

### 4.2 Compliance

- **Audit log:** Todas las acciones sensibles registradas; retención configurable (ej. 1 año); exportación para auditorías externas.
- **RGPD / privacidad:** Exportación de datos del usuario (bots, mensajes, perfiles); derecho al olvido (borrado completo); DPA (Data Processing Agreement) y cláusulas estándar.
- **SOC 2 / ISO 27001:** Procesos documentados, controles de acceso, gestión de incidentes; puede requerir auditoría externa.
- **Facturación y contratos:** Factura con NIF/CUIT; condiciones contractuales claras; posibilidad de contrato marco y orden de compra (PO).

### 4.3 Observabilidad

- **SLA medible:** Definición de uptime (ej. 99.9%) y latencia P99; medición con monitoreo (Prometheus, Datadog, etc.) y reporte en dashboard o informe mensual.
- **Página de estado:** status.platform.com con componentes (API, Dashboard, Pagos, etc.) e histórico de incidentes.
- **Alertas proactivas:** Si el SLA se incumple, notificación al cliente (y opcionalmente crédito o descuento según contrato).
- **Trazabilidad:** Trace ID de punta a punta (ya existe en parte); correlación con logs y métricas para soporte y debugging.

### 4.4 Escalabilidad

- **Rate limiting distribuido:** Redis (o similar) para límites por plan y por organización en gateway; sin depender de una sola instancia.
- **Circuit breakers y degradación:** En todos los clientes HTTP entre servicios; fallback (ej. “bot no disponible”) en lugar de cascada de errores.
- **Escalado horizontal:** Servicios stateless; colas para trabajo asíncrono (webhooks, notificaciones, audit); BD y caché preparados para réplicas.
- **Multi-región (opcional):** Datos en región (ej. EU) para cumplir residencia de datos; réplicas por región si el negocio lo exige.

### 4.5 Contratos y comercial

- **Contrato enterprise:** MSA (Master Service Agreement), DPA, SLA con penalidades o créditos; firma electrónica.
- **Facturación flexible:** PO, facturación mensual/anual, moneda; opcional facturación por uso con techo (cap).
- **Soporte dedicado:** Canal (email, chat, teléfono), SLA de respuesta (ej. 4 h para críticos); opcional CSM (Customer Success Manager).
- **Onboarding guiado:** Flujo para enterprise: configuración SSO, invitación de equipos, migración de bots o datos si aplica.

### 4.6 Resumen enterprise

| Área | Acciones clave |
|------|----------------|
| Seguridad | SSO/SAML, 2FA, cifrado, secrets management, opción VPC |
| Compliance | Audit log, RGPD (export/delete), DPA, SOC 2 path |
| Observabilidad | SLA definido y medido, status page, alertas |
| Escalabilidad | Rate limit distribuido, circuit breakers, colas, multi-región si aplica |
| Contratos | MSA, DPA, SLA, facturación flexible, soporte con SLA |

---

## PARTE 5 – Roadmap estratégico 6 meses

Priorizado por **impacto real** en producto, ingresos y capacidad de vender a empresas.

---

### Mes 1 – Quick wins (fundamentos y confianza)

| Iniciativa | Descripción | Impacto |
|------------|-------------|---------|
| **Facturación visible** | Historial de pagos y facturas descargables en el dashboard; backend: persistir transacciones e invoices, endpoint de listado y descarga. | Confianza B2B; menos “¿me cobraron?”. |
| **Uso y límites en dashboard** | Vista “Uso” con mensajes/bots usados vs límite del plan; aviso al 80% (email o in-app). Backend: ya hay uso; solo exponer y agregar notificación. | Transparencia y prevención de bloqueos. |
| **Rate limit por plan (backend)** | Límites por plan en subscription; gateway consulta y aplica (aunque sea in-memory primero). | Protección de costos y base para SLA. |
| **Centro de ayuda y estado** | Página “Ayuda” con enlace a docs y “Estado del sistema” (estático o enlace a status page). | Menos fricción y más credibilidad. |
| **Checklist pre-producción** | Documentar y validar: secretos, BD, CORS, Mercado Pago, OpenAI, SMTP; script o doc PREPRODUCCION.md. | Deploy seguro. |

**Entregables:** Dashboard con Facturación + Uso + Ayuda; backend con facturas y avisos de límite; rate limit por plan en gateway.

---

### Mes 2–3 – Expansión de producto (diferenciación y retención)

| Iniciativa | Descripción | Impacto |
|------------|-------------|---------|
| **Webhooks salientes** | Backend: eventos (mensaje_recibido, conversacion_cerrada, limite_alcanzado); suscripción por URL + secret; cola + reintentos. Dashboard: sección Webhooks (URL, eventos, log). | Integraciones CRM/ticketing; retención. |
| **RAG / conocimiento del bot** | Backend: carga de documentos o FAQs por bot; embedding + búsqueda; inyección en prompt. Dashboard: en bot config, “Base de conocimiento” (subir archivos o pegar texto). | Valor premium; justifica precio mayor. |
| **Audit log** | Backend: eventos de acciones sensibles (crear/editar/eliminar bot, API key, cambio de plan); persistencia y API. Dashboard: vista “Registro de actividad” con filtros. | Compliance y enterprise. |
| **Feature flags por plan** | Backend: en subscription/plan, lista de features (rag, webhooks, etc.); runtime y gateway respetan. Dashboard: mostrar “Disponible en plan X” donde aplique. | Monetización por tier. |
| **Mejoras de facturación** | Método de pago en dashboard; próxima fecha de cobro; email “Factura disponible”. | Experiencia de pago completa. |

**Entregables:** Webhooks operativos; al menos un flujo RAG (documentos por bot); audit log visible; facturación completa en UI.

---

### Mes 4–5 – Organización y escalado comercial

| Iniciativa | Descripción | Impacto |
|------------|-------------|---------|
| **Organizaciones (Workspaces)** | Backend: entidad Organization; usuarios pueden crear/ unirse a org; bots y API keys asociables a org. Dashboard: “Mi organización”, invitación por email. | Habilitador B2B. |
| **Roles básicos (RBAC)** | Roles: Owner, Admin, Member (o Editor), Viewer. Permisos: gestionar bots, ver analytics, gestionar facturación, gestionar miembros. Backend: validación en cada recurso. Dashboard: asignar rol al invitar; vista por rol. | Requisito enterprise. |
| **Canal WhatsApp o Webchat** | Un canal listo para usar: WhatsApp Business API (o webchat embebible). Backend: adaptador de canal → mismo runtime de mensajes. Dashboard: “Canales” > conectar WhatsApp o obtener snippet webchat. | Amplía mercado más allá de devs. |
| **Versionado de bots** | Draft vs Published; historial de versiones; rollback. Dashboard: “Publicar cambios” y “Historial de versiones”. | Menos miedo a cambios; equipos. |

**Entregables:** Cuentas con organización y miembros con roles; al menos un canal adicional (WhatsApp o webchat); bots con versionado publicado.

---

### Mes 6 – Preparación enterprise

| Iniciativa | Descripción | Impacto |
|------------|-------------|---------|
| **SLA y estado** | Definir SLA (ej. 99.5% uptime para API); medición con monitoreo; página de estado pública; mención en dashboard. | Confianza enterprise. |
| **Audit log export y retención** | Exportación de audit (CSV/JSON) para periodo; retención configurable (ej. 90 días por defecto, 1 año en enterprise). | Compliance. |
| **SSO (beta)** | SAML u OIDC para un IdP (ej. Azure AD). identity-service como SP; dashboard: “Conectar con [IdP]” en organizaciones. | Requisito grandes cuentas. |
| **Documentación y DX** | Docs públicas: API reference (OpenAPI), guías (primer bot, webhooks, RAG); ejemplos de código (curl, SDK si aplica). | Adopción y soporte. |
| **Usage-based u overage (opcional)** | Si el plan lo permite, cobro por mensajes extra o “pack de mensajes adicionales”. Backend: cálculo de overage; factura con ítem extra. | Más MRR sin forzar cambio de plan. |

**Entregables:** Status page y SLA documentado; audit exportable; SSO en al menos un IdP; documentación pública; opción overage en al menos un plan.

---

### Vista consolidada del roadmap

| Fase | Plazo | Foco |
|------|--------|------|
| **Quick wins** | Mes 1 | Facturación visible, uso y límites, rate limit por plan, ayuda y estado, pre-producción. |
| **Expansión de producto** | Mes 2–3 | Webhooks, RAG, audit log, feature flags, facturación completa. |
| **Organización y canales** | Mes 4–5 | Organizaciones, RBAC, canal WhatsApp o webchat, versionado de bots. |
| **Enterprise** | Mes 6 | SLA y status, audit export, SSO, documentación, overage opcional. |

---

## Resumen ejecutivo

- **Brecha principal:** La plataforma es sólida como **runtime de IA + API**, pero le falta capa de **producto** (canales, conocimiento, flujos), **organización** (teams, RBAC), **visibilidad** (facturación, uso, auditoría) y **confianza** (SLA, estado, compliance).
- **Backend:** Priorizar Organizaciones + RBAC, rate limits y feature flags, webhooks, RAG, facturación avanzada y audit log. Después: canales, versionado, event-driven, usage-based.
- **Dashboard:** Añadir módulos Facturación, Uso detallado, Webhooks, Integraciones, Audit log, Centro de ayuda, Organización/Miembros y preferencias de notificaciones; vistas y paneles asociados.
- **Enterprise:** Seguridad (SSO, 2FA), compliance (audit, RGPD), observabilidad (SLA, status), escalabilidad (rate limit distribuido, colas) y contratos (MSA, DPA, SLA comercial).
- **Roadmap 6 meses:** Mes 1 = quick wins (facturación, uso, rate limit, ayuda); Mes 2–3 = webhooks, RAG, audit, feature flags; Mes 4–5 = organizaciones, RBAC, canal, versionado; Mes 6 = SLA, status, audit export, SSO, docs, overage.

Este documento debe usarse como **hoja de ruta viva**: revisar prioridades según feedback de clientes, costes de desarrollo y estrategia comercial (SMB vs enterprise, región, sector).
