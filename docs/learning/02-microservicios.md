# 2. Qué son los microservicios

## Concepto

**Microservicios** es un estilo de arquitectura en el que la aplicación se divide en varios **servicios pequeños e independientes**, cada uno desplegable por separado y con una responsabilidad de negocio acotada. Se comunican por red (HTTP, colas, eventos) en lugar de compartir memoria o una única base de datos.

---

## Qué es

- **Servicio:** Un proceso (o conjunto de procesos) que expone una API (REST, gRPC, etc.) y que puede tener su propia base de datos.
- **Micro:** Cada servicio se centra en un **dominio acotado** (ej. “gestión de usuarios”, “pagos”, “procesamiento de mensajes del bot”). No es que el código sea mínimo; es que el alcance funcional es limitado.
- **Independencia:** Idealmente, un equipo puede desarrollar, desplegar y escalar un microservicio sin desplegar el resto del sistema (respetando contratos de API y eventos).

En este proyecto, **identity-service** es un microservicio (solo identidad y auth), **subscription-service** otro (solo planes y uso), **bot-runtime-service** otro (solo orquestación y ejecución de mensajes del bot), etc.

---

## Cómo funciona en teoría

1. **Descomposición por dominio:** Se identifica un bounded context (identidad, pagos, catálogo de bots, runtime, etc.) y se asigna a un servicio.
2. **Cada servicio tiene su propia persistencia:** La base de datos (o el schema) es “propiedad” del servicio; otros servicios no acceden directamente a sus tablas, sino vía API o eventos.
3. **Comunicación por red:** Servicio A llama a Servicio B por HTTP (síncrono) o publica un evento que B consume (asíncrono). No se comparte estado en memoria.
4. **Despliegue:** Cada servicio se empaqueta (contenedor, binario) y se despliega de forma independiente; las versiones pueden ser distintas entre servicios.

---

## Por qué se usa en arquitectura moderna

- **Escalabilidad selectiva:** Subir réplicas solo del servicio que sufre carga (ej. bot-runtime).
- **Tecnología heterogénea:** En teoría, cada servicio podría usar otro lenguaje o framework (en este proyecto todo es Java/Spring).
- **Fallos acotados:** Si payment-service cae, el resto puede seguir; el pago se reintenta después.
- **Organización por equipos:** Equipos distintos pueden ser dueños de distintos servicios (Conway’s law).

---

## Cómo lo implementa este proyecto

Cada “carpeta” de servicio en el repo es un microservicio Spring Boot:

| Servicio | Responsabilidad única | No hace |
|----------|------------------------|---------|
| identity-service | Auth, usuarios, organizaciones, JWT | No gestiona suscripciones ni bots |
| subscription-service | Planes, suscripción, uso, límites | No procesa pagos ni mensajes |
| payment-service | Integración Mercado Pago, webhook | No persiste suscripciones |
| bot-catalog-service | CRUD de bots, versiones, config | No ejecuta mensajes ni valida suscripción |
| bot-runtime-service | Procesar mensajes, IA, contexto | No gestiona catálogo ni planes; los consulta |
| webhook-service | Endpoints y entregas webhook | No decide qué evento es; recibe evento o dispatch |
| crm-service | Contactos, identificadores, enlace con conversaciones | No procesa mensajes |
| automation-service | Reglas trigger → acciones | No es dueño de contactos ni de mensajes |

Cada uno expone endpoints REST; los que necesitan datos de otros los obtienen por **HTTP** (clientes RestTemplate/WebClient) o por **eventos** (consumidores RabbitMQ). Por ejemplo, bot-runtime **no** tiene tabla de suscripciones: llama a subscription-service para `getActiveSubscription`, `canProcessMessage`, `recordMessage`.

---

## Ejemplo simple

**Crear un bot:**

1. El usuario (frontend) envía `POST /api/user/bots` con JWT al gateway.
2. El gateway reenvía a **bot-catalog-service**.
3. Bot-catalog puede llamar a **subscription-service** (`canCreateBot(userId, currentCount)`) para comprobar el límite de bots del plan.
4. Bot-catalog persiste el bot en **su** base de datos y responde.
5. Ni identity ni subscription conocen la estructura interna de “Bot”; solo exponen sus APIs.

**Procesar un mensaje:**

1. La petición llega a **bot-runtime-service**.
2. Bot-runtime llama a **bot-catalog** (bot activo, config), **subscription** (activa, límite mensajes), **knowledge** (RAG si aplica).
3. Ejecuta la lógica del mensaje, luego llama a **subscription** (`recordMessage`) y notifica a **webhook-service** (evento o HTTP).
4. Cada servicio mantiene su propio estado; bot-runtime orquesta pero no es dueño de suscripciones ni del catálogo.

---

## Problemas que resuelve

- **Acoplamiento reducido:** Cambios en el modelo de suscripción no obligan a tocar bot-runtime; solo el contrato (API o evento).
- **Escalado:** Se pueden poner más instancias de bot-runtime sin duplicar identity o payment.
- **Claridad:** Un desarrollador nuevo entiende “subscription-service = planes y uso” sin navegar un monolito gigante.

---

## Alternativas posibles

- **Monolito modular:** Una sola aplicación con módulos bien separados y una sola BD; más simple de operar, menos independencia real de despliegue.
- **Servicios más grandes:** Agrupar identity + subscription en “user-service”; menos servicios, más acoplamiento.
- **Serverless (Lambda, Cloud Functions):** Cada “servicio” sería un conjunto de funciones; en este proyecto se eligió procesos largos (Spring Boot).

---

## Resumen para entrevista técnica

- **Microservicios** = aplicación dividida en servicios pequeños, con responsabilidad acotada y comunicación por red.
- En esta plataforma hay **14+ microservicios** (identity, subscription, payment, bot-catalog, bot-runtime, webhook, crm, automation, etc.).
- Cada servicio tiene **su propia persistencia** (o schema); no se accede a tablas ajenas.
- La **orquestación** (ej. flujo de un mensaje) se hace por **llamadas HTTP** entre servicios y, opcionalmente, **eventos** con RabbitMQ.
- El **API Gateway** es el único punto de entrada; los clientes no hablan directamente con los microservicios.
