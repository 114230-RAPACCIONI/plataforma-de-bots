# Auditoría completa Bot Platform API – Técnica, arquitectónica y estratégica

**Fecha:** Febrero 2026  
**Alcance:** Frontend (Angular), API Gateway, microservicios Java (identity, subscription, payment, api-key, bot-catalog, bot-runtime, analytics, notification)

---

## 1. Estado actual

### 1.1 Integración frontend–gateway

| Aspecto | Estado | Detalle |
|--------|--------|---------|
| Base URL única | ✅ | Frontend usa solo `environment.apiUrl` (8080) y `authApiUrl` (8080). No hay URLs hardcodeadas a otros puertos. |
| Rutas usadas | ✅ | Todas las rutas del dashboard pasan por el gateway; paths coinciden con el routing del gateway (`/api/auth/**`, `/api/user/bots/**`, `/api/subscriptions/**`, `/api/payments/**`, `/api/user/api-keys/**`, `/api/analytics/**`, `/api/internal/on-user-registered`). |
| Headers | ✅ | `ApiService` y `AuthService` envían `Authorization: Bearer <token>` cuando hay sesión; el gateway reenvía el JWT y añade `X-Internal-Key` en todas las peticiones. |
| Post-registro | ✅ | Tras `register`, el front llama `POST /api/internal/on-user-registered` con JWT; identity-service exige JWT y valida que `body.userId` coincida con el usuario del token. |

**Conclusión Fase 1 (integración):** El frontend está correctamente acoplado al gateway como único punto de entrada. No hay llamadas directas a puertos 8081–8088 desde el dashboard.

### 1.2 Arquitectura de servicios

- **Gateway (8080):** Spring Cloud Gateway; 11 rutas por path; filtro global que inyecta `X-Internal-Key` y, si existe `X-API-Key`, valida contra api-key-service e inyecta `X-User-Id` y `X-Bot-Id`.
- **Comunicación servicio a servicio:** Directa por URL (ej. bot-runtime → `BOT_CATALOG_SERVICE_URL`, payment → `SUBSCRIPTION_SERVICE_URL`), no vía gateway. Cada servicio usa `X-Internal-Key` en llamadas internas.
- **Bases de datos:** Una BD por servicio (H2 por defecto; PostgreSQL vía env en prod). No hay schema por tenant; el aislamiento es por **userId** (row-level).
- **Idempotencia en pagos:** subscription-service implementa idempotencia en `on-payment-approved` por `externalPaymentId` + `userId` + plan ACTIVE; evita aplicar dos veces el mismo pago.
- **Webhook Mercado Pago:** payment-service valida firma (`x-signature` / `x-request-id`) cuando `MERCADOPAGO_WEBHOOK_SECRET` está definido; luego llama a subscription-service con `X-Internal-Key`.

### 1.3 Multi-tenancy y modelo de negocio

- No existe el concepto explícito de **tenant** (empresa/organización). Cada **usuario** es una unidad de aislamiento: sus bots, suscripción, API keys y uso están acotados por `userId`.
- Modelo actual: **B2C o B2B con un usuario por cuenta**. Para un verdadero multi-tenant B2B (varias personas por organización, roles, facturación por organización) haría falta introducir `tenantId` y capa de autorización por organización.
- Aislamiento de datos: en bot-catalog, api-key y subscription los accesos están filtrados por `userId` (repositorios `findByUserId`, `findByIdAndUserId`). Las rutas de usuario exigen JWT y usan `SecurityUtils.getCurrentUserId()`.

---

## 2. Problemas detectados

### 2.1 Crítico: endpoints internos expuestos en el gateway

El gateway define rutas que reenvían **tráfico de clientes** a endpoints que deberían ser solo **servicio a servicio**:

