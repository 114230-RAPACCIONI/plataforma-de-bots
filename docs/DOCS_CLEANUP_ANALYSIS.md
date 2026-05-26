# Análisis exhaustivo de documentación — Limpieza de docs/

**Fecha:** Marzo 2026  
**Objetivo:** Identificar redundancias, documentos obsoletos y propuesta de consolidación antes de eliminar archivos.

---

## 1. Inventario y clasificación

| Archivo | Tipo | Propósito | Estado |
|---------|------|-----------|--------|
| **PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md** | Referencia maestra | Análisis completo, API, eventos, UX, roadmap. **Documento principal del producto.** | ✅ MANTENER |
| **DEVELOPER_PORTAL_API_REFERENCE.md** | Referencia | Tabla rápida de endpoints, eventos, errores. Complementa PLATFORM_ANALYSIS. | ✅ MANTENER |
| **IMPLEMENTATION_REPORT.md** | Estado actual | Gap analysis, roadmap Phases 1–5, lo implementado (Phases 1–4 completadas). **Fuente de verdad del progreso.** | ✅ MANTENER |
| **ARCHITECTURE.md** | Referencia | Visión general, gateway, microservicios, flujos. Corto y útil. | ✅ MANTENER |
| **WORKSPACE_MAP.md** | Referencia | Mapa del repo, estructura, rutas. Útil para onboarding. | ✅ MANTENER |
| **ERROR_HANDLING.md** | Referencia | Contrato de errores (code, message, timestamp, path). | ✅ MANTENER |
| **SECURITY.md** | Referencia | JWT, API Key, X-Internal-Key, CORS, rate limit. | ✅ MANTENER |
| **EVENT_BUS_RABBITMQ.md** | Referencia | RabbitMQ, exchanges, colas, consumidores. | ✅ MANTENER |
| **WEBHOOK_PAYLOAD_SPEC.md** | Referencia | Especificación de payloads de webhooks. | ✅ MANTENER |
| **ANALYTICS_EVENTS.md** | Referencia | Eventos message.responded, usage_aggregates. | ✅ MANTENER |
| **INTEGRATIONS.md** | Referencia | Integraciones (Zapier, webhooks). | ✅ MANTENER |
| **LOGGING.md** | Referencia | Logback, correlation-id, MDC. | ✅ MANTENER |
| **TESTING.md** | Referencia | Comandos mvn, JaCoCo, Given/When/Then. | ✅ MANTENER |
| **PREPRODUCCION.md** | Referencia | Checklist de despliegue, secretos, BD. | ✅ MANTENER |
| **SLA.md** | Referencia | Acuerdo de nivel de servicio. | ✅ MANTENER |
| **SUPER_ADMIN.md** | Referencia | Funcionalidad Super Admin (operador). | ✅ MANTENER |
| **SUPER_ADMIN_DESIGN.md** | Referencia | Diseño técnico del Super Admin. | ✅ MANTENER |
| **FUTURE_ARCHITECTURE_PLATFORM.md** | Análisis histórico | Propuesta de arquitectura event-driven. **Mucho ya implementado** (RabbitMQ, CRM, automation). | ⚠️ CONSOLIDAR o ARCHIVAR |
| **GUIA_IMPLEMENTACION_CHECKLIST.md** | Checklist histórico | Fases 0–4 con ítems [x]. **Casi todo marcado como hecho.** Referencia a FUTURE_ARCHITECTURE. | ⚠️ CONSOLIDAR o ARCHIVAR |
| **cosas para hacer.md** | Lista informal | "Lo que ya está implementado" + "Qué puede seguir". **Redundante con IMPLEMENTATION_REPORT.** | ❌ CANDIDATO A ELIMINAR |
| **PLAN DE EVOLUCIÓN v1.0.md** | Plan largo | Plan de evolución (641 líneas). Fases 1–N. **Solapa con IMPLEMENTATION_REPORT y PLATFORM_ANALYSIS.** | ⚠️ CONSOLIDAR o ARCHIVAR |
| **PROMPT_IMPLEMENTACIONES_1.md** | Prompt histórico | Instrucciones para implementar facturación, invoices, etc. **Código de ejecución, no doc de referencia.** | ❌ CANDIDATO A ELIMINAR |
| **PROMPT_IMPLEMENTACIONES_2.md** | Prompt histórico | "Super prompt" para cerrar webhooks, integraciones. **Código de ejecución.** | ❌ CANDIDATO A ELIMINAR |
| **CORRECCIONES_APLICADAS.md** | Registro histórico | Correcciones de auditoría (ddl-auto, facturas, idempotencia, etc.). **Útil como historial.** | ⚠️ OPCIONAL: mover a `docs/archive/` |
| **DIFERENCIAS_AUDITORIA_VS_CODIGO.md** | Validación puntual | "Fase 1 validación: código coincide con auditoría". **Puntual, ya no relevante.** | ❌ CANDIDATO A ELIMINAR |
| **IMPLEMENTACION_MEJORAS_AUDITORIA.md** | Registro histórico | Lista de cambios (Fases 2–9 de auditoría). **Útil como historial de implementación.** | ⚠️ OPCIONAL: mover a `docs/archive/` |
| **AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md** | Auditoría | Auditoría completa (693 líneas). Visión, flujos, problemas, recomendaciones. **Muy detallada.** | ⚠️ CONSOLIDAR: partes útiles en PLATFORM_ANALYSIS |
| **AUDITORIA_TECNICA_FUNCIONAL.md** | Auditoría | Auditoría técnica (331 líneas). Arquitectura, debilidades, recomendaciones. **Solapa con AUDITORIA_PROFUNDA.** | ⚠️ REDUNDANTE con AUDITORIA_PROFUNDA |
| **AUDITORIA_BOT_PLATFORM_2026.md** | Auditoría | Auditoría Feb 2026. Integración frontend, endpoints internos. **Problemas ya resueltos** (validate, bots quitados del gateway). | ❌ CANDIDATO A ELIMINAR (obsoleto) |
| **AUDITORIA_PRODUCTION_READY.md** | Auditoría | "Production Ready". **Deprecado** en su contenido (notification-service). | ❌ CANDIDATO A ELIMINAR |
| **AUDITORIA_CAPAS_SUBSCRIPTION_SERVICE.md** | Auditoría puntual | Capas de subscription-service. **Puntual, técnico.** | ⚠️ OPCIONAL: integrar en README del servicio |
| **ANALISIS_INCONSISTENCIAS_Y_MEJORAS.md** | Análisis puntual | Inconsistencias doc vs código (ESTADO_PROYECTO, Mercado Pago, etc.). **Feb 2026, puede estar desactualizado.** | ❌ CANDIDATO A ELIMINAR (referencias a ESTADO_PROYECTO que puede no existir) |
| **ANALISIS_Y_PLANIFICACION_CRM.md** | Análisis | Planificación del módulo CRM. **CRM ya implementado.** Información histórica. | ⚠️ OPCIONAL: mover a archive |
| **ANALISIS_NOTIFICATION_MICROSERVICE.md** | Auditoría puntual | Auditoría del notification-service. **Marcado como "Deprecado"** en el propio archivo. | ❌ CANDIDATO A ELIMINAR |
| **EVOLUCION_ESTRATEGICA_PRODUCTO.md** | Estrategia | Gap analysis producto, B2B, roadmap. **Visión de producto, no técnica.** | ⚠️ MANTENER si se usa para producto; si no, archivar |

