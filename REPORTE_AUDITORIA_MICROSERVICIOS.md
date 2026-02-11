# Reporte de Auditoría – Arquitectura de Microservicios
## Bot Platform – Java / Spring Boot

**Fecha:** 10 de febrero de 2026  
**Alcance:** identity-service, notification-service, payment-service, subscription-service, api-key-service, bot-catalog-service, bot-runtime-service.

---

## 1. Resumen ejecutivo

El proyecto implementa **7 microservicios** independientes (sin padre Maven multi-módulo), con una arquitectura alineada a **DDD y puertos/adaptadores**. La separación por bounded context está bien planteada y la comunicación entre servicios usa **RestTemplate** con URLs configurables y header **X-Internal-Key** para llamadas internas. Hay puntos fuertes en estructura de paquetes, uso de DTOs en APIs y validación con Bean Validation; los principales gaps están en **configuración externalizada (secretos)**, **manejo global de excepciones**, **seguridad del notification-service**, **RestTemplate sin timeouts/resiliencia** y **falta de variables de entorno** en properties.

---

## 2. Qué está bien implementado

### 2.1 Arquitectura y organización

- **Separación por bounded context:** identity, subscription, payment, bot-catalog, api-key, notification y bot-runtime están bien delimitados y con responsabilidades claras.
- **Estructura de paquetes:** En todos los servicios se respeta una organización tipo **DDD/hexagonal:**
  - `application/` (servicios de aplicación, DTOs, puertos)
  - `domain/` (entidades, value objects, enums)
  - `infrastructure/` (persistencia, integración, seguridad)
  - `controller/`, `config/`
- **Controllers delgados:** Los controllers delegan en servicios de aplicación y no contienen lógica de negocio.
- **Uso de DTOs en APIs:** Se usan DTOs para entrada/salida (AuthResponseDTO, BotRequestDTO, SubscriptionActivatedRequest, etc.) y las entidades JPA no se exponen directamente en los controllers públicos.
- **Validación:** Uso correcto de `@Valid` y anotaciones de Bean Validation en requests (identity, notification, bot-runtime).
- **Inyección de dependencias:** Uso consistente de constructor (`@RequiredArgsConstructor`) y `@Component`/`@Service`; no hay anotaciones obsoletas ni mezcla de estilos.
- **Comunicación entre servicios:** Clientes HTTP en `infrastructure/integration` (o equivalente), con URLs y clave interna configurables vía `@Value`; uso de **X-Internal-Key** en endpoints internos (identity, subscription, payment, bot-catalog, api-key, bot-runtime).
- **Autenticación interna:** Filtros `InternalKeyAuthenticationFilter` y validación manual de X-Internal-Key en controllers internos; en subscription y bot-runtime se combina con **X-User-Id** para establecer el usuario en el SecurityContext.
- **Puertos:** identity-service define el puerto `TokenProvider` en la capa de aplicación; la implementación está en infrastructure.
- **Documentación API:** SpringDoc OpenAPI en varios servicios (subscription, payment, identity, bot-catalog, api-key).
- **CORS:** Configuración por lista de orígenes en properties (`app.cors.allowed-origins`) en los servicios que exponen API web.

### 2.2 Configuración

- **Puertos distintos por servicio:** 8081 (identity), 8082 (notification), 8083 (payment), 8084 (subscription), 8085 (api-key), 8086 (bot-catalog), 8087 (bot-runtime); evita conflictos en local.
- **Nombres de aplicación:** `spring.application.name` definido en cada servicio.
- **Perfiles implícitos:** Uso de H2 en memoria y `ddl-auto=create-drop`/`update` coherente con desarrollo.

### 2.3 Dominio y persistencia

- **Entidades JPA:** Uso correcto de `@Entity`, `@Table`, índices donde aplica (users.email, subscriptions, usage).
- **Dominio en bot-runtime:** Separación clara entre dominio (conversation, intent, action, subscription como modelo local) e integración con bot-catalog y subscription vía clientes HTTP.

