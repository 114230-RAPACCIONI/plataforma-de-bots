# AUDITORÍA DEL MICROSERVICIO — bot-runtime-service

**Fecha:** 2 de marzo de 2025  
**Versión:** 0.1.0-SNAPSHOT

---

## 1. ESTRUCTURA DEL PROYECTO

```
bot-runtime-service/
├── src/main/java/com/tomirapaccioni/botplatform/runtime/
│   ├── application/
│   │   ├── dto/                    # DTOs de transporte
│   │   │   ├── BotRequestDTO.java
│   │   │   ├── BotResponseDTO.java
│   │   │   └── ConversationSummaryDTO.java
│   │   ├── orchestrator/           # Orquestador principal
│   │   │   └── BotOrchestrator.java
│   │   ├── service/                # Servicios de aplicación
│   │   │   ├── ActionService.java (interface)
│   │   │   ├── ActionServiceImpl.java
│   │   │   ├── MessageService.java (interface)
│   │   │   ├── MessageServiceImpl.java
│   │   │   ├── IntentMappingService.java (interface)
│   │   │   └── IntentMappingServiceImpl.java
│   │   └── util/
│   │       └── PlanLimits.java
│   ├── config/                     # Configuración
│   │   ├── GlobalExceptionHandler.java
│   │   ├── OpenAIConfig.java
│   │   ├── RestTemplateConfig.java
│   │   └── RuntimeConfig.java
│   ├── controller/                 # Controladores HTTP
│   │   ├── BotMessageController.java
│   │   └── InternalController.java
│   ├── domain/                     # Entidades de dominio
│   │   ├── action/
│   │   ├── bot/
│   │   ├── conversation/
│   │   ├── intent/
│   │   └── subscription/
│   └── infrastructure/
│       ├── action/                 # Implementaciones de acciones
│       │   └── AIResponseAction.java
│       ├── ai/                     # Cliente OpenAI
│       │   ├── OpenAIClient.java
│       │   └── dto/
│       ├── integration/            # Clientes HTTP
│       │   ├── BotCatalogClient.java
│       │   ├── KnowledgeClient.java
│       │   ├── SubscriptionClient.java
│       │   └── WebhookClient.java
│       ├── persistence/            # Repositorios y conversores
│       │   ├── ConversationContextRepository.java
│       │   └── JsonMapConverter.java
│       └── security/
│           ├── InternalKeyAuthenticationFilter.java
│           └── SecurityUtils.java
└── src/main/resources/
    └── application.properties
```

---

## 2. CAPAS ACTUALES Y RESPONSABILIDADES

| Capa | Ubicación | Responsabilidad |
|------|-----------|------------------|
| **Controller** | `controller/` | Recibe HTTP, delega a orquestador/servicios |
| **Orchestrator** | `application/orchestrator/` | Coordina flujo de procesamiento de mensajes |
| **Service** | `application/service/` | Lógica de negocio (actions, messages, intent mapping) |
| **Repository** | `infrastructure/persistence/` | Acceso a datos JPA |
| **Client** | `infrastructure/integration/` y `infrastructure/ai/` | Llamadas a servicios externos |
| **DTO** | `application/dto/` y `infrastructure/ai/dto/` | Transporte de datos |
| **Config** | `config/` | Configuración Spring, beans |
| **Exception** | `config/GlobalExceptionHandler.java` | Manejo global de excepciones |
| **Domain** | `domain/` | Entidades y modelos de negocio |

---

## 3. RESPONSABILIDADES DE CADA CLASE

### Controllers
- **BotMessageController**: POST /api/bot/message, GET /api/bot/health. Valida usuario, delega a BotOrchestrator.
- **InternalController**: GET /api/internal/conversations. Resúmenes para analytics.

### Services / Orchestrator
- **BotOrchestrator**: Flujo completo: auth → bot activo → suscripción → permisos → contexto → intent → acción → respuesta.
- **ActionServiceImpl**: Mapea intent a ActionType, obtiene config, ejecuta acción registrada.
- **MessageServiceImpl**: CRUD de ConversationContext y mensajes.
- **IntentMappingServiceImpl**: Resuelve intent → action type (actualmente siempre AI_RESPONSE).

### Clients
- **BotCatalogClient**: Bots, config, isActive, getBotsByUserId.
- **SubscriptionClient**: Suscripción activa, canCreateBot, canProcessMessage, recordMessage.
- **WebhookClient**: Dispatch de eventos (fire-and-forget).
- **KnowledgeClient**: Búsqueda RAG.
- **OpenAIClient**: Generación de respuesta y detección de intención.

### Repository
- **ConversationContextRepository**: JPA para ConversationContext.

### Config
- **RestTemplateConfig**: RestTemplate con timeouts.
- **OpenAIConfig**: Propiedades OpenAI.
- **RuntimeConfig**: Registro de acciones en PostConstruct.
- **GlobalExceptionHandler**: Validación, IllegalArgumentException, IllegalStateException, Exception genérica.

