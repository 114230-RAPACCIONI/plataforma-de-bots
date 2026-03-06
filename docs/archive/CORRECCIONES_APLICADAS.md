# Correcciones aplicadas – Auditoría SaaS

**Fecha:** Marzo 2026  
**Basado en:** AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md

---

## 1. identity-service: ddl-auto

**Problema:** `create-drop` borraba las tablas al reiniciar el servicio.

**Solución:** Default cambiado a `update`. En producción usar `JPA_DDL_AUTO=validate` vía variable de entorno.

**Archivo:** `identity-service/src/main/resources/application.properties`

---

## 2. Facturas: constraint UNIQUE

**Problema:** Condición de carrera podía crear facturas duplicadas para el mismo usuario y periodo.

**Solución:**
- Constraint `uk_invoice_user_period` en (user_id, period_start)
- `ensureInvoiceForPayment` captura `DataIntegrityViolationException` y devuelve la factura existente

**Archivos:** `Invoice.java`, `InvoiceService.java`

---

## 3. recordMessage: idempotencia

**Problema:** Reintentos del cliente contaban el mismo mensaje varias veces.

**Solución:**
- Nueva entidad `UsageIdempotencyRecord` y tabla `usage_idempotency`
- `recordMessage(userId, idempotencyKey)` opcional
- Si `idempotencyKey` ya existe → no incrementar
- BotRequestDTO: campo opcional `requestId`
- Fallback: `sessionId + hash(message)` cuando el cliente no envía requestId

**Archivos:**
- `subscription-service`: UsageIdempotencyRecord, UsageIdempotencyRepository, SubscriptionApplicationService, SubscriptionController
- `bot-runtime-service`: BotRequestDTO, BotOrchestrator, SubscriptionClient

---

## 4. Payment: webhook secret en producción

**Problema:** Webhooks de Mercado Pago se aceptaban sin firma si el secret no estaba configurado.

**Solución:**
- Propiedad `app.production.require-webhook-secret`
- Perfil `application-production.properties`: `require-webhook-secret=true`
- Con perfil `production` activo, si `MERCADOPAGO_WEBHOOK_SECRET` no está configurado → rechazar webhook

**Archivos:** `MercadoPagoWebhookValidator.java`, `application-production.properties`

---

## 5. Tests

**Añadido:** `SubscriptionApplicationServiceRecordMessageTest` – verifica idempotencia de recordMessage.

**Archivo:** `subscription-service/src/test/.../SubscriptionApplicationServiceRecordMessageTest.java`

---

## Checklist para producción

- [ ] `JPA_DDL_AUTO=validate` en todos los servicios
- [ ] `JWT_SECRET`, `INTERNAL_KEY` solo por variables de entorno
- [ ] `MERCADOPAGO_WEBHOOK_SECRET` configurado
- [ ] `spring.profiles.active=production` en payment-service
- [ ] `RATE_LIMIT_USE_REDIS=true` en gateway
- [ ] PostgreSQL configurado (no H2)
