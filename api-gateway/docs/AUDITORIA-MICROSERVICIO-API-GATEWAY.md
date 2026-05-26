# AUDITORÍA DEL MICROSERVICIO — api-gateway

**Fecha:** 2025-03-03  
**Microservicio:** api-gateway  
**Tecnologías:** Spring Boot 3.4.6, Spring Cloud Gateway 2024.0.0, Reactor, Redis (opcional)

---

## 1. Estructura del proyecto

```
api-gateway/
├── pom.xml
├── docs/
│   └── AUDITORIA-MICROSERVICIO-API-GATEWAY.md
├── src/main/java/com/tomirapaccioni/botplatform/gateway/
│   ├── ApiGatewayApplication.java
│   ├── client/
│   │   ├── ApiKeyValidationClient.java        # Interfaz cliente validación API Key
│   │   └── ApiKeyValidationClientImpl.java   # Implementación con WebClient
│   ├── config/
│   │   ├── RateLimitRedisConfig.java
│   │   └── WebClientConfig.java
│   ├── dto/
│   │   └── ApiKeyValidationResult.java        # Resultado validación (userId, botId)
│   ├── filter/
│   │   ├── AuthResolutionGlobalFilter.java
│   │   └── RateLimitingGlobalFilter.java
│   ├── ratelimit/
│   │   └── RedisRateLimitService.java
│   └── util/
│       └── GatewayResponseUtils.java          # escapeJson, writeJsonError
├── src/main/resources/
│   └── application.properties
└── src/test/java/.../gateway/
    ├── ApiGatewayIntegrationTest.java
    ├── client/ApiKeyValidationClientImplTest.java
    ├── dto/ApiKeyValidationResultTest.java
    ├── filter/AuthResolutionGlobalFilterTest.java
    ├── filter/RateLimitingGlobalFilterTest.java
    ├── ratelimit/RedisRateLimitServiceTest.java
    └── util/GatewayResponseUtilsTest.java
```

---

## 2. Capas actuales

| Capa        | Ubicación        | Componentes |
|------------|------------------|-------------|
| **Config** | `config/`        | `RateLimitRedisConfig`, `WebClientConfig` |
| **Filter** | `filter/`        | `RateLimitingGlobalFilter`, `AuthResolutionGlobalFilter` |
| **Service**| `ratelimit/`     | `RedisRateLimitService` |
| **Main**   | raíz             | `ApiGatewayApplication` |

**No existen en este microservicio (por naturaleza de API Gateway):**
- **Controller:** El gateway no expone REST propio; enruta y aplica filtros.
- **Repository:** No hay persistencia propia (Redis es infraestructura para rate limit).
- **Client:** La llamada a api-key-service está **dentro** de `AuthResolutionGlobalFilter` (WebClient inyectado en el filtro).
- **DTO / Mapper:** No hay modelos de dominio ni DTOs; solo construcción de cuerpos JSON en los filtros.

---

## 3. Responsabilidades de cada clase

| Clase | Responsabilidad declarada | Comentario |
|-------|----------------------------|------------|
| **ApiGatewayApplication** | Arranque; excluir auto-config de Redis | Correcto. |
| **RateLimitRedisConfig** | Crear `ReactiveRedisConnectionFactory` y `ReactiveStringRedisTemplate` si `app.rate-limit.use-redis=true` | Correcto. |
| **WebClientConfig** | Bean `WebClient` con límite de buffer | Correcto; no define base URL (se usa URI completo en el filtro). |
| **RedisRateLimitService** | Comprobar e incrementar rate limit en Redis (ventana 60 s) | Correcto; lógica acotada. |
| **RateLimitingGlobalFilter** | Rate limit por ruta (login/register, bot/message); Redis o in-memory; respuesta 429 | Mezcla: orquestación, resolución de clave, decisión Redis vs in-memory, construcción de respuesta JSON y escape. |
| **AuthResolutionGlobalFilter** | Añadir X-Internal-Key; si hay X-API-Key, validar con api-key-service y añadir X-User-Id, X-Bot-Id; respuesta 401 | Mezcla: orquestación, llamada HTTP a api-key-service, parseo de respuesta, construcción de request mutado, construcción de respuesta JSON y escape. |

