# Logging Config - Bot Platform

Configuración centralizada de logging para todos los microservicios: Logback, correlation-id/trace-id, rotación, JSON para Docker/ELK/Loki.

---

## 1. Decisiones arquitectónicas

| Decisión | Motivo |
|----------|--------|
| **Un solo `logback-spring.xml` en un módulo compartido** | Evita duplicación y desvíos entre servicios; un cambio aplica a todos. |
| **Perfiles Spring (`!prod & !docker`, `prod`, `docker`)** | Dev: consola legible; Prod: archivo + rotación; Docker: solo stdout JSON para contenedores y agregadores. |
| **Rotación SizeAndTimeBased** | Diaria por fecha y por tamaño (100MB): evita archivos gigantes y facilita retención (ej. 30 días, 3GB cap). |
| **Correlation-id y trace-id en MDC** | Permite filtrar todos los logs de una misma petición; preparado para Micrometer Tracing/OpenTelemetry. |
| **Filtros de correlation-id por tipo de app** | Servlet: `CorrelationIdFilter`; Reactivo (Gateway): `CorrelationIdWebFilter`; registro vía autoconfiguración. |
| **Logstash JSON encoder** | Formato estándar para ELK/Loki; campos `@timestamp`, `level`, `logger`, `message`, `correlationId`, `traceId`, `service`. |
| **No incluir `base.xml` de Spring** | Usamos `defaults.xml` y definimos appenders/root a mano para evitar duplicados y tener control total. |

---

## 2. Seguridad: qué no loguear

- **Nunca**: contraseñas, tokens JWT completos, API keys, tarjetas, CVV, datos de pago completos.
- **Evitar**: cuerpos de petición que puedan contener PII o datos sensibles; en errores, no loguear el stack si puede filtrar rutas internas (en prod valorar reducir detalle).
- **Sí**: IDs opacos (userId, botId, correlationId), método y ruta (sin query con tokens), códigos HTTP, duración, mensajes de error genéricos.
- **Recomendación**: Si en el futuro se loguean requests/responses, usar máscaras (ej. `password=***`, `token=***`) o excluir campos por lista negra.

---

## 3. Uso en cada microservicio

1. **Dependencia** (ya añadida en todos los servicios):

```xml
<dependency>
    <groupId>com.tomirapaccioni.botplatform</groupId>
    <artifactId>logging-config</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

2. **Configuración** en `application.properties`:

```properties
logging.config=classpath:com/tomirapaccioni/botplatform/logging/logback-spring.xml
```

3. **Perfiles**:
   - Sin perfil / `dev`: consola con patrón legible, `com.tomirapaccioni` en DEBUG.
   - `prod`: consola + archivo con rotación (ruta por `logging.file.path` / `logging.file.name`).
   - `docker`: solo stdout en JSON (para contenedores y centralización). Activar con `SPRING_PROFILES_ACTIVE=docker`.

4. **Correlation-id**: El filtro (servlet o reactivo) se registra por autoconfiguración. Propaga `X-Correlation-Id` y `X-Trace-Id`; si no vienen en la petición, se generan. En servicios servlet aparecen en MDC y en cada línea de log.

---

## 4. Ejemplo de uso de @Slf4j

**Controlador** – entrada/salida sin datos sensibles (usar `LoggingUtils.maskEmail` del módulo `logging-config`):

```java
@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody LoginRequestDTO request) {
        log.info("Login attempt for email={}", LoggingUtils.maskEmail(request.getEmail()));
        AuthResponseDTO response = authService.login(request);
        log.info("Login successful for email={}", LoggingUtils.maskEmail(request.getEmail()));
        return ResponseEntity.ok(response);
    }
}
```

**Servicio** – operaciones y errores:

```java
@Slf4j
@Service
public class PaymentApplicationService {