| Ruta en gateway | Destino | Riesgo |
|-----------------|---------|--------|
| `POST /api/internal/validate` | api-key-service | Un atacante podría probar API keys enviando `POST /api/internal/validate` con `{"apiKey":"..."}`. El gateway inyecta `X-Internal-Key`; si el backend solo valida esa key, devuelve `userId`/`botId`. Aunque el gateway usa esta URL solo en el filtro (WebClient hacia api-key-service), la ruta está **expuesta** a clientes. |
| `GET/POST /api/internal/bots/**` | bot-catalog-service | **Fuga de datos.** Cualquier cliente que llame al gateway, por ejemplo `GET /api/internal/bots/by-user/123`, recibe la petición en bot-catalog **con** `X-Internal-Key` inyectada por el gateway. El servicio acepta la petición y devuelve la lista de bots del usuario 123. Permite enumerar bots de cualquier usuario sin autenticación de ese usuario. |

**Causa:** Las rutas `/api/internal/validate` y `/api/internal/bots/**` están pensadas para que **solo** otros microservicios las usen (bot-runtime usa `BOT_CATALOG_SERVICE_URL` directo, no el gateway). El gateway no debería exponer estas rutas al exterior.

**Recomendación:**  
- Eliminar del gateway las rutas hacia `/api/internal/validate` y `/api/internal/bots/**`.  
- Mantener en el gateway solo lo que el cliente debe poder invocar: `/api/internal/on-user-registered` (con JWT).  
- El gateway ya llama a api-key-service por WebClient a la URL configurada (`app.api-key-service-url`); no necesita una ruta pública para `/api/internal/validate`.

### 2.2 Internal key en desarrollo

En varios servicios (p. ej. bot-catalog `InternalController`, identity `isValidInternalKey`) cuando `app.internal.key` está vacío se considera válida **cualquier** petición a `/api/internal/*`:

```java
private boolean isInternalRequest(String key) {
    return key != null && (internalKey == null || internalKey.isBlank() || key.equals(internalKey));
}
```

En desarrollo, si no se define `INTERNAL_KEY`, un atacante que llegue al gateway (o directamente al servicio si está expuesto) podría llamar a endpoints internos. En producción, con `INTERNAL_KEY` definida, el problema se reduce a la exposición de rutas del punto anterior.

### 2.3 JWT_SECRET compartido y default inseguro

- Todos los servicios que validan JWT usan la misma variable `JWT_SECRET`. Es correcto para firma única, pero un fallo en un servicio expone la validación en todos.
- El valor por defecto en propiedades (`mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong`) está en el repo. En producción debe inyectarse solo por variable de entorno y no dejarse el default.

### 2.4 Sin rate limiting ni protección DDoS en gateway

El gateway no aplica rate limiting ni límites por IP/usuario. Con 10.000 clientes, un atacante o un cliente mal configurado podría saturar el gateway o los servicios de backend.

### 2.5 Inconsistencia CORS

CORS se configura en cada microservicio y en el gateway. Si en producción el front se sirve desde un dominio distinto, hay que asegurar que `CORS_ALLOWED_ORIGINS` y la config del gateway estén alineados; un error puede provocar fallos en el navegador que son difíciles de rastrear.

### 2.6 Documentación vs realidad en identity

En `identity-service/docs/identity-service.html` se indica que `/api/internal/on-user-registered` requiere "X-Internal-Key". En realidad ese endpoint exige **JWT** y que el `userId` del body coincida con el del token. Conviene actualizar la documentación para evitar confusiones.

---

## 3. Riesgos reales

### 3.1 Seguridad

| Riesgo | Probabilidad | Impacto | Mitigación |
|--------|--------------|---------|------------|
| Exposición de datos de bots por `/api/internal/bots/**` en el gateway | Alta si la URL es descubierta | Alto (listado de bots por usuario) | Quitar rutas internas del gateway (ver 2.1). |
| Uso de JWT_SECRET o INTERNAL_KEY por defecto en producción | Media | Crítico | Checklist pre-prod: obligar env; no desplegar con defaults. |
| Ataques de fuerza bruta en login/registro | Media | Medio | Rate limiting y/o captcha en identity y en gateway. |

### 3.2 Arquitectura y escalabilidad

