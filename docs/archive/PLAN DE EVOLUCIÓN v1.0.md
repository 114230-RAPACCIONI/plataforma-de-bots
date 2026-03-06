# BOT PLATFORM — PLAN DE EVOLUCIÓN v1.0

## Objetivo del sistema

Construir una **plataforma SaaS multi-tenant de bots de IA** que permita:

* crear bots
* conectarlos a APIs o canales
* procesar conversaciones con IA
* controlar uso y facturación
* integrar conocimiento (RAG)
* escalar a múltiples organizaciones

Con foco en:

* estabilidad
* facturación correcta
* seguridad
* escalabilidad
* experiencia de usuario

---

# Estado actual (resumen)

El sistema ya tiene:

✔ arquitectura de microservicios
✔ gateway
✔ autenticación JWT
✔ API Keys
✔ bots con OpenAI
✔ RAG / knowledge service
✔ suscripciones
✔ facturación
✔ MercadoPago
✔ analytics
✔ auditoría
✔ webhooks

Nivel actual aproximado:

| Área           | Nivel |
| -------------- | ----- |
| Arquitectura   | 8/10  |
| Backend        | 7/10  |
| Frontend       | 7/10  |
| Testing        | 2/10  |
| Observabilidad | 4/10  |
| Producto       | 5/10  |

---

# Objetivo de madurez


| Área           | Target          |
| -------------- | --------------- |
| Arquitectura   | 9/10            |
| Testing        | 85–90% coverage |
| Observabilidad | 8/10            |
| Escalabilidad  | 8/10            |
| Producto       | 8/10            |

---

# FASE 1 — Production Ready

Duración estimada: **2–3 semanas**

Objetivo:

> Que el sistema pueda operar en producción **sin romper datos ni facturación**.

---

# 1️⃣ Idempotencia en operaciones críticas

Agregar protección contra duplicados.

### recordMessage

Agregar:

```
idempotency_key
```

Tabla:

```
processed_messages
message_id UNIQUE
```

Evita doble conteo de uso.

---

### pagos

En `payment-service`

Tabla:

```
processed_payments
external_payment_id UNIQUE
```

Si MercadoPago reintenta webhook:

→ no duplicar suscripción.

---

# 2️⃣ Integridad de facturación

Agregar constraint:

```
UNIQUE(user_id, period_start)
```

para evitar doble factura.

---

# 3️⃣ Rate limiting real

Actualmente parece en memoria.

Mover a:

```
Redis
```

Beneficios:

* distribuido
* consistente
* escalable

---

# 4️⃣ Manejo de errores estándar

Definir formato común:

```
{
  code,
  message,
  traceId,
  details
}
```

en todos los microservicios.

---

# 5️⃣ Seguridad mínima obligatoria

Eliminar secretos default:

```
JWT_SECRET
INTERNAL_API_KEY
OPENAI_API_KEY
MP_WEBHOOK_SECRET
```

Todos deben venir de:

```
environment variables
```

---

# 6️⃣ Tests de integración obligatorios

Implementar al menos:

1️⃣ register user
2️⃣ login
3️⃣ create bot
4️⃣ process message
5️⃣ payment webhook
6️⃣ activate subscription

Esto detecta el 80% de errores.

---

# FASE 2 — Testing profesional

Duración: **3–4 semanas**

Objetivo:

> **80–90% de coverage en backend crítico**

---

# Estrategia de testing

Tipos de test:

### Unit tests

Framework:

```
JUnit 5
Mockito
```

Cobertura esperada:

```
90%+
```

para:

* services
* validators
* business logic

---

### Integration tests

Framework:

```
SpringBootTest
Testcontainers
MockMvc
```

Para:

* controllers
* DB
* comunicación entre capas

---

### Contract tests

Para microservicios.

Verificar:

* endpoints
* DTOs
* responses

---

# Coverage target

Backend global:

```
≥ 80%
```

Servicios críticos:

| Servicio             | Coverage |
| -------------------- | -------- |
| identity-service     | 90%      |
| subscription-service | 90%      |
| payment-service      | 90%      |
| bot-runtime          | 85%      |
| bot-catalog          | 80%      |

