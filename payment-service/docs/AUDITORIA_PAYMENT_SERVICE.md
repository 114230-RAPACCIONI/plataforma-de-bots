# Auditoría payment-service – Production Ready

> **Referencia.** La documentación técnica oficial está en **[docs/payment-service.html](docs/payment-service.html)**. Este archivo se mantiene como referencia del análisis previo.

**Rol:** Software Architect Senior.  
**Objetivo:** Diagnóstico del estado actual y plan de evolución para dejarlo production-ready (sin sobreingeniería).

---

## 1. Qué tiene hoy

### 1.1 Responsabilidad

- Crear preferencias de suscripción recurrente en **Mercado Pago** (preapproval).
- Recibir **webhooks** de MP y **callback** de vuelta del usuario.
- Notificar a **subscription-service** (o monolito) cuando un pago se aprueba o falla.
- Exponer estado de un pago (`GET /status/{paymentId}`).

### 1.2 Endpoints

| Método | Ruta | Auth | Descripción |
|--------|------|------|-------------|
| POST | /api/payments/create-preference | JWT | Crea preapproval en MP; devuelve `preference_url` (init_point). Params: plan, backUrl. |
| POST | /api/payments/webhook | Ninguno | Recibe notificaciones de MP. Valida firma (x-signature, webhook-secret). Procesa subscription_preapproval y payment; llama a subscription on-payment-approved / on-payment-failed. |
| GET | /api/payments/callback | Ninguno | Callback tras checkout. Params: status, payment_id, preapproval_id. Reprocesa notificación. |
| GET | /api/payments/status/{paymentId} | JWT | Estado del pago (consulta a MP). |

### 1.3 Integraciones

- **Identity-service:** GET /api/auth/me con JWT para obtener email del usuario (crear preapproval con payer_email).
- **Subscription-service:** POST /api/internal/on-payment-approved, POST /api/internal/on-payment-failed con X-Internal-Key.
- **Mercado Pago:** API preapproval (crear, GET por id), API payments (GET por id). Webhook con validación HMAC.

### 1.4 Seguridad

- create-preference y status/** requieren JWT (JwtAuthenticationFilter, SecurityUtils.getCurrentUserId()).
- Webhook y callback en permitAll (necesario para MP).
- Webhook: validación de firma con mercadopago.webhook-secret (si no está configurado, acepta en dev).
- SubscriptionClient envía X-Internal-Key.

### 1.5 Configuración

- application.properties: server.port, app.identity.url, app.subscription.url, app.internal.key, app.frontend.base-url, jwt.secret, mercadopago.access-token, mercadopago.webhook-secret, CORS.
- Sin base de datos: servicio stateless; no persiste transacciones ni webhooks.

### 1.6 Manejo de errores

- GlobalExceptionHandler: IllegalArgumentException → 400, IllegalStateException → 409, Exception → 500.
- Controller create-preference: 401 si no hay usuario, 503 si MP no configurado, 400 si argumento inválido.

---

## 2. Gaps y riesgos para production-ready

### 2.1 Idempotencia del webhook

- **Problema:** Si MP reenvía el mismo webhook, subscription-service puede recibir dos veces on-payment-approved para el mismo externalPaymentId y aplicar dos veces el mismo pago (cambiar plan, crear registro, etc.).
- **Recomendación:** subscription-service debería considerar `externalPaymentId` (o preapproval_id / payment_id) como clave de idempotencia y no aplicar dos veces el mismo pago. Si ya se implementó en subscription-service, documentarlo. Si no, es responsabilidad de subscription; payment-service solo reenvía.

### 2.2 Retry al notificar a subscription

- **Problema:** Si subscription-service está caído o responde 5xx, SubscriptionClient solo hace log y devuelve false; no hay reintentos ni cola.
- **Recomendación:** Retry con backoff (2–3 intentos) dentro del mismo request, o al menos log claro y métrica. Opcional a futuro: publicar evento y que un consumer reintente.

### 2.3 MeResponseDTO vs identity /me

- **Problema:** Identity /api/auth/me devuelve `userId` (no `id`). MeResponseDTO tiene campo `id`; puede deserializar en null. En createPreference solo se usa getEmail(); el userId lo toma de SecurityUtils. Si en el futuro se usara me.getId() podría fallar.
- **Recomendación:** En MeResponseDTO usar campo `userId` (o `id` con @JsonProperty("userId")) para alinear con identity.

### 2.4 GET /status/{paymentId} y autorización

- **Problema:** Cualquier usuario autenticado puede consultar el estado de cualquier paymentId si lo conoce.
- **Recomendación:** Validar que el pago pertenezca al usuario (p. ej. metadata en MP con user_id, o persistir en payment-service una relación paymentId → userId y comprobar). Si no hay persistencia, al menos documentar el riesgo y acotar en un siguiente paso (ej. guardar en BD paymentId + userId al crear la preferencia).

### 2.5 Persistencia opcional (auditoría)

- **Hoy:** No hay BD; no queda registro de transacciones ni de webhooks procesados.
- **Recomendación:** Para producción seria, valorar una tabla mínima (ej. payment_events: id, external_id, type, user_id, plan, status, created_at) para auditoría e idempotencia. No obligatorio para “cerrar” el servicio; se puede dejar como evolución.

### 2.6 Logs y observabilidad

- **Hoy:** Logs en create preapproval, webhook (type, id), callback, notificación a subscription, errores.
- **Recomendación:** Mantener; opcional: log estructurado (JSON) y métricas (contador de webhooks procesados, errores de notificación).

### 2.7 Validación de webhook

- **Hoy:** Si webhook-secret no está configurado, se acepta (útil en dev).
- **Recomendación:** En producción exigir mercadopago.webhook-secret configurado y rechazar si falta x-signature o la firma no coincide.

---

## 3. Plan de acción (orden sugerido)

1. **Alineación con identity:** Ajustar MeResponseDTO (userId / @JsonProperty) para que coincida con /api/auth/me.
2. **Documentación:** Añadir variables de entorno en README y, cuando el servicio esté estable, generar **docs/payment-service.html** (un único HTML por microservicio: overview, arquitectura, endpoints, configuración, flujos, consideraciones, checklist).
3. **Retry en SubscriptionClient:** Reintentos (2–3) con delay corto al llamar on-payment-approved y on-payment-failed.
4. **Autorización en GET /status:** Si es posible sin persistencia (p. ej. MP devuelve metadata con user_id), validar que el payment pertenezca al usuario actual; si no, documentar limitación y dejar evolución con persistencia.
5. **Producción webhook:** En perfil prod (o cuando webhook-secret esté definido), no aceptar webhooks sin firma válida.
6. **Checklist y cierre:** Validaciones, seguridad, configuración, observabilidad; marcar production-ready y seguir con el siguiente microservicio.

---

## 4. Resumen

- **Tiene:** Flujo completo create-preference → MP → webhook/callback → notificación a subscription; validación de firma webhook; JWT en create-preference y status; GlobalExceptionHandler; integración con identity y subscription.
- **Falta / mejorar:** MeResponseDTO alineado con identity; retry al notificar a subscription; autorización en GET /status (o documentar); exigir webhook-secret en prod; documentación HTML única.
- **Opcional a futuro:** Persistencia mínima para auditoría e idempotencia; métricas.