| Riesgo | Descripción |
|--------|-------------|
| **Un solo JWT secret** | Rotación de secret implica coordinar todos los servicios; no hay distinción por entorno (ej. distintos secrets por canal). |
| **Sin circuit breaker** | RestTemplate/WebClient sin circuit breaker: si subscription o bot-catalog caen, bot-runtime puede acumular timeouts y no degradar de forma controlada. |
| **Escalado horizontal** | Stateless con H2 en memoria no escala; con PostgreSQL y sin sticky session el diseño es escalable, pero no hay evidencia de pruebas de múltiples instancias (p. ej. conversaciones, uso). |
| **Cola de eventos** | Notificaciones y flujos post-pago son síncronos. Con mucho tráfico, picos en payment/subscription pueden retrasar respuestas y no hay cola para desacoplar. |

### 3.3 Producto y negocio

- **Sin tenant/organización:** No se puede vender “una cuenta para mi empresa” con varios usuarios y una sola factura. Limita el posicionamiento B2B.
- **Facturación:** Planes por usuario y límites por mensaje están; no hay usage-based billing fino (por token, por canal, etc.) ni add-ons claros para IA.

---

## 4. Oportunidades (benchmark vs mercado 2026)

Comparación con tendencias típicas en plataformas de bots con IA (2025–2026):

| Tema | En la plataforma actual | En el mercado | Oportunidad |
|------|-------------------------|---------------|-------------|
| **RAG / conocimiento propio** | No | Base vectorial, documentos, FAQs | Alto: diferenciador para soporte/ventas. |
| **Workflow / builder visual** | No; bots por tipo y config estática | No-code/low-code, flujos condicionales | Alto: reduce fricción y soporte. |
| **Multicanal** | Solo API (integración vía API Key) | WhatsApp, Instagram, Webchat, Telegram | Alto: requisito frecuente en ventas. |
| **Human handoff** | No | Escalar a agente humano | Medio: importante en soporte. |
| **Memoria contextual por usuario** | Contexto de conversación en runtime | Memoria de largo plazo, preferencias | Medio: mejora experiencia. |
| **Analytics e insights con IA** | Métricas y uso básicos | Insights, resúmenes, sugerencias | Medio. |
| **A/B testing de prompts** | No | Variantes y métricas por variante | Bajo a medio. |
| **Versionado de bots** | No | Historial, rollback, entornos | Medio para equipos. |
| **Usage-based billing** | Límites por plan (mensajes) | Por token, por canal, add-ons IA | Medio: alinea coste con valor. |
| **Marketplace / templates** | No | Plantillas, bots preconfigurados | Bajo a medio. |
| **Observabilidad** | Actuator, logs | Trazas, métricas por tenant, SLO | Importante para escalar. |

**Qué falta de forma crítica para competir:**  
RAG o conocimiento propio, canal conversacional (al menos uno: WhatsApp o webchat), y un builder visual o al menos flujos configurables sin código. Sin eso, la plataforma queda como “API de bot con IA” más que como producto no-code orientado a negocio.

**Qué es innecesario en esta etapa:**  
Marketplace, A/B de prompts y human handoff pueden esperar hasta tener base de usuarios y un canal principal definido.

---

## 5. Roadmap estratégico

### 5.1 Mejoras urgentes (0–2 meses)

1. **Quitar del gateway las rutas públicas** hacia `/api/internal/validate` y `/api/internal/bots/**`. Dejar solo `/api/internal/on-user-registered` para clientes (con JWT). Comunicación entre servicios solo por URLs directas con `X-Internal-Key`.
2. **Checklist de producción:** No desplegar con `JWT_SECRET` ni `INTERNAL_KEY` por defecto; usar solo variables de entorno y, si hace falta, secretos de plataforma (Vault, etc.).
3. **Rate limiting en gateway:** Por IP y/o por usuario (por JWT) en login, registro y/o en rutas costosas (p. ej. `/api/bot/message`).
4. **Documentación:** Actualizar identity (y resto de docs) para reflejar que `on-user-registered` exige JWT y coincidencia de `userId`.

### 5.2 Mejoras importantes (2–6 meses)

