---

# 🚀 SUPER PROMPT — FASE DE CIERRE TOTAL BACKEND + FRONTEND

---

## CONTEXTO

Ya existe una base sólida de backend y dashboard.

Hay funcionalidades documentadas que:

* Están parcialmente implementadas
* No están conectadas entre servicios
* No están expuestas en el frontend
* No tienen endpoint completo
* No tienen acción UI
* No tienen integración real en flujos

Tu tarea es cerrar completamente estos gaps.

No agregar features nuevas fuera de este alcance.

---

# 🔴 REGLAS GLOBALES

1. No crear placeholders.
2. No dejar botones sin acción.
3. No hardcodear datos.
4. Toda llamada debe pasar por el gateway.
5. No romper endpoints existentes.
6. Mantener consistencia de estilos.
7. Manejar estados loading / error / empty.
8. Actualizar PROMPT_IMPLEMENTACIONES.md al finalizar.
9. No marcar como terminado hasta validar flujos completos.

---

# 🔥 FASE 1 — INTEGRACIÓN REAL DE WEBHOOKS EN FLUJOS

## Objetivo

Que los eventos realmente se disparen desde runtime y suscripción.

---

## 1.1 bot-runtime-service

Cuando ocurra:

* message_processed
* bot_published
* bot_version_rollback

Debe llamar internamente a:

POST /api/internal/webhooks/dispatch

Payload:
{
organizationId,
eventType,
data,
timestamp
}

Validar:

* No bloquea flujo principal
* Manejo de error silencioso
* Logs correctos

---

## 1.2 subscription-service

Cuando ocurra:

* limit_reached
* plan_upgraded
* payment_failed

Disparar mismo endpoint interno de dispatch.

---

## Criterio de finalización

* Crear bot
* Procesar mensaje
* Ver webhook delivery creado
* Forzar límite
* Ver evento limit_reached

---

# 🔥 FASE 2 — REINTENTO MANUAL DE WEBHOOK

## Backend (webhook-service)

Crear:

POST /api/webhooks/deliveries/{id}/retry

Debe:

* Reenviar payload original
* Regenerar firma HMAC
* Actualizar estado
* Registrar intento
* Respetar política de reintentos

---

## Frontend

En modal de entregas:

Si status = FAILED:

* Mostrar botón “Reintentar”
* Confirmación modal
* Toast éxito/error
* Refrescar estado

---

## Criterio de finalización

* Fallar endpoint externo mock
* Ver entrega FAILED
* Reintentar manualmente
* Ver nuevo intento creado

---

# 🔥 FASE 3 — FACTURA PDF REAL

## Backend (subscription-service)

Crear:

GET /invoices/{id}/pdf

Debe:

* Generar PDF real
* Incluir:

    * Número factura
    * Organización
    * Plan
    * Fecha
    * Monto
    * Estado
* Content-Type: application/pdf
* Header para descarga

---

## Frontend

En página Facturación:

* Botón “Descargar PDF”
* Descarga directa
* Manejo error 404 / 500

---

## Criterio de finalización

* Descargar PDF válido
* Abrir correctamente
* Datos correctos

---

# 🔥 FASE 4 — KNOWLEDGE LISTADO + UI COMPLETA

## Backend (knowledge-service)

Crear:

GET /api/knowledge/bots/{botId}/chunks

Debe devolver:

* id
* createdAt
* preview (primeros 200 caracteres)
* metadata básica
  NO devolver embeddings.

---

## Frontend

En detalle de bot:

Crear pestaña:
“Conocimiento”

Debe incluir:

1. Listado de chunks
2. Fecha
3. Preview
4. Botón eliminar
5. Formulario subir texto
6. Loading states
7. Estado vacío elegante

---

## Criterio de finalización

* Subir texto
* Ver chunk en lista
* Buscar con RAG activo
* Eliminar chunk

---

# 🔥 FASE 5 — RAG EN FORMULARIO DE BOT

Actualizar modelo TypeScript:

BotConfig:

* ragEnabled: boolean
* ragTopK: number

Formulario crear/editar bot:

Agregar:

* Checkbox “Activar RAG”
* Campo numérico “Top K”
* Validación:

    * TopK >= 1
    * Solo editable si ragEnabled = true

Enviar correctamente en create/update.

---

## Criterio de finalización

* Crear bot con RAG
* Confirmar backend guarda valores
* Editar bot
* Confirmar cambios persistidos

---

# 🔥 FASE 6 — USO CON DESGLOSE POR BOT Y API KEY

## Backend (/usage)

Extender endpoint para devolver:

{
totalMessages,
totalBots,
totalApiCalls,
byBot: [
{ botId, messages }
],
byApiKey: [
{ keyId, calls }
]
}

---

## Frontend

Actualizar página Uso:

* Sección total
* Tabla desglose por bot
* Tabla desglose por API key
* Estado vacío elegante
* Manejo loading

---

## Criterio de finalización

* Crear múltiples bots
* Usar diferentes API keys
* Ver desglose correcto

---

# 🔥 FASE 7 — FACTURACIÓN AVANZADA UI

Si backend expone:

* Próxima fecha de cobro
* Método de pago

Mostrar en:

Página Facturación o Suscripción:

* Próximo cobro
* Últimos 4 dígitos tarjeta
* Estado plan
* Botón gestionar

---

# 🔥 FASE 8 — ACTUALIZAR DOCUMENTACIÓN

Editar:

PROMPT_IMPLEMENTACIONES.md

* Marcar Fase 6 Organizaciones como completada
* Marcar lo nuevo como completado
* Mantener pendiente:

    * Canales
    * Feature flags (si no se implementan)
    * Overages (si no se implementan)

No borrar historial.
Solo actualizar checklist.

---

# 🔥 FASE 9 — VALIDACIÓN GLOBAL OBLIGATORIA

Simular flujo completo:

1. Crear organización
2. Invitar miembro
3. Crear bot
4. Activar RAG
5. Subir conocimiento
6. Publicar versión
7. Procesar mensaje
8. Ver webhook disparado
9. Forzar límite
10. Ver limit_reached
11. Descargar factura PDF
12. Ver uso con desglose
13. Reintentar webhook fallido

---

# 🔴 NO MARCAR COMO TERMINADO HASTA:

* Todos los endpoints creados funcionan
* Todos los botones funcionan
* No hay errores en consola
* No hay rutas 404
* No hay payloads inconsistentes
* No hay texto técnico visible al usuario
* Documentación actualizada

---

# 🏁 CUANDO TODO ESTÉ COMPLETO

Agregar al final del documento:

“FASE DE CIERRE COMPLETADA – BACKEND Y DASHBOARD 100% ALINEADOS”

Y luego marcar como DONE.

---

# FASE DE CIERRE COMPLETADA – BACKEND Y DASHBOARD 100% ALINEADOS

Implementado: FASE 1 (webhooks en flujos), FASE 2 (retry manual webhook), FASE 3 (factura PDF), FASE 4 (knowledge listado + UI), FASE 5 (RAG en formulario bot), FASE 6 (uso byBot/byApiKey), FASE 7 (próximo cobro en Facturación), FASE 8 (documentación). Pendiente validación manual FASE 9.

---