### 2.4 Flujo de negocio

- **BotOrchestrator:** Orquesta de forma clara: validación de bot activo, suscripción activa, ownership, límites de bots/mensajes, contexto, intención, acción y registro de uso.
- **Subscription-service:** Centraliza suscripciones, uso y notificaciones (vía IdentityClient y NotificationClient); recibe callbacks de payment (on-payment-approved/on-payment-failed) y create-initial.

---

## 3. Qué está mal implementado

### 3.1 Seguridad y secretos

- **JWT secret en properties:** En todos los servicios que usan JWT, `jwt.secret` está fijado en `application.properties` (mismo valor en todos). En producción esto es inaceptable; debe salir de variable de entorno o gestor de secretos.
- **notification-service sin autenticación:** No usa Spring Security; los endpoints `/api/notifications/*` están abiertos. La propiedad `app.notification.internal-key` existe en `application.properties` pero **no se usa en ningún código**; cualquier cliente puede enviar emails si conoce la URL.
- **Endpoints internos con key vacía:** Cuando `app.internal.key` está vacío, la lógica actual hace `return true` en `isValidInternalKey`/`isValidKey`, es decir, **acepta cualquier petición** (incluidas sin header). Esto es razonable solo en desarrollo; en producción debe ser obligatorio configurar la clave y rechazar si falta o no coincide.

### 3.2 Configuración externalizada

- **Sin variables de entorno:** No hay uso de placeholders tipo `${JWT_SECRET}` o `${DB_PASSWORD}` en los properties. URLs de servicios, secretos JWT, claves internas, OpenAI, Mercado Pago y SMTP están en valores por defecto en el repo; para entornos reales es imprescindible externalizar.

### 3.3 Manejo de excepciones

- **No existe @ControllerAdvice / @RestControllerAdvice** en ningún microservicio. Las excepciones se manejan en cada controller con try/catch y respuestas ad hoc (Map.of("error", ...)), lo que genera:
  - Código repetitivo.
  - Posibles fugas de mensajes internos al cliente.
  - Códigos HTTP y formatos de error no unificados.

### 3.4 Comunicación HTTP

- **RestTemplate sin configuración:** Se usa `new RestTemplate()` sin timeouts (connect/read). Una llamada lenta o colgada a otro microservicio puede bloquear hilos y propagar fallos.
- **NotificationClient no envía X-Internal-Key:** subscription-service llama a notification-service sin header de autenticación; aunque notification no lo valide hoy, el diseño queda inconsistente y abierto.

### 3.5 Pequeños fallos de diseño

- **identity-service:** `/api/internal/users/**` está en `permitAll()` en SecurityConfig; la protección real es solo la validación manual de X-Internal-Key en el controller. Si en el futuro se añade un filtro antes del controller, podría haber confusión; es preferible que las rutas internas exijan un rol o mecanismo reconocido por Security.
- **SubscriptionController.recordMessage:** Resolución de `userId` mezcla query param, body y SecurityContext; si se envía `userId` en query/body sin validar que coincida con el principal, podría registrarse uso por otro usuario (depende de quién llame; bot-runtime envía X-User-Id y el filtro establece el principal, por lo que en la práctica el riesgo es bajo si solo bot-runtime llama, pero la semántica es confusa).

---

## 4. Qué es mejorable

### 4.1 Arquitectura y organización

- **Pom raíz / BOM:** No hay un `pom.xml` padre que unifique versiones de Spring Boot, Lombok, springdoc, etc. Cada servicio declara su parent y dependencias por separado; una BOM o padre multi-módulo facilitaría upgrades y consistencia.
- **Contratos entre servicios:** BotCatalogClient y SubscriptionClient usan clases de dominio del propio bot-runtime (Bot, BotConfig, Subscription) para deserializar respuestas. Funciona si los JSON coinciden, pero es frágil ante cambios en bot-catalog o subscription. Sería más robusto definir DTOs de contrato en un módulo compartido o al menos en el consumidor con nombres estables.

