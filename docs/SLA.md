# Acuerdo de Nivel de Servicio (SLA) – Bot Platform

**Versión:** 0.1.0  
**Última actualización:** 2025

## 1. Alcance

Este documento describe los compromisos de disponibilidad y respuesta de la **Bot Platform API** para clientes en entorno productivo.

## 2. Disponibilidad

| Entorno | Objetivo de disponibilidad | Ventana de mantenimiento |
|--------|----------------------------|---------------------------|
| Producción | 99,5 % mensual | Domingos 02:00–06:00 UTC (ventana de 4 h) |
| Staging   | Sin compromiso formal | — |

La disponibilidad se mide sobre el endpoint de estado (`GET /api/status` o `/actuator/health`) de cada servicio. Se considera **no disponible** un período de más de 2 minutos consecutivos en los que el servicio no responda con HTTP 2xx.

## 3. Tiempos de respuesta

| Tipo de operación | Objetivo (p95) |
|-------------------|-----------------|
| Consultas (GET)   | &lt; 500 ms     |
| Escrituras (POST/PUT/DELETE) | &lt; 1 s |
| Exportación de auditoría (CSV/PDF/Excel) | &lt; 30 s (hasta 10.000 registros) |

## 4. Límites de uso

- **Exportación de auditoría:** máximo 10.000 filas por solicitud (CSV, PDF o Excel).
- **Listado de auditoría (paginado):** máximo 200 elementos por página.
- **Rate limiting:** según plan; en caso de superarse, el API devolverá HTTP 429.

## 5. Exclusiones

No se consideran fallos de SLA:

- Indisponibilidad por mantenimiento anunciado (ventana indicada arriba).
- Causas de fuerza mayor (desastres naturales, ataques DDoS masivos, fallos de proveedores externos críticos).
- Uso indebido del API o violación de los términos de uso.
- Indisponibilidad de servicios de terceros (p. ej. OpenAI) que la plataforma consuma.

## 6. Notificación de incidentes

Los incidentes que afecten la disponibilidad se comunicarán por los canales definidos en el contrato o en la configuración de la cuenta (email, webhook, panel).

## 7. Revisión

Este SLA puede revisarse con una antelación mínima de 30 días. Las versiones se publican en este documento y se indica la fecha de última actualización.
