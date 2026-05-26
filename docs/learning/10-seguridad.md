# 10. Seguridad del sistema

## Concepto

La **seguridad** en esta plataforma cubre: **autenticación** (quién eres: JWT o API Key), **autorización** (qué puedes hacer: filtrado por userId/organizationId), **protección de rutas internas** (X-Internal-Key), **validación de webhooks** (firmas), **rate limiting** (mitigar abuso), **aislamiento multi-tenant** (que un usuario no vea datos de otro) y **gestión de secretos** (JWT_SECRET, INTERNAL_KEY, claves de APIs externas). No se asume que el lector conozca todos estos conceptos; se explican en el documento.

---

## Qué es (conceptos básicos)

- **Autenticación:** Verificar la identidad del cliente. Aquí: (1) **JWT** — el usuario hace login y recibe un token; en cada petición envía `Authorization: Bearer <token>`; el servidor valida la firma y extrae userId. (2) **API Key** — para integraciones (bots, scripts); el cliente envía `X-API-Key: <key>`; el gateway valida la key con api-key-service y obtiene userId y botId; no se reenvía la key al backend, sino headers `X-User-Id` y `X-Bot-Id`.
- **Autorización:** Decidir si ese usuario puede hacer esa acción. En esta plataforma es sobre todo **por recurso**: todas las consultas filtran por `userId` (o organizationId) que viene del token o de los headers inyectados. No hay roles granulares (admin vs user) más allá de lo que cada servicio implemente (p. ej. admin-service para super-admin).
- **Rutas internas:** Endpoints que solo deben ser llamados por otros servicios (ej. subscription onPaymentApproved, webhook dispatch). Se protegen con un header **X-Internal-Key** compartido entre gateway y microservicios; si el valor no coincide con el configurado, se responde 401.
- **Rate limiting:** Límite de peticiones por tiempo (ej. 10/min para login, 120/min para mensajes del bot) por IP o por API Key. Si se supera, se responde **429 Too Many Requests**. Reduce fuerza bruta en login y abuso en la API del bot.
- **Multi-tenant:** Varios “inquilinos” (usuarios/organizaciones) en la misma aplicación. El aislamiento se hace **por filas**: cada tabla tiene userId (o organizationId); todas las queries incluyen ese filtro. Así un usuario nunca ve datos de otro.
- **Secretos:** Contraseñas hasheadas (no en claro), JWT_SECRET para firmar tokens, INTERNAL_KEY para llamadas entre servicios, MERCADOPAGO_WEBHOOK_SECRET para validar webhooks, OPENAI_API_KEY. No se guardan en código ni en el repo; se inyectan por variables de entorno (o en producción con un gestor de secretos tipo Vault).

---

## Cómo funciona en teoría

1. **Cliente → Gateway:** El cliente envía JWT (dashboard) o X-API-Key (integración). El gateway no valida el JWT; lo reenvía. Si hay X-API-Key, el gateway llama a api-key-service para validar y obtiene userId y botId; añade X-User-Id, X-Bot-Id y X-Internal-Key a la petición hacia el backend.
2. **Gateway → Microservicio:** Cada microservicio que recibe la petición valida JWT (donde aplica) con JWT_SECRET y obtiene userId, o acepta X-Internal-Key + X-User-Id en rutas internas. Nunca debe confiar en userId que venga solo en el body en operaciones sensibles; debe usar el del SecurityContext o del header inyectado por el gateway.
3. **Consultas:** Cualquier listado o recurso por “usuario actual” usa el userId del token/contexto para filtrar (WHERE user_id = ?). Así se evita que un usuario pida “dame los bots del usuario 999” si no es él.
4. **Webhooks entrantes:** Se valida la firma del proveedor (Mercado Pago) con el secret compartido antes de procesar. Si el secret está vacío en producción, la validación es débil.
5. **Rate limiting:** En el gateway, antes de reenviar, se comprueba si la clave (IP o API Key) ha superado el límite en la ventana (ej. 60 s). Si sí, 429 sin llamar al backend.

---

## Por qué se usa en arquitectura moderna

- **Un solo punto de entrada:** Solo el gateway está expuesto; los microservicios pueden estar en red interna. La autenticación (API Key) se resuelve en el borde.
- **Secretos fuera del código:** Variables de entorno o vault; no se suben a Git. Rotación sin redesplegar código (solo config).
- **Rate limiting:** Protección básica contra abuso y ataques de fuerza bruta sin depender solo del firewall.
- **Multi-tenant por diseño:** Evita fugas de datos entre clientes en un SaaS.

---

## Cómo lo implementa este proyecto