---

## 4. Problemas de arquitectura detectados

1. **Lógica de negocio e infraestructura dentro de filtros**  
   Los filtros no se limitan a “HTTP y orquestación”; contienen construcción de claves, escape JSON, construcción de respuestas de error y (en Auth) la llamada al api-key-service. Esto dificulta testing y reutilización.

2. **Ausencia de capa “client”**  
   La validación de API Key (POST a api-key-service) está embebida en `AuthResolutionGlobalFilter`. Debería existir un **client** (por ejemplo `ApiKeyValidationClient`) que reciba la API Key y devuelva userId/botId, dejando al filtro solo orquestar y mutar el request.

3. **Código duplicado entre filtros**  
   - `escapeJson(String s)` está duplicado en `RateLimitingGlobalFilter` y `AuthResolutionGlobalFilter`.  
   - Construcción de respuesta JSON de error (status + body + write) se repite en ambos (429 vs 401). Debería existir un helper o util compartido.

4. **Inyección de dependencia poco clara**  
   `RateLimitingGlobalFilter` usa `@Autowired(required = false)` para `RedisRateLimitService`. Funciona pero no es ideal para testabilidad ni para dejar explícita la dependencia opcional (mejor constructor con `Optional<RedisRateLimitService>` o interfaz + implementación nula).

5. **Estructura de paquetes**  
   No hay paquete `client`, `dto`, `util` ni `exception`. Para un gateway pequeño está aceptable, pero un `util` para escape y construcción de respuestas de error mejoraría claridad y tests.

---

## 5. Violaciones de arquitectura limpia

- **Regla de dependencia:** Los filtros dependen de implementaciones concretas (e.g. `RedisRateLimitService`) y de detalles de infraestructura (construcción de `DataBuffer`, cabeceras, JSON como String). La “lógica” (qué clave usar, qué mensaje devolver) debería poder probarse sin ServerWebExchange.
- **Single Responsibility:**  
  - `RateLimitingGlobalFilter`: resolución de clave + decisión de ruta + rate limit (Redis/in-memory) + respuesta 429.  
  - `AuthResolutionGlobalFilter`: decisión de flujo + llamada HTTP + parseo + mutación de request + respuesta 401.  
  Cada uno hace demasiado en una sola clase.
- **Testabilidad:** No hay interfaces para “rate limit checker” ni “api key validator”; los tests tendrían que mockear clases concretas y ServerWebExchange, lo cual es más costoso que mockear interfaces de aplicación.

---

## 6. Lógica mal ubicada

- **En filtros (debería estar en service/util):**  
  - Resolución de clave de rate limit (por path, IP, X-Forwarded-For, X-API-Key) → podría estar en un `RateLimitKeyResolver` o dentro de un servicio de “rate limit policy”.  
  - `escapeJson` y construcción del cuerpo `{"error":"...","message":"..."}` → en un `GatewayResponseHelper` o `JsonErrorResponseUtil`.  
  - Parseo del body de validación de API Key (extraer userId, botId) → en el client o en un DTO/mapper.

- **En AuthResolutionGlobalFilter:**  
  La llamada `webClient.post()...bodyToMono(Map.class)` y el mapeo de `userId`/`botId` es lógica de “cliente externo”; debe vivir en un componente tipo `ApiKeyValidationClient`.

---

## 7. Métodos demasiado grandes o complejos

- **AuthResolutionGlobalFilter.validateApiKeyAndContinue**  
  ~45 líneas: construcción del request, llamada WebClient, manejo de status 4xx/5xx, timeout, flatMap con mutación del exchange y encadenamiento. Conviene extraer:  
  - Llamada al servicio (client) que devuelve `Mono<ApiKeyValidationResult>`.  
  - Método que, dado el result, construye el `ServerWebExchange` mutado (añadir headers).  
  Así el filtro solo orquesta: “si hay apiKey → llamar client → si ok, mutar y continuar; si error, 401”.

