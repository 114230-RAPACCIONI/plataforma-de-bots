# Logging en la plataforma

## Cómo funciona

Todos los microservicios usan la **misma configuración de logging** del módulo **`logging-config`**:

- **Logback** (`logback-spring.xml`) con perfiles según entorno.
- **MDC** para `correlationId`, `traceId`, `userId`, `botId` (se incluyen en cada línea si están presentes).
- Cada servicio define en su `application.properties`:
  ```properties
  logging.config=classpath:com/tomirapaccioni/botplatform/logging/logback-spring.xml
  ```

## Perfiles y salida

| Perfil    | Cuándo se usa              | Dónde van los logs                         | Formato |
|----------|-----------------------------|--------------------------------------------|--------|
| **default** (dev) | Sin perfil / desarrollo local | **Consola (stdout)**                        | Texto legible con nivel, correlationId, traceId, userId, botId |
| **prod** | `SPRING_PROFILES_ACTIVE=prod` | **Archivo con rotación** + consola         | Mismo patrón de texto; archivo en `logging.file.path` (por defecto `./logs/<nombre-servicio>.log`) |
| **docker** | `SPRING_PROFILES_ACTIVE=docker` | **Solo stdout** (para que Docker/ Kubernetes capturen) | **JSON** (para ELK, Loki, etc.) con `@timestamp`, `level`, `logger`, `message`, MDC |

En **desarrollo** y en **Docker** (si no se define perfil) se usa el perfil por defecto: logs en **consola** en formato legible.

---

## Dónde ver los logs

### 1. Ejecución local (IDE o `mvn spring-boot:run`)

- Los logs salen en la **consola / terminal** del proceso que levantaste.
- No se escriben archivos a menos que actives el perfil `prod`.

### 2. Docker Compose

- Cada contenedor escribe en su **stdout**.
- Para ver los logs de un servicio:
  ```bash
  docker compose -f docker-compose.yml -p plataforma-de-bots logs -f identity-service
  ```
- Para todos los servicios a la vez:
  ```bash
  docker compose -f docker-compose.yml -p plataforma-de-bots logs -f
  ```
- Para un servicio y últimas N líneas:
  ```bash
  docker compose -f docker-compose.yml -p plataforma-de-bots logs -f --tail=200 api-gateway
  ```

Los logs quedan en el **driver de logging de Docker** (por defecto en disco, según la configuración de Docker Desktop o del daemon). No hay carpeta `./logs` dentro del contenedor a menos que uses perfil `prod` y montes un volumen para `./logs`.

### 3. Perfil `prod` (archivos)

- Si arrancas con `SPRING_PROFILES_ACTIVE=prod`:
  - Se crean archivos en **`./logs/<spring.application.name>.log`** (por defecto; la ruta se puede cambiar con `logging.file.path` y `logging.file.name`).
  - Rotación por tamaño y tiempo (por defecto 100MB, 30 días, tope 3GB).
- En Docker con perfil `prod` tendrías que montar un volumen para que esos archivos persistan fuera del contenedor.

---

## Niveles por defecto

- **default/dev:** `root=INFO`, `com.tomirapaccioni=DEBUG`, SQL de Hibernate en DEBUG.
- **prod / docker:** `root=INFO`, `com.tomirapaccioni=INFO`, menos ruido de Spring/Security.

Puedes sobreescribir niveles en `application.properties` de cada servicio, por ejemplo:

```properties
logging.level.com.tomirapaccioni.botplatform.identity=DEBUG
logging.level.org.springframework.web=DEBUG
```

---

## Resumen rápido

| Entorno   | Dónde mirar los logs |
|----------|------------------------|
| Local    | Consola del IDE o terminal donde corre el servicio |
| Docker   | `docker compose logs -f <nombre-servicio>` (o `logs -f` para todos) |
| Prod (con perfil prod) | Archivos en `./logs/<servicio>.log` (y opcionalmente consola) |
