# Future Architecture – Bot Platform (Production-Grade SaaS)

**Date:** March 2026  
**Scope:** Full repository analysis and technical proposal to evolve the microservices-based bot platform into a production-grade SaaS with event-driven design, CRM, and automation.

---

## Step 1 — Current Architecture Analysis

### 1.1 Service Responsibilities and Dependencies

| Service | Port | Responsibility | Outbound dependencies | Persistence |
|---------|------|----------------|------------------------|-------------|
| **api-gateway** | 8080 | Single entry point, routing, CORS, rate limiting, JWT propagation, API Key validation (WebClient → api-key-service) | api-key-service (validate) | Redis (rate limit, optional) |
| **identity-service** | 8081 | Register, login, JWT, refresh, verify-email, forgot/reset password, organizations & members | subscription-service (create-initial), notification-service (verification email), audit-service (@Async) | H2/PostgreSQL (users, orgs) |
| **notification-service** | 8082 | Send emails (SMTP/console): verification, welcome, subscription-activated, payment-failed, message-limit | None | H2 (notification_records, if any) |
| **payment-service** | 8083 | Mercado Pago: create preference, webhook handler, callback | subscription-service (on-payment-approved, on-payment-failed), identity-service (get user email) | None (stateless) |
| **subscription-service** | 8084 | Plans, current subscription, create-initial, on-payment-approved/failed, usage, invoices, limits (can-create-bot, can-process-message, record-message) | identity (getUserById), notification, audit, bot-catalog (bot count), webhook (dispatch) | H2/PostgreSQL (subscriptions, usage, invoices) |
| **api-key-service** | 8085 | CRUD API Keys, internal validate (for gateway) | audit, organization (check-member) | H2/PostgreSQL (api_keys) |
| **bot-catalog-service** | 8086 | CRUD bots, versions, publish, activate/deactivate; internal APIs for runtime | subscription (can-create-bot), audit, webhook (bot_published), organization (check-member) | H2/PostgreSQL (bots, versions) |
| **bot-runtime-service** | 8087 | Process messages (OpenAI), conversations (ConversationContext, Message), RAG via knowledge-service | bot-catalog, subscription (limits, record-message), webhook (message_processed), knowledge-service (search) | H2/PostgreSQL (conversation_context, conversation_message) |
| **analytics-service** | 8088 | Aggregate usage, bot analytics, recent conversations | subscription (getUsage), bot-catalog (getBots, getBotById), bot-runtime (getConversations) | None (read-only aggregator) |
| **webhook-service** | 8089 | CRUD webhook endpoints, deliveries, internal dispatch (POST /api/internal/webhooks/dispatch) | None (sink; called by bot-runtime, subscription, bot-catalog) | H2/PostgreSQL (webhook_endpoints, webhook_deliveries) |
| **audit-service** | 8090 | Ingest events (POST /api/internal/audit/events), list, export CSV/PDF/Excel | None (sink) | H2/PostgreSQL (audit_events) |
| **knowledge-service** | 8091 | Chunks per bot, embeddings (OpenAI), search for RAG | bot-catalog (validate bot ownership) | H2/PostgreSQL (knowledge_chunks) |
| **crm-service** | 8092 | Contactos, identificadores (channel + external_id), conversaciones; resolve, link conversation; GET contact by conversationId (para webhook) | None (sink para eventos; webhook-service llama a CRM para enriquecer payload) | H2/PostgreSQL (contacts, contact_identifiers, contact_conversations) |

**Communication pattern:** All inter-service calls are **synchronous REST** (RestTemplate). Gateway uses **WebClient** only for API Key validation. **No message broker** (Kafka/RabbitMQ). Audit clients use **@Async** for fire-and-forget HTTP to avoid blocking callers.

### 1.2 Dependency Graph (Who Calls Whom)

```
                    ┌─────────────────┐
                    │   api-gateway   │
                    └────────┬────────┘
                             │ WebClient
                             ▼
                    ┌─────────────────┐
                    │  api-key-service│
                    └─────────────────┘

identity-service ──► subscription-service, notification-service, audit-service
payment-service  ──► subscription-service, identity-service
subscription-service ──► identity, notification, audit, bot-catalog, webhook
bot-catalog-service ──► subscription, audit, webhook, organization (identity)
bot-runtime-service ──► bot-catalog, subscription, webhook, knowledge-service
analytics-service  ──► subscription, bot-catalog, bot-runtime
knowledge-service  ──► bot-catalog
```