---

## 2. Redundancias detectadas

### 2.1 Arquitectura y microservicios

- **ARCHITECTURE.md**, **WORKSPACE_MAP.md**, **PLATFORM_ANALYSIS** (Parte 2), **FUTURE_ARCHITECTURE**, **AUDITORIA_TECNICA_FUNCIONAL**, **AUDITORIA_PROFUNDA**  
  Todos describen la arquitectura. **ARCHITECTURE** y **WORKSPACE_MAP** son concisos. **PLATFORM_ANALYSIS** es la referencia maestra. Los demás pueden consolidarse o archivarse.

### 2.2 Roadmaps y planes

- **IMPLEMENTATION_REPORT** (roadmap Phases 1–5)  
- **PLAN DE EVOLUCIÓN v1.0** (plan largo)  
- **GUIA_IMPLEMENTACION_CHECKLIST** (checklist por fases)  
- **PLATFORM_ANALYSIS** (Parte 7 — Recommended Roadmap)  
- **cosas para hacer.md**  

**IMPLEMENTATION_REPORT** es la fuente de verdad del progreso actual. Los demás están desfasados o duplican información.

### 2.3 Auditorías

- **AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026** (la más completa)  
- **AUDITORIA_TECNICA_FUNCIONAL** (similar, más corta)  
- **AUDITORIA_BOT_PLATFORM_2026** (problemas ya resueltos)  
- **AUDITORIA_PRODUCTION_READY** (deprecado)  
- **AUDITORIA_CAPAS_SUBSCRIPTION_SERVICE** (puntual)  

