# Fase 1 — Validación auditoría vs código

**Fecha:** 2026-03-04  
**Referencia:** docs/AUDITORIA_TECNICA_FUNCIONAL.md

## Resumen

El código actual **coincide** con lo descrito en la auditoría. No se detectan diferencias que invaliden las conclusiones del documento.

## Puntos verificados

| Ámbito | Auditoría | Código actual | Estado |
|--------|-----------|----------------|--------|
| Estructura monorepo | 12 microservicios + api-gateway + logging-config | 14 módulos en pom.xml raíz | OK |
| API Gateway rutas | /api/auth/**, /api/subscriptions/**, etc. | application.properties con 14 rutas | OK |
| X-Internal-Key opcional en dev | Si app.internal.key vacío → acepta | InternalKeyValidator: `if (internalKey.isBlank()) return true` | OK |
| identity-service | Sin handler MethodArgumentNotValidException | GlobalExceptionHandler sin ese handler | OK |
| audit-service | Solo IllegalArgumentException en handler | GlobalExceptionHandler solo handleIllegalArgument | OK |
| RestTemplate / WebClient | RestTemplate en servicios; WebClient solo en gateway | Confirmado en clientes y gateway | OK |
| Docker | Un Dockerfile raíz, docker-compose sin PostgreSQL | Confirmado | OK |
| logging-config | Logback, correlation-id, JSON (docker) | logback-spring.xml, CorrelationIdFilter, ProductionSecretsValidator | OK |

## Diferencias menores (no funcionales)

- **ProductionSecretsValidator** ya existe en logging-config y valida JWT_SECRET e INTERNAL_KEY en arranque cuando el perfil es prod. La auditoría pide "lanzar error en startup"; ya está implementado. MERCADOPAGO_ACCESS_TOKEN se validará en payment-service en Fase 2.
- Algunos servicios usan **InternalKeyValidator** (audit, api-key, webhook, bot-catalog) y otros lógica inline (subscription) o filtros (notification, bot-runtime). Comportamiento equivalente; en Fase 2 se unifica la regla "prod → key obligatoria".

## Conclusión

No hay discrepancias que obliguen a corregir el documento de auditoría. Se procede con la implementación de las fases 2–9.
