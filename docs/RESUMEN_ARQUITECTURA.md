# Resumen de arquitectura – Plataforma de Bots

**Fecha:** 2026-03-04  
**Ámbito:** `C:\Users\trapaccioni\Desktop\bots\plataforma-de-bots`  
**Destinatario:** Arquitecto de software

---

## 1. Estructura de directorios raíz

```
plataforma-de-bots/
├── .idea/                    # Configuración IDE (IntelliJ/Cursor)
├── analytics-service/
├── api-gateway/
├── api-key-service/
├── audit-service/
├── bot-catalog-service/
├── bot-runtime-service/
├── docs/                      # Documentación (auditorías, análisis, prompts)
├── identity-service/
├── knowledge-service/
├── logging-config/            # Módulo compartido (no servicio ejecutable)
├── notification-service/
├── payment-service/
├── subscription-service/
├── webhook-service/
├── .dockerignore
├── .env.docker.example
├── .gitignore
├── docker-compose.yml
├── Dockerfile                 # Dockerfile único multi-servicio
├── env.example
├── pom.xml                    # POM agregador Maven
└── README.md
```

**Carpetas principales:** 14 módulos (13 servicios + `logging-config`) + `docs` + `.idea`. No hay carpeta de frontend en este repositorio.

---

## 2. Microservicios / módulos backend

Todos son **Java + Spring Boot 3.x** (parent `spring-boot-starter-parent` 3.5.9), **Java 17**, **Maven**. Cada uno tiene su propio `pom.xml`.

| # | Módulo | ¿pom.xml? | Descripción breve |
|---|--------|-----------|-------------------|
| 1 | **api-gateway** | ✅ | API Gateway (Spring Cloud Gateway). Punto de entrada único, rate limit con Redis. |
| 2 | **identity-service** | ✅ | Identidad y autenticación (JWT, registro, login, forgot-password). |
| 3 | **api-key-service** | ✅ | Gestión de API keys para integraciones. |
| 4 | **subscription-service** | ✅ | Suscripciones y planes (STARTER, etc.). |
| 5 | **payment-service** | ✅ | Pagos (Mercado Pago, webhooks). |
| 6 | **notification-service** | ✅ | Notificaciones (email vía SMTP/Thymeleaf, modo console/smtp). |
| 7 | **bot-catalog-service** | ✅ | Catálogo de bots. |
| 8 | **bot-runtime-service** | ✅ | Ejecución de bots (OpenAI, resiliencia con Resilience4j). |
| 9 | **analytics-service** | ✅ | Analíticas y uso. |
| 10 | **webhook-service** | ✅ | Webhooks externos. |
| 11 | **audit-service** | ✅ | Auditoría de acciones. |
| 12 | **knowledge-service** | ✅ | Conocimiento/RAG para bots. |
| 13 | **logging-config** | ✅ | **No es microservicio.** JAR de configuración compartida (Logback, correlation-id, JSON). Dependencia de los demás. |

**Total:** 12 microservicios ejecutables + 1 módulo de configuración compartida (`logging-config`).

---

## 3. Frontend

- **En este repositorio:** **No hay frontend.** No existe `package.json`, `angular.json`, `vite.config.*` ni carpeta típica de SPA (Angular/React/Vue) dentro de `plataforma-de-bots`.
- **Referencias en el código:** La documentación y los `application.properties` asumen un **dashboard externo** que:
  - Se sirve en `http://localhost:4200` (puerto típico de Angular) o `3000` / `5173` (React/Vite).
  - Se comunica con el backend **solo** a través del API Gateway en `http://localhost:8080`.
- **Conclusión:** Frontend (p. ej. “dashboard” Angular) está en **otro proyecto/carpeta**; este repo es **solo backend**.

---

## 4. Archivos de configuración relevantes

| Archivo | Ubicación | Uso |
|---------|-----------|-----|
| **pom.xml** | Raíz | POM agregador Maven; declara los 13 módulos. |
| **docker-compose.yml** | Raíz | Orquesta todos los servicios + Redis; un solo comando para levantar el backend. |
| **Dockerfile** | Raíz | **Único** Dockerfile para todos los microservicios. Build con `--build-arg SERVICE_NAME=<módulo>`. |
| **env.example** / **.env.docker.example** | Raíz | Plantillas de variables de entorno (JWT, internal key, SMTP, CORS, etc.). |
| **package.json** | — | No existe en el proyecto. |