- **RateLimitingGlobalFilter.checkAllow**  
  Menor complejidad, pero mezcla Redis vs in-memory, fallback y construcción de respuesta. Extraer la “decisión” (allowed/denied) y la “respuesta 429” en métodos o servicios más pequeños mejora legibilidad y tests.

---

## 8. Código duplicado

- **escapeJson(String):** idéntico en ambos filtros. Solución: clase de utilidad estática, por ejemplo `GatewayResponseUtils.escapeJson(s)`.
- **Respuesta JSON de error:** ambos filtros hacen `setStatusCode`, `setContentType(APPLICATION_JSON)`, construyen un String `{"error":"...","message":"..."}` y escriben con `exchange.getResponse().writeWith(...)`. Solución: método común, por ejemplo `GatewayResponseUtils.writeJsonError(exchange, status, errorCode, message)`.

---

## 9. Problemas de mantenibilidad o testabilidad

- **Sin tests:** Cero cobertura; cualquier refactor puede romper comportamiento.
- **Dependencias opcionales:** `RedisRateLimitService` opcional con `@Autowired(required = false)` hace que los tests tengan que simular “con Redis” y “sin Redis” con mocks; un diseño con interfaz `RateLimitChecker` y dos implementaciones (Redis e in-memory) permitiría inyectar siempre una implementación (incluso “no-op” en tests) y simplificaría casos.
- **Construcción manual de JSON:** Strings concatenados para JSON son frágiles (ej. mensajes con `"` o `\`). Un helper que reciba código de error y mensaje y escapen correctamente reduce bugs.
- **Métodos estáticos privados (escapeJson, maskKey):** Son fáciles de testear si se extraen a una clase util pública (o package-private) y se testean allí; si se quedan privados, se puede usar `ReflectionTestUtils` o testear vía filtro (más pesado).

---

## 10. Dependencias innecesarias

- **pom.xml:** No se detectan dependencias claramente innecesarias. `spring-boot-starter-data-redis-reactive` solo se usa cuando Redis está habilitado; `spring-boot-starter-test` está en scope test. No hay JaCoCo ni plugin de cobertura; se recomienda añadirlos para objetivo 80–90% cobertura.

---

## Resumen ejecutivo

- El microservicio es un **API Gateway** (Spring Cloud Gateway) con dos filtros globales (rate limiting y resolución de auth/API Key) y un servicio de rate limit con Redis. No tiene controllers ni repositorios por diseño.
- **Principales problemas:** lógica y construcción de respuestas dentro de filtros, código duplicado (escapeJson, respuesta JSON), ausencia de capa client para api-key-service, inyección opcional poco clara y **ausencia total de tests**.
- **Refactors recomendados (sin romper contratos):** extraer utilidades (escapeJson, writeJsonError), extraer client de validación de API Key, opcionalmente extraer resolución de clave de rate limit y uso de interfaz para rate limit; añadir tests unitarios para servicios/util y tests de integración para filtros/endpoints críticos.

---

# REFACTORS REALIZADOS

1. **GatewayResponseUtils** (nuevo `util/`): centraliza `escapeJson(String)` y `writeJsonError(ServerWebExchange, HttpStatus, String, String)` para evitar duplicación y facilitar tests.
2. **ApiKeyValidationClient** (interfaz) y **ApiKeyValidationClientImpl**: la llamada HTTP a api-key-service y el mapeo del body a `ApiKeyValidationResult` se movieron del filtro al client. El filtro solo orquesta y muta el request.
3. **ApiKeyValidationResult** (nuevo `dto/`): DTO inmutable con `userId`, `botId` y helpers `hasUserId()`, `hasBotId()`.
4. **AuthResolutionGlobalFilter**: ahora inyecta `ApiKeyValidationClient`, delega la validación al client, usa `GatewayResponseUtils.writeJsonError` para 401 y extrae `mutateRequestWithAuthHeaders(exchange, result)` para claridad.
5. **RateLimitingGlobalFilter**: usa `GatewayResponseUtils.writeJsonError` para 429; `resolveKey` y `allowRequestInMemory` dejados package-private para tests; `maskKey` estático para poder testearlo.
6. **pom.xml**: añadidos JaCoCo (reporte de cobertura), `reactor-test` y `wiremock-standalone` para tests.
7. **Tests**: añadidos tests unitarios para `GatewayResponseUtils`, `ApiKeyValidationResult`, `RedisRateLimitService`, `ApiKeyValidationClientImpl` (mapToResult vía ReflectionTestUtils y validate cuando URL no configurada), `RateLimitingGlobalFilter` (resolveKey, allowRequestInMemory, maskKey, filter con/sin Redis y fallback), `AuthResolutionGlobalFilter` (con/sin API Key, validación OK/error, URL no configurada), más un test de integración que arranca el contexto y comprueba actuator y ruta desconocida.

---

# COBERTURA ESTIMADA

- **GatewayResponseUtils:** escapeJson y writeJsonError cubiertos (casos felices, null, escape).
- **ApiKeyValidationResult:** builder, hasUserId, hasBotId.
- **RedisRateLimitService:** limit ≤ 0, allow dentro del límite, por encima del límite, prefijo de clave.
- **ApiKeyValidationClientImpl:** mapToResult (vía reflexión) con distintos bodies; validate cuando URL vacía.
- **RateLimitingGlobalFilter:** resolveKey (todas las ramas), allowRequestInMemory, maskKey, filter sin límite, login dentro/por encima del límite, con Redis allow/deny, fallback Redis→in-memory.
- **AuthResolutionGlobalFilter:** sin API Key, con API Key y validación OK/error, URL no configurada, solo userId.
- **Integración:** arranque del gateway, health, ruta desconocida.

**Objetivo:** cobertura de líneas > 80%, idealmente > 90%. Ejecutar `mvn test jacoco:report` y revisar `target/site/jacoco/index.html`.

---

# RECOMENDACIONES ADICIONALES

1. **Rate limit:** valorar una interfaz `RateLimitChecker` con implementaciones Redis e in-memory e inyectar siempre una (p. ej. en tests una no-op o in-memory) para evitar `@Autowired(required = false)` y simplificar tests.
2. **Resolución de clave:** extraer `resolveKey` a un componente `RateLimitKeyResolver` inyectable para testear la lógica de clave sin depender del filtro.
3. **API Key client:** considerar reintentos o circuit breaker (Resilience4j) en `ApiKeyValidationClientImpl` para mayor resiliencia ante fallos del api-key-service.
4. **Validación de entrada:** si en el futuro se aceptan más parámetros desde el request, valorar beans de validación (p. ej. Validator) en el gateway.
5. **Métricas:** exponer métricas de rate limit (contadores por ruta/clave) y de validación de API Key (éxito/fallo) para observabilidad.

---

# RESULTADO FINAL

| Entregable | Estado |
|------------|--------|
| Documento auditoría técnica | `docs/AUDITORIA-MICROSERVICIO-API-GATEWAY.md` |
| Lista de refactors realizados | Incluida en este documento (sección REFACTORS REALIZADOS) |
| Código refactorizado | `util/`, `client/`, `dto/`, filtros actualizados |
| Tests creados | 7 clases de test (util, dto, client, ratelimit, 2 filtros, integración) |
| Cobertura estimada | Objetivo 80–90%; ejecutar `mvn test` y revisar reporte JaCoCo |
| Recomendaciones adicionales | Incluidas arriba |

**Compatibilidad:** No se ha cambiado ningún contrato de endpoint ni cabecera; el gateway sigue enrutando igual y los filtros mantienen el mismo comportamiento (rate limit por ruta, X-Internal-Key, validación de X-API-Key con api-key-service).
