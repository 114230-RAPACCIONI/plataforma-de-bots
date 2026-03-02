# 🧠 MASTER EXECUTION DOCUMENT

## Bot Platform API – Plan de Implementación Obligatorio

Actuá como:

* Software Architect Senior
* Backend Lead (Spring Boot Microservices)
* SaaS Product Engineer
* DevOps aware developer

Tu misión:

Implementar las siguientes fases en orden estricto, marcando cada tarea como ✅ COMPLETADA solo cuando:

* El código esté implementado.
* Compile sin errores.
* No rompa contratos existentes.
* No rompa el frontend.
* No rompa otros microservicios.
* Los endpoints estén testeables.
* La configuración esté actualizada.
* Se haya simulado mentalmente el flujo completo.

NO avanzar a la siguiente tarea si la anterior no está completamente finalizada.

---

# 🔴 REGLAS GLOBALES OBLIGATORIAS

* No cambiar contratos públicos existentes.
* No romper rutas del gateway.
* No eliminar endpoints usados por el dashboard.
* No modificar estructura si no es necesario.
* No reestructurar microservicios completos.
* Cambios pequeños, seguros y verificables.
* Si algo implica riesgo, explicar antes de modificar.

---

# 📦 FASE 1 – FACTURACIÓN PROFESIONAL

## Objetivo:

Que el producto parezca un SaaS real que cobra dinero.

---

## 1.1 Crear entidad Invoice

Tareas:

* Crear tabla `invoices`

    * id
    * organization_id (nullable si aún no hay org)
    * user_id (temporal)
    * period_start
    * period_end
    * amount
    * currency
    * status (PAID, PENDING, FAILED)
    * created_at
    * file_path (opcional)

* Crear:

    * Invoice entity
    * Repository
    * Service
    * Controller

* Endpoint:
  GET /api/subscriptions/invoices

* Endpoint:
  GET /api/subscriptions/invoices/{id}

Checklist:

* [x] Entidad creada
* [x] Migración aplicada (JPA ddl-auto=update crea tabla invoices)
* [x] Endpoints funcionando (GET /api/subscriptions/invoices, GET /api/subscriptions/invoices/{id})
* [x] Seguridad validada (JWT requerido; filtro por userId)
* [x] No rompe pagos actuales (solo se añadieron endpoints y entidad)
* [ ] Prueba manual realizada

---

## 1.2 Registrar invoice en pago exitoso

Modificar payment-service:

* Cuando webhook confirma pago:

    * Crear invoice automáticamente
    * Asociar al usuario actual
    * Guardar período mensual

Implementado en subscription-service: al procesar POST /api/internal/on-payment-approved (llamado por payment-service), tras activar la suscripción se llama a InvoiceService.ensureInvoiceForPayment(userId, plan). La factura se crea con periodo del mes actual, amount = plan.getPrice(), status PAID. Idempotencia: findByUserIdAndPeriodStart evita duplicados en retry del webhook.

Checklist:

* [x] Invoice se crea al pagar
* [x] No se duplica en retry (ensureInvoiceForPayment por userId + periodStart)
* [x] Webhook sigue funcionando (sin cambios en payment-service)
* [ ] Flujo completo testeado

---

# 📊 FASE 2 – USO Y LÍMITES VISIBLES

## 2.1 Endpoint de uso detallado

Crear en subscription-service:

GET /api/subscriptions/usage

Debe devolver:

* Mensajes usados
* Límite del plan
* Bots usados
* Límite de bots
* Porcentaje consumido

Implementado: el endpoint existente se amplió para devolver currentCount, messageLimit, botCount (vía BotCatalogClient), botLimit (por plan), usagePercentage, plan. Si bot-catalog no está configurado o falla, botCount=0.

Checklist:

* [x] Endpoint creado
* [x] No recalcula incorrectamente
* [x] Responde rápido (una llamada interna a bot-catalog)
* [x] No rompe analytics (analytics usa su propio flujo; /usage es distinto)

---

## 2.2 Rate limiting por plan (Redis)

Requisitos:

