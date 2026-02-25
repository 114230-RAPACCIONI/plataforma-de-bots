# Orden y objetivos – Microservicios (metodología arquitecto senior)

**Enfoque:** Un microservicio a la vez. No pasar al siguiente hasta dejar el actual sólido y con checklist Production Ready cubierto.

---

## Orden de migración (plan 4.1)

| # | Microservicio           | Estado        | Puerto |
|---|--------------------------|---------------|--------|
| 1 | **identity-service**    | ✅ Cerrado    | 8081   |
| 2 | **notification-service**| ⬅️ **SIGUIENTE** | 8082   |
| 3 | payment-service         | Pendiente     | 8083   |
| 4 | subscription-service    | Pendiente     | 8084   |
| 5 | api-key-service         | Pendiente     | 8085   |
| 6 | bot-catalog-service     | Pendiente     | 8086   |
| 7 | bot-runtime-service     | Pendiente     | 8087   |
| 8 | analytics-service       | Fase 2        | 8088   |

---

## Metodología por microservicio

Para **cada** microservicio hacer (en este orden):

1. **Análisis funcional**
   - Qué hace hoy (endpoints, flujos, integraciones).
   - Qué falta para un sistema real (obligatorio vs opcional).
   - Resumen: tiene / falta.

2. **Análisis técnico**
   - Capas, DTOs, validaciones, excepciones, seguridad, configuración, logs, tests.
   - Bugs o incoherencias (ej. rutas en authenticated que deben ser permitAll).
   - Detalles: encoding, redundancias, H2 en prod.

3. **Mejoras estructurales**
   - Correcciones inmediatas (sin nuevas funcionalidades).
   - Nuevos endpoints/flujos si aplica.
   - Seguridad y robustez (rate limiting, auditoría, etc.).

4. **Checklist “Production Ready”**
   - Funcionalidad, validaciones, seguridad, errores/logs, calidad, tests, configuración/despliegue.
   - Documentar en ANALISIS_*_MICROSERVICE.md del servicio.

5. **Implementación**
   - Seguir el orden sugerido del análisis (correcciones → nuevos flujos → rate limiting → tests → revisión).
   - Actualizar README y docs con endpoints y variables de entorno.

6. **Cierre**
   - Marcar ítems del checklist hechos.
   - Solo entonces pasar al **siguiente** microservicio de la tabla.

7. **Verificación de rutas:** Tras cerrar el micro, comprobar que lo que llama el dashboard (paths, métodos, query/body) coincida con el gateway y con los endpoints del microservicio.

---

## Estado actual

- **identity-service:** Análisis en `identity-service/ANALISIS_AUTH_MICROSERVICE.md`. Hecho: refresh permitAll, GlobalExceptionHandler, UnauthorizedException, logs login/register, validación contraseña registro, Forgot/Reset/Change password (backend + dashboard), documentación. Pendiente para “perfecto”: rate limiting, auditoría, logout con revocación, tests. **Dado por cerrado para seguir con notification.**

- **Siguiente:** **notification-service.** Crear `notification-service/ANALISIS_NOTIFICATION_MICROSERVICE.md` con análisis funcional + técnico + mejoras + checklist Production Ready, luego implementar en el mismo orden que identity.

---

## Ideas clave (del prompt original)

- **Un servicio a la vez:** no dispersar en 8 servicios; profundizar en uno hasta dejarlo production-ready.
- **Análisis antes de código:** entender qué tiene, qué falta y qué está mal antes de tocar.
- **Checklist explícito:** funcionalidad, validaciones, seguridad, errores/logs, calidad, tests, config.
- **Documentar:** README con endpoints y env; análisis en ANALISIS_*_MICROSERVICE.md.
- **Front + back:** si un flujo toca dashboard (ej. forgot password), cerrar ambos lados.