Mantener **AUDITORIA_PROFUNDA** como referencia histórica. El resto es redundante o obsoleto.

### 2.4 Prompts e instrucciones de implementación

- **PROMPT_IMPLEMENTACIONES_1**  
- **PROMPT_IMPLEMENTACIONES_2**  

Son prompts para el modelo, no documentación de producto. No aportan valor como referencia técnica.

---

## 3. Propuesta de acciones

### 3.1 Eliminar (candidatos seguros)

| Archivo | Motivo |
|---------|--------|
| **cosas para hacer.md** | Redundante con IMPLEMENTATION_REPORT. Lista informal. |
| **PROMPT_IMPLEMENTACIONES_1.md** | Prompt de ejecución, no documentación. |
| **PROMPT_IMPLEMENTACIONES_2.md** | Prompt de ejecución, no documentación. |
| **DIFERENCIAS_AUDITORIA_VS_CODIGO.md** | Validación puntual ya superada. |
| **AUDITORIA_BOT_PLATFORM_2026.md** | Problemas descritos ya resueltos (endpoints internos). |
| **ANALISIS_NOTIFICATION_MICROSERVICE.md** | Marcado como deprecado en el propio archivo. |
| **ANALISIS_INCONSISTENCIAS_Y_MEJORAS.md** | Referencias a ESTADO_PROYECTO/FRONTEND.md que pueden no existir; análisis de feb 2026. |

### 3.2 Mover a `docs/archive/` (histórico)

Crear carpeta `docs/archive/` y mover:

| Archivo | Motivo |
|---------|--------|
| **GUIA_IMPLEMENTACION_CHECKLIST.md** | Checklist casi completo; valor histórico. |
| **PLAN DE EVOLUCIÓN v1.0.md** | Plan largo; reemplazado por IMPLEMENTATION_REPORT. |
| **FUTURE_ARCHITECTURE_PLATFORM.md** | Propuesta ya mayormente implementada. |
| **AUDITORIA_TECNICA_FUNCIONAL.md** | Redundante con AUDITORIA_PROFUNDA. |
| **AUDITORIA_PRODUCTION_READY.md** | Deprecado. |
| **CORRECCIONES_APLICADAS.md** | Historial de correcciones. |
| **IMPLEMENTACION_MEJORAS_AUDITORIA.md** | Historial de implementación. |
| **ANALISIS_Y_PLANIFICACION_CRM.md** | CRM ya implementado; valor histórico. |

### 3.3 Mantener sin cambios

- PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md  
- DEVELOPER_PORTAL_API_REFERENCE.md  
- IMPLEMENTATION_REPORT.md  
- ARCHITECTURE.md  
- WORKSPACE_MAP.md  
- ERROR_HANDLING.md  
- SECURITY.md  
- EVENT_BUS_RABBITMQ.md  
- WEBHOOK_PAYLOAD_SPEC.md  
- ANALYTICS_EVENTS.md  
- INTEGRATIONS.md  
- LOGGING.md  
- TESTING.md  
- PREPRODUCCION.md  
- SLA.md  
- SUPER_ADMIN.md  
- SUPER_ADMIN_DESIGN.md  

### 3.4 Decisión pendiente

| Archivo | Opciones |
|---------|----------|
| **AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md** | Mantener como referencia histórica completa **o** archivar si se considera que PLATFORM_ANALYSIS la supera. |
| **EVOLUCION_ESTRATEGICA_PRODUCTO.md** | Mantener si se usa para estrategia de producto; archivar si no. |
| **AUDITORIA_CAPAS_SUBSCRIPTION_SERVICE.md** | Integrar en `subscription-service/README.md` o archivar. |

---

## 4. Resumen de lo que queda por hacer (según IMPLEMENTATION_REPORT)

### Phase 5 — Advanced features (pendiente)