**No circular dependencies** at service level. **audit-service** and **webhook-service** are pure sinks (no outbound calls).

### 1.3 Shared Models and Duplication

| Model | Locations | Problem |
|-------|-----------|---------|
| **SubscriptionPlan** | subscription-service (domain), payment-service (domain), bot-runtime (domain.subscription for DTO from subscription client) | **Duplicated enum** in subscription and payment (FREE, STARTER, PROFESSIONAL, ENTERPRISE + price, limits). Must be kept in sync manually. |
| **UserInfo / MeResponse** | Each client (IdentityClient, etc.) often uses Map or local DTO | No shared contract library; minor duplication. |
| **Internal key validation** | Each service has InternalKeyValidator or equivalent (filter) | Repeated logic; could be a shared library. |

**Recommendation:** Introduce a **shared API contract module** (e.g. `platform-api-contracts`) with only DTOs and enums (SubscriptionPlan, event types) used at service boundaries. No business logic.

### 1.4 Communication Patterns and Problems

- **Synchronous only:** If subscription-service is down, bot-runtime cannot validate limits or record message; request fails or degrades. No buffering.
- **Direct HTTP to service URL:** Services use `app.subscription.url`, `app.bot-catalog.url`, etc. Gateway is not in the path for service-to-service calls (correct).
- **Webhook dispatch:** bot-runtime and subscription call webhook-service’s `/api/internal/webhooks/dispatch`; webhook-service creates PENDING deliveries and processes asynchronously with a scheduler. **Good:** non-blocking for caller. **Gap:** payload does not yet include contact_id or conversation_id (CRM-ready).
- **Audit:** Callers use @Async to post to audit-service. If audit is down, events are lost (no retry or queue).

### 1.5 Identified Problems

| Problem | Severity | Description |
|---------|----------|-------------|
| **SubscriptionPlan duplicated** | Medium | payment-service and subscription-service each define the enum; bot-runtime has its own for client response. Risk of drift (e.g. new plan only in one place). |
| **No event bus** | High | Analytics, audit, and webhook are **called directly** by producers. Tight coupling; no replay, no new consumers without code changes. |
| **Analytics synchronous aggregation** | Medium | Each analytics request triggers multiple HTTP calls (subscription, bot-catalog, bot-runtime). Latency and cascading failures. |
| **Identity on-user-registered is synchronous** | Medium | Frontend calls identity; identity calls subscription and notification in sequence. If subscription or notification is slow/down, registration fails or times out. |
| **Payment → subscription retry** | Low | payment-service has retry (3 attempts) for on-payment-approved; good. No event sourcing if all retries fail. |
| **Missing abstractions** | Medium | No shared interfaces (e.g. EventPublisher, ContactResolver); each service implements its own client. |

---

## Step 2 — Domain Boundaries Evaluation

### 2.1 Current Mapping

| Domain | Service(s) | Correct? | Notes |
|--------|------------|----------|-------|
| **Identity / Auth** | identity-service | Yes | Users, JWT, orgs, members. Clear. |
| **Billing / Subscriptions** | subscription-service, payment-service | Mostly | subscription = plans, usage, invoices; payment = MP only. subscription correctly owns subscription state; payment is an adapter. |
| **Bot Catalog** | bot-catalog-service | Yes | Bots, versions, publish. Clear. |
| **Bot Runtime** | bot-runtime-service | Yes | Message processing, conversations, RAG orchestration. Clear. |
| **Knowledge (RAG)** | knowledge-service | Yes | Chunks, embeddings, search. Clear. |
| **Analytics** | analytics-service | Yes | Read-only aggregation. Could be event-driven later. |
| **Audit** | audit-service | Yes | Event sink. Clear. |
| **Webhooks** | webhook-service | Yes | Endpoints + delivery. Clear. |

### 2.2 Boundary Issues