### 4.2 Configuración

- **application.yml:** Uso de `application.properties` en todos los servicios; para configuraciones más anidadas (listas, perfiles), `application.yml` suele ser más legible.
- **Perfiles:** No hay perfiles explícitos (`application-dev.properties`, `application-prod.properties`); todo está en un solo archivo con comentarios. Perfiles por entorno mejorarían claridad y seguridad.

### 4.3 Resiliencia y observabilidad

- **RestTemplate:** Sin circuit breaker, retry ni timeouts; un fallo o lentitud de un servicio impacta directamente al llamador.
- **Logs:** Hay buen uso de SLF4J; podría estandarizarse formato (por ejemplo MDC con traceId) para correlación entre servicios.
- **Health:** bot-runtime expone `/api/bot/health`; no se ve un uso sistemático de Spring Boot Actuator con health por dependencias (BD, llamadas a otros servicios).

### 4.4 Código

- **IdentityClient (subscription):** Devuelve `UserInfo` con campos públicos y asignación manual desde `Map`; un DTO tipado y deserialización con Jackson sería más seguro y claro.
- **Duplicación de filtros/seguridad:** Varios servicios replican InternalKeyAuthenticationFilter, JwtAuthenticationFilter, SecurityUtils, JwtValidator; un artefacto común (jar) reduciría duplicación y garantizaría el mismo comportamiento.
- **SubscriptionController.getActive:** Si el servicio no encuentra suscripción activa devuelve 404; para el caso “usuario sin suscripción” podría ser más claro un 200 con cuerpo vacío o un código de negocio, según convención del frontend.

---

## 5. Qué es crítico corregir

1. **Externalizar secretos y configuración sensible**
   - JWT secret, claves internas, OpenAI API key, Mercado Pago, SMTP: no deben estar en properties con valor por defecto en el repositorio.
   - Usar variables de entorno o un gestor de secretos y referenciarlas en properties (ej. `jwt.secret=${JWT_SECRET}`).

2. **Proteger notification-service**
   - Añadir Spring Security y validar un header (por ejemplo X-Internal-Key) o un token de servicio en `/api/notifications/*`; conectar con `app.notification.internal-key` (o equivalente) y que NotificationClient envíe ese header.

3. **Manejo global de excepciones**
   - Implementar `@RestControllerAdvice` en cada servicio (o en un módulo común) para:
     - Traducir excepciones de negocio a códigos HTTP y cuerpos de error unificados.
     - Evitar exponer mensajes internos en producción.
     - Reducir duplicación de try/catch en controllers.

4. **RestTemplate con timeouts y resiliencia**
   - Configurar connect/read timeouts en el bean RestTemplate.
   - Valorar Resilience4j (circuit breaker, retry) en las llamadas a otros microservicios y a OpenAI/Mercado Pago.

5. **Política clara de X-Internal-Key en producción**
   - En producción, `app.internal.key` no debe estar vacío; si está vacío o no coincide, rechazar con 401 y no aceptar la petición.

---

## 6. Validación técnica

### 6.1 Compilación

- **Maven:** No hay wrapper (`mvnw`) en el repositorio; la compilación se asume con Maven instalado (`mvn compile`). En la auditoría no se ejecutó Maven (no disponible en el entorno); la existencia de `target/` con `.class` en varios servicios indica que el proyecto ha compilado correctamente en otro entorno (p. ej. IDE).
- **Recomendación:** Añadir Maven Wrapper para que cualquier desarrollador pueda compilar con `./mvnw compile` sin instalar Maven.

### 6.2 Entrypoints (@SpringBootApplication)