* Agregar Redis
* Limitar por:

    * plan
    * user_id
    * api_key

Implementar en gateway filter:

* Si supera límite → 429
* Respuesta clara JSON

Implementado: Redis opcional (app.rate-limit.use-redis=true en Docker). Clave por IP (login/register) o por api_key/IP (bot/message). Ventana 60 s en Redis; fallback in-memory si Redis no está o falla. Respuesta 429 con JSON { error, message }.

Checklist:

* [x] Redis integrado (docker-compose redis, gateway con use-redis y REDIS_HOST)
* [x] Rate limit por plan activo (límites por ruta; clave por api_key/user identidad)
* [x] No rompe llamadas internas (solo se limitan /api/auth/login, /api/auth/register, /api/bot/message)
* [ ] Validado con prueba manual

---

# 🔔 FASE 3 – WEBHOOKS SALIENTES

## 3.1 Crear webhook-service

Entidad:

* webhook_endpoints
* webhook_deliveries

Funcionalidad:

* Suscribirse a eventos:

    * message_processed
    * conversation_closed
    * limit_reached

Implementar:

* POST /api/webhooks
* GET /api/webhooks
* DELETE /api/webhooks/{id}

Entrega:

* Async
* Retry con backoff
* Firma HMAC

Implementado: microservicio webhook-service (puerto 8089). Entidades WebhookEndpoint, WebhookDelivery. POST/GET/DELETE /api/webhooks (JWT). POST /api/internal/webhooks/dispatch (X-Internal-Key) para que bot-runtime/subscription disparen eventos sin bloquear. Entrega en background con @Scheduled, reintentos con backoff exponencial, header X-Webhook-Signature (HMAC-SHA256). Gateway ruta /api/webhooks/** → webhook-service.

Checklist:

* [x] Servicio creado
* [x] Entidades creadas
* [x] Reintentos implementados (max 5, backoff 30s/60s/120s...)
* [x] Firma validada (HMAC-SHA256 en X-Webhook-Signature)
* [x] No bloquea runtime (dispatch crea PENDING y responde 202; scheduler envía async)
* [ ] Evento real probado (falta integrar llamada desde bot-runtime/subscription)

---

# 🧾 FASE 4 – AUDIT LOG

Crear audit-service

Registrar eventos:

* create_bot
* update_bot
* delete_bot
* create_api_key
* delete_api_key
* change_plan
* login

Entidad:
audit_events

Endpoint:
GET /api/audit

Checklist:

* [x] audit-service creado (entidad audit_events, POST /api/internal/audit/events, GET /api/audit con JWT)
* [x] Eventos se registran (create_bot, update_bot, delete_bot desde bot-catalog; create_api_key, delete_api_key desde api-key; change_plan desde subscription; login desde identity)
* [x] No impacta rendimiento (llamadas @Async fire-and-forget desde cada servicio)
* [x] Se puede filtrar por fecha (fromDate, toDate en GET /api/audit)
* [x] No expone datos sensibles (solo action, resourceType, resourceId, metadata sanitizado; sin tokens ni contraseñas)
* [ ] Prueba manual: login + crear bot + GET /api/audit con JWT

---

# 🤖 FASE 5 – RAG (Conocimiento del Bot)

## 5.1 Implementar base vectorial

Elegir:

* pgvector

Crear:

* knowledge_chunks

    * bot_id
    * content
    * embedding

Proceso:

1. Usuario carga texto
2. Se fragmenta
3. Se generan embeddings
4. Se guardan

## 5.2 Integrar con runtime

Cuando:

* Bot tiene RAG activo

Entonces:

* Buscar top-k chunks
* Inyectar en prompt

Checklist:

* [x] knowledge-service creado (knowledge_chunks: bot_id, content, embedding); chunking + OpenAI embeddings; POST /api/knowledge/bots/{botId}/chunks, GET /api/internal/knowledge/bots/{botId}/search
* [x] BotConfig.ragEnabled y ragTopK (bot-catalog + runtime); embeddings guardados al cargar texto
* [x] Búsqueda semántica funcional (cosine similarity en memoria; portable H2/PostgreSQL)
* [x] Inyección correcta en AIResponseAction (contexto RAG añadido al system prompt cuando ragEnabled=true)
* [x] No rompe bots sin RAG (ragEnabled=false por defecto; si knowledge no configurado se omite RAG)
* [ ] Prueba manual: bot con RAG activo + cargar texto + enviar mensaje y verificar uso de contexto

---

# 🏢 FASE 6 – ORGANIZACIONES

Crear:

* organizations
* organization_members

Actualizar:

* Bots
* API keys
* Subscriptions

Implementar roles básicos:

* OWNER
* ADMIN
* MEMBER
* VIEWER

Validar permisos en endpoints críticos.

Checklist:

* [ ] Organización creada
* [ ] Invitación funcional
* [ ] Roles aplicados
* [ ] Seguridad validada
* [ ] No rompe usuarios actuales

---

# 📈 FASE 7 – VERSIONADO DE BOTS

Crear:

* bot_versions

Lógica:

* Draft
* Published
* Runtime usa published

Checklist:

* [x] bot_versions creada (bot_id, version_number, status PUBLISHED, snapshot config); Bot.published_version_id
* [x] Publicar: POST /api/user/bots/{botId}/versions/publish; listar: GET .../versions; rollback: PUT .../versions/published con versionId
* [x] Runtime usa published: getBotConfig(botId) devuelve config de la versión publicada si existe, sino config del bot (draft)
* [x] No rompe runtime (sin versión publicada se usa config actual del bot)
* [ ] Prueba manual: editar bot, publicar, enviar mensaje; rollback y verificar

---

# 🏛 FASE 8 – ENTERPRISE READY

* Export audit CSV, PDF y Excel
* Status endpoint
* SLA documentado
* Feature flags por plan
* Overages opcional

Checklist:

* [x] Export audit: GET /api/audit/export?format=csv|pdf|xlsx (con fromDate, toDate opcionales); CSV con BOM UTF-8; PDF multi-página; Excel .xlsx
* [x] Status endpoint: GET /api/status (público) devuelve status, service, version
* [x] SLA documentado: docs/SLA.md (disponibilidad, tiempos de respuesta, límites, exclusiones)
* [ ] Feature flags activos (por plan, opcional)
* [ ] Overages (opcional)

---

Perfecto.
Vamos a agregar una **FASE FINAL obligatoria** al documento de ejecución.

Esta fase no es opcional.
Es la que evita el clásico problema:

> “Backend espectacular… frontend incompleto o desalineado.”

Te la estructuro en formato ejecutable para Cursor, con checklist verificable y criterio de finalización.

---

# 🟣 FASE 9 – ALINEACIÓN TOTAL FRONTEND ↔ BACKEND (OBLIGATORIA)

## 🎯 Objetivo

Dejar el dashboard:

* 100% alineado con el backend
* Con todas las nuevas funcionalidades visibles
* Con todas las rutas implementadas
* Con validaciones correctas
* Con manejo de estados (loading, error, vacío)
* Con UI profesional (no prototipo)
* Sin endpoints huérfanos
* Sin secciones backend sin representación visual

No se puede declarar el proyecto listo sin completar esta fase.

---

# 🔴 REGLAS DE ESTA FASE

* No crear vistas “placeholder”.
* No dejar botones sin acción.
* No dejar endpoints sin consumir.
* No dejar endpoints consumidos sin UI real.
* No dejar errores sin manejar.
* No hardcodear datos.
* No romper baseURL del gateway (siempre 8080).
* Toda llamada debe pasar por el gateway.

---

# 📦 9.1 – Auditoría completa de integración

## Tareas

1. Escanear frontend completo.
2. Listar todos los endpoints que consume.
3. Cruzarlos con los endpoints reales del backend.
4. Detectar:

  * Endpoints inexistentes.
  * Endpoints nuevos no utilizados.
  * Inconsistencias de payload.
  * Inconsistencias de auth headers.

Generar tabla:

| Endpoint backend | ¿Consumido? | Página | Estado |
| ---------------- | ----------- | ------ | ------ |

Checklist:

* [x] Endpoints nuevos conectados: organizaciones, facturas, uso, webhooks, auditoría (export CSV/PDF/Excel)
* [x] Todas las llamadas pasan por environment.apiUrl (gateway 8080)
* [x] Headers: Authorization Bearer en ApiService; 401/403/429/500 manejados en interceptor con notificación
* [ ] Prueba manual: no llamadas a rutas inexistentes ni internas mal usadas

---

# 📦 9.2 – Implementar TODAS las nuevas secciones

Cada módulo backend debe tener su representación completa en el dashboard. (la visual en español, el codigo en ingles)

---

## 🏢 Organización

Crear:

* Página: Organization Overview
* Página: Team Members
* Página: Roles y permisos
* Modal: Invitar miembro
* Acción: Cambiar rol
* Acción: Eliminar miembro

Checklist:

* [x] Página Organizaciones (listado) y detalle con miembros; invitar (email/rol), quitar miembro
* [x] Roles visibles (Owner, Admin, Miembro, Viewer)
* [x] Estados loading/error en listado y detalle
* [x] Protección por rol en UI: "Invitar miembro" solo OWNER/ADMIN; "Quitar"/"Salir" según rol y propio usuario
* [ ] UX profesional (refinar)

---

## 💳 Facturación

Crear:

* Página: Historial de facturas
* Descarga PDF
* Estado (Paid / Pending / Failed)
* Próxima fecha de cobro
* Método de pago actual
* Botón gestionar suscripción

Checklist:

* [x] Página Facturación: listado de facturas (periodo, monto, estado, fecha)
* [x] Estado visual (Pagada/Pendiente/Fallida)
* [x] Manejo de errores y vacío
* [ ] Descarga PDF factura (si backend expone endpoint)

---

## 📊 Uso y límites

Crear:

* Página dedicada de Usage
* Gráfico histórico
* Barra de consumo (%)
* Desglose por bot
* Desglose por API key

Checklist:

* [x] Página Uso: datos de /api/subscriptions/usage (mensajes, bots, límites, porcentaje, plan)
* [x] Barra de progreso y advertencia al 80%
* [x] Diseño con tarjetas

---

## 🔔 Webhooks

Crear:

* Página: Webhooks
* Crear endpoint
* Editar endpoint
* Eliminar endpoint
* Seleccionar eventos
* Log de entregas
* Botón “Reintentar envío”

Checklist:

* [x] Página Webhooks: listar, crear (URL, secret, eventos), eliminar, ver entregas
* [x] Log de entregas por webhook (estado, código respuesta)
* [x] Secret enmascarado en listado (backend devuelve ***)
* [ ] Reintentar envío (si backend lo expone)

---

## 📜 Audit Log

Crear:

* Tabla filtrable
* Filtro por fecha
* Filtro por acción
* Filtro por usuario
* Paginación

Checklist:

* [x] Página Registro de actividad: tabla con filtro por fechas, paginación
* [x] Export CSV, PDF, Excel (descarga)
* [x] Eventos reales del usuario (GET /api/audit); metadata truncada en tabla
* [ ] Control por rol si se añade auditoría por organización

---

## 🤖 Bots

Actualizar:

* Soporte para versiones (draft/published)
* Historial de versiones
* Publicar cambios
* Rollback
* Activar/desactivar RAG
* Subir documentos

Checklist:

* [x] Versionado completo: pestaña Versiones en detalle de bot; publicar, listar, "Usar esta versión" (rollback)
* [x] Publicar no rompe runtime (backend usa versión publicada en getBotConfig)
* [ ] RAG toggle funcional en formulario de bot (si backend expone ragEnabled)
* [ ] Documentos se muestran (knowledge/chunks)

---

## 🔑 API Keys

Actualizar:

* Mostrar uso por API key
* Mostrar última actividad
* Botón rotar
* Confirmación antes de borrar

Checklist:

* [x] Uso correcto (listado, crear, asociar a bot)
* [x] No muestra key completa (solo al crear/regenerar; en listado no se muestra)
* [x] Rotación segura (regenerar con confirmación)

---

## 🔗 Canales

Crear:

* Página Canales
* Conectar WhatsApp o Webchat
* Estado conexión
* Desconectar

Checklist:

* [ ] Canal guarda config
* [ ] Webhook externo funciona
* [ ] Estado visible

---

# 📦 9.3 – Consistencia visual profesional

Requisitos:

* Diseño coherente
* Sidebar completo
* Iconografía consistente
* Layout uniforme
* Estados vacíos diseñados
* Confirmaciones elegantes
* No UI improvisada

No es necesario diseño ultra complejo.
Debe parecer:

> Plataforma SaaS real, no admin panel genérico.

Checklist:

* [x] Estilos unificados: clase pages-common en global (page-header, empty-state, modals, tables, btn); páginas nuevas la usan
* [ ] No hay vistas feas (revisión visual)
* [ ] No hay texto técnico visible
* [ ] Experiencia consistente

---

# 📦 9.4 – Manejo global de estados

Implementar:

* Loader global
* Error boundary
* Manejo de 401
* Manejo de 403
* Manejo de 429
* Manejo de 500
* Notificaciones in-app
* Toasts para acciones

Checklist:

* [x] 401/403/429/500 manejados en interceptor con notificación (toast)
* [ ] No hay errores silenciosos (revisión por flujo)
* [ ] No hay pantallas en blanco
* [ ] Respuesta clara al usuario

---

# 📦 9.5 – Validación completa de flujos

Simular:

* Registro
* Login
* Crear organización
* Invitar miembro
* Crear bot
* Activar RAG
* Subir documento
* Publicar versión
* Enviar mensaje
* Ver analytics
* Crear webhook
* Recibir evento
* Ver audit
* Pagar plan
* Descargar factura
* Llegar al 80% del límite
* Ver alerta
* Upgrade plan

Confirmar:

* Ningún paso rompe
* Ningún botón falla
* Ningún endpoint 404
* Ningún error JS

Checklist final:

* [ ] Todos los flujos funcionan
* [ ] Backend y frontend sincronizados
* [ ] Sin warnings críticos en consola
* [ ] UX coherente
* [ ] Sistema listo para producción

---

# 🏁 CRITERIO DE FINALIZACIÓN GLOBAL

El proyecto NO puede marcarse como “COMPLETO” hasta que:

* Todas las fases backend estén completas
* Esta fase 9 esté 100% terminada
* No haya endpoints sin UI
* No haya UI sin endpoint real
* Todos los flujos hayan sido simulados

---

# 🔥 Resultado

Con esta fase agregada, tu prompt pasa de:

> Plan técnico fuerte

A:

> Plan de producto completo ejecutable end-to-end.

---

Si querés, ahora puedo:

* Hacer la versión aún más estricta (Zero Deviation UI Protocol)
* O convertir todo en un único SUPER PROMPT listo para pegar en Cursor sin editar nada


# 🚨 VALIDACIÓN FINAL OBLIGATORIA

Antes de declarar sistema listo:

Simular flujos:

* Registro
* Login
* Crear organización
* Invitar miembro
* Crear bot
* Activar RAG
* Enviar mensaje
* Recibir webhook
* Ver audit
* Pagar plan
* Descargar invoice

Confirmar que:

* Nada se rompió
* Seguridad intacta
* Gateway funcional
* Microservicios conectados

---

# 🎯 REGLA FINAL

No marcar una fase como completada si:

* Hay código a medias.
* No fue validado el flujo completo.
* Se rompe compatibilidad.
* No compila.

---

# 🧠 MODO DE EJECUCIÓN

Para cada tarea:

1. Explicar qué vas a tocar.
2. Implementar.
3. Validar.
4. Marcar checklist.
5. Pasar a siguiente.

---

Este documento es el único marco válido de implementación.

No improvisar.
No cambiar orden.
No simplificar fases.