- **subscription-service** calls **bot-catalog** to get bot count for usage summary. This is a read across a boundary; acceptable. Alternative: bot-catalog could publish “bot.count.changed” and subscription could cache or subscribe.
- **bot-runtime** holds **conversation state** (ConversationContext, Message). This is runtime/chat domain. **Contact** and **Lead** do not exist yet; they belong in a future **CRM** bounded context.
- **Organization** is in identity; bot-catalog and api-key use “organization check” for permissions. Correct: identity is source of truth for org membership.

**Conclusion:** Domain boundaries are **largely correct**. The main missing domain is **CRM** (contacts, leads, link to conversations), which is proposed in Step 4.

---

## Step 3 — Event Architecture

### 3.1 Current State

The system is **not** event-driven:

- **No message broker** (Kafka, RabbitMQ, etc.).
- **No application events** (Spring ApplicationEventPublisher not used for cross-service flow).
- **Audit:** @Async HTTP to audit-service (fire-and-forget).
- **Webhook:** Synchronous HTTP POST to webhook-service `/dispatch`; webhook-service then processes deliveries in background (scheduler). So “dispatch” is synchronous from caller’s view; “delivery” is async inside webhook-service.

### 3.2 Proposed Centralized Event Model

Introduce an **internal event bus** (recommendation: **Kafka** or **RabbitMQ**) and a **canonical event schema** so that:

- **Producers** (bot-runtime, subscription, payment, identity, bot-catalog) publish **domain events** instead of (or in addition to) calling audit, webhook, analytics.
- **Consumers:** audit-service, webhook-service, analytics-service, and future **crm-service** and **automation-engine** subscribe to events.

### 3.3 Common Event Schema

All events should share a minimal envelope and a type-specific payload.

**Envelope (common):**

```json
{
  "eventId": "uuid",
  "eventType": "string",
  "timestamp": "ISO8601",
  "source": "service-name",
  "version": "1.0",
  "userId": "optional-platform-user-id",
  "organizationId": "optional",
  "correlationId": "optional",
  "payload": { }
}
```

**Suggested event types and payloads:**

| eventType | Source | Payload (minimal) | Use case |
|-----------|--------|-------------------|----------|
| **message.received** | bot-runtime | botId, sessionId, messageId, channel?, externalContactId?, content (truncated) | Analytics, CRM (link to contact), automation |
| **message.responded** | bot-runtime | botId, sessionId, messageId, conversationContextId, intent?, success | Analytics, webhook, automation |
| **conversation.created** | bot-runtime | conversationContextId, botId, sessionId, channel?, externalContactId? | CRM (create/link contact), automation |
| **conversation.closed** | bot-runtime | conversationContextId, botId, sessionId | Webhook, CRM, automation |
| **contact.created** | crm-service | contactId, botId, channel, externalId, organizationId | Analytics, webhook, automation |
| **lead.created** | crm-service | leadId, contactId, source, stage | Webhook, automation |
| **subscription.updated** | subscription-service | userId, plan, status, previousPlan? | Audit, webhook, analytics |
| **payment.approved** | payment-service | userId, plan, externalPaymentId | subscription-service (consumer), audit, webhook |
| **payment.failed** | payment-service | userId, externalPaymentId | subscription-service, audit, webhook |
| **bot.published** | bot-catalog-service | botId, versionId, userId | Audit, webhook |
| **audit.action** | any | action, resourceType, resourceId, actorId, metadata | audit-service (primary consumer) |

### 3.4 How Events Should Flow

1. **bot-runtime:** After processing a message, instead of (or in addition to) calling webhook-service HTTP:
   - Publish **message.received** and **message.responded** (and optionally **conversation.created** on first message).
   - **webhook-service** subscribes to these events and dispatches to configured endpoints (same as today, but triggered by event).
   - **analytics-service** can consume **message.received** / **message.responded** to update aggregates or caches without being called synchronously by bot-runtime.
   - **audit-service** can consume the same or a dedicated **audit.action** topic.

2. **subscription-service:** On plan change, usage limit reached, etc.:
   - Publish **subscription.updated** or **limit.reached**.
   - **webhook-service** subscribes and sends to customer URLs.
   - **audit-service** subscribes for compliance.

3. **payment-service:** On webhook from Mercado Pago:
   - Publish **payment.approved** or **payment.failed**.
   - **subscription-service** subscribes and runs **activateSubscriptionAfterPayment** or **handleFailedPayment** (idempotent by externalPaymentId). This **replaces** direct HTTP call from payment to subscription.
   - **audit** and **webhook** can also subscribe.