5. **Resiliencia:** Circuit breaker (Resilience4j o similar) en llamadas entre servicios (bot-runtime → bot-catalog, subscription; payment → subscription). Timeouts explícitos y respuestas de fallback donde aplique.
6. **Observabilidad:** Trazas distribuidas (trace-id desde gateway), métricas por servicio y por usuario/tenant; dashboards básicos y alertas.
7. **Tests:** Tests de integración que validen flujo completo (registro → login → crear bot → mensaje → uso) y que los endpoints internos no sean accesibles vía gateway sin la clave interna (o que no existan en el gateway).
8. **CORS y seguridad:** Política clara de CORS por entorno; revisión de headers expuestos y de cabeceras sensibles.

### 5.3 Innovaciones estratégicas (6–12 meses)

9. **RAG / conocimiento propio:** Al menos un modo “documentos/FAQs” por bot (embedding + búsqueda) para soporte y ventas.
10. **Un canal conversacional:** WhatsApp (API oficial o proveedor) o webchat embebido como primer canal además de la API.
11. **Builder visual o flujos:** Definición de flujos (respuestas, condiciones, handoff) sin código para reducir dependencia de desarrolladores.
12. **Modelo multi-tenant B2B (opcional):** Si el objetivo es empresas, introducir `tenantId`, organizaciones, roles y facturación por organización; mantener compatibilidad con usuarios actuales (tenant = usuario).

### 5.4 Nuevas funcionalidades clave (impacto)

| Funcionalidad | Impacto técnico | Impacto producto | Impacto monetización |
|---------------|------------------|-------------------|------------------------|
| RAG / documentos | Nuevo servicio o módulo, vector DB o embedding API | Diferenciación, menos “chat genérico” | Planes por volumen de documentos o por consultas RAG |
| Canal WhatsApp | Integración con API/proveedor, cola de mensajes | Alcance masivo en LATAM/España | Posible recargo por canal o por mensaje |
| Builder visual | Modelo de flujos, versionado, UI compleja | No-code, más adopción | Planes por número de flujos o por uso |
| Usage-based billing | Métricas por token/canal, facturación flexible | Precios alineados con uso | Add-ons IA, por canal, por mensaje |

### 5.5 Evolución del modelo de negocio

- **Mantener:** Suscripción mensual/anual por planes (FREE, BASIC, PRO, etc.) con límites de bots y mensajes.
- **Introducir:**  
  - **Usage-based opcional:** Add-on de mensajes o de tokens IA por encima del plan.  
  - **Add-ons por canal:** Ej. “WhatsApp” como add-on con precio por mensaje o fijo.  
  - **Bots premium:** Plantillas o tipos de bot con mayor capacidad (RAG, flujos) en planes superiores.  
- **Marketplace:** Solo si hay demanda y capacidad de soporte; no prioritario al inicio.

---

## 6. Conclusión ejecutiva

- **Integración:** El frontend usa solo el gateway (8080); los paths y la propagación de JWT e internal key están bien alineados. La integración técnica actual es correcta.
- **Problema crítico:** El gateway expone rutas internas (`/api/internal/validate`, `/api/internal/bots/**`) a clientes externos. Cualquier persona puede obtener listados de bots por usuario llamando al gateway. Es un fallo de diseño que debe corregirse quitando esas rutas del gateway.
- **Arquitectura:** Separación por servicios, idempotencia en pagos y uso de `X-Internal-Key` están bien. El modelo es “un usuario = una cuenta”; no hay multi-tenant por organización. Para escalar en clientes y en confiabilidad faltan rate limiting, circuit breakers y observabilidad.
- **Competitividad:** La base (API, IA con OpenAI, planes, API keys, analytics básicos) es sólida para un MVP. Para competir con plataformas de bots con IA en 2026 hacen falta al menos: conocimiento propio (RAG), un canal conversacional (p. ej. WhatsApp o webchat) y un builder o flujos configurables. RAG y un canal son los diferenciadores más claros.
- **Recomendación:** Priorizar en el corto plazo la eliminación de la exposición de endpoints internos en el gateway y el endurecimiento de configuración y secretos en producción. En el medio plazo, añadir resiliencia y observabilidad, y en producto, RAG y un primer canal conversacional para convertir la plataforma en un producto competitivo y escalable.

---

*Documento generado en el marco de la auditoría técnica, arquitectónica y estratégica de la Bot Platform API.*
