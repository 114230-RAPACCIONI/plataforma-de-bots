# Análisis de inconsistencias y mejoras – Bot Platform

**Alcance:** `bot-platform-dashboard/` y `plataforma-de-bots/`  
**Fecha:** 19 de febrero de 2026

---

## 1. Resumen ejecutivo

Se analizaron la documentación (.md) y el código de ambos proyectos. La plataforma es un **SaaS de bots con IA**: frontend Angular (dashboard) y backend en **microservicios** (plataforma-de-bots) con API Gateway en 8080. Hay varias **inconsistencias entre documentación y realidad**, y oportunidades de mejora en back y front.

---

## 2. Inconsistencias encontradas

### 2.1 Documentación del dashboard

| Dónde | Qué dice | Realidad |
|-------|----------|----------|
| **ESTADO_PROYECTO.md** línea 51 | "Integración con Mercado Pago ... **COMPLETADO**" | ✅ Correcto: el front ya tiene create-preference, callback, retry y redirección a MP. |
| **ESTADO_PROYECTO.md** Fase 5 (líneas 86-91) | Pendiente: "Botón Pagar", "Llamada create-preference", "Redirección MP", "Callback", "Actualización UI" | ❌ Ya está hecho en `SubscriptionPageComponent` y `SubscriptionService`. |
| **ESTADO_PROYECTO.md** tabla (línea 108) | "API Keys y Suscripciones \| ✅ \| 90% (falta integración MP)" | Debería ser **100%**; la integración MP en front está hecha. |
| **README.md** (dashboard) | "⏳ Integración con Mercado Pago en frontend" | ❌ Incorrecto: ya está integrado. |
| **FRONTEND.md** (líneas 577, 1027-1029) | Pagos "PENDIENTE" y "pendiente integración en frontend" | ❌ Debe actualizarse a integrado. |

**Acción:** Actualizar ESTADO_PROYECTO, README y FRONTEND.md para marcar Mercado Pago como completado en el frontend y eliminar la Fase 5 duplicada de pagos.

### 2.2 URL de API: dashboard vs arquitectura

| Documentación (plataforma-de-bots) | Dashboard (código) |
|------------------------------------|--------------------|
| "El dashboard debe apuntar a **http://localhost:8080**". "El frontend usa **una sola** base URL: **8080**". Todas las rutas (`/api/auth/**`, etc.) pasan por el gateway. | `environment.ts`: **apiUrl: 8080**, **authApiUrl: 8081**. Auth (login, register, me, refresh) va **directo a identity-service (8081)** y el resto a 8080. |

**Problema:** Con gateway en 8080, la doc pide un único punto de entrada, pero el dashboard usa dos URLs. Así se salta el gateway para auth (CORS, trazabilidad, configuración en producción pueden ser distintos).

**Acción:** Usar una sola base URL cuando se use el gateway (por ejemplo `apiUrl` para todo, incluido auth), y opcionalmente documentar `authApiUrl` solo para desarrollo sin gateway.

### 2.3 Ruta `/api/internal/on-user-registered`

- **api-gateway/README.md:** `/api/analytics/**` y `/api/internal/**` → Monolito (8090).
- **plataforma-de-bots/README.md:** "`/api/internal/on-user-registered` → identity-service (8081); suscripción inicial + email verificación (sin monolito)".

Si el gateway manda todo `/api/internal/**` al monolito, entonces con arquitectura "sin monolito" la ruta `on-user-registered` no llegaría a identity a menos que el gateway tenga una excepción. Conviene aclarar en la doc o en la config del gateway que, en modo sin monolito, `on-user-registered` debe ir a identity (o al servicio que implemente suscripción inicial + email).

### 2.4 Analytics en el dashboard

- **ESTADO_PROYECTO / FRONTEND.md:** Página dedicada `/analytics` y gráficos pendientes.
- **app.routes.ts:** No existe ruta `/analytics`; solo hay métricas en el dashboard principal.

**Conclusión:** Consistente: analytics avanzado sigue pendiente. Solo corregir la documentación de Mercado Pago para no mezclar con “pendiente”.

---

## 3. Mejoras recomendadas

### 3.1 Frontend (bot-platform-dashboard)

1. **Una sola URL de API con gateway**  
   - Hacer que AuthService use `environment.apiUrl` (8080) para login, register, me, refresh cuando se use el gateway.  
   - Dejar `authApiUrl` opcional (por ejemplo para desarrollo contra identity directo) o eliminarlo y usar siempre `apiUrl`.

2. **Página de Analytics**  
   - Añadir ruta `/analytics` y un componente que consuma `GET /api/analytics/usage`, `GET /api/analytics/bot/:id`, etc. (el gateway ya enruta a analytics-service 8088).  
   - Incluir en el sidebar enlace a "Analytics" (como en FRONTEND.md).

