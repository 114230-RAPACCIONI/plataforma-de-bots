# Documentación pedagógica — Aprender la plataforma de bots

Esta carpeta contiene documentación **educativa** para entender el sistema a nivel conceptual y técnico: arquitectura, microservicios, eventos, RabbitMQ, CRM, bot-runtime, automation, suscripciones, webhooks y seguridad. Está pensada para quien debe **mantener el proyecto, explicarlo o responder preguntas en una entrevista técnica**.

## Estructura de cada documento

Cada tema sigue esta estructura:

- **Concepto** — De qué se trata.
- **Qué es** — Definición y alcance.
- **Cómo funciona en teoría** — Explicación general (sin asumir que conoces todos los conceptos).
- **Por qué se usa en arquitectura moderna** — Beneficios y contexto.
- **Cómo lo implementa este proyecto** — Detalle concreto (servicios, eventos, config).
- **Ejemplo simple** — Flujo paso a paso o casos de uso.
- **Problemas que resuelve** — Resumen de valor.
- **Alternativas posibles** — Otras opciones de diseño.
- **Resumen para entrevista técnica** — Puntos clave para explicar en poco tiempo.

## Índice de documentos

| # | Documento | Contenido |
|---|-----------|-----------|
| 1 | [01-arquitectura-general.md](./01-arquitectura-general.md) | Visión general: SaaS multi-tenant, API Gateway, microservicios, comunicación HTTP y eventos. |
| 2 | [02-microservicios.md](./02-microservicios.md) | Qué son los microservicios, por qué se usan y cómo están repartidos en este proyecto. |
| 3 | [03-event-driven-architecture.md](./03-event-driven-architecture.md) | Event Driven Architecture: eventos, publicadores, consumidores, bus (RabbitMQ). |
| 4 | [04-rabbitmq.md](./04-rabbitmq.md) | RabbitMQ: broker, exchanges, colas, routing keys y cómo se usa como bus de eventos. |
| 5 | [05-crm.md](./05-crm.md) | Qué es un CRM en este contexto y cómo funciona el crm-service (contactos, canales, conversaciones). |
| 6 | [06-bot-runtime.md](./06-bot-runtime.md) | Cómo funciona el bot-runtime: orquestación, contexto, intención, acciones, uso y eventos. |
| 7 | [07-automation-service.md](./07-automation-service.md) | Motor de reglas: triggers, filtros, acciones (send_webhook, send_email) y consumo de eventos. |
| 8 | [08-suscripciones-y-billing.md](./08-suscripciones-y-billing.md) | Planes, suscripción, uso (mensajes/bots), Mercado Pago, límites e idempotencia. |
| 9 | [09-webhooks.md](./09-webhooks.md) | Webhooks entrantes (Mercado Pago, canales) y salientes (entregas a URLs del usuario). |
| 10 | [10-seguridad.md](./10-seguridad.md) | JWT, API Key, X-Internal-Key, rate limiting, multi-tenant, firmas y secretos. |

## Orden recomendado de lectura

- Para **visión global:** 01 → 02 → 03 → 04.
- Para **flujo de un mensaje:** 01, 06, 08 (y 09 si te interesan las notificaciones).
- Para **integraciones y automatización:** 03, 04, 07, 09.
- Para **pagos y límites:** 08, 09 (webhook entrante de Mercado Pago).
- Para **identidad y permisos:** 05 (CRM/contactos), 10 (seguridad).

## Convenciones

- **Gateway** = API Gateway (puerto 8080), único punto de entrada.
- **Eventos** = Tipos como `payment.approved`, `message.responded`, `conversation.created`; se publican en RabbitMQ (o se simulan por HTTP cuando RabbitMQ está desactivado).
- **X-Internal-Key** = Header usado entre servicios para llamadas internas; no expuesto al cliente final.
- **userId** = Identificador del usuario de la plataforma (identity); en contexto multi-tenant todas las consultas filtran por este valor.

## Referencias en el repositorio

- Auditoría y flujos: [../AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md](../AUDITORIA_ARQUITECTURA_Y_NEGOCIO.md)
- Plan de mejoras: [../PLAN_MEJORA_ARQUITECTURA_10_10.md](../PLAN_MEJORA_ARQUITECTURA_10_10.md)
- Eventos y RabbitMQ: [../EVENT_BUS_RABBITMQ.md](../EVENT_BUS_RABBITMQ.md)
- Documentación maestra: [../../README.md](../../README.md)
