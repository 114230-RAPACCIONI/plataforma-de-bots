# Plan de alineación Frontend — Bot Platform

**Objetivo:** Alinear el dashboard Angular con el backend unificado y, sobre todo, convertirlo en un **producto SaaS fácil de usar**: claro, guiado y sin fricción para usuarios no técnicos.

El frontend no debe ser solo una capa que consume APIs; debe estar pensado desde la **experiencia de usuario (UX)** y la **usabilidad**: flujos intuitivos, reducción de complejidad, onboarding claro e interfaz limpia. La plataforma debe sentirse como un producto profesional, no como una interfaz técnica.

**Frontend analizado:** `bot-platform-dashboard` (Angular 19).  
**Backend de referencia:** `plataforma-de-bots` (API Gateway en 8080, rutas `/api/v1/`).

---

## 1. Resumen del estado actual del frontend

### Estructura

- **Framework:** Angular 19 (standalone components).
- **Ubicación:** Proyecto separado (`bot-platform-dashboard/`), fuera del repo del backend.
- **Rutas:** Landing, login, register, forgot/reset password; área autenticada con MainLayout (dashboard, bots, api-keys, subscription, analytics, inbox, organizations, billing, usage, webhooks, integrations, audit, crm, automation, settings, admin).
- **Servicios de API:** `ApiService` (base con JWT en headers), `AuthService`, `BotService`, `SubscriptionService`, `ApiKeyService`, `WebhookService`, `IntegrationService`, `AnalyticsService`, `AuditService`, `KnowledgeService`, `CrmService`, `AutomationService`, `AdminService`, `OrganizationService`.
- **Guards:** `authGuard` (token en localStorage), `guestGuard`, `superAdminGuard` (localStorage `superAdmin`).
- **Interceptor:** `AuthInterceptor` inyecta Bearer token, maneja 401 con refresh token y redirección a login, y muestra notificaciones para 403/429/5xx.

### Puntos fuertes

- Cobertura amplia de flujos: auth, bots, suscripciones, pagos, API Keys, webhooks, integraciones, analytics, inbox, CRM, automation, auditoría, organizaciones, admin.
- Loading states en la mayoría de las páginas.
- Uso de `getErrorMessage()` y `NotificationService` para errores.
- Post-registro: llamada a `POST /api/internal/on-user-registered` tras register.
- Refresh token implementado en el interceptor ante 401.

### Debilidades detectadas

- **Prefijo de API:** Todas las llamadas usan `/api/...`; el gateway solo enruta **`/api/v1/...`**. Las peticiones actuales no coinciden con el gateway y devolverían 404.
- **Almacenamiento de tokens:** JWT y refresh en `localStorage` (riesgo XSS).
- **Contrato de errores:** El backend usa RFC 7807 (`code`, `message`, `timestamp`, `path`); el frontend no usa `code` para lógica (p. ej. TOO_MANY_REQUESTS, UNAUTHORIZED).
- **CRM:** Falta `updateContact` (PATCH) y todo el módulo de **campos personalizados** (custom-fields).
- **Integraciones:** No hay consumo de **plantillas** (templates) ni flujo "activar desde plantilla".
- **Canales:** No hay UI para configurar Telegram/WhatsApp/Instagram (channel-service).
- **Documentación para desarrolladores:** No existe sección en el dashboard (uso de API, webhooks, API Keys).

---

## 2. Análisis UX del frontend actual

### Navegación y estructura del dashboard

- **Sidebar:** Lista plana de 14+ ítems (Dashboard, Mis Bots, API Keys, Suscripción, Analytics, Inbox, Organizaciones, Facturación, Uso, Webhooks, Integraciones, Registro de actividad, CRM, Automatización, Configuración, Super Admin). No hay agrupación ni jerarquía visual; un usuario nuevo no sabe por dónde empezar.
- **Falta de agrupación:** Conceptos como “Monetización” (Suscripción, Facturación, Uso), “Integraciones” (Webhooks + Integraciones) o “Datos” (CRM, Inbox, Analytics) podrían agruparse o mostrarse de forma progresiva (ej. “Empezar” vs “Avanzado”).
- **Plan visible:** El footer del sidebar muestra el plan actual (Plan: Free/Starter…), lo cual está bien; no hay CTA claro para mejorar plan desde ahí.

### Jerarquía visual y organización

- **Dashboard:** Métricas claras (bots activos, mensajes, suscripción, uso API) y sección “Mis Bots” con empty state y CTA “Crear mi primer bot”. Acciones rápidas (Crear bot, Generar API Key, Actualizar plan) ayudan. Falta un camino guiado para “primer uso”.
- **Páginas de listado:** Bots, API Keys, Webhooks, Integraciones tienen título + subtítulo + botón principal; filtros en bots (tipo, estado). Algunas pantallas (CRM, Audit) son más densas o técnicas (“Registro de actividad” en vez de un nombre más amigable).

### Flujos de usuario y fricción

| Flujo | Estado actual | Fricción UX |
|-------|----------------|-------------|
| **Registro** | Formulario largo (email, contraseña, nombre, empresa, teléfono, términos). Mensaje sobre organización “después”. | No hay onboarding post-registro (qué hacer primero). Usuario llega al dashboard sin guía. |
| **Crear primer bot** | Formulario en una sola página con secciones numeradas (1. Básico, 2. Comportamiento…). Campos técnicos: “ID del Bot”, “Tipo”, “Prompt”, “Temperatura”. | ID y tipo pueden intimidar. No hay wizard paso a paso con lenguaje simple (“¿Qué hace tu bot?”). |
| **Obtener API Key** | Modal: nombre + bot asociado. Tras crear, modal “Guardá esta key; no se vuelve a mostrar” + copiar. | Bien resuelto. Falta en la misma pantalla un bloque “Cómo usar esta key” (ej. header, ejemplo) para no desarrolladores. |
| **Configurar webhook** | Modal: URL, secret opcional, checkboxes de eventos (labels técnicos). | Términos como “Secret (opcional)”, “eventos” y nombres de eventos pueden confundir. No hay flujo “Conectar en 3 pasos” ni plantillas. |
| **Conectar integración (Zapier)** | Modal: nombre, URL, secret, eventos. Texto “Webhooks by Zapier → Catch Hook”. | Bien orientado a Zapier. No se ofrecen plantillas (“Activar desde plantilla”) ni pasos guiados; usuario debe saber ya qué URL pegar. |
| **CRM** | Dos pestañas: Contactos y Leads. Lista de tarjetas; en contactos solo se ve nombre/email/bot/fecha. | No se puede editar un contacto desde la lista (falta “Editar” / detalle). No hay campos personalizados ni explicación clara de “qué es un lead” vs “contacto”. |
| **Suscripción / pago** | Página de suscripción con planes; upgrade redirige a Mercado Pago. | Flujo funcional; podría reforzarse feedback post-pago (éxito, qué hacer ahora) y mensaje si falla el pago. |