    public CreatePreferenceResult createPreference(Long userId, ...) {
        log.debug("Creating payment preference for userId={}", userId);
        try {
            // ...
            log.info("Payment preference created, preferenceId={}", result.getPreferenceId());
            return result;
        } catch (ExternalApiException e) {
            log.error("External payment API error for userId={}: {}", userId, e.getMessage());
            throw e;
        }
    }
}
```

**GlobalExceptionHandler** – nivel y mensaje, stack solo en no-prod si se desea:

```java
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<...> handleUnauthorized(UnauthorizedException e) {
        log.warn("Unauthorized: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(...);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<...> handleGeneric(Exception e) {
        log.error("Unhandled error: {}", e.getMessage(), e);  // stack en dev; en prod valorar solo message
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(...);
    }
}
```

**Poner userId/botId en MDC** (opcional, para que salgan en JSON y en patrón):

```java
// Tras resolver el usuario (ej. en un filter o en el controlador)
MDC.put(LoggingConstants.MDC_USER_ID, String.valueOf(userId));
try {
    // ...
} finally {
    MDC.remove(LoggingConstants.MDC_USER_ID);
}
```

---

## 5. Qué loguear por tipo de servicio

### API Gateway
- **Sí**: ruta, método, downstream (servicio destino), código HTTP, latencia, fallo de validación de API Key (sin loguear la key).
- **Evitar**: cuerpo del request/response, cabeceras completas (Authorization, X-API-Key).
- **Nota**: En reactivo el MDC no se propaga por defecto; para tener correlation-id en cada línea en Gateway, usar Micrometer Tracing o loguear explícitamente el valor del exchange (ej. del atributo o cabecera).

### identity-service
- **Sí**: intentos de login (éxito/fallo) con email enmascarado, registro, verificación de email, cambio/restablecimiento de contraseña (acción, no el valor).
- **Nunca**: contraseñas, tokens JWT completos, tokens de reset en claro.
- **Recomendado**: Tras autenticar, poner `userId` en MDC para que aparezca en todos los logs de la petición.

### payment-service
- **Sí**: creación de preferencia (userId, preferenceId), webhooks recibidos (tipo, id externo, resultado), fallos de integración con Mercado Pago (sin datos de pago).
- **Nunca**: tokens de acceso de MP, datos de tarjeta, CVV, datos completos del pagador.
- **Recomendado**: En handlers de webhook, loguear solo IDs y resultado (approved/failed) y códigos de error genéricos.

### bot-runtime-service
- **Sí**: recepción de mensaje (botId, userId si aplica, no el contenido completo si es PII), invocación a IA (botId, latencia), errores de cuota o suscripción.
- **Evitar**: contenido completo de mensajes de usuario si pueden ser sensibles; en prod valorar loguear solo longitud o hash.
- **Recomendado**: Poner `botId` y `userId` en MDC cuando se resuelvan (X-Bot-Id, X-User-Id desde Gateway).

---

## 6. Posibles malas prácticas y escalabilidad

- **Loguear objetos grandes (DTOs, entidades)**: Aumenta volumen y puede exponer datos. Loguear solo IDs y campos necesarios.
- **Nivel DEBUG en prod**: Aumenta I/O y costo en agregadores. Mantener INFO en prod y DEBUG solo por paquete y temporalmente.
- **Archivos de log en el mismo disco que la app**: En alto volumen puede llenar el disco. En K8s/Docker usar volúmenes dedicados o solo stdout (perfil `docker`) y que el orquestador/agente envíe a ELK/Loki.
- **Correlation-id solo en el primer servicio**: El Gateway ya propaga cabeceras; los backends deben leerlas (el filtro lo hace). Si se añaden más gateways o sidecars, mantener la misma cabecera `X-Correlation-Id`.
- **Futuro**: Al integrar Micrometer Tracing/OpenTelemetry, se puede reemplazar trace-id por el de la traza; mantener correlation-id como identificador de negocio si lo usáis en soporte.

---

## 7. Ejemplos de configuración por entorno

Ver en este módulo:
- `src/main/resources/logging/application-logging-example.yml` – ejemplo dev (niveles, ruta de archivo).
- `src/main/resources/logging/application-prod-logging-example.yml` – ejemplo prod (rutas típicas `/var/log/app`).

Variables de entorno útiles en prod/docker:
- `SPRING_PROFILES_ACTIVE=prod` o `docker`
- `LOGGING_FILE_PATH=/var/log/app`
- `LOG_MAX_FILE_SIZE=100MB`, `LOG_MAX_HISTORY=30`, `LOG_TOTAL_SIZE_CAP=3GB` (si se exponen en el futuro vía propiedades Spring)