4. **identity-service:** On user registered:
   - Publish **user.registered**.
   - **subscription-service** and **notification-service** subscribe and create initial subscription / send verification email. This **decouples** registration from subscription and notification availability.

**Benefits:** No direct HTTP from runtime to analytics; no blocking of registration on subscription/notification; audit and webhook become consumers of the same events; new consumers (CRM, automation) can be added without changing producers.

---

## Step 4 — CRM Domain Proposal: crm-service

### 4.1 Responsibilities

- **Contact management:** Create, read, update contacts. Contacts represent “end users” who interact with bots (not platform users).
- **Contact identifiers:** Resolve identity across channels with (channel + external_id). Multi-channel identity resolution.
- **Linking contacts to conversations:** Associate ConversationContext (or conversationId) with a Contact so that all messages in that conversation are attributed to the same contact.
- **Optional lead pipeline:** Lead as an extension of Contact (or separate entity) with stage, source, assignment.

### 4.2 Domain Model

**Contact**

- `id` (PK)
- `organization_id` (or `user_id` for single-tenant; platform owner)
- `bot_id` (optional; can be global per org)
- `display_name`, `email`, `phone` (optional, from channels or enrichment)
- `created_at`, `updated_at`
- `metadata` (JSON for flexible attributes)

**ContactIdentifier**

- `id` (PK)
- `contact_id` (FK → Contact)
- `channel` (e.g. `api`, `whatsapp`, `webchat`, `telegram`)
- `external_id` (id in that channel: sessionId for api, phone for whatsapp, etc.)
- `created_at`
- **Unique constraint:** (organization_id, bot_id, channel, external_id) or (contact_id, channel, external_id) to avoid duplicates and allow getOrCreate.

**ContactConversation**

- `id` (PK)
- `contact_id` (FK → Contact)
- `conversation_id` (e.g. conversationContextId from bot-runtime; or external reference)
- `bot_id`
- `channel`
- `started_at`, `ended_at` (optional)
- **Unique:** (contact_id, conversation_id) or (conversation_id) if one conversation belongs to one contact.

**Lead (optional)**

- `id` (PK)
- `contact_id` (FK → Contact)
- `stage` (e.g. new, qualified, proposal, won, lost)
- `source` (e.g. webchat, api, campaign)
- `assigned_to` (platform user id, optional)
- `score` (optional)
- `created_at`, `updated_at`
- `metadata` (JSON)

### 4.3 Multi-Channel Identity Resolution

- **Resolution key:** `(organization_id, bot_id, channel, external_id)`.
- **getOrCreateContact(organizationId, botId, channel, externalId):** Look up ContactIdentifier; if found, return Contact; else create Contact + ContactIdentifier and return Contact.
- When a new **conversation** starts (event **conversation.created** or first **message.received**), call getOrCreateContact with channel and external_id (e.g. sessionId for api, phone for whatsapp). Then create **ContactConversation** linking contact and conversationContextId.
- **Same person, multiple channels:** If later the same person is identified (e.g. email match), a **merge** operation can link multiple ContactIdentifiers to one Contact (advanced; can be Phase 2).

### 4.4 Service Boundaries

- **crm-service** owns: Contact, ContactIdentifier, ContactConversation, Lead.
- **bot-runtime** does **not** own contacts; it publishes events (conversation.created, message.received) with (channel, external_id). **crm-service** subscribes and:
  - Resolves or creates Contact.
  - Creates/updates ContactConversation.
  - Optionally creates Lead (e.g. on first conversation or when intent = “lead”).
- **crm-service** can expose REST API for dashboard: list contacts, list conversations by contact, list leads, update lead stage. It can also publish **contact.created**, **lead.created** for webhook and automation.

### 4.5 API Sketch (crm-service)

- `POST /api/internal/crm/contacts/resolve` (internal): body `{ organizationId, botId, channel, externalId, displayName?, email?, phone? }` → returns Contact (getOrCreate).
- `POST /api/internal/crm/contacts/{contactId}/conversations` (internal): body `{ conversationId, botId, channel }` → link conversation to contact.
- `GET /api/crm/contacts` (JWT): list contacts for current user/org.
- `GET /api/crm/contacts/{id}/conversations`: list conversations for contact.
- `GET /api/crm/leads`, `PATCH /api/crm/leads/{id}` (stage, assigned_to): optional lead pipeline.