| Servicio              | Clase principal                          | Puerto |
|-----------------------|------------------------------------------|--------|
| identity-service      | IdentityServiceApplication               | 8081   |
| notification-service  | NotificationServiceApplication           | 8082   |
| payment-service       | PaymentServiceApplication                | 8083   |
| subscription-service  | SubscriptionServiceApplication           | 8084   |
| api-key-service       | ApiKeyServiceApplication                 | 8085   |
| bot-catalog-service   | BotCatalogServiceApplication             | 8086   |
| bot-runtime-service   | BotRuntimeServiceApplication             | 8087   |

### 6.3 Orden de arranque sugerido

Por dependencias entre servicios:

1. **identity-service** (8081) – no depende de otros para arrancar.
2. **notification-service** (8082) – no depende de otros.
3. **api-key-service** (8085).
4. **bot-catalog-service** (8086).
5. **subscription-service** (8084) – usa identity y notification (opcionales al arranque).
6. **payment-service** (8083) – usa identity y subscription (opcionales al arranque).
7. **bot-runtime-service** (8087) – usa bot-catalog y subscription; debe arrancar después.

Todos pueden levantarse en paralelo si las URLs de los demás están configuradas; los clientes comprueban `isConfigured()` o equivalentes y degradan si el servicio no está disponible.

### 6.4 Comunicación entre microservicios

- **subscription-service → identity-service:** `IdentityClient.getUserById` (GET /api/internal/users/{id}), X-Internal-Key.
- **subscription-service → notification-service:** `NotificationClient` (POST /api/notifications/subscription-activated, payment-failed, message-limit); **sin X-Internal-Key**.
- **payment-service → identity-service:** para obtener datos de usuario (p. ej. /api/auth/me con JWT según documentación).
- **payment-service → subscription-service:** `SubscriptionClient.onPaymentApproved`, `onPaymentFailed` (POST /api/internal/on-payment-*), X-Internal-Key.
- **bot-runtime-service → bot-catalog-service:** `BotCatalogClient` (GET /api/internal/bots/{id}, .../active, .../config, .../by-user/{userId}), X-Internal-Key.
- **bot-runtime-service → subscription-service:** `SubscriptionClient` (GET active, can-create-bot, can-process-message, usage; POST record-message), X-Internal-Key y X-User-Id.

Posibles errores en runtime si las URLs están mal configuradas o un servicio no está levantado: los clientes devuelven Optional.empty(), false o null y el orquestador puede devolver errores de negocio (“Bot no disponible”, “No tienes suscripción activa”, etc.), lo cual es aceptable; el punto crítico es no tener timeouts para evitar bloqueos indefinidos.

---

## 7. Recomendaciones de nivel senior

### 7.1 Arquitectura

- Introducir un **API Gateway** (Spring Cloud Gateway, Kong, etc.) como único punto de entrada para el frontend; el gateway enruta por path a cada microservicio y puede validar JWT/API Key una vez e inyectar headers (X-User-Id, X-Internal-Key) a los servicios internos.
- Valorar **eventos asíncronos** (RabbitMQ/Kafka) para “suscripción activada”, “pago fallido”, “límite alcanzado”; notification-service y subscription-service podrían consumir eventos en lugar de ser llamados por HTTP síncrono, mejorando desacoplamiento y resiliencia.
- Definir **contratos de API** (OpenAPI) por servicio y generar clientes o al menos DTOs a partir de ellos para reducir desalineación entre consumidor y proveedor.

### 7.2 Configuración

- Usar **Spring Cloud Config** o variables de entorno + `application-{profile}.yml` para mantener secretos fuera del código y distintos valores por entorno.
- Perfiles: `dev` (H2, internal key vacía, CORS amplio), `prod` (PostgreSQL, internal key obligatoria, CORS restringido, timeouts y circuit breaker activos).

### 7.3 Robustez

