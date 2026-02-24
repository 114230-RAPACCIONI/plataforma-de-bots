# payment-service

Microservicio de **pagos con Mercado Pago** para Bot Platform. Crea suscripciones recurrentes (preapproval), recibe webhooks y notifica al monolito (o subscription-service) cuando un pago es aprobado o falla.

**Documentación técnica oficial:** [docs/payment-service.html](docs/payment-service.html) (overview, arquitectura, endpoints, configuración, flujos, checklist production-ready).

## Comportamiento

- **Crear preferencia:** `POST /api/payments/create-preference?plan=STARTER|PROFESSIONAL|ENTERPRISE&backUrl=...` con JWT. Obtiene el email del usuario vía identity-service (`GET /api/auth/me`) y crea la preapproval en Mercado Pago. Devuelve `preference_url` (init_point) para redirigir al usuario.
- **Webhook:** `POST /api/payments/webhook` (Mercado Pago envía aquí). Valida firma con `mercadopago.webhook-secret`, procesa `subscription_preapproval` y `payment`, y llama al monolito `POST /api/internal/on-payment-approved` o `on-payment-failed` con `X-Internal-Key`.
- **Callback:** `GET /api/payments/callback?preapproval_id=...&payment_id=...` para procesar retorno del usuario.
- **Estado:** `GET /api/payments/status/{paymentId}` con JWT. Solo devuelve el pago si pertenece al usuario (metadata user_id en MP). Notificación a subscription con reintentos configurables.

## Cómo correr

```bash
cd payment-service
mvn spring-boot:run
```

- API: http://localhost:8083  
- Swagger: http://localhost:8083/swagger-ui.html  

## Configuración

| Propiedad | Descripción |
|-----------|-------------|
| `app.identity.url` | URL de identity-service (para GET /api/auth/me y obtener email). |
| `app.subscription.url` | URL del monolito o subscription-service (para on-payment-approved / on-payment-failed). |
| `app.internal.key` | Clave enviada en header `X-Internal-Key` al llamar al monolito. Debe coincidir con `app.internal.key` del monolito. |
| `mercadopago.access-token` | Access Token de Mercado Pago. |
| `mercadopago.webhook-secret` | Secret para validar webhooks (obligatorio en producción). |
| `app.frontend.base-url` | URL del frontend para `back_url` por defecto. |
| `jwt.secret` | Mismo valor que identity-service y monolito para validar JWT. |
| `PAYMENT_SUBSCRIPTION_RETRY_MAX` | Reintentos al notificar a subscription (default 3). |
| `PAYMENT_SUBSCRIPTION_RETRY_DELAY_MS` | Delay entre reintentos en ms (default 1000). |

## Integración

1. **Monolito:** Configurar `app.payment.url=http://localhost:8083`. El dashboard sigue llamando al monolito; el monolito delega create-preference y status a payment-service. Configurar `app.internal.key` en ambos para proteger los endpoints internos.
2. **Mercado Pago:** En el panel de webhooks, apuntar la URL a `https://tu-dominio/payment-service/api/payments/webhook` (o en local con ngrok/tunnel a http://localhost:8083/api/payments/webhook).
3. **Flujo:** Usuario paga → MP envía webhook a payment-service → payment-service notifica al monolito → monolito actualiza suscripción y puede enviar emails vía notification-service.

Cuando exista **subscription-service**, cambiar `app.subscription.url` para que payment-service notifique allí en lugar del monolito.