Además, varios servicios tienen **Dockerfile propio** en su carpeta (p. ej. `api-gateway/Dockerfile`, `identity-service/Dockerfile`). El `docker-compose.yml` actual usa el **Dockerfile de raíz** con `context: .` y `SERVICE_NAME`, no los Dockerfiles por servicio.

---

## 5. Por cada microservicio: nombre y pom.xml

Todos los módulos listados en la sección 2 tienen **pom.xml** en su carpeta. Resumen:

- api-gateway → `api-gateway/pom.xml`
- identity-service → `identity-service/pom.xml`
- api-key-service → `api-key-service/pom.xml`
- subscription-service → `subscription-service/pom.xml`
- payment-service → `payment-service/pom.xml`
- notification-service → `notification-service/pom.xml`
- bot-catalog-service → `bot-catalog-service/pom.xml`
- bot-runtime-service → `bot-runtime-service/pom.xml`
- analytics-service → `analytics-service/pom.xml`
- webhook-service → `webhook-service/pom.xml`
- audit-service → `audit-service/pom.xml`
- knowledge-service → `knowledge-service/pom.xml`
- logging-config → `logging-config/pom.xml` (solo librería, no se despliega como servicio)

---

## 6. Componentes clave de arquitectura

### API Gateway
- **Sí.** Módulo `api-gateway`.
- Spring Cloud Gateway, puerto **8080**.
- Enruta por path a cada microservicio, añade `X-Internal-Key`, propaga JWT y rate limiting (Redis).
- CORS configurado para orígenes del frontend (4200, 3000, 5173).

### Servicio de autenticación
- **Sí.** Módulo **identity-service** (puerto **8081**).
- Registro, login, JWT, refresh, forgot-password, verificación por email.
- Descripción en POM: *"Microservicio de identidad y autenticación para Bot Platform"*.

### Bases de datos
- **PostgreSQL:** Referenciado en varios `pom.xml` (dependencia `org.postgresql:postgresql`) y en propiedades para **producción**. No aparece como contenedor en `docker-compose.yml` (se asume externo o despliegue aparte).
- **H2:** Uso en desarrollo (memoria o archivo). Varios servicios tienen `com.h2database` y en `application.properties` comentarios del tipo “H2 por defecto (dev); en prod usar PostgreSQL”.
- **Redis:** Contenedor en `docker-compose.yml` (imagen `redis:7-alpine`, puerto 6379). Usado por el **api-gateway** para rate limiting y estado (`RATE_LIMIT_USE_REDIS`, `REDIS_HOST`/`REDIS_PORT`).
- **MongoDB:** No detectado en este repositorio.

---

## 7. Resumen ejecutivo para arquitecto

| Aspecto | Conclusión |
|--------|------------|
| **Número total de “servicios”** | 12 microservicios + 1 API Gateway = **13 servicios ejecutables**. Más 1 módulo compartido (`logging-config`) y 1 infraestructura (Redis). |
| **Tecnologías backend** | Java 17, Spring Boot 3.5.9, Maven, Spring Cloud Gateway, Spring Security, JPA, Redis (gateway), H2 (dev), PostgreSQL (prod). Resilience4j (bot-runtime), Mercado Pago (payment), SMTP/Thymeleaf (notification), OpenAI (bot-runtime, knowledge). |
| **Contenedores** | Un solo `Dockerfile` en raíz (build por `SERVICE_NAME`). `docker-compose.yml` levanta los 13 servicios + Redis. Sin PostgreSQL en compose (entorno externo o .env). |
| **Frontend** | No incluido en este repo. Se asume dashboard externo (Angular en 4200 u otro en 3000/5173) que consume solo el gateway (8080). |
| **Monorepo vs multi-repo** | **Monorepo.** Un único repositorio con POM agregador en raíz y 13 módulos Maven; un solo `docker-compose` y un solo `Dockerfile` parametrizado. |
| **Puertos** | Gateway 8080; identity 8081; notification 8082; payment 8083; subscription 8084; api-key 8085; bot-catalog 8086; bot-runtime 8087; analytics 8088; webhook 8089; audit 8090; knowledge 8091; Redis 6379. |

---

*Documento generado a partir de exploración del código y configuración del proyecto.*