3. **Manejo de errores y loading**  
   - Ya hay NotificationService, LoadingSpinner y getErrorMessage (error.utils). Revisar que todas las llamadas críticas muestren loading y toasts de error de forma uniforme.

4. **Lazy loading**  
   - FRONTEND.md recomienda lazy loading de módulos; valorar rutas lazy para `/bots`, `/api-keys`, `/subscription`, `/analytics` para mejorar tiempo de carga inicial.

### 3.2 Backend (plataforma-de-bots)

Las siguientes mejoras ya están descritas en **REPORTE_AUDITORIA_MICROSERVICIOS.md** y **docs/MEJORAS_CODIGO_EJEMPLOS.md**; se resumen aquí:

1. **Crítico**  
   - Externalizar secretos (JWT, INTERNAL_KEY, OpenAI, Mercado Pago, SMTP) vía variables de entorno.  
   - Proteger **notification-service** con Spring Security y validación de **X-Internal-Key**; que NotificationClient en subscription-service envíe ese header.  
   - RestTemplate con **timeouts** (connect/read) en todos los servicios.  
   - **@RestControllerAdvice** (GlobalExceptionHandler) en cada microservicio para respuestas de error unificadas.

2. **Corto plazo**  
   - Resilience4j (circuit breaker, retry) en clientes HTTP entre servicios.  
   - Maven Wrapper donde falte.  
   - Perfiles `dev` / `prod` y documentar variables en README o ANALISIS_Y_ARQUITECTURA_MICROSERVICIOS.md.

3. **Configuración del gateway**  
   - Dejar documentado (o configurado) que en modo sin monolito, `/api/internal/on-user-registered` va a identity-service (o al servicio que corresponda).

### 3.3 Documentación cruzada

1. **bot-platform-dashboard**  
   - En README o ESTADO_PROYECTO: aclarar que con **microservicios** el front debe apuntar solo a 8080 (gateway); con **monolito** solo, puede ser 8080 (monolito) y opcionalmente 8081 para auth si se usa identity por separado.  
   - Añadir una línea sobre "Arquitectura de backend": enlace a `plataforma-de-bots/README.md` cuando el backend sea la stack de microservicios.

2. **plataforma-de-bots**  
   - En README, sección "Frontend": indicar que el dashboard debe usar **una sola URL** (8080) y que no debe usarse `authApiUrl` distinta en producción cuando se use el gateway.

---

## 4. Checklist de lo que está hecho vs pendiente

### Dashboard (resumen)

| Área | Estado | Nota |
|-----|--------|------|
| Landing, registro, login, guards, JWT, refresh | ✅ | Hecho |
| Dashboard principal con métricas | ✅ | Hecho |
| CRUD bots, API Keys, suscripción (plan, upgrade, cancel) | ✅ | Hecho |
| Integración Mercado Pago (create-preference, callback, retry) | ✅ | Hecho (doc no actualizada) |
| NotificationService, LoadingSpinner, getErrorMessage | ✅ | Hecho |
| Página dedicada /analytics con gráficos | ⏳ | Pendiente |
| Lazy loading de rutas | ⏳ | Pendiente |
| Responsive y pulido UX | ⏳ | Parcial |

### Backend microservicios

| Área | Estado | Nota |
|-----|--------|------|
| Gateway 8080, identity, subscription, payment, api-key, bot-catalog, bot-runtime, analytics | ✅ | Hecho |
| Docker Compose, healthchecks | ✅ | Hecho |
| Secretos por variables de entorno | ⏳ | Recomendado (auditoría) |
| notification-service con X-Internal-Key | ⏳ | Recomendado (auditoría) |
| RestTemplate con timeouts + GlobalExceptionHandler | ⏳ | Ejemplos en MEJORAS_CODIGO_EJEMPLOS.md |
| Circuit breaker / retry entre servicios | ⏳ | Recomendado |

---

## 5. Archivos modificados en esta pasada

- **bot-platform-dashboard/ESTADO_PROYECTO.md** – Mercado Pago marcado completado; Fase 5 de pagos eliminada; tabla y próximos pasos actualizados.
- **bot-platform-dashboard/README.md** – Mercado Pago quitado de pendiente.
- **bot-platform-dashboard/FRONTEND.md** – Pagos marcados integrados; checklist y endpoints actualizados.
- **bot-platform-dashboard/bot-platform-dashboard/src/app/constants/environment.ts** – Uso de una sola URL (apiUrl) para todo cuando se usa gateway; authApiUrl solo como respaldo.
- **plataforma-de-bots/README.md** – Aclaración de que el dashboard debe usar una sola URL (8080) en producción.

Este documento sirve como informe único de inconsistencias y mejoras; puede moverse a `bot-platform-dashboard/` o `plataforma-de-bots/docs/` si se prefiere.