---

# CI pipeline

Agregar en CI:

```
coverage check
```

Si coverage < 80%:

```
build fail
```

---

# FASE 3 — Observabilidad

Duración: **1–2 semanas**

Objetivo:

> Poder operar el sistema sin volverse loco.

---

# Métricas

Agregar **Prometheus metrics**.

Ejemplos:

```
messages_processed_total
messages_failed_total
payments_total
payments_failed_total
active_subscriptions
```

---

# Logging estructurado

Logs JSON:

```
timestamp
service
traceId
userId
message
level
```

---

# Correlation ID

Gateway genera:

```
X-Trace-ID
```

Se propaga a todos los servicios.

---

# Dashboard

Usar:

```
Grafana
```

Mostrar:

* mensajes por minuto
* errores
* latencia
* pagos

---

# Alertas

Ejemplo:

alerta si:

```
error_rate > 5%
```

---

# FASE 4 — Experiencia de producto

Duración: **1–2 meses**

Aquí empieza la diferencia con la competencia.

---

# 1️⃣ Bot Builder Visual

Crear builder visual tipo:

```
Trigger
   ↓
Condition
   ↓
Action
   ↓
Response
```

Tecnologías posibles:

Frontend:

```
Rete.js
```

o

```
Drawflow
```

---

# 2️⃣ Templates de bots

Ejemplos:

* soporte al cliente
* generación de leads
* FAQ
* ecommerce

Esto mejora onboarding.

---

# 3️⃣ Integraciones

Primero:

1️⃣ WhatsApp
2️⃣ Telegram
3️⃣ Discord
4️⃣ Slack

---

# 4️⃣ Webchat embebible

Script:

```
<script src="bot.js"></script>
```

para integrar bots en sitios.

---

# FASE 5 — Escalabilidad

Duración: **1–2 meses**

---

# Cache inteligente

Para:

* knowledge chunks
* prompts
* embeddings

Usar:

```
Redis
```

---

# Event driven parcial

Para eventos no críticos:

* analytics
* auditoría
* notificaciones

Tecnología posible:

```
Kafka
```

o

```
RabbitMQ
```

---

# Colas para procesamiento IA

Para evitar saturación:

```
bot-runtime
   ↓
queue
   ↓
worker
```

---

# FASE 6 — Monetización avanzada

---

# Planes

Ejemplo:

| Plan       | Mensajes  |
| ---------- | --------- |
| Free       | 1000      |
| Starter    | 10k       |
| Pro        | 100k      |
| Enterprise | ilimitado |

---

# Facturación automática

Mensual.

---

# Add-ons

Ejemplo:

* extra messages
* extra bots
* extra storage

---

# Roadmap resumido

### Mes 1

Production ready
Testing 80%

---

### Mes 2

Observabilidad
Stabilidad

---

### Mes 3–4

Bot builder
Templates
Integraciones

---

### Mes 5–6

Escalabilidad
Eventos
Optimización

---

# Arquitectura objetivo

Arquitectura SaaS estable:

```
Gateway
   ↓
Auth / Identity
   ↓
API Key Service
   ↓
Bot Runtime
   ↓
Subscription
   ↓
Payment
   ↓
Analytics
   ↓
Audit
   ↓
Knowledge
```

con:

* Redis
* Prometheus
* Grafana
* CI con coverage

---

# Resultado final esperado

Después de este plan tendrás:

✔ SaaS estable
✔ facturación segura
✔ 80–90% testing coverage
✔ monitoreo real
✔ producto competitivo
✔ base para escalar

---

💡 Si querés, en el próximo paso puedo hacer algo **mucho más potente todavía**:

Te puedo diseñar:

**La arquitectura SaaS v2 (nivel empresa tipo Botpress)**

incluyendo:

* event driven completo
* workers de IA
* streaming de respuestas
* multi-modelo (OpenAI, Anthropic, etc.)
* memory avanzada

que es **la evolución natural de tu plataforma**.