### Funcionalidades del backend que el usuario no descubre fácilmente

- **Campos personalizados en CRM:** El backend los soporta; en el frontend no hay forma de definirlos ni de editarlos en contacto/lead. El usuario no descubre que puede adaptar el CRM.
- **Plantillas de integraciones:** Backend ofrece “activar desde plantilla” (Zapier, Slack, etc.); el frontend solo tiene “Conectar integración” manual. No hay descubribilidad de plantillas.
- **Canales (Telegram, WhatsApp, Instagram):** Backend tiene channel-service; el dashboard no ofrece ninguna pantalla para conectar un bot a un canal. Usuario no sabe que puede hacerlo.
- **Documentación para desarrolladores:** No hay sección “API” o “Para desarrolladores” dentro del producto; quien integra debe ir a docs externas o adivinar.

### Resumen de problemas de UX actuales

- Demasiados ítems en el menú sin agrupación ni “primeros pasos”.
- No hay onboarding post-registro (tour, checklist “Crear bot → Obtener API Key → Enviar primer mensaje”).
- Formulario de bot muy técnico (ID, tipo, temperatura); falta wizard con lenguaje simple.
- CRM de solo lectura en la práctica (no se puede editar contacto); sin campos personalizados ni flujo “agregar lead desde contacto”.
- Webhooks e integraciones sin flujo guiado ni plantillas visibles.
- Errores y límites (429, 409) sin mensajes claros para el usuario.
- Sin sección in-app de documentación para quien integra (API Keys, webhooks, eventos).

---

## 3. Problemas detectados

### Técnicos

| # | Problema | Severidad |
|---|----------|-----------|
| 1 | Rutas sin versión: frontend usa `/api/*`, gateway exige `/api/v1/*` | **Crítica** |
| 2 | Tokens en localStorage (XSS); no uso de httpOnly cookies para refresh | Alta |
| 3 | Auth guard solo comprueba existencia de token, no expiración ni validez | Media |
| 4 | Interceptor: varias peticiones 401 simultáneas pueden disparar varios refresh; no hay cola de peticiones en espera | Media |
| 5 | No se excluye `/api/auth/verify-email`, `/forgot-password`, `/reset-password` del interceptor (riesgo menor si no envían token) | Baja |
| 6 | Super admin: rol basado en localStorage sin revalidar con backend | Media |
| 7 | CRM: falta PATCH contacto y CRUD de custom fields en servicio y UI | Alta |
| 8 | Integraciones: falta listado de plantillas y "activar desde plantilla" | Media |
| 9 | No hay UI de canales (Telegram, WhatsApp, etc.) | Media |
| 10 | Errores: no se usa `error.error?.code` para mensajes o lógica (rate limit, conflict) | Baja |
| 11 | Audit export usa `fetch` manual en lugar de `ApiService`/HttpClient (no pasa por interceptor, pero lleva token) | Baja |
| 12 | Documentación para integradores inexistente en el producto | Media |

### UX y usabilidad

| # | Problema | Impacto |
|---|----------|--------|
| U1 | Menú plano con 14+ ítems; sin agrupación ni “empezar aquí” | Usuario nuevo no sabe por dónde empezar |
| U2 | No hay onboarding post-registro (checklist, tour o primeros pasos) | Abandono o uso superficial |
| U3 | Formulario de bot muy técnico (ID, tipo, temperatura); sin wizard guiado | Fricción al crear el primer bot |
| U4 | CRM sin edición de contacto ni campos personalizados visibles | CRM poco útil para el día a día |
| U5 | Webhooks e integraciones sin flujo “en 3 pasos” ni plantillas destacadas | Configuración percibida como difícil |
| U6 | Mensajes de error genéricos; 429/409 sin explicación clara | Usuario no sabe qué hacer |
| U7 | Sin documentación in-app para desarrolladores (API Keys, webhooks) | Integradores dependen de docs externas |

---

## 4. Mejoras necesarias (enfoque UX)

- **Onboarding:** Tras el primer login, mostrar un bloque o checklist: “Creá tu primer bot” → “Obtené una API Key” → “Revisá el uso”. Opcional: tour guiado o tooltips en la primera visita.
- **Navegación:** Agrupar el menú (ej. “Empezar” / “Bots y API” / “Datos y analíticas” / “Facturación” / “Configuración”) o mostrar solo ítems esenciales al inicio y “Más” para el resto.
- **Crear bot:** Ofrecer un wizard paso a paso con lenguaje simple (nombre, qué hace el bot, tono) y dejar opciones avanzadas (ID, temperatura) en un acordeón o paso final.
- **API Keys:** En la misma pantalla, después de crear una key, mostrar un bloque “Cómo usarla” (ej. header `X-API-Key`, ejemplo de request) y enlace a “Para desarrolladores”.
- **Webhooks:** Flujo guiado en 3 pasos: 1) Pegá la URL, 2) Elegí qué eventos te interesan (con descripción breve), 3) Opcional: secret para firma. Mensajes de error entendibles (ej. “Tu servidor no respondió a tiempo”).
- **Integraciones:** Sección “Plantillas” (Zapier, Slack…) con botón “Activar en 3 pasos”: elegir plantilla → pegar URL → listo. Reducir jerga técnica.
- **CRM:** Poder editar contacto desde la interfaz (formulario claro: nombre, email, teléfono, campos personalizados si existen). Definir campos personalizados en una subsección “Campos del CRM” con formulario simple. Flujo “Convertir contacto en lead” visible.
- **Errores:** Mensajes según código (ej. “Demasiadas peticiones; esperá un minuto”, “Este recurso ya fue modificado”). Estados de carga y vacío coherentes en todas las listas.
- **Documentación en el producto:** Sección “Para desarrolladores” (o “API”) con: autenticación, uso de API Keys, webhooks (eventos y firma), enlace a referencia completa.