- **RestTemplate:** Bean único con `RestTemplateBuilder` o `ClientHttpRequestFactory` con connect/read timeout (ej. 5s / 10s).
- **Resilience4j:** Circuit breaker en BotCatalogClient, SubscriptionClient, IdentityClient, OpenAIClient; retry con backoff para llamadas idempotentes; fallback donde tenga sentido (ej. “servicio no disponible” en lugar de 500).
- **Idempotencia:** En `on-payment-approved` y `recordMessage`, valorar claves de idempotencia (p. ej. externalPaymentId o requestId) para evitar duplicados si hay reintentos.

### 7.4 Seguridad

- **notification-service:** Añadir Spring Security; filtro que exija X-Internal-Key (o token de servicio) en `/api/notifications/**`; mismo valor que `app.notification.internal-key` y que envíe NotificationClient.
- **identity /api/internal/users:** Mantener validación de X-Internal-Key en controller; en producción no dejar `app.internal.key` vacío.
- **CORS:** En producción restringir `app.cors.allowed-origins` a los dominios del frontend reales.

### 7.5 Código

- **GlobalExceptionHandler** por servicio (o compartido):

```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(new ErrorResponse("BAD_REQUEST", e.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception e) {
        log.error("Unhandled error", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("INTERNAL_ERROR", "Error interno del servidor"));
    }
}
```

- **RestTemplate con timeouts:**

```java
@Bean
public RestTemplate restTemplate(RestTemplateBuilder builder) {
    return builder
            .setConnectTimeout(Duration.ofSeconds(5))
            .setReadTimeout(Duration.ofSeconds(10))
            .build();
}
```

- **Variables de entorno en properties:**

```properties
jwt.secret=${JWT_SECRET:}
app.internal.key=${INTERNAL_KEY:}
app.identity.url=${IDENTITY_SERVICE_URL:http://localhost:8081}
```

Así en producción se inyectan las variables y en desarrollo puede usarse el valor por defecto o dejar vacío donde sea aceptable.

---

## 8. Cómo dejar el sistema en estado profesional

1. **Inmediato (crítico)**  
   - Externalizar JWT secret, internal keys, OpenAI, Mercado Pago y SMTP (variables de entorno o secret manager).  
   - Añadir protección a notification-service (Spring Security + X-Internal-Key) y que NotificationClient envíe el header.  
   - Configurar timeouts en todos los RestTemplate.  
   - Añadir @RestControllerAdvice en al menos identity, subscription, payment y bot-runtime con formato de error unificado.

2. **Corto plazo**  
   - Introducir Resilience4j (circuit breaker + retry) en los clientes HTTP.  
   - Maven Wrapper y, si es posible, un pom padre o BOM para versiones.  
   - Perfiles `dev` / `prod` y documentar variables de entorno necesarias en un README o en ANALISIS_Y_ARQUITECTURA_MICROSERVICIOS.md.

3. **Medio plazo**  
   - API Gateway como único punto de entrada.  
   - Contratos OpenAPI estables y, donde aplique, DTOs de integración desacoplados de las entidades de dominio.  
   - Health checks (Actuator) que incluyan dependencias críticas (BD, servicios llamados).

4. **Opcional / largo plazo**  
   - Eventos asíncronos para notificaciones y actualizaciones de suscripción.  
   - Módulo común de seguridad (filtros, JwtValidator, SecurityUtils) para evitar duplicación entre servicios.

Con esto el sistema queda alineado con buenas prácticas de microservicios, más seguro, más resiliente y más fácil de operar en distintos entornos.

---

## 9. Archivos generados en esta auditoría

- **`REPORTE_AUDITORIA_MICROSERVICIOS.md`** (este archivo): reporte completo.
- **`scripts/start-all-services.sh`**: script para levantar los 7 microservicios en background (requiere Maven en el PATH).
- **`docs/MEJORAS_CODIGO_EJEMPLOS.md`**: ejemplos de código listos para aplicar (GlobalExceptionHandler, RestTemplate con timeouts, variables de entorno, protección de notification-service con X-Internal-Key).
