# 1. Arquitectura general del sistema

## Concepto

La **arquitectura** de un sistema software es la estructura de alto nivel: qué componentes existen, cómo se comunican y qué responsabilidades tiene cada uno. En este proyecto, la arquitectura es **distribuida** y **orientada a microservicios**.

---

## Qué es

- **SaaS multi-tenant:** Un solo producto sirve a muchos clientes (tenants); cada usuario/organización tiene sus datos aislados (bots, suscripciones, API keys).
- **Punto de entrada único:** Todo el tráfico (dashboard web e integraciones por API) pasa por el **API Gateway** (puerto 8080).
- **Microservicios:** En lugar de una sola aplicación monolítica, hay más de 14 servicios independientes (identity, subscription, bot-runtime, payment, webhook, crm, automation, etc.), cada uno con su propia base de datos lógica y su puerto.
- **Comunicación:** Entre servicios se usa **HTTP/REST** (llamadas síncronas) y, cuando está habilitado, **RabbitMQ** como bus de eventos (comunicación asíncrona).

---

## Cómo funciona en teoría

1. **Cliente (frontend o integración)** → envía petición a `http://gateway:8080`.
2. **API Gateway** → aplica rate limiting, resuelve autenticación (JWT o API Key), añade headers internos (`X-Internal-Key`, `X-User-Id`, `X-Bot-Id`) y reenvía la petición al microservicio que corresponde según la ruta.
3. **Microservicio** → valida JWT o headers, ejecuta la lógica de negocio, persiste en su BD si aplica, y opcionalmente publica eventos en RabbitMQ o llama por HTTP a otros servicios.
4. **Otros servicios** → pueden reaccionar a eventos (consumidores RabbitMQ) o ser invocados por HTTP para completar el flujo.

Los datos están **repartidos**: cada servicio es dueño de sus entidades (identity tiene Users, subscription tiene Subscriptions, bot-runtime tiene ConversationContext, etc.). No hay una base de datos central compartida por todos; en Docker se puede usar una misma instancia Postgres con schemas separados por servicio.

---

## Por qué se usa en arquitectura moderna

- **Escalabilidad:** Se puede escalar solo el servicio que recibe más carga (por ejemplo bot-runtime o subscription).
- **Despliegue independiente:** Se puede desplegar un cambio en payment-service sin tocar identity o bot-runtime.
- **Responsabilidad clara:** Cada equipo o módulo puede enfocarse en un dominio (identidad, pagos, bots, notificaciones).
- **Resiliencia:** Si un servicio cae, los demás pueden seguir funcionando (con degradación); con eventos, los consumidores pueden procesar más tarde.

---

## Cómo lo implementa este proyecto

| Capa | Componente | Función |
|------|------------|---------|
| **Entrada** | API Gateway (8080) | CORS, rate limiting, resolución JWT/API Key, enrutamiento por path. |
| **Identidad** | identity-service (8081) | Registro, login, JWT, verificación email, organizaciones. |
| **Notificaciones** | notification-service (8082) | Envío de emails (verificación, reset password, límites). Solo llamadas internas. |
| **Pagos** | payment-service (8083) | Mercado Pago: preferencias, webhook de pago, callback. |
| **Suscripciones** | subscription-service (8084) | Planes, suscripción por usuario, uso (mensajes/mes), límites. |
| **API Keys** | api-key-service (8085) | CRUD de API Keys; validación para el gateway. |
| **Catálogo de bots** | bot-catalog-service (8086) | Definición de bots, versiones, configuración. |
| **Motor del bot** | bot-runtime-service (8087) | Procesamiento de mensajes con IA, contexto, RAG, uso, webhooks. |
| **Analytics** | analytics-service (8088) | Métricas de uso, consultas agregadas. |
| **Webhooks** | webhook-service (8089) | Endpoints y entregas; consumidor de eventos y POST /dispatch. |
| **CRM** | crm-service | Contactos, identificadores por canal, conversaciones enlazadas. |
| **Automatización** | automation-service | Reglas trigger + acciones (send_email, send_webhook). |
| **Auditoría** | audit-service | Registro de eventos de auditoría. |
| **Conocimiento** | knowledge-service | RAG: chunks, embeddings, búsqueda por bot. |
| **Canales** | channel-service | Webhooks de WhatsApp, Telegram, etc.; reenvío a bot-runtime. |

El frontend (Angular) habla solo con el gateway. Los servicios se llaman entre sí por HTTP con `X-Internal-Key` y, cuando RabbitMQ está activado, publican/consumen eventos en los exchanges `platform.messages`, `platform.subscriptions`, `platform.payments`.

---

## Ejemplo simple

**Flujo “usuario envía un mensaje al bot”:**

1. Cliente hace `POST /api/bot/message` con `X-API-Key` y body `{ botId, message, sessionId }`.
2. Gateway valida la API Key con api-key-service, obtiene `userId` y `botId`, añade `X-User-Id`, `X-Bot-Id` y reenvía a bot-runtime.
3. Bot-runtime: valida que el bot esté activo (bot-catalog), que el usuario tenga suscripción activa y límite de mensajes (subscription), obtiene/crea contexto de conversación, llama a OpenAI, guarda la respuesta, registra uso en subscription (`recordMessage`), notifica a webhook-service (por evento o HTTP).
4. La respuesta vuelve al cliente; en paralelo, webhook-service puede enviar POST a URLs configuradas por el usuario (entregas webhook).

---

## Problemas que resuelve

- **Un solo punto de entrada:** El cliente no necesita conocer la URL de cada microservicio.
- **Seguridad:** Los puertos de los microservicios no se exponen al público; solo el gateway.
- **Autenticación centralizada en el borde:** El gateway resuelve JWT/API Key y propaga identidad con headers.
- **Límites de abuso:** Rate limiting en login/register y en mensajes del bot.

---

## Alternativas posibles

- **Monolito:** Una sola aplicación y una sola BD; más simple de desplegar pero menos escalable y más acoplado.
- **Servicio por equipo:** Menos servicios, agrupando por dominio (ej. “user-service” que incluya identity + subscription).
- **API Gateway gestionado:** Usar AWS API Gateway, Kong o similar en lugar de un gateway propio.
- **Service mesh (Istio, Linkerd):** Para observabilidad, retries y seguridad entre servicios sin tocar código.

---

## Resumen para entrevista técnica

- La plataforma es un **SaaS multi-tenant** de bots conversacionales con IA.
- **API Gateway** en 8080 como único punto de entrada; enruta por path y resuelve JWT/API Key.
- **Microservicios** para identidad, suscripciones, pagos, catálogo de bots, runtime del bot, analytics, webhooks, CRM, automatización, etc.
- Comunicación **HTTP** entre servicios con `X-Internal-Key`; **RabbitMQ** opcional para eventos (payment.approved, message.responded, conversation.created, etc.).
- Cada servicio es dueño de sus datos; no hay BD única compartida (en producción se recomienda schema o BD por servicio).