---

## Step 5 — Automation Engine (Future)

### 5.1 Purpose

An **automation engine** reacts to **platform events** and executes **actions** (e.g. send webhook, create lead, send email, update contact tag). It is a **consumer** of the same event bus used for audit, webhook, and CRM.

### 5.2 Triggers (examples)

- **message.received** (e.g. when intent = “support”)
- **conversation.created**
- **lead.created**
- **contact.created**
- **subscription.updated** (e.g. plan downgrade)

### 5.3 Actions (examples)

- **send_webhook:** POST to a URL with payload (already similar to webhook-service).
- **create_lead:** Call crm-service internal API to create a Lead from Contact.
- **send_email:** Call notification-service or an external provider.
- **update_contact_tag:** Call crm-service to add/remove tag on Contact.
- **notify_slack:** Custom action (e.g. POST to Slack webhook).

### 5.4 Design

- **automation-service** (or module inside a broader “integration-service”):
  - Subscribes to the **internal event bus** (e.g. Kafka topics).
  - Stores **rules**: trigger (eventType + optional filters, e.g. botId, channel) → list of actions (type + config).
  - When an event arrives, evaluate rules; for each matching rule, execute actions (async, with retry).
- **Rules** can be CRUD via REST (dashboard); stored in DB. Example: “On **conversation.created** for bot X, **create_lead** and **send_webhook** to URL Y.”
- **Execution:** Actions are implemented as adapters (WebhookAction, CreateLeadAction, SendEmailAction). Idempotency by (eventId, ruleId) to avoid double execution.

### 5.5 Subscription to Events

- Automation engine subscribes to the **same topics** as webhook and audit (e.g. `platform.messages`, `platform.conversations`, `platform.leads`, `platform.subscriptions`).
- It does **not** replace webhook-service: webhook-service still delivers to **customer-configured** URLs; automation engine runs **platform-configured** rules (and can call webhook-service as an action). Alternatively, webhook-service could be refactored to be one of the consumers of the event bus, and automation could be another consumer that “sends webhook” as an action.

---

## Step 6 — Testing Architecture

### 6.1 Current State

- **Test count:** ~147 test files under `src/test` across the repo (from glob search).
- **Distribution:** api-gateway, bot-runtime, subscription, bot-catalog, webhook, payment, identity, api-key, audit, notification have unit and/or integration tests. Analytics and knowledge have fewer tests.
- **Patterns:** JUnit 5, Mockito, MockMvc (controllers), some SpringBootTest integration tests. Some tests use **Given/When/Then** style (e.g. in subscription, bot-runtime); others are less structured.
- **Coverage:** No single coverage report was run in this analysis; docs state target **80–90%** and that many services have tests but coverage is uneven (audits mention “practically no tests” in some areas vs. good coverage in others). Dockerfile uses `-DskipTests` for image build (tests not run in CI as part of image build in some flows).

### 6.2 Recommendations

1. **Unify structure:** Use **Given/When/Then** for all unit and integration tests. Name tests to describe scenario and outcome (e.g. `whenSubscriptionExpired_thenGetActiveReturnsEmpty`).
2. **Unit tests:** For every **service** (application layer): mock repositories and clients; test business logic only. Target **≥ 90%** line coverage for service classes.
3. **Integration tests:** For **controllers**: use MockMvc or WebTestClient; mock downstream services (e.g. with @MockBean) or use Testcontainers for DB and optional Kafka. Target **≥ 80%** for controller endpoints.
4. **Refactor large methods:** If a method is hard to test (e.g. BotOrchestrator.processMessage with many steps), extract private methods or delegate to smaller services and test those in isolation; then test orchestrator with mocks.
5. **Reflection for private methods:** Use only when extracting is not feasible; prefer extracting to package-private or a dedicated helper class and testing that.
6. **CI:** Run `mvn verify` (with tests) **before** building Docker images; fail the build if coverage falls below 80% (e.g. JaCoCo minimum threshold).
7. **Coverage per module:** Enforce 80–90% on **identity**, **subscription**, **payment**, **bot-runtime**, **bot-catalog**, **webhook**, **api-gateway**; 70%+ on others.

