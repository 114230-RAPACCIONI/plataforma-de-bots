# Docker – Bot Platform Microservicios

Guía para levantar toda la plataforma con Docker y Docker Compose.

## Requisitos

- **Docker** 20.10+
- **Docker Compose** v2 (incluido en Docker Desktop o `docker compose` en CLI)

## Comandos básicos

### Levantar todos los servicios

```bash
# Desde la raíz del repositorio
docker compose up -d --build
```

- **`--build`**: construye las imágenes antes de levantar (necesario la primera vez o tras cambios en el código).
- **`-d`**: ejecuta en segundo plano.

El primer arranque puede tardar varios minutos (descarga de imágenes base y compilación Maven de cada servicio). Los siguientes son más rápidos gracias a la caché.

### Ver estado y logs

```bash
# Estado de los contenedores
docker compose ps

# Logs de todos los servicios (en tiempo real)
docker compose logs -f

# Logs de un solo servicio
docker compose logs -f identity-service
docker compose logs -f bot-runtime-service
```

### Detener todo

```bash
docker compose down
```

Para eliminar también volúmenes (datos en H2 se pierden):

```bash
docker compose down -v
```

## Orden de arranque y dependencias

Compose arranca los servicios en este orden gracias a `depends_on` y healthchecks:

1. **identity-service**, **notification-service**, **api-key-service**, **bot-catalog-service** (sin dependencias).
2. **subscription-service** (espera a identity y notification en estado healthy).
3. **payment-service** (espera a identity y subscription).
4. **bot-runtime-service** (espera a bot-catalog y subscription).

Cada servicio hace healthcheck contra `/actuator/health`; si falla, se reintenta hasta que responda o se cumplan las reintentos configurados.

## Puertos

| Servicio              | Puerto en el host |
|-----------------------|-------------------|
| identity-service      | 8081              |
| notification-service  | 8082              |
| payment-service       | 8083              |
| subscription-service  | 8084              |
| api-key-service       | 8085              |
| bot-catalog-service   | 8086              |
| bot-runtime-service   | 8087              |

Desde tu máquina: `http://localhost:8081`, `http://localhost:8082`, etc.  
Entre contenedores se usan los nombres de servicio: `http://identity-service:8081`, `http://subscription-service:8084`, etc.

## Variables de entorno

En **desarrollo** no hace falta configurar nada: el `docker-compose.yml` define valores por defecto (JWT, INTERNAL_KEY, etc.) para que todo funcione en local.

Para **producción** o staging:

1. Copiar la plantilla:
   ```bash
   cp .env.docker.example .env
   ```
2. Editar `.env` con tus valores (JWT_SECRET, INTERNAL_KEY, MERCADOPAGO_*, OPENAI_API_KEY, etc.).
3. No subir `.env` al repositorio (debe estar en `.gitignore`).

Compose carga automáticamente un archivo `.env` en la misma carpeta que `docker-compose.yml` y sustituye `${VAR}` en el compose.

## Reconstruir un solo servicio

Tras cambiar código de un microservicio:

```bash
docker compose up -d --build identity-service
```

O forzar reconstrucción sin caché:

```bash
docker compose build --no-cache identity-service
docker compose up -d identity-service
```

## Construir imágenes sin levantar

```bash
docker compose build
```

Útil para validar que todos los Dockerfiles compilan correctamente.

## Estructura de cada imagen

Cada servicio tiene su **Dockerfile** en su carpeta:

- **Fase 1 (build):** imagen `maven:3.9-eclipse-temurin-17-alpine`; copia `pom.xml` y `src`, ejecuta `mvn package -DskipTests`.
- **Fase 2 (run):** imagen `eclipse-temurin:17-jre-alpine`; copia el JAR generado y ejecuta `java -jar app.jar`. El proceso corre con un usuario no root (`appuser`).

El **.dockerignore** en cada servicio evita copiar `target/`, `.idea/`, etc., para builds más rápidos y limpios.

## Solución de problemas

### Un servicio no arranca o falla el healthcheck

- Revisar logs: `docker compose logs identity-service` (o el servicio que falle).
- Comprobar que el puerto no esté en uso en el host: `lsof -i :8081` (o el puerto correspondiente).
- Aumentar el `start_period` del healthcheck en `docker-compose.yml` si la JVM tarda mucho en estar lista.

### “Cannot connect to identity-service:8081” desde otro contenedor

- Todos los servicios deben estar en la misma red `botplatform` (ya configurada en el compose).
- Usar el **nombre del servicio** como hostname: `http://identity-service:8081`, no `localhost`.

### Reconstruir todo desde cero

```bash
docker compose down
docker compose build --no-cache
docker compose up -d
```

### Limpiar imágenes y caché

```bash
docker compose down
docker system prune -f
```

Con esto podés levantar toda la plataforma con un solo comando y tenerla lista para desarrollo o pruebas de integración.
