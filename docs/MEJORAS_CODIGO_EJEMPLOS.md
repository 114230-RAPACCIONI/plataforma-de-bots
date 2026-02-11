# Ejemplos de código para mejoras críticas

Estos fragmentos se pueden incorporar a los microservicios para aplicar las correcciones recomendadas en el reporte de auditoría.

---

## 1. Manejo global de excepciones (@RestControllerAdvice)

Crear en cada servicio (por ejemplo en `application.exception` o `config`):

```java
package com.tomirapaccioni.botplatform.subscription.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException e) {
        log.warn("Bad request: {}", e.getMessage());
        return ResponseEntity.badRequest().body(errorBody("BAD_REQUEST", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException e) {
        log.warn("Conflict: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorBody("CONFLICT", e.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception e) {
        log.error("Unhandled error", e);
        String message = "Error interno del servidor"; // No exponer detalle en producción
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorBody("INTERNAL_ERROR", message));
    }

    private static Map<String, Object> errorBody(String code, String message) {
        return Map.of(
                "error", code,
                "message", message != null ? message : "",
                "timestamp", Instant.now().toString()
        );
    }
}
```

---

## 2. RestTemplate con timeouts

En la clase principal del servicio (o en un `@Configuration`):

```java
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(15))
                .build();
    }
}
```

Reemplazar el `@Bean RestTemplate restTemplate()` que devuelve `new RestTemplate()` en `SubscriptionServiceApplication`, `PaymentServiceApplication`, `RuntimeConfig`, etc.

---

## 3. Variables de entorno en application.properties

En `src/main/resources/application.properties` (o mejor en `application-prod.properties`):

```properties
# Secretos desde variables de entorno (producción)
jwt.secret=${JWT_SECRET:}
jwt.expiration=${JWT_EXPIRATION_MS:1800000}
jwt.refresh-expiration=${JWT_REFRESH_EXPIRATION_MS:604800000}

# Clave interna entre microservicios
app.internal.key=${INTERNAL_KEY:}

# URLs de servicios (desarrollo por defecto)
app.identity.url=${IDENTITY_SERVICE_URL:http://localhost:8081}
app.notification.url=${NOTIFICATION_SERVICE_URL:http://localhost:8082}
app.subscription.url=${SUBSCRIPTION_SERVICE_URL:http://localhost:8084}
app.bot-catalog.url=${BOT_CATALOG_SERVICE_URL:http://localhost:8086}

# OpenAI
openai.api-key=${OPENAI_API_KEY:}
openai.base-url=${OPENAI_BASE_URL:https://api.openai.com/v1}
```

Así, si `JWT_SECRET` está definida en el entorno, se usa; si no, queda vacío (y la app puede fallar al arrancar en prod si lo validas).

---

## 4. Notification-service: proteger con X-Internal-Key

**1) Añadir dependencia en `notification-service/pom.xml`:**

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

**2) Configuración de seguridad (solo validar header en /api/notifications):**

```java
package com.tomirapaccioni.botplatform.notification.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.notification.internal-key:}")
    private String internalKey;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/notifications/**").authenticated()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/actuator/health").permitAll()
                        .anyRequest().denyAll())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterAt(new InternalKeyFilter(internalKey), AbstractPreAuthenticatedProcessingFilter.class);
        return http.build();
    }
}
```

**3) Filtro que valida X-Internal-Key y marca la request como autenticada:**

```java
package com.tomirapaccioni.botplatform.notification.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Collections;

public class InternalKeyFilter extends AbstractPreAuthenticatedProcessingFilter {

    private final String expectedKey;

    public InternalKeyFilter(String expectedKey) {
        this.expectedKey = expectedKey;
    }

    @Override
    protected Object getPreAuthenticatedPrincipal(HttpServletRequest request) {
        String key = request.getHeader("X-Internal-Key");
        if (!StringUtils.hasText(expectedKey)) {
            return key != null ? "internal" : null; // Desarrollo: sin key configurada, aceptar si envían algo
        }
        if (key != null && key.equals(expectedKey)) {
            return "internal";
        }
        return null; // Sin principal → request no autenticada → 401/403
    }

    @Override
    protected Object getPreAuthenticatedCredentials(HttpServletRequest request) {
        return "N/A";
    }

    @Override
    protected void successfulAuthentication(HttpServletRequest request, HttpServletResponse response,
                                            FilterChain chain, org.springframework.security.core.Authentication authResult)
            throws IOException, ServletException {
        var token = new PreAuthenticatedAuthenticationToken(
                authResult.getPrincipal(), authResult.getCredentials(),
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_SERVICE")));
        token.setDetails(authResult.getDetails());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(token);
        chain.doFilter(request, response);
    }
}
```

**4) En subscription-service, NotificationClient debe enviar el header:**

Añadir en `NotificationClient` (igual que en IdentityClient):

```java
@Value("${app.internal.key:}")
private String internalKey;

// En el método post(), antes del exchange:
if (internalKey != null && !internalKey.isBlank()) {
    headers.set("X-Internal-Key", internalKey);
}
```

Y en `application.properties` de notification-service usar la misma variable:

```properties
app.notification.internal-key=${INTERNAL_KEY:}
```

Con esto, en producción se configura `INTERNAL_KEY` y tanto subscription como notification la usan.