- Multi-channel adapters (WhatsApp, Telegram, etc.)  
- Marketplace de integraciones  
- Roles y permisos (RBAC)  
- CRM custom fields  

### Otras mejoras mencionadas

- OpenAPI / doc generation (Phase 3)  
- Tests E2E para flujos críticos  
- Rate limit distribuido (Redis)  
- Más métricas de observabilidad  

---

## 5. Estructura propuesta tras limpieza

```
docs/
├── README.md                    # Índice de documentación (crear si no existe)
├── PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md  # Referencia maestra
├── DEVELOPER_PORTAL_API_REFERENCE.md
├── IMPLEMENTATION_REPORT.md
├── ARCHITECTURE.md
├── WORKSPACE_MAP.md
├── ERROR_HANDLING.md
├── SECURITY.md
├── EVENT_BUS_RABBITMQ.md
├── WEBHOOK_PAYLOAD_SPEC.md
├── ANALYTICS_EVENTS.md
├── INTEGRATIONS.md
├── LOGGING.md
├── TESTING.md
├── PREPRODUCCION.md
├── SLA.md
├── SUPER_ADMIN.md
├── SUPER_ADMIN_DESIGN.md
├── EVOLUCION_ESTRATEGICA_PRODUCTO.md   # Opcional
├── AUDITORIA_PROFUNDA_SAAS_BOT_PLATFORM_2026.md  # Opcional
└── archive/                     # Histórico
    ├── GUIA_IMPLEMENTACION_CHECKLIST.md
    ├── PLAN DE EVOLUCIÓN v1.0.md
    ├── FUTURE_ARCHITECTURE_PLATFORM.md
    ├── AUDITORIA_TECNICA_FUNCIONAL.md
    ├── AUDITORIA_PRODUCTION_READY.md
    ├── CORRECCIONES_APLICADAS.md
    ├── IMPLEMENTACION_MEJORAS_AUDITORIA.md
    └── ANALISIS_Y_PLANIFICACION_CRM.md
```

**Eliminados:** 7 archivos (cosas para hacer, PROMPT_1, PROMPT_2, DIFERENCIAS_AUDITORIA, AUDITORIA_BOT_2026, ANALISIS_NOTIFICATION, ANALISIS_INCONSISTENCIAS)

**Archivados:** 8 archivos

**Mantenidos en raíz:** ~17 archivos

---

## 6. Dependencias y actualizaciones requeridas

Antes de eliminar o mover archivos, actualizar estas referencias:

| Archivo que referencia | Referencia a | Acción |
|------------------------|--------------|--------|
| **plataforma-de-bots/README.md** (líneas 661, 696) | `cosas para hacer.md` | Cambiar a `docs/IMPLEMENTATION_REPORT.md` |
| **bot-platform-dashboard/README.md** (línea 23) | `ESTADO_PROYECTO.md` | Verificar si existe; si no, apuntar a docs del dashboard o eliminar referencia |
| **audit-service/.../AuditAction.java** (comentario) | "PROMPT_IMPLEMENTACIONES (Fase 4)" | Cambiar a "docs/EVENT_BUS_RABBITMQ.md" o similar |
| **IMPLEMENTACION_MEJORAS_AUDITORIA.md** | DIFERENCIAS_AUDITORIA_VS_CODIGO | Si se archiva IMPLEMENTACION_MEJORAS, la referencia queda en archive (OK) |

**Nota:** ESTADO_PROYECTO.md y FRONTEND.md **no existen** en el repo actual (verificado). ANALISIS_INCONSISTENCIAS referencia archivos inexistentes → confirma que está obsoleto y es seguro eliminar.

---

## 7. Recomendación final

1. **No eliminar** hasta validar que ningún enlace interno o externo apunte a los archivos candidatos.  
2. **Actualizar README.md** para reemplazar referencia a `cosas para hacer.md` por `IMPLEMENTATION_REPORT.md`.  
3. **Crear `docs/archive/`** antes de mover; añadir un `README.md` en archive explicando que son documentos históricos.  
4. **Revisar manualmente** ANALISIS_INCONSISTENCIAS por si las correcciones sugeridas siguen pendientes.  
5. **Actualizar IMPLEMENTATION_REPORT** con una sección "Documentación" que indique qué docs son la fuente de verdad.