---

## 5. Funcionalidades del backend no integradas en el frontend

| Backend (API / doc) | Estado en frontend |
|--------------------|--------------------|
| **Prefijo /api/v1/** | No usado; todas las llamadas son /api/... |
| **GET/POST/PATCH/DELETE /api/v1/crm/custom-fields** | No hay servicio ni UI |
| **PATCH /api/v1/crm/contacts/{id}** (metadata, displayName, email, phone) | No hay updateContact en CrmService ni formulario |
| **GET /api/v1/webhooks/integrations/templates** | No integrado |
| **GET /api/v1/webhooks/integrations/templates/{id}** | No integrado |
| **POST /api/v1/webhooks/integrations/from-template/{templateId}** | No integrado |
| **Rutas /api/v1/channels/** (conexiones Telegram, WhatsApp, etc.) | No hay ninguna pantalla ni servicio |
| **Códigos de error estándar (code: UNAUTHORIZED, FORBIDDEN, TOO_MANY_REQUESTS, etc.)** | No se usan para mensajes ni lógica |
| **Documentación pública para desarrolladores** (cómo usar API, webhooks, API Keys) | No existe en el dashboard |

---

## 6. Problemas de seguridad en frontend

| # | Problema | Recomendación |
|---|----------|----------------|
| 1 | **JWT y refresh en localStorage** | Valorar refresh en httpOnly cookie o, si se mantiene localStorage, mitigar XSS (CSP, sanitización, evitar guardar datos sensibles en DOM). |
| 2 | **Auth guard solo comprueba presencia de token** | No comprueba expiración. Aceptable si el interceptor hace refresh en 401; opcional: decodificar JWT y redirigir a login si expirado antes de la primera llamada. |
| 3 | **Super admin en localStorage** | Puede ser manipulado. Revalidar con `GET /api/v1/auth/me` (el backend ya devuelve `superAdmin`) al cargar el área admin. |
| 4 | **Rutas sensibles** | Admin ya protegido por `superAdminGuard`; asegurar que el backend también valide ROLE_SUPER_ADMIN (ya lo hace el gateway). |
| 5 | **Manejo 401/403** | Interceptor hace logout y redirección en 401 cuando no hay refresh o falla el refresh; 403 muestra notificación. Añadir redirección a login en 403 cuando sea “sesión inválida” si el backend lo indica. |
| 6 | **Tokens en logs** | Asegurar que ningún servicio o interceptor registre el token en consola. |

---

## 7. Problemas de integridad de datos

| # | Problema | Recomendación |
|---|----------|----------------|
| 1 | **Contrato de error** | Backend devuelve `code`, `message`, `path`, etc. Unificar en un tipo (p. ej. `ApiError`) y usar `code` para mensajes y para lógica (429, 409). |
| 2 | **Validaciones de formularios** | Revisar que los DTOs (register, login, bot, webhook, etc.) coincidan con las validaciones del backend (@Valid) para reducir 400 por validación. |
| 3 | **Sincronización de estados** | Tras crear/actualizar/eliminar (bot, webhook, integración, etc.), recargar listas o actualizar estado local para evitar datos desactualizados. |
| 4 | **Tipos de ID** | CRM: confirmar si contacto/lead usan `number` o `string` (UUID) según el backend y alinear modelos TypeScript. |
| 5 | **Metadata CRM** | Contactos y leads tienen `metadata` (JSON). Si se añaden custom fields, el frontend debe construir/parsear ese JSON según las definiciones de custom-fields. |

---

## 8. Roadmap de actualización (centrado en UX)

El roadmap está ordenado para: primero corregir lo que impide usar el backend (Phase 1), luego seguridad e integridad (Phase 2), después rediseñar flujos para que sean claros y guiados (Phase 3), integrar el backend como flujos de producto (Phase 4), mejorar la experiencia de desarrolladores (Phase 5) y cerrar con mejoras de producto (Phase 6).

---

### PHASE 1 — Correcciones críticas

**Objetivos UX:** Que la aplicación funcione contra el backend actual; el usuario no debe ver 404 ni fallos de red por rutas incorrectas.

| Aspecto | Detalle |
|---------|--------|
| **Funcionalidades** | Todas las pantallas deben poder cargar datos y ejecutar acciones contra el gateway. |
| **Cambios en frontend** | Unificar prefijo de API a `/api/v1/` en todas las llamadas; excepción: `/api/internal/on-user-registered`. Ajustar interceptor para reconocer `/api/v1/auth/login`, `/api/v1/auth/register`, `/api/v1/auth/refresh`. |
| **Endpoints backend** | Todos los ya documentados bajo `/api/v1/*` (auth, user/bots, user/api-keys, subscriptions, payments, analytics, webhooks, audit, knowledge, crm, automation, admin). |
| **Servicios Angular** | `ApiService` (base URL + prefijo), `AuthService`; resto de servicios usan el mismo base. |
| **Componentes UI** | Ninguno; solo configuración de rutas y servicios. |

**Entregable:** Login, registro, listado de bots, suscripción, API Keys, webhooks, etc., funcionando contra el gateway sin 404.

---

### PHASE 2 — Seguridad e integridad

**Objetivos UX:** El usuario no debe ser deslogueado por error ni ver mensajes de error crípticos; los errores (429, 403, 409) deben explicarse en lenguaje claro.

| Aspecto | Detalle |
|---------|--------|
| **Funcionalidades** | Revalidar super admin al entrar en admin; manejo de errores unificado (code + message); mensajes claros para "demasiadas peticiones", "sin permiso", "conflicto". |
| **Cambios en frontend** | Revalidar `GET /api/v1/auth/me` al acceder a `/admin`; tipo `ApiError` y uso de `error.error?.code` en interceptor y en `getErrorMessage`; textos específicos para 429, 403, 409. |
| **Endpoints backend** | `GET /api/v1/auth/me`. Respuestas de error estándar (code, message). |
| **Servicios Angular** | `AuthService`, `AuthInterceptor`, `error.utils.ts` (o módulo de errores). |
| **Componentes UI** | Notificaciones/toasts con mensajes revisados; opcional: componente de "error amigable" reutilizable. |

**Entregable:** Errores entendibles; área admin segura; usuario sabe qué hacer cuando hay rate limit o conflicto.

### PHASE 3 — Rediseño de flujos UX

**Objetivos UX:** Navegación clara, onboarding para nuevos usuarios, creación de bot guiada, API Keys y webhooks explicados sin jerga innecesaria.

| Aspecto | Detalle |
|---------|--------|
| **Funcionalidades** | Onboarding post-registro (checklist o bloque "Primeros pasos"); menú agrupado o simplificado; wizard de creación de bot (pasos: nombre/propósito → opciones avanzadas); en API Keys, bloque "Cómo usar esta key"; en Webhooks, flujo en 3 pasos (URL → eventos con descripción → secret opcional). |
| **Cambios en frontend** | Nuevo componente/página de onboarding o bloque en dashboard; sidebar con grupos o "Empezar" vs "Más"; bot-form como wizard multi-paso con lenguaje simple en el primer paso; en api-keys-page, sección colapsable "Cómo usar"; en webhooks-page, stepper o pasos numerados. |
| **Endpoints backend** | Los mismos ya usados (bots, api-keys, webhooks); sin cambios de contrato. |
| **Servicios Angular** | Opcional: `OnboardingService` (estado de "primeros pasos"); resto existente. |
| **Componentes UI** | `OnboardingBlock` o `FirstStepsChecklist`; `BotCreateWizard` (o refactor de bot-form en pasos); `WebhookSetupStepper`; revisión de sidebar (agrupación o submenús). |

**Entregable:** Usuario nuevo sabe por dónde empezar; crear bot e instalar webhook se perciben como tareas guiadas y simples.

### PHASE 4 — Integración completa del backend (como flujos de producto)

**Objetivos UX:** El usuario puede editar contactos, definir campos del CRM, activar integraciones desde plantillas y (si aplica) conectar canales, sin sentirse frente a "APIs".

| Aspecto | Detalle |
|---------|--------|
| **Funcionalidades** | **CRM:** Editar contacto desde la interfaz (formulario: nombre, email, teléfono, campos personalizados); pantalla o pestaña "Campos del CRM" para definir campos personalizados; flujo "Convertir en lead" visible. **Integraciones:** Sección "Plantillas" con tarjetas (Zapier, Slack…); flujo "Activar en 3 pasos" (elegir plantilla → pegar URL → confirmar). **Canales (opcional):** Pantalla o wizard para conectar bot a Telegram/WhatsApp/Instagram si el backend lo expone. |
| **Cambios en frontend** | CRM: detalle/edición de contacto (modal o página), formulario con metadata según custom fields; página o modal "Campos del CRM" (CRUD de definiciones); botón "Convertir en lead" en contacto. Integraciones: lista de plantillas + flujo "Activar plantilla" (nombre, URL, eventos opcionales). Canales: nueva ruta y componentes según API de channels. |
| **Endpoints backend** | `PATCH /api/v1/crm/contacts/{id}`; `GET/POST/PATCH/DELETE /api/v1/crm/custom-fields`; `GET /api/v1/webhooks/integrations/templates`, `GET .../templates/{id}`, `POST .../from-template/{templateId}`; `GET/POST /api/v1/channels/*` (si aplica). |
| **Servicios Angular** | `CrmService`: `updateContact`, `listCustomFields`, `createCustomField`, etc.; `IntegrationService`: `listTemplates()`, `getTemplate(id)`, `createFromTemplate(templateId, body)`; opcional `ChannelService`. |
| **Componentes UI** | `ContactEditForm`, `ContactDetailModal` o página; `CustomFieldsSettings` (lista + formulario); `IntegrationTemplatesList`, `ActivateTemplateWizard` (3 pasos); opcional: `ChannelConnectionWizard`. |

**Entregable:** CRM útil (editar contacto, campos a medida, convertir en lead); integraciones activables desde plantillas; experiencia de producto, no de "consumir endpoints".

### PHASE 5 — Experiencia de desarrolladores

**Objetivos UX:** Quien integra con API Keys o webhooks encuentra dentro del producto la información necesaria: cómo autenticarse, cómo usar la key, qué eventos hay y cómo verificar la firma.

| Aspecto | Detalle |
|---------|--------|
| **Funcionalidades** | Sección "Para desarrolladores" (o "API") en el dashboard: base URL, autenticación (JWT vs API Key), uso de API Keys (header, ejemplo), webhooks (eventos, payload, firma HMAC). Enlace a documentación externa si existe. En la página de API Keys, bloque "Cómo usar esta key" con ejemplo. |
| **Cambios en frontend** | Nueva ruta `/developers` o `/docs/api`; contenido estático o enlazado a referencia; en api-keys-page, panel o colapsable "Cómo usar" con ejemplo de header y enlace a desarrolladores. |
| **Endpoints backend** | Ninguno nuevo; la sección es documentación. |
| **Servicios Angular** | Ninguno nuevo. |
| **Componentes UI** | `DevelopersPage` o `ApiDocsPage` (secciones: Autenticación, API Keys, Webhooks, Eventos). Reutilizar o crear `HowToUseKeyBlock` en api-keys-page. |

**Entregable:** Desarrolladores pueden entender y usar la API desde el propio dashboard, sin depender solo de docs externas.

### PHASE 6 — Mejoras de producto

**Objetivos UX:** Interfaz limpia, estados de carga y vacío coherentes, feedback post-pago y flujos completos sin fricción.

| Aspecto | Detalle |
|---------|--------|
| **Funcionalidades** | Estados de carga y vacío en todas las listas (skeleton o spinner + mensaje); feedback claro tras pago (éxito / fallo) y "qué hacer ahora"; auditoría con export vía HttpClient (y mensaje claro si falla); revisión de copy (ej. "Registro de actividad" → nombre más amigable si se desea). |
| **Cambios en frontend** | Revisar cada página de listado (loading + empty state); en subscription/payment callback, pantalla o toast de éxito/error con CTA; AuditService.getBlob para export; mensajes y etiquetas revisados. |
| **Endpoints backend** | `GET /api/v1/audit/export` (ya existente); callbacks de pago ya usados. |
| **Servicios Angular** | `AuditService`: usar `getBlob` en lugar de `fetch`. |
| **Componentes UI** | Componentes de empty state y loading reutilizables donde falten; pantalla o modal "Pago exitoso" / "Pago fallido" con siguiente paso claro. |

**Entregable:** Experiencia consistente: cargas, vacíos y errores bien comunicados; usuario sabe qué pasó después de pagar y qué hacer a continuación.

---

## 9. Plan técnico para implementarlo

- **Phase 1:** Introducir constante `API_VERSION_PREFIX = '/api/v1'` (environment o `api-paths.ts`). En `ApiService`, para endpoints públicos usar `baseUrl + API_VERSION_PREFIX + path`; en `AuthService` igual para auth; excluir el prefijo para `/api/internal/on-user-registered`. En `AuthInterceptor.isAuthEndpoint()` incluir URLs con `/api/v1/auth/login`, etc. Probar login, registro, bots, suscripción, API Keys, webhooks.
- **Phase 2:** Crear tipo `ApiError` (code, message, path, timestamp). En interceptor y en `getErrorMessage` usar `error.error?.code` y mapear a mensajes (TOO_MANY_REQUESTS → "Demasiadas peticiones...", etc.). En `superAdminGuard` o layout admin llamar a `getCurrentUser()` y actualizar estado.
- **Phase 3:** Implementar bloque onboarding (dashboard) o checklist; refactorizar sidebar (grupos o submenús); convertir bot-form en wizard (paso 1: nombre y propósito, pasos siguientes: configuración avanzada); en webhooks, stepper de 3 pasos; en API Keys, panel "Cómo usar".
- **Phase 4:** En `CrmService` añadir `updateContact`, `listCustomFields`, `createCustomField`, etc.; en `IntegrationService` añadir `listTemplates`, `getTemplate`, `createFromTemplate`. Crear componentes de edición de contacto, campos del CRM, plantillas de integraciones y wizard de activación; opcional: ChannelService y UI de canales.
- **Phase 5:** Crear ruta `/developers` y página con secciones (Autenticación, API Keys, Webhooks, Eventos); en api-keys-page añadir bloque "Cómo usar esta key".
- **Phase 6:** Revisar loading y empty state en todas las listas; implementar feedback post-pago (éxito/error + CTA); en `AuditService` reemplazar `fetch` por `getBlob`; revisar copy de etiquetas y mensajes.

---

## 10. Checklist de implementación

_(El checklist detallado por tarea se mantiene debajo; las fases del checklist se alinean con PHASE 1–6 del roadmap anterior.)_

---

### Phase 1 — Correcciones críticas (checklist)

- **CRM**
  - Añadir `updateContact(id, body)` en `CrmService` (PATCH contacto).
  - Crear servicio y pantalla para **campos personalizados**: list/create/update/delete `custom-fields`; en formularios de contacto/lead, leer definiciones y mapear valores a `metadata`.
- **Integraciones**
  - Servicio: `listTemplates()`, `getTemplate(id)`, `createFromTemplate(templateId, body)`.
  - UI: listado de plantillas y flujo “Activar plantilla” (nombre, URL, eventos).
- **Canales (opcional)**
  - Servicio para `/api/v1/channels/*` (según documentación del backend).
  - Pantalla o wizard para configurar conexiones (Telegram, WhatsApp, etc.) si el backend expone flujo de alta.
- **Manejo de códigos de error**
  - Usar `error.error?.code` (TOO_MANY_REQUESTS, UNAUTHORIZED, FORBIDDEN, CONFLICT, etc.) para mensajes y, si aplica, redirecciones o acciones específicas.

### Phase 4 — UX y manejo de errores

- Unificar presentación de errores usando el contrato del backend (p. ej. `ApiError`: `code`, `message`, `path`).
- Revisar mensajes para 429 (rate limit) y 409 (conflict) con textos claros.
- Comprobar loading y estados vacíos en todas las vistas que consumen listados.
- Revisar flujos completos: registro → onboarding, upgrade de plan → pago → callback, creación de bot → config → API Key → envío de mensaje (si hay UI de prueba).

### Phase 5 — Documentación para desarrolladores

- Añadir sección “Para desarrolladores” (o “API”) en el dashboard:
  - Cómo autenticarse (JWT vs API Key).
  - Uso de la API (base URL, versionado `/api/v1/`).
  - Cómo usar y rotar API Keys.
  - Cómo configurar webhooks (URL, eventos, secret, firma).
  - Enlace o resumen de eventos de plataforma (message.responded, limit.reached, etc.).
  - Enlace a documentación externa si existe (p. ej. `DEVELOPER_PORTAL_API_REFERENCE.md` o un portal público).

---

## 7. Checklist de implementación

Cada ítem en formato: **[ ] Tarea** + Descripción + Por qué es importante + Servicios involucrados + Cómo implementarlo.

---

### Phase 1 — Seguridad y autenticación

- [ ] **Unificar prefijo de API a /api/v1**
  - **Descripción:** Todas las llamadas al gateway deben usar el prefijo `/api/v1/` para coincidir con las rutas configuradas en el gateway.
  - **Por qué es importante:** Sin este cambio, las peticiones devuelven 404 y el dashboard no puede usar el backend actual.
  - **Servicios involucrados:** `ApiService`, `AuthService`, y todos los servicios que construyen rutas (BotService, SubscriptionService, ApiKeyService, WebhookService, IntegrationService, AnalyticsService, AuditService, KnowledgeService, CrmService, AutomationService, AdminService, OrganizationService).
  - **Cómo implementarlo:** Introducir constante `API_VERSION_PREFIX = '/api/v1'` en `environment` o en un `api-paths.ts`; en `ApiService` concatenar `baseUrl + API_VERSION_PREFIX + endpoint` para endpoints públicos; en `AuthService` usar el mismo prefijo para auth; para `/api/internal/on-user-registered` no usar prefijo v1.

- [ ] **Ajustar interceptor para endpoints de auth con y sin v1**
  - **Descripción:** El interceptor no debe inyectar token ni intentar refresh en login, register y refresh; debe reconocer tanto `/api/auth/...` como `/api/v1/auth/...`.
  - **Por qué es importante:** Evitar envío de token en login/register y evitar bucles en refresh.
  - **Servicios involucrados:** `AuthInterceptor`.
  - **Cómo implementarlo:** En `isAuthEndpoint(url)` incluir también las variantes con `/api/v1/auth/login`, `/api/v1/auth/register`, `/api/v1/auth/refresh`.

- [ ] **Revalidar super admin al entrar en área admin**
  - **Descripción:** Al acceder a cualquier ruta bajo `/admin`, revalidar con `GET /api/v1/auth/me` y actualizar el flag `superAdmin` en localStorage (o en un servicio de usuario).
  - **Por qué es importante:** Evitar confiar solo en localStorage, que puede ser manipulado.
  - **Servicios involucrados:** `AuthService`, `superAdminGuard` o un resolver/layout de admin.
  - **Cómo implementarlo:** En `superAdminGuard` o en el componente padre de admin, llamar a `getCurrentUser()` y actualizar estado; si la respuesta no indica superAdmin, redirigir a dashboard.

- [ ] **Documentar almacenamiento de tokens y riesgos XSS**
  - **Descripción:** Dejar documentado en el repo (p. ej. README o docs de seguridad) que los tokens se guardan en localStorage y qué medidas se toman (CSP, no loguear tokens, etc.).
  - **Por qué es importante:** Claridad para futuros cambios (p. ej. migrar a httpOnly cookies).
  - **Servicios involucrados:** Ninguno de código; documentación.
  - **Cómo implementarlo:** Añadir sección “Seguridad / Autenticación” en README o en `docs/FRONTEND_ALIGNMENT_PLAN.md` con la decisión actual y recomendaciones.

---

### Phase 2 — Integración de APIs actualizadas

- [ ] **Actualizar AuthService a /api/v1/auth**
  - **Descripción:** Cambiar todas las URLs de auth a `/api/v1/auth/register`, `/api/v1/auth/login`, `/api/v1/auth/me`, `/api/v1/auth/refresh`, etc.
  - **Por qué es importante:** El gateway solo enruta `/api/v1/auth/**`.
  - **Servicios involucrados:** `AuthService`.
  - **Cómo implementarlo:** Reemplazar `/api/auth/` por `${apiVersionPrefix}/auth/` o equivalente usando la constante de Phase 1.

- [ ] **Actualizar BotService a /api/v1/user/bots**
  - **Descripción:** Todas las rutas de bots deben ser `/api/v1/user/bots`, `/api/v1/user/bots/:id`, etc.
  - **Por qué es importante:** Coincidir con el gateway y bot-catalog-service.
  - **Servicios involucrados:** `BotService`.
  - **Cómo implementarlo:** Usar prefijo `/api/v1/user/bots` para todos los endpoints del servicio.

- [ ] **Actualizar SubscriptionService y pagos a /api/v1**
  - **Descripción:** Suscripciones en `/api/v1/subscriptions/*`, pagos en `/api/v1/payments/*`.
  - **Por qué es importante:** Enrutamiento correcto a subscription-service y payment-service.
  - **Servicios involucrados:** `SubscriptionService`.
  - **Cómo implementarlo:** Reemplazar `/api/subscriptions/` y `/api/payments/` por las rutas con `/api/v1/`.

- [ ] **Actualizar ApiKeyService a /api/v1/user/api-keys**
  - **Descripción:** Rutas bajo `/api/v1/user/api-keys/*`.
  - **Por qué es importante:** El gateway enruta a api-key-service solo con v1.
  - **Servicios involucrados:** `ApiKeyService`.
  - **Cómo implementarlo:** Usar prefijo `/api/v1/user/api-keys` en todas las llamadas.

- [ ] **Actualizar WebhookService e IntegrationService a /api/v1/webhooks**
  - **Descripción:** Webhooks en `/api/v1/webhooks`, integraciones en `/api/v1/webhooks/integrations`.
  - **Por qué es importante:** Gateway y webhook-service esperan rutas versionadas.
  - **Servicios involucrados:** `WebhookService`, `IntegrationService`.
  - **Cómo implementarlo:** Cambiar base a `/api/v1/webhooks`; integraciones como `/api/v1/webhooks/integrations`.

- [ ] **Actualizar AnalyticsService, AuditService, KnowledgeService a /api/v1**
  - **Descripción:** Analytics `/api/v1/analytics/*`, audit `/api/v1/audit/*`, knowledge `/api/v1/knowledge/*`.
  - **Por qué es importante:** Coincidir con las rutas del gateway.
  - **Servicios involucrados:** `AnalyticsService`, `AuditService`, `KnowledgeService`.
  - **Cómo implementarlo:** Sustituir prefijos por `/api/v1/analytics`, `/api/v1/audit`, `/api/v1/knowledge`.

- [ ] **Actualizar CrmService y AutomationService a /api/v1**
  - **Descripción:** CRM en `/api/v1/crm/*`, automation en `/api/v1/automation/*`.
  - **Por qué es importante:** Enrutamiento correcto a crm-service y automation-service.
  - **Servicios involucrados:** `CrmService`, `AutomationService`.
  - **Cómo implementarlo:** Bases `/api/v1/crm` y `/api/v1/automation`.

- [ ] **Actualizar AdminService a /api/v1/admin**
  - **Descripción:** Todas las rutas de admin bajo `/api/v1/admin/*`.
  - **Por qué es importante:** El gateway aplica filtro de super admin y reescribe a `/api/admin/**` hacia admin-service.
  - **Servicios involucrados:** `AdminService`.
  - **Cómo implementarlo:** Cambiar `base` de `/api/admin` a `/api/v1/admin`.

- [ ] **Actualizar OrganizationService (auth) a /api/v1/auth/organizations**
  - **Descripción:** Organizaciones suelen estar bajo identity; si el gateway las expone como `/api/v1/auth/organizations`, usar esa ruta.
  - **Por qué es importante:** Consistencia y enrutamiento correcto.
  - **Servicios involucrados:** `OrganizationService`.
  - **Cómo implementarlo:** Usar `/api/v1/auth/organizations` para list/get/post/delete members.

- [ ] **Mantener /api/internal/on-user-registered sin versión**
  - **Descripción:** La ruta de post-registro es `/api/internal/on-user-registered` (sin v1).
  - **Por qué es importante:** El gateway no versiona rutas internas.
  - **Servicios involucrados:** `AuthService` (llamada desde register).
  - **Cómo implementarlo:** No añadir prefijo v1 a esta URL.

---

### Phase 3 — Nuevas funcionalidades del backend

- [ ] **CRM: Añadir updateContact en CrmService**
  - **Descripción:** Implementar PATCH contacto (displayName, email, phone, metadata) según API del backend.
  - **Por qué es importante:** Permite editar contactos desde el dashboard.
  - **Servicios involucrados:** `CrmService`, modelos CRM.
  - **Cómo implementarlo:** Añadir método `updateContact(id, body: UpdateContactRequest)` que llame a `PATCH /api/v1/crm/contacts/{id}`; definir interfaz `UpdateContactRequest` según el backend.

- [ ] **CRM: Servicio y API de custom fields**
  - **Descripción:** Crear servicio (o extender CrmService) para GET/POST/PATCH/DELETE en `/api/v1/crm/custom-fields` y opcionalmente por scope (CONTACT, LEAD).
  - **Por qué es importante:** El backend ya expone campos personalizados; la UI debe poder definirlos y usarlos en contactos/leads.
  - **Servicios involucrados:** Nuevo método o `CrmService`, modelos para CustomFieldDefinition.
  - **Cómo implementarlo:** Métodos `listCustomFields(scope?)`, `getCustomField(id)`, `createCustomField(body)`, `updateCustomField(id, body)`, `deleteCustomField(id)`; tipos según backend (scope, fieldKey, label, fieldType, required, options, position).

- [ ] **CRM: UI de definición de campos personalizados**
  - **Descripción:** Pantalla (o pestaña en configuración/CRM) para listar, crear, editar y eliminar definiciones de campos personalizados.
  - **Por qué es importante:** Los usuarios pueden adaptar el CRM a su negocio.
  - **Servicios involucrados:** Servicio de custom fields, componentes de formulario y tabla.
  - **Cómo implementarlo:** Página o modal con tabla de definiciones; formulario con scope, fieldKey, label, fieldType (TEXT, NUMBER, DATE, SELECT), required, options (para SELECT), position; llamar al CRUD del servicio.

- [ ] **CRM: Formularios de contacto/lead con metadata y custom fields**
  - **Descripción:** Al editar contacto o lead, cargar definiciones de custom fields y mostrar campos dinámicos; guardar valores en `metadata` (JSON) en el PATCH.
  - **Por qué es importante:** Los valores de campos personalizados se persisten en el backend vía metadata.
  - **Servicios involucrados:** CrmService, custom fields, componentes de detalle/edición de contacto y lead.
  - **Cómo implementarlo:** Al abrir edición, GET custom-fields por scope; renderizar inputs según fieldType; al guardar, construir objeto metadata con las claves (fieldKey) y valores y enviar en PATCH.

- [ ] **Integraciones: Listar plantillas y activar desde plantilla**
  - **Descripción:** Consumir GET `/api/v1/webhooks/integrations/templates` y GET `.../templates/{id}`; implementar flujo “Activar plantilla” con POST `.../from-template/{templateId}` (body: url, name?, events?).
  - **Por qué es importante:** Mejora la descubribilidad y el onboarding de integraciones (Zapier, etc.).
  - **Servicios involucrados:** `IntegrationService`, modelos para template.
  - **Cómo implementarlo:** Añadir `listTemplates()`, `getTemplate(id)`, `createFromTemplate(templateId, body)`; en la página de integraciones, sección “Plantillas disponibles” y botón “Activar” que abra modal con URL y opcionalmente nombre y eventos.

- [ ] **Canales: Servicio y UI (opcional)**
  - **Descripción:** Si el backend expone flujo de configuración de canales (Telegram, WhatsApp, Instagram) vía `/api/v1/channels/*`, crear servicio y pantalla o wizard.
  - **Por qué es importante:** Permite a usuarios no técnicos conectar bots a canales.
  - **Servicios involucrados:** Nuevo `ChannelService`, componentes de configuración.
  - **Cómo implementarlo:** Revisar documentación del backend (CHANNEL_INTEGRATION_ARCHITECTURE.md, DEVELOPER_PORTAL_API_REFERENCE); implementar solo los endpoints que estén pensados para el dashboard (p. ej. listar conexiones, crear conexión).

- [ ] **Manejo de códigos de error del backend**
  - **Descripción:** Usar `error.error?.code` (UNAUTHORIZED, FORBIDDEN, TOO_MANY_REQUESTS, CONFLICT, VALIDATION_ERROR, etc.) para mostrar mensajes adecuados y, si aplica, redirigir o deshabilitar acciones.
  - **Por qué es importante:** Mejor UX y comportamiento predecible ante rate limit o conflictos.
  - **Servicios involucrados:** `AuthInterceptor`, `error.utils.ts`, `NotificationService`, posible tipo `ApiError`.
  - **Cómo implementarlo:** Definir tipo/interfaz para respuesta de error (code, message, path, timestamp); en interceptor y en getErrorMessage considerar `code`; para 429 mostrar mensaje de “demasiadas peticiones”; para 409 mensaje de conflicto.

---

### Phase 4 — UX y manejo de errores

- [ ] **Unificar contrato de errores en el frontend**
  - **Descripción:** Centralizar la lectura de errores HTTP en un tipo (p. ej. ApiError) y en una función que extraiga code y message según el backend.
  - **Por qué es importante:** Consistencia y mantenibilidad.
  - **Servicios involucrados:** `error.utils.ts`, posible `api-error.model.ts`.
  - **Cómo implementarlo:** Crear interfaz con code, message, path, timestamp; en handleError del ApiService y en getErrorMessage usar esa estructura; exponer code para que los componentes puedan decidir mensaje o acción.

- [ ] **Revisar mensajes para 429 y 409**
  - **Descripción:** Asegurar que el usuario vea mensajes claros cuando recibe rate limit (429) o conflicto (409).
  - **Por qué es importante:** Evitar que el usuario piense que “no pasa nada” o que hay un fallo genérico.
  - **Servicios involucrados:** Interceptor, notificaciones, posiblemente formularios.
  - **Cómo implementarlo:** En el interceptor o en un handler global, si status === 429 o code === 'TOO_MANY_REQUESTS', mostrar mensaje tipo “Demasiadas peticiones. Esperá un momento.”; si 409/CONFLICT, mensaje de conflicto (ej. “El recurso ya fue modificado”).

- [ ] **Revisar estados de carga y vacío**
  - **Descripción:** Comprobar que todas las vistas con listados muestren loading y estado vacío (sin datos) de forma coherente.
  - **Por qué es importante:** Mejor percepción de calidad y claridad.
  - **Servicios involucrados:** Componentes de listas (bots, webhooks, integraciones, CRM, audit, admin, etc.).
  - **Cómo implementarlo:** Revisar cada página; asegurar `*ngIf="isLoading"` y `*ngIf="!isLoading && items?.length === 0"` con mensaje apropiado.

- [ ] **Audit export con HttpClient**
  - **Descripción:** Opcional: hacer el export de auditoría (CSV/PDF/Excel) mediante HttpClient (y ApiService.getBlob) para que pase por el interceptor y se refresque el token si hace falta.
  - **Por qué es importante:** Consistencia y manejo automático de 401.
  - **Servicios involucrados:** `AuditService`.
  - **Cómo implementarlo:** Reemplazar el `fetch` manual por `this.apiService.getBlob(\`/api/v1/audit/export?${query}\`)` y suscribirse igual que en otros getBlob.

---

### Phase 5 — Documentación para desarrolladores

- [ ] **Sección “Para desarrolladores” en el dashboard**
  - **Descripción:** Añadir una sección o página accesible desde el dashboard (p. ej. “API” o “Para desarrolladores”) con: base URL y versionado, autenticación (JWT y API Key), uso de API Keys, configuración de webhooks (eventos, URL, secret, firma), referencia breve de eventos de plataforma.
  - **Por qué es importante:** Los integradores tienen un único lugar donde entender cómo usar la API desde el producto.
  - **Servicios involucrados:** Nuevo módulo o página, enlaces en menú o footer.
  - **Cómo implementarlo:** Crear ruta (p. ej. `/developers` o `/docs/api`) y componente con contenido estático o enlazando a documentación existente (DEVELOPER_PORTAL_API_REFERENCE.md); incluir ejemplos de Authorization header, X-API-Key, y enlace a webhooks e eventos.

- [ ] **Documentar uso de API Keys en la UI**
  - **Descripción:** En la página de API Keys (o en la sección de desarrolladores), explicar cómo crear una key, usarla en headers (X-API-Key), y para qué sirve (p. ej. POST /api/v1/bot/message).
  - **Por qué es importante:** Reduce soporte y errores de integración.
  - **Servicios involucrados:** Página de API Keys, posiblemente componente de ayuda o tooltip.
  - **Cómo implementarlo:** Texto o colapsable en la página de API Keys con ejemplo de curl o de header; enlace a “Para desarrolladores” si existe.

- [ ] **Documentar webhooks (eventos y firma)**
  - **Descripción:** En la sección de desarrolladores o en la página de webhooks, describir eventos disponibles (message_processed, limit_reached, etc.), formato del payload y firma HMAC si aplica.
  - **Por qué es importante:** Los integradores pueden implementar receptores de webhooks correctamente.
  - **Servicios involucrados:** Página de webhooks o página de documentación.
  - **Cómo implementarlo:** Incluir lista de eventos y enlace a documentación backend (event reference); si el backend documenta la firma, resumirla (algoritmo, header, ejemplo).

---

## Resumen ejecutivo

| Fase | Objetivo principal |
|------|---------------------|
| **1** | Alinear URLs con el gateway (`/api/v1/`) y reforzar seguridad (revalidar super admin, documentar tokens). |
| **2** | Actualizar todos los servicios para usar rutas versionadas y comprobar flujos críticos. |
| **3** | Integrar CRM (PATCH contacto, custom fields), plantillas de integraciones y, opcionalmente, canales; mejorar manejo de códigos de error. |
| **4** | Unificar manejo de errores, mensajes 429/409 y estados de carga/vacío. |
| **5** | Añadir sección “Para desarrolladores” (API, API Keys, webhooks, eventos). |

Prioridad máxima: **Phase 1 y Phase 2** (sin ellas el dashboard no funciona contra el backend y los errores siguen siendo crípticos). Luego Phase 3 (UX y onboarding) y Phase 4 (CRM e integraciones como flujos de producto); Phase 5 y 6 cierran documentación y pulido.

---

*Documento generado a partir del análisis del frontend `bot-platform-dashboard` y del backend `plataforma-de-bots` (gateway, microservicios y documentación). Última actualización: marzo 2026.*