- **JWT:** Emitido por identity-service (login/register). Contiene userId, email, roles (si aplica), expiración. Mismo **JWT_SECRET** en identity-service y en todos los servicios que validan el token (api-key, subscription, payment, bot-catalog, bot-runtime, analytics). En perfil prod, si JWT_SECRET falta o es el valor por defecto, el arranque puede fallar (logging-config).
- **API Key:** Almacenadas en api-key-service como **hash** (no en claro). El gateway llama a POST /api/internal/validate con X-Internal-Key y body { apiKey }; la ruta validate no está expuesta en el gateway. Si la key es válida, el gateway añade X-User-Id y X-Bot-Id y reenvía; si no, 401.
- **X-Internal-Key:** Obligatoria en endpoints bajo `/api/internal/*` cuando está configurada (INTERNAL_KEY). Usada por payment → subscription, identity → subscription/notification, bot-runtime → webhook dispatch, etc. webhook-service y otros tienen filtro o validador que comprueba este header en rutas internas.
- **Rate limiting (Gateway):** RateLimitingGlobalFilter. Por ruta: login/register 10 req/min por IP (configurable); POST /api/bot/message 120 req/min por IP o por X-API-Key. Ventana 60 s. Puede usar Redis (app.rate-limit.use-redis=true) para límite distribuido entre réplicas del gateway, o in-memory por instancia.
- **Multi-tenant:** Todas las entidades (bots, api-keys, subscriptions, contactos, reglas de automation, endpoints webhook) tienen userId (u organizationId). Los controllers obtienen userId del SecurityContext (JWT o X-User-Id) y lo usan en las queries. Riesgo: si algún endpoint aceptara userId del body para operaciones sensibles sin validar contra el token, podría haber elevación de privilegios; por eso se insiste en que el userId venga del contexto.
- **Webhooks Mercado Pago:** payment-service usa MercadoPagoWebhookValidator con MERCADOPAGO_WEBHOOK_SECRET. En producción este secret no debe estar vacío.
- **Webhooks salientes:** SignatureService firma el body con el secret del endpoint; el receptor puede verificar X-Webhook-Signature.
- **Datos sensibles:** Contraseñas solo hasheadas; tokens de verificación y reset en identity. OPENAI_API_KEY, MERCADOPAGO_*, JWT_SECRET por variable de entorno.

---

## Ejemplo simple

- **Dashboard:** Usuario hace login → identity devuelve JWT. Frontend guarda el token y en cada petición envía Authorization: Bearer <token>. El gateway reenvía el token. Bot-catalog recibe GET /api/user/bots; valida JWT, extrae userId=1, devuelve solo bots donde user_id=1.
- **Integración:** Cliente envía POST /api/bot/message con X-API-Key: abc123. Gateway llama a api-key-service validate → userId=1, botId=bot-1. Gateway reenvía con X-Internal-Key, X-User-Id: 1, X-Bot-Id: bot-1. Bot-runtime no ve la API Key; usa userId del header para recordMessage y comprobaciones.
- **Interno:** payment-service recibe webhook de Mercado Pago; valida firma; llama a subscription POST /api/internal/on-payment-approved con header X-Internal-Key y body { userId, plan, externalPaymentId }. subscription-service comprueba X-Internal-Key; si no coincide, 401.

---

## Problemas que resuelve

- **Suplantación:** JWT firmado y API Key validada impiden que un cliente se haga pasar por otro usuario.
- **Acceso cruzado:** Filtrado por userId evita que un usuario vea o modifique recursos de otro.
- **Abuso:** Rate limiting limita intentos de login y uso masivo del bot sin plan.
- **Llamadas internas falsas:** X-Internal-Key evita que un atacante llame directamente a on-payment-approved o dispatch desde fuera (si el gateway no expone esas rutas y el atacante no conoce la key).

---

## Alternativas posibles

- **OAuth2 / OpenID Connect:** En lugar de JWT propio, delegar en un IdP (Auth0, Keycloak). Más estándar para SSO y terceros.
- **API Key por servicio:** Claves distintas por microservicio para llamadas internas en lugar de una sola INTERNAL_KEY.
- **Rate limit por plan:** Límites rpm/rpd según suscripción (consultando subscription-service desde el gateway); en el diseño actual el rate limit es por ruta fija (10, 120).
- **Gestor de secretos (Vault):** En lugar de variables de entorno, leer secretos desde HashiCorp Vault o equivalente en arranque o en cada uso.

---

## Resumen para entrevista técnica

- **Autenticación:** JWT (identity, reenviado por gateway) para dashboard; API Key (validada en gateway con api-key-service) para integraciones; el backend recibe X-User-Id y X-Bot-Id, no la key.
- **Autorización:** Por recurso; userId (y organizationId) del SecurityContext; todas las queries filtran por ese usuario.
- **Rutas internas:** X-Internal-Key obligatoria en /api/internal/*; payment, identity, bot-runtime, etc. la envían; subscription, webhook, notification la validan.
- **Rate limiting:** Gateway; login/register y bot/message por IP o API Key; Redis opcional para límite distribuido.
- **Webhooks:** Mercado Pago con firma (MERCADOPAGO_WEBHOOK_SECRET); webhooks salientes firmados con secret del endpoint (X-Webhook-Signature).
- **Secretos:** JWT_SECRET, INTERNAL_KEY, MERCADOPAGO_*, OPENAI_API_KEY por variables de entorno; en prod no usar valores por defecto; contraseñas solo hasheadas.
- **Multi-tenant:** Aislamiento por userId/organizationId en todas las entidades; nunca confiar en userId del body en operaciones sensibles.