---

## 4. PROBLEMAS DE ARQUITECTURA DETECTADOS

### 4.1 Orquestador con demasiadas responsabilidades
- **BotOrchestrator.processMessage()** (~90 líneas): mezcla validaciones de auth, suscripción, permisos, generación de sessionId, construcción de mensajes, idempotencia, webhook dispatch y construcción de respuestas.
- Viola **Single Responsibility Principle**.
- Dificulta testing unitario.

### 4.2 Lógica en capas incorrectas
- **BotMessageController**: Maneja excepciones con try-catch y construye BotResponseDTO manualmente (debería delegar al GlobalExceptionHandler o a un servicio).
- **BotOrchestrator**: Contiene lógica de negocio (validaciones de suscripción, límites) que podría estar en un servicio dedicado (SubscriptionValidationService).
- **OpenAIClient.detectIntent()**: En caso de error retorna un DTO por defecto en lugar de lanzar excepción; el orquestador interpreta "success" vs "failure" según IntentResult, pero el cliente no lanza → inconsistencia.

### 4.3 SecurityUtils estático
- **SecurityUtils.getCurrentUserId()** usa `SecurityContextHolder` estático.
- Dificulta mocking en tests.
- Recomendación: inyectar un `SecurityContextProvider` (interface) para poder mockear.

### 4.4 Falta capa mapper
- No existe un `mapper` explícito. Conversiones DTO ↔ Domain se hacen inline en orquestador y servicios.
- Ejemplo: `ConversationSummaryDTO` se construye manualmente en `MessageServiceImpl`.

### 4.5 GlobalExceptionHandler no devuelve BotResponseDTO
- Los endpoints de bot devuelven `BotResponseDTO` en errores, pero el GlobalExceptionHandler devuelve `Map<String, Object>`.
- Inconsistencia en formato de error entre validación (GlobalExceptionHandler) y errores de negocio (BotOrchestrator).

### 4.6 ActionServiceImpl con Map mutable
- `actionRegistry` es un `HashMap` mutable inyectado implícitamente por el registro en PostConstruct.
- No es un problema grave, pero el registro podría ser más explícito (por ejemplo, lista de BotAction inyectada).

---

## 5. VIOLACIONES DE ARQUITECTURA LIMPIA

1. **Dependencia de infraestructura en dominio**: `ConversationContext` usa `JsonMapConverter` (infra) en anotación JPA.
2. **Orquestador acoplado a clients**: BotOrchestrator depende directamente de 6+ clients; debería depender de puertos (interfaces) si se aplicara hexagonal estricto.
3. **ObjectMapper en orquestador**: BotOrchestrator usa ObjectMapper para parsear entities JSON; esta responsabilidad podría estar en un mapper o en el cliente de IA.
4. **PlanLimits en application.util**: Lógica de límites por plan está duplicada conceptualmente con subscription-service; podría ser un contrato compartido.

---

## 6. LÓGICA MAL UBICADA

| Ubicación | Problema |
|-----------|----------|
| BotMessageController | try-catch con construcción de BotResponseDTO de error |
| BotOrchestrator | Generación de idempotencyKey (lógica de negocio) |
| BotOrchestrator | buildErrorResponse/buildSuccessResponse (podrían ser métodos de un ResponseBuilder) |
| OpenAIClient | parseIntentDetectionResponse con lógica de limpieza de JSON (podría ser util) |

---

## 7. MÉTODOS DEMASIADO GRANDES O COMPLEJOS

| Clase | Método | Líneas aprox. | Complejidad |
|-------|--------|---------------|-------------|
| BotOrchestrator | processMessage | ~90 | Alta |
| OpenAIClient | generateResponse | ~35 | Media |
| OpenAIClient | detectIntent | ~45 | Media |
| AIResponseAction | execute | ~40 | Media |

---

## 8. CÓDIGO DUPLICADO

- **Construcción de HttpHeaders** en BotCatalogClient, SubscriptionClient, WebhookClient, KnowledgeClient: patrón similar (X-Internal-Key, etc.).
- **CircuitBreaker** en BotCatalogClient y SubscriptionClient: patrón repetido.
- **Construcción de mensajes para OpenAI** en OpenAIClient: `buildMessageHistory` y bloque en `detectIntent` son similares.

---

## 9. PROBLEMAS DE MANTENIBILIDAD Y TESTABILIDAD

1. **Sin tests**: No existe `src/test`. Cobertura 0%.
2. **SecurityUtils estático**: No mockeable sin ReflectionTestUtils.
3. **ObjectMapper en BotOrchestrator**: Acoplamiento a Jackson.
4. **Clients con @Value**: URLs y keys inyectadas; en tests se pueden mockear con @TestPropertySource.
5. **ActionServiceImpl.actionRegistry**: Se inicializa en PostConstruct; en tests hay que llamar registerAction o mockear.

