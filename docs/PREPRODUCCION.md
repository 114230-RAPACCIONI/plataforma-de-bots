# Checklist de preproducción — Bot Platform

Antes de desplegar en un entorno de producción, verificar que **no** se usen valores por defecto de desarrollo. Este documento complementa `env.example` y `.env.docker.example`.

---

## 1. Secretos y claves

| Variable | Dónde | Comprobación |
|----------|--------|----------------|
| **JWT_SECRET** | identity-service y todos los que validan JWT (api-key, subscription, payment, bot-catalog, analytics) | Mínimo 256 bits. En perfil `prod`/`production`, el arranque puede fallar si falta o es el valor por defecto (logging-config). |
| **INTERNAL_KEY** | Gateway y todos los microservicios (identity, subscription, payment, api-key, bot-catalog, bot-runtime, webhook, audit, notification, knowledge) | En perfil **prod**, los endpoints `/api/internal/*` **rechazan** peticiones si `X-Internal-Key` está vacía o no coincide. Definir un valor fuerte y compartido. |
| **MERCADOPAGO_ACCESS_TOKEN** | payment-service | Token de Mercado Pago para crear preferencias y consultar pagos. |
| **MERCADOPAGO_WEBHOOK_SECRET** | payment-service | Secreto para validar la firma del webhook de Mercado Pago. En perfil `production`, el payment-service puede exigir que esté configurado. |
| **OPENAI_API_KEY** | bot-runtime-service, knowledge-service | API Key de OpenAI. Sin ella, el bot no puede procesar mensajes ni generar embeddings. |

---

## 2. CORS

- **CORS_ALLOWED_ORIGINS**: En producción debe contener solo los orígenes del frontend (ej. `https://app.tudominio.com`). No usar `*` ni dejar los valores de desarrollo (`http://localhost:4200` salvo que sea el entorno de staging).

---

## 3. Base de datos (PostgreSQL por servicio)

Cada microservicio con persistencia debe usar su propia base PostgreSQL en producción (no H2):

- **identity-service**, **subscription-service**, **api-key-service**, **bot-catalog-service**, **notification-service**, **webhook-service**, **audit-service**, **knowledge-service**: configurar `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATASOURCE_DRIVER=org.postgresql.Driver`.

---

## 4. JPA / DDL en producción

- **identity-service** (y el resto de servicios con JPA): en producción **no** usar `ddl-auto=create-drop` (borra datos al reiniciar). Usar `validate` o `update` según política del equipo.
  - **Recomendado:** `JPA_DDL_AUTO=validate` o perfil `prod` con `spring.jpa.hibernate.ddl-auto=validate` (identity-service incluye `application-prod.properties` con `validate`).
  - En tests se usa `create-drop` o H2 en memoria; eso es correcto solo en entorno de pruebas.

---

## 5. URLs de servicios (entorno Docker/Kubernetes)

En producción, las URLs entre servicios deben apuntar a los nombres de servicio o a los hosts reales, por ejemplo:

- `IDENTITY_SERVICE_URL`, `SUBSCRIPTION_SERVICE_URL`, `NOTIFICATION_SERVICE_URL`, `PAYMENT_SERVICE_URL`, `API_KEY_SERVICE_URL`, `BOT_CATALOG_SERVICE_URL`, `BOT_RUNTIME_SERVICE_URL`, `WEBHOOK_SERVICE_URL`, `AUDIT_SERVICE_URL`, `KNOWLEDGE_SERVICE_URL`, `ANALYTICS_SERVICE_URL`.

Ver `env.example` para la lista completa por servicio.

---

## 6. Endpoints internos y X-Internal-Key

En perfil **prod** o **production**:

- Las llamadas a `/api/internal/*` **deben** incluir el header `X-Internal-Key` con el mismo valor configurado en `INTERNAL_KEY`.
- Si `INTERNAL_KEY` está vacía o el header no coincide, los servicios responden **401 Unauthorized**.
- Servicios que exponen endpoints internos: identity, subscription, bot-catalog, api-key, webhook, audit, knowledge (y bot-runtime para `/api/internal/conversations`, payment para webhook de Mercado Pago con firma).
- **knowledge-service:** las rutas `/api/internal/**` están actualmente en `permitAll`; se recomienda añadir validación de `X-Internal-Key` en producción para alinearlas con el resto.

---

## 7. Resumen de comprobaciones

- [ ] `JWT_SECRET` definido y distinto del valor por defecto de desarrollo.
- [ ] `INTERNAL_KEY` definido y mismo valor en gateway y todos los microservicios.
- [ ] `MERCADOPAGO_ACCESS_TOKEN` y `MERCADOPAGO_WEBHOOK_SECRET` configurados en payment-service.
- [ ] `OPENAI_API_KEY` configurado en bot-runtime y knowledge (si se usa RAG).
- [ ] `CORS_ALLOWED_ORIGINS` restringido a los dominios del frontend de producción.
- [ ] PostgreSQL configurado por servicio (no H2 en prod).
- [ ] `JPA_DDL_AUTO=validate` (o perfil prod con `ddl-auto=validate`) en identity y servicios con JPA; **nunca** `create-drop` en producción.
- [ ] URLs de microservicios apuntando a los hosts/nombres de servicio correctos.
- [ ] Perfil `prod` o `production` activo en el arranque cuando corresponda.
