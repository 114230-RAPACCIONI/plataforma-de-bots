# Integraciones externas — Conectores y webhooks

Este documento describe los conectores e integraciones soportados (o previstos) para enviar eventos de la plataforma a sistemas externos (Zapier, CRMs, etc.).

---

## 1. Zapier (vía webhooks genéricos)

**Estado:** Implementado. La plataforma no requiere un “conector Zapier” específico: los **webhooks** del dashboard permiten enviar eventos a cualquier URL, incluida la URL de un Zap (Webhooks by Zapier).

### Cómo conectar

1. En Zapier, crear un Zap que comience con **Webhooks by Zapier** → **Catch Hook**. Zapier muestra una URL (ej. `https://hooks.zapier.com/hooks/catch/12345/abcdef/`).
2. En el **dashboard** de la plataforma puede:
   - **Webhooks:** crear un endpoint con esa URL y los eventos deseados; o
   - **Integraciones:** POST a `/api/webhooks/integrations` con `type: "ZAPIER"` y `config` JSON: `{"url": "https://hooks.zapier.com/...", "events": ["message_processed", ...], "secret": null}`.
3. En ambos casos, crear el destino así:
   - **URL:** pegar la URL de Zapier.
   - **Eventos:** marcar los que interesen (ej. `message_processed`, `conversation_closed`, `limit_reached`, `plan_upgraded`).
   - **Secret:** opcional; si se configura, Zapier puede verificar la firma en `X-Webhook-Signature` (HMAC-SHA256 del cuerpo con el secret).
3. Cada vez que ocurra un evento seleccionado, la plataforma envía un **POST** a esa URL con el payload documentado en [WEBHOOK_PAYLOAD_SPEC.md](WEBHOOK_PAYLOAD_SPEC.md).

### Eventos que envía

| Evento (event)        | Cuándo se dispara |
|----------------------|-------------------|
| `message_processed`  | El bot respondió a un mensaje. Incluye `botId`, `userId`, `conversation_id`, `contact_id` (si CRM está configurado), etc. |
| `conversation_closed`| Conversación cerrada. |
| `limit_reached`      | El usuario alcanzó el límite de mensajes del plan. |
| `plan_upgraded`      | Cambio de plan de suscripción. |
| `payment_failed`     | Fallo de pago. |
| `bot_published`      | Bot publicado. |
| `bot_version_rollback` | Rollback de versión del bot. |

### Formato del payload

Ver [WEBHOOK_PAYLOAD_SPEC.md](WEBHOOK_PAYLOAD_SPEC.md). Estructura común:

- **event:** tipo de evento.
- **payload:** objeto con datos (botId, userId, conversationId, contact_id, etc. según evento).
- **timestamp:** ISO-8601.

### Autenticación

- **API:** no se envía API key en el webhook; la URL es secreta (solo la conoce el usuario y Zapier).
- **Verificación:** opcionalmente configurar un **Secret** en el endpoint; el servidor envía el header `X-Webhook-Signature` (HMAC-SHA256 del cuerpo con ese secret). En Zapier se puede añadir un paso de verificación si se desea.

---

## 2. Conectores previstos (futuro)

| Conector     | Descripción | Autenticación | Estado |
|-------------|-------------|---------------|--------|
| **Salesforce** | Enviar eventos (mensajes, conversaciones, contactos) a objetos/registros de Salesforce. | API key / OAuth (org por usuario). | Previsto; no implementado. |
| **HubSpot**  | Sincronizar contactos y actividades (eventos de conversación) con HubSpot CRM. | API key / OAuth por org. | Previsto; no implementado. |

Para estos conectores se prevé:

- Configuración por organización/usuario (credenciales en vault o variables de entorno; no hardcodear).
- Cliente HTTP que transforme el payload de la plataforma al formato esperado por la API externa.
- Pantalla “Integraciones” en el dashboard para conectar cuenta y elegir qué eventos enviar (persistir en `integration_config` o equivalente).

---

## 3. Motor de automatización (automation-service)

Además de webhooks “a una URL”, la plataforma incluye un **motor de reglas** (automation-service) que puede ejecutar acciones ante eventos (ej. `message.responded`, `conversation.created`). Una de las acciones es **send_webhook**: POST a una URL con el payload del evento. Esto permite encadenar lógica (filtros por bot/canal) antes de enviar a Zapier u otro sistema. Ver [automation-service/README.md](../../automation-service/README.md).