---

## 10. DEPENDENCIAS INNECESARIAS

- **spring-boot-starter-data-jpa**: Necesaria (ConversationContext).
- **resilience4j**: Usada en clients. Necesaria.
- **springdoc-openapi**: Documentación. Opcional pero útil.
- **logging-config**: Módulo interno. OK.
- No se detectan dependencias claramente innecesarias.

---

## RESUMEN EJECUTIVO

El microservicio tiene una estructura razonable (controller → orchestrator → service → client/repository) pero presenta:

- **Orquestador sobrecargado** que requiere refactor (extracción de validaciones y builders).
- **Falta total de tests**.
- **SecurityUtils estático** que dificulta testing.
- **Alguna lógica en controller** (manejo de excepciones).
- **Inconsistencia** en formato de errores (GlobalExceptionHandler vs BotOrchestrator).

Las refactorizaciones propuestas son **no destructivas** y mantienen compatibilidad con los endpoints existentes.

---

## FASE 9 — RESULTADO FINAL

### Refactors realizados

1. **SecurityContextProvider**: Creada interfaz `application.port.SecurityContextProvider` e implementación `SecurityContextProviderImpl` para permitir inyección y mocking en tests. Controllers y BotOrchestrator ahora usan esta interfaz en lugar de `SecurityUtils` estático.

2. **BotResponseBuilder**: Extraída construcción de respuestas a `application.util.BotResponseBuilder` (success/error). BotOrchestrator usa este builder.

3. **IdempotencyKeyGenerator**: Extraída lógica de generación de clave de idempotencia a `application.util.IdempotencyKeyGenerator`.

4. **SessionIdGenerator**: Extraída generación de sessionId a `application.util.SessionIdGenerator`.

5. **BotOrchestrator refactorizado**:
   - Método `processMessage` dividido en métodos más pequeños.
   - Validaciones extraídas a métodos package-private testeables: `validateAuthorization`, `validateBotActive`, `validateSubscription`, `validateBotAccess`, `validateBotLimit`, `validateMessageLimit`.
   - Método `detectIntent` expuesto como package-private para tests.
   - Uso de `resolveSessionId`, `buildUserMessage`, `persistBotResponseAndNotify`, `buildIntentFromDto`.

6. **Controllers**: Actualizados para inyectar `SecurityContextProvider` en lugar de usar `SecurityUtils` directamente.

### Tests creados

| Test | Tipo | Descripción |
|------|------|-------------|
| PlanLimitsTest | Unitario | Límites por plan |
| BotResponseBuilderTest | Unitario | Construcción de respuestas |
| IdempotencyKeyGeneratorTest | Unitario | Generación de claves |
| SessionIdGeneratorTest | Unitario | Generación de sessionIds |
| BotOrchestratorTest | Unitario | Validaciones y flujo completo |
| ActionServiceImplTest | Unitario | Ejecución de acciones |
| MessageServiceImplTest | Unitario | CRUD de contexto y mensajes |
| IntentMappingServiceImplTest | Unitario | Mapeo intent → action |
| AIResponseActionTest | Unitario | Acción AI con/sin RAG |
| AIResponseActionPrivateMethodTest | Unitario | getLastUserMessage (ReflectionTestUtils) |
| BotMessageControllerTest | Controller | POST /message, GET /health |
| InternalControllerTest | Controller | GET /conversations |
| GlobalExceptionHandlerTest | Unitario | Manejo de excepciones |
| JsonMapConverterTest | Unitario | Serialización JSON |
| BotRuntimeServiceIntegrationTest | Integración | Health y message endpoint |

### Cobertura estimada

Con los tests creados se espera alcanzar:
- **Services**: >85%
- **Orchestrator**: >90%
- **Controllers**: >80%
- **Utils/Helpers**: >95%
- **Global**: ~85-90%

Ejecutar `mvn test jacoco:report` para ver el reporte en `target/site/jacoco/index.html`.

### Recomendaciones adicionales

1. **Mapper explícito**: Crear `ConversationSummaryMapper` para mapear `ConversationContext` → `ConversationSummaryDTO` en lugar de hacerlo inline en MessageServiceImpl.

2. **Excepciones de dominio**: Considerar excepciones como `SubscriptionRequiredException`, `BotNotFoundException` que el GlobalExceptionHandler pueda convertir a `BotResponseDTO` para consistencia.

3. **Contract tests**: Para clients (BotCatalogClient, SubscriptionClient), considerar Spring Cloud Contract o tests de contrato para validar integración.

4. **Resilience4j en tests**: Los tests unitarios mockean los clients; los tests de integración podrían usar WireMock para simular servicios externos.

5. **IntentMappingService**: Actualmente siempre retorna AI_RESPONSE. Cuando se implemente mapeo por intent/bot, añadir tests parametrizados.