---

## Step 7 — Implementation Roadmap

### Phase 1 — Event Model and Bus

**Goals:**

- Introduce a message broker (Kafka or RabbitMQ) and a canonical event envelope.
- Publish at least **one** event from one service (e.g. bot-runtime publishes **message.responded**) and consume it in webhook-service (so webhook delivery is triggered by event instead of HTTP).
- No breaking changes: keep existing HTTP dispatch path until event path is validated.

**Required work:**

- Add **event-bus** abstraction (e.g. Spring Kafka or Spring AMQP); define **platform-events** contract (DTOs).
- bot-runtime: after processing message, publish **message.responded** (and optionally **message.received**).
- webhook-service: add consumer for **message.responded**; create deliveries from event; keep existing POST /dispatch for backward compatibility.
- subscription-service: publish **subscription.updated** on plan change; **limit.reached** when applicable.
- payment-service: publish **payment.approved** / **payment.failed**; subscription-service consumes and performs activation/fail (idempotent). Can keep HTTP retry as fallback initially.

**Risks:** Broker availability; schema evolution. **Complexity:** Medium–High.

---

### Phase 2 — CRM Service

**Goals:**

- New **crm-service**: Contact, ContactIdentifier, ContactConversation, optional Lead.
- bot-runtime (or event consumer) calls crm-service to **resolve contact** (getOrCreate) and **link conversation** when conversation is created or first message.
- Webhook payloads include **contact_id**, **conversation_id**, **channel** for CRM integrations.

**Required work:**

- Implement crm-service (clean layers: controller, service, repository, clients).
- Domain model as in Step 4; DB migrations (e.g. Flyway).
- Internal API: resolve contact, link conversation.
- Consumer of **conversation.created** / **message.received**: resolve contact, create ContactConversation.
- Enrich webhook payload (in webhook-service or in event payload) with contact_id, conversation_id.
- Dashboard API and UI for contacts/conversations/leads (optional in Phase 2).

**Risks:** Identity resolution across channels; performance if every message triggers CRM lookup. **Complexity:** High.

---

### Phase 3 — Automation Engine

**Goals:**

- **automation-service** (or module) subscribes to platform events.
- Rules: trigger (event type + filters) → actions (send webhook, create lead, send email, update contact).
- REST API and dashboard to create/edit rules.

**Required work:**

- Event consumer; rule storage (DB); rule engine (evaluate event vs. rules); action executors (webhook, crm, notification).
- Idempotency (eventId + ruleId) to avoid duplicate actions.
- Dashboard: list rules, create rule (trigger + actions), enable/disable.

**Risks:** Rule complexity; ordering and retries. **Complexity:** High.

---

### Phase 4 — Advanced Integrations

**Goals:**

- Pre-built connectors (e.g. Salesforce, HubSpot, Zapier) that consume platform events or CRM data and push to external systems.
- Optional: event-driven analytics (materialized views or caches from events) to reduce synchronous aggregation in analytics-service.

**Required work:**

- Connector adapters (per integration) that map platform events/contacts to external API format.
- Configuration per org/bot: which integrations are enabled, credentials (vault).
- Analytics: optional Kafka consumer to update aggregates; REST API reads from cache/DB.

**Risks:** Per-integration maintenance; credentials and compliance. **Complexity:** Medium per connector.

---

## Summary Table

| Phase | Focus | Services involved | Risk | Complexity |
|-------|--------|-------------------|------|------------|
| 1 | Event model, bus, first producers/consumers | All (event lib), bot-runtime, webhook, subscription, payment | Medium | Medium–High |
| 2 | CRM service, contact/conversation/lead | crm-service (new), bot-runtime (or event consumer), webhook | Medium | High |
| 3 | Automation engine | automation-service (new), event bus, crm, webhook, notification | Medium | High |
| 4 | Connectors, analytics from events | analytics, crm, new connector services | Low–Medium | Medium |

---

This document describes the **current state** (Steps 1–2), the **target event and CRM design** (Steps 3–4), the **automation vision** (Step 5), **testing improvements** (Step 6), and a **phased roadmap** (Step 7) to evolve the platform to a production-grade, event-driven SaaS with CRM and automation capabilities. Implementation details (code, config, and deployment) are left for subsequent iterations.
