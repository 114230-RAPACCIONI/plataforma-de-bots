# Auditoría de capas – subscription-service

**Fecha:** 2026-03-02  
**Objetivo:** Verificar que la lógica está en la capa correcta antes de ampliar tests (Given-When-Then).

---

## 1. Estructura de paquetes

```
subscription-service/src/main/java/.../subscription/
├── controller/          → SubscriptionController, InternalController
├── application/service/  → SubscriptionApplicationService, InvoiceService
├── domain/               → Subscription, SubscriptionPlan, Invoice, Usage, etc.
├── infrastructure/
│   ├── persistence/      → Repositorios JPA
│   ├── integration/      → Clientes (BotCatalog, Identity, Notification, Audit, Webhook)
│   ├── pdf/              → InvoicePdfGenerator
│   └── security/         → Filtros, JwtValidator, SecurityUtils
└── config/
```

---

## 2. Resumen por capa

| Capa | Estado | Observaciones |
|------|--------|----------------|
| **Controller** | Ajustes menores | SubscriptionController usa infra (PDF, SecurityUtils) y arma respuesta de usage. InternalController correcto. |
| **Application** | Funcional | Lógica de negocio en el servicio. Depende de clases concretas de infra (sin puertos/interfaces). |
| **Domain** | Aceptable | Lógica pura en enums/entidades (isActive, getPrice, etc.). Entidades con JPA (acoplamiento conocido). |
| **Infrastructure** | Correcto | Solo persistencia, clientes HTTP y PDF. Sin reglas de negocio. |

---

## 3. Puntos a corregir (orden sugerido)

### 3.1 Controller no debe usar infra directa (prioridad alta)

**Archivo:** `controller/SubscriptionController.java`

- **Problema:** Importa y usa `InvoicePdfGenerator` y `SecurityUtils`. El endpoint de descarga de PDF genera el PDF en el controller.
- **Acción:** Delegar en aplicación: por ejemplo `InvoiceService.getPdfBytes(invoiceId, userId)` (o método en SubscriptionApplicationService). El servicio usaría el generador de PDF; el controller solo devuelve los bytes.

### 3.2 Ensamblado de “usage” en el controller

**Archivo:** `controller/SubscriptionController.java` (método `getUsage`)

- **Problema:** El controller arma el mapa de respuesta (byBot, byApiKey, messageLimit, etc.).
- **Acción:** Mover a aplicación: que el servicio exponga un DTO/`UsageSummary` y el controller devuelva `ResponseEntity.ok(service.getUsage(userId))`.

### 3.3 Application depende de infra concreta (prioridad media)

**Archivos:** `SubscriptionApplicationService`, `InvoiceService`

- **Problema:** Inyectan repositorios y clientes concretos (SubscriptionRepository, BotCatalogClient, etc.). No hay puertos (interfaces).
- **Acción (opcional):** Definir interfaces en application (ej. `SubscriptionRepositoryPort`, `BotCatalogPort`) e implementarlas en infrastructure. El servicio solo depende de las interfaces.

### 3.4 Excepciones JPA en aplicación

**Archivos:** `SubscriptionApplicationService`, `InvoiceService`

- **Problema:** Capturan `DataIntegrityViolationException` (Spring/JPA).
- **Acción:** En infra (implementación del port o repositorio), capturar y traducir a excepción de dominio o resultado que el servicio interprete.

### 3.5 Dominio con JPA (opcional)

**Archivos:** Entidades en `domain/`

- **Problema:** Las entidades de dominio llevan anotaciones JPA.
- **Acción (opcional):** Dominio con POJOs puros; en infra usar entidades JPA o mappers que conviertan a/desde dominio.

---

## 4. Próximos pasos

1. **Tests:** Seguir con tests Given-When-Then por método (sin bloquearse por los ajustes de capas).
2. **Refactors:** Aplicar 3.1 y 3.2 cuando se toque ese código (o en una tarea dedicada); 3.3–3.5 según prioridad del equipo.

---

*Documento generado a partir de la revisión de código del subscription-service.*
