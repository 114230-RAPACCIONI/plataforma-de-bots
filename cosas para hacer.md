Lo que ya está implementado
Fase	Hecho
1. Seguridad crítica	Rutas /api/internal/validate y /api/internal/bots/** quitadas del gateway. Solo el gateway valida API Key y bot-runtime llama directo a bot-catalog.
2. Hardening	Con perfil prod, el arranque falla si faltan JWT_SECRET o INTERNAL_KEY. Rate limiting en login, register y /api/bot/message.
3. Resiliencia	Circuit breaker (Resilience4j) en bot-runtime hacia bot-catalog y subscription. Timeouts configurables en RestTemplate.
4. Observabilidad	Trace/correlation ID desde gateway, logs con traceId, userId, botId en MDC (y filtro de userId desde JWT).
Qué puede seguir (en orden sugerido)
Corto plazo (antes de producción)
Probar en conjunto
Levantar todo con mvn install + Docker (o los servicios a mano) y probar: registro → login → crear bot → mensaje con API Key → flujo de pago. Confirmar que no hay 404/500 por los cambios.
Checklist de despliegue
Revisar el README de producción: JWT_SECRET, INTERNAL_KEY, PostgreSQL, CORS, Mercado Pago, OpenAI, SMTP. Tener un .env.example o doc con todas las variables.
Front en Docker (opcional)
Si en el README se menciona “Dashboard en Docker”: añadir el build del front (Angular) + nginx al docker-compose para un solo comando de arranque.
Medio plazo (mejoras importantes de la auditoría)
Tests de integración
Un test (o suite) que recorra: registro → login → crear bot → enviar mensaje vía gateway y compruebe que los endpoints internos no sean accesibles desde fuera.
Circuit breaker en otros clientes
Aplicar el mismo patrón (Resilience4j) en payment → subscription, identity → notification/subscription, bot-catalog → subscription, donde haya llamadas HTTP entre servicios.
Observabilidad
Exponer métricas de circuit breaker (p. ej. Actuator + Resilience4j) y, si querés, un health agregado en el gateway que consulte a los backends.
Más adelante (innovación / producto)
RAG o “conocimiento propio”
Un bot que use documentos/FAQs (embedding + búsqueda) para respuestas más precisas.
Un canal conversacional
Integrar al menos un canal (WhatsApp o webchat) además de la API.
Builder visual / flujos
Definir flujos (respuestas, condiciones) sin código para acercarse a “no-code”.
Recomendación inmediata
Lo más útil ahora es:
Ejecutar un flujo completo a mano (registro, login, bot, mensaje, pago) para validar que todo sigue estable.
Dejar documentado en el README o en un “PREPRODUCCION.md” el checklist (secretos, BD, CORS, etc.) y el comando para levantar todo.
Si me decís si priorizás “dejar listo para producción”, “más tests” o “nueva funcionalidad (RAG/canal/builder)”, te propongo el siguiente paso concreto (incluidos archivos y cambios a tocar).
