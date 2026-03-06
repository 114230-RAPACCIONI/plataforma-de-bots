# Super Admin System — Architecture & Implementation Design

**Document version:** 1.0  
**Audience:** Platform operator (internal only).  
**Purpose:** Internal support tool for the platform owner to inspect, manage, debug and support the entire multi-tenant system. **Not for customers.**

---

## STEP 1 — Platform Analysis: Entities & Admin Visibility

### 1.1 Entities by Service and Admin Access

| Service | Entity | Admin visibility | Editable | Read-only | Notes |
|--------|--------|------------------|----------|-----------|--------|
| **identity-service** | User | ✅ All users, search | Block/unblock (status), reset password, verify email, impersonate (opt) | email, name, createdAt, lastLoginAt | Sensitive: no raw password |
| | Organization | ✅ All orgs | name, slug, deactivate | ownerId, createdAt | |
| | OrganizationMember | ✅ Per org | role, remove member | joinedAt | |
| | PasswordResetToken | ✅ List/expire | — | expiresAt, usedAt | Debug only |
| **notification-service** | NotificationRecord | ✅ All, filter by type/status | — | type, channel, recipient, status, sentAt, failureReason, retryCount | Debug delivery issues |
| **payment-service** | *(no persistence)* | — | — | — | Payments via MP API; admin needs **view** of callbacks/status via logs or new read model |
| **subscription-service** | Subscription | ✅ All, by org/user | plan, status, endDate, grant credits | startDate, externalSubscriptionId | Manual upgrade/downgrade |
| | Usage | ✅ All | — | messageCount, period | View limits/usage |
| | Invoice | ✅ All | — | amount, status, filePath | Read-only |
| **api-key-service** | ApiKey | ✅ All keys (masked) | revoke, regenerate | lastUsedAt, expiresAt | No raw key |
| **bot-catalog-service** | Bot | ✅ All bots | active (disable), config | publishedVersionId, userId, organizationId | |
| | BotVersion | ✅ All versions | — | versionNumber, status, model, ragEnabled | |
| **bot-runtime-service** | ConversationContext | ✅ All conversations | — | sessionId, botId, lastActivity, state | |
| | Message | ✅ Inspect | — | content, role, timestamp | AI/debug |
| **analytics-service** | UsageAggregate | ✅ All | — | userId, botId, messageCount, aggregateDate | |
| **webhook-service** | WebhookEndpoint | ✅ All | active (disable) | url (mask secret), events | |
| | WebhookDelivery | ✅ All | retry | status, responseCode, retryCount, errorMessage, payload | |
| | IntegrationConfig | ✅ All | active | type, name, config (redact secrets) | |
| **audit-service** | AuditEvent | ✅ All, filter org/user/action | — | action, resourceType, resourceId, metadata, ip, createdAt | Platform-wide audit |
| **knowledge-service** | KnowledgeChunk | ✅ Per bot | — / reprocess | content, embedding (hash only) | Reprocess = re-ingest |
| **crm-service** | Contact, ContactIdentifier | ✅ All | — | displayName, email, channel | Read for support |
| | ContactConversation, Lead | ✅ All | — | stage, source, score | Read-only |
| **automation-service** | AutomationRule | ✅ All | active (disable) | triggerEventType, actions | |
| | AutomationExecution | ✅ All | — | status, executedAt, errorMessage | Debug |

### 1.2 Data Not Exposed to Admin

- **Raw secrets:** password hashes, API key values, webhook secrets, tokens (only hash/last4 or “present”).
- **PII minimization:** mask email/phone in list views; full PII only in detail when needed for support.
- **Payment card data:** never stored; only MP payment_id, status, metadata (no PAN).

### 1.3 Summary: What Super Admin Can Do

- **Read:** All entities above (with masking rules).
- **Write (safe):** User status, verify email, reset password; org deactivate; subscription plan/status/credits; bot active; webhook endpoint active; retry delivery; revoke API key; disable automation rule.
- **Impersonate (optional):** Issue a token “as user” for debugging (must be audited and time-limited).

---

## STEP 2 — Super Admin Capabilities (Consolidated)

| Area | Capability | Implementation note |
|------|------------|----------------------|
| **User management** | View all users, search (email, name, status) | Paginated list, filters |
| | Block/unblock (set UserStatus) | PATCH user status |
| | Reset password | Admin triggers reset flow or sets temp password (audit) |
| | Verify email | Force set verified / resend verification |
| | Impersonate (optional) | JWT with `userId` + `admin_impersonation: true`, short TTL, audit |
| **Organization** | List all, view detail, edit (name, slug), deactivate | Orgs not tied to single tenant for super admin |
| | See subscription status per org | Join with subscription-service |
| **Subscription** | View all subscriptions, filter by org/user/plan | Read from subscription-service |
| | Upgrade/downgrade plan manually | Internal API or admin API to subscription-service |
| | Grant temporary credits / extend period | New field or usage override in subscription-service |
| | See usage limits | Usage + plan limits |
| **Payment debugging** | View payments (by user/org, status) | Admin read API; payment-service may need minimal persistence or admin calls MP + subscription |
| | See Mercado Pago callbacks | Log store or “last N webhook payloads” (no PCI) |
| | Check failed payments | List failed + reason from subscription/payment flow |
| | Manually trigger subscription update | Call subscription-service internal “force sync” for a subscription |
| **Bot management** | List all bots, view versions, runtime activity | Aggregate from bot-catalog + bot-runtime + analytics |
| | Disable bot | Set `Bot.active = false` |
| **Conversations** | View conversations, messages, AI responses, RAG context | Read from bot-runtime (+ knowledge if needed) |
| **Webhooks** | See endpoints, delivery attempts, retry | webhook-service already has deliveries; admin list + retry |
| **Audit & events** | View all platform events, filter by org/user/action/date | audit-service with no tenant filter for super admin |
| **API keys** | List keys, revoke, see usage | api-key-service admin list + revoke |
| **Knowledge** | Inspect chunks/embeddings (hash), reprocess | knowledge-service admin read + “reprocess” endpoint |

---

## STEP 3 — Security Model

### 3.1 Role: `ROLE_SUPER_ADMIN`

- **Single global role** for platform operators.
- **Not** an organization role: super admins do **not** belong to any tenant organization (or belong to a special “Platform” org that is not used for tenant scoping).
- Stored in identity-service: either:
  - **Option A:** New table `user_global_roles(user_id, role)` with `ROLE_SUPER_ADMIN`, or  
  - **Option B:** Dedicated flag `User.superAdmin` (boolean).
- JWT must include this role/flag so gateway and admin-service can enforce “only super admin” on `/admin/**`.

### 3.2 Access Rules

- **Only** users with `ROLE_SUPER_ADMIN` can call any `/admin/**` endpoint.
- Super admin accounts must **not** be used for tenant-scoped operations in the customer dashboard (optional: block access to `/api/user/**` for super admin, or allow for “login as support”).
- Authentication: **existing identity-service** (login with same JWT); admin dashboard uses same gateway and sends `Authorization: Bearer <jwt>` with super-admin claims.
- **No** tenant context required for admin APIs: all list/detail endpoints are global (with optional filters by org/user for convenience).

### 3.3 Network / Deployment

- Admin UI and API should be:
  - **Not** exposed on the same URL as the product in production (e.g. `admin.<platform>.com` or VPN-only).
  - Rate limited and IP allowlist recommended for production.
- Gateway: route `/api/admin/**` only if JWT contains `ROLE_SUPER_ADMIN`; otherwise 403.

---

## STEP 4 — Backend Architecture

### 4.1 Separate Admin API Layer

- **Do not** mix admin logic with normal tenant APIs.
- **Single prefix:** `/api/admin/**` for all super-admin operations.
- Two possible topologies:

**Option A — Admin as orchestrator (recommended)**  
- New **admin-service** (Java/Spring Boot).
- Responsibilities:
  - Authenticate/authorize (validate JWT and `ROLE_SUPER_ADMIN`).
  - Aggregate data from other microservices via internal HTTP clients (using `X-Internal-Key` or service-to-service JWT).
  - Expose only `/api/admin/**` (no tenant-scoped `/api/user/**` logic).
  - Write audit events to audit-service for every admin action (who, what, when).
- Other services: add **internal** endpoints or reuse existing internal APIs that return global data when called with internal key; admin-service calls them.

**Option B — Admin endpoints in each service**  
- Each service exposes e.g. `GET /api/internal/admin/users` (identity), `GET /api/internal/admin/subscriptions` (subscription-service), etc., protected by `X-Internal-Key` + optional super-admin check in a shared library.
- Gateway routes `/api/admin/users/**` → identity-service, `/api/admin/subscriptions/**` → subscription-service, etc., and gateway enforces “only super admin” before forwarding.
- Drawback: more scattered logic and duplicate “admin” checks.

**Recommendation:** **Option A — admin-service** for a single place to enforce super-admin role, aggregate views (e.g. “user + subscriptions + last payment”), and consistent audit.

### 4.2 Admin-Service Structure (Option A)

```
admin-service
├── application
│   ├── service/          # AdminUserService, AdminSubscriptionService, ...
│   └── dto/              # AdminUserDTO, AdminOrgDTO, ...
├── infrastructure
│   ├── client/           # IdentityClient, SubscriptionClient, AuditClient, ...
│   └── security/         # SuperAdminAuthorizer, JWT parser
├── controller
│   └── Admin*Controller  # /api/admin/users, /api/admin/organizations, ...
└── config                # SecurityConfig (only ROLE_SUPER_ADMIN on /api/admin/**)
```

- **No persistence** in admin-service (except optional cache); it only orchestrates and calls other services.
- Internal clients use `RestTemplate` or `WebClient` with `X-Internal-Key` and service URLs from config.
- For “list all users”, admin-service calls identity-service internal API (e.g. `GET /api/internal/admin/users`) that only exists for admin and is protected by internal key; identity-service can enforce “caller is admin-service” by key or by forwarding a “super-admin user id” header.

### 4.3 Required Endpoints (High Level)

Base path: **`/api/admin`**. All require `Authorization: Bearer <jwt>` with `ROLE_SUPER_ADMIN`.

| Resource | Method | Path | Description |
|----------|--------|------|-------------|
| **Overview** | GET | /overview | Counts: users, orgs, subscriptions, bots, failed webhooks, failed payments (aggregate from services) |
| **Users** | GET | /users | List all (paginated, sort, filter by email, status, org) |
| | GET | /users/{id} | User detail + orgs + subscriptions summary |
| | PATCH | /users/{id}/status | Set status (ACTIVE, SUSPENDED, etc.) |
| | POST | /users/{id}/reset-password | Trigger reset or set temp password (audit) |
| | POST | /users/{id}/verify-email | Force verify |
| | POST | /users/{id}/impersonate | (Optional) Return short-lived token as user |
| **Organizations** | GET | /organizations | List all (paginated, filter) |
| | GET | /organizations/{id} | Detail + members + subscription |
| | PATCH | /organizations/{id} | Update name, slug, active |
| **Subscriptions** | GET | /subscriptions | List all (filter by org, user, plan, status) |
| | GET | /subscriptions/{id} | Detail + usage + invoices |
| | PATCH | /subscriptions/{id} | Change plan, status, end date; grant credits |
| **Payments** | GET | /payments | List (from payment-service or log); filter by user/org/status |
| | GET | /payments/callbacks | Last N MP webhook/callback events (if stored) |
| | POST | /payments/subscriptions/{id}/sync | Trigger subscription sync after payment |
| **Bots** | GET | /bots | List all (filter by org, user, active) |
| | GET | /bots/{id} | Detail + versions + usage summary |
| | PATCH | /bots/{id}/active | Disable/enable bot |
| **Conversations** | GET | /conversations | List (filter by bot, user, date) |
| | GET | /conversations/{id} | Messages + metadata (RAG context if available) |
| **Webhooks** | GET | /webhooks/endpoints | All endpoints (mask secret) |
| | GET | /webhooks/deliveries | Failed deliveries, filter by endpoint/event |
| | POST | /webhooks/deliveries/{id}/retry | Retry delivery |
| **Events / Audit** | GET | /events | All audit events (filter by org, user, action, date range) |
| | GET | /events/export | Export (csv/pdf) |
| **API Keys** | GET | /api-keys | List all (masked), filter by user/org |
| | DELETE | /api-keys/{id} | Revoke key (audit) |
| **Knowledge** | GET | /knowledge/bots/{botId}/chunks | List chunks (content + embedding hash) |
| | POST | /knowledge/bots/{botId}/reprocess | Trigger reprocess (re-ingest) |
| **Observability** | GET | /health | Aggregate health of all services |
| | GET | /health/services | Per-service status (from each actuator/health) |
| | GET | /observability/rate-limits | Current rate limit state (if exposed by gateway) |

Internal services (identity, subscription, etc.) either:

- Expose **internal admin-only** endpoints (e.g. `GET /api/internal/admin/users`) that only accept `X-Internal-Key` and optionally a header like `X-Admin-User-Id` (so audit can record who did the action), and are called by admin-service, or  
- Admin-service uses existing internal endpoints (e.g. internal list users) and adds new ones where “list all” does not exist.

### 4.4 Gateway Configuration

- New route:  
  `Path=/api/admin/**` → `admin-service` (or to respective services if Option B).
- **Filter:** Before forwarding, gateway checks JWT for `ROLE_SUPER_ADMIN`; if missing → 403.
- No tenant resolution for `/api/admin/**` (no organization in context).

---

## STEP 5 — Admin Dashboard (Frontend)

### 5.1 App / Shell

- **Separate app** or **separate module** in the same repo: “Internal Admin Dashboard”.
- URL: e.g. `https://admin.<platform>.com` or `/admin` with guard that redirects non–super-admins to login or 403.
- Login: same identity-service login; after login, if user has `ROLE_SUPER_ADMIN`, allow access to admin shell; otherwise show “Access denied”.

### 5.2 Sections and Main Actions

| Section | Main features | Detail view | Safe edit actions |
|--------|----------------|-------------|-------------------|
| **Overview** | Cards: total users, orgs, active subscriptions, bots; alerts: failed webhooks, failed payments, unhealthy services | — | — |
| **Users** | Search (email, name), filter (status, org), table (id, email, name, status, lastLogin, orgs) | User detail: profile, orgs, subscriptions, audit trail | Block/unblock, Reset password, Verify email, Impersonate (opt) |
| **Organizations** | Search, filter; table (id, name, slug, owner, subscription status) | Org detail: members, subscription, usage | Edit name/slug, Deactivate |
| **Subscriptions** | Filter by org/user/plan/status; table (id, user, org, plan, status, endDate, usage) | Subscription + usage + invoices | Change plan, Extend, Grant credits |
| **Payments** | List payments (id, user, amount, status, date); callbacks log | Payment detail + MP metadata | Trigger subscription sync |
| **Bots** | Filter by org/user/active; table (id, name, type, org, active, version) | Bot + versions + usage | Disable/enable bot |
| **Conversations** | Filter by bot/user/date; list conversations | Thread with messages, role, timestamp, RAG snippet if any | Read-only |
| **Webhooks** | List endpoints; list deliveries (failed first) | Endpoint detail + delivery history | Retry delivery, Disable endpoint |
| **Events** | Filter by org, user, action, date range; table (time, user, action, resource, metadata) | Event payload (JSON) | — |
| **API Keys** | List (masked), filter by user/org | Key metadata, last used | Revoke |
| **Knowledge** | Per-bot chunk list (content preview, embedding hash) | Chunk detail | Reprocess |

- **Clarity:** Tables with clear column names, timestamps in local TZ, status badges.
- **Debugging:** Expandable JSON for payloads, error messages, stack traces (if stored).
- **System monitoring:** Overview and Health sections with service status and links to logs if available.

---

## STEP 6 — Observability (Admin Panel)

- **System health:**  
  Admin backend calls each service’s `/actuator/health` (or gateway exposes an aggregate) and shows UP/DOWN + details (DB, Redis, etc.).
- **Service status:**  
  List of services with last check time and status.
- **Event flow:**  
  Link to “Events” section with filters; optional simple diagram (e.g. “payment_approved → subscription updated”).
- **Failed webhooks:**  
  Dedicated list in Webhooks section (filter status = FAILED), with retry and error message.
- **Failed payments:**  
  List from payments/subscription (payments that didn’t activate subscription) with reason.
- **Rate limits:**  
  If gateway or Redis exposes current counters per key, show in Observability section (read-only).

---

## STEP 7 — Audit Safety

- **Every** admin action that changes state (user status, reset password, verify email, org edit, subscription change, bot disable, webhook retry, revoke API key, etc.) must generate an **audit event**.
- Use **audit-service**: admin-service (or each service when implementing admin endpoints) sends `POST /api/internal/audit/events` with:
  - `userId`: super admin user id (from JWT).
  - `action`: e.g. `admin_user_status_change`, `admin_reset_password`, `admin_subscription_plan_change`, `admin_bot_disabled`, `admin_webhook_retry`, `admin_api_key_revoked`.
  - `resourceType`: `user`, `organization`, `subscription`, `bot`, `webhook_delivery`, `api_key`, etc.
  - `resourceId`: target entity id.
  - `metadata`: JSON with old/new value (e.g. previous and new status), reason if any, IP.
- **Impersonation:** If implemented, must create an audit event (who impersonated whom, when, TTL).

---

## STEP 8 — Documentation (For Operators)

Provide a short **Super Admin** doc (e.g. `docs/SUPER_ADMIN.md` or a section in the main docs) that explains:

1. **What it is:** Internal tool for platform operators to manage and debug the system. Not for customers.
2. **Who can access:** Only users with role `ROLE_SUPER_ADMIN` (assigned manually or via seed).
3. **How it works:** Login with normal credentials; same JWT; admin UI and `/api/admin/**` require super admin role. Optionally: VPN or IP allowlist in production.
4. **What actions are available:** List by section (users, orgs, subscriptions, payments, bots, conversations, webhooks, events, API keys, knowledge) with “view / edit / action” summary.
5. **Audit:** All sensitive actions are logged in audit-service; how to query (Events section, filter by action prefix `admin_`).
6. **Security:** Do not share super admin credentials; use separate account from personal; rotate credentials; restrict admin URL in production.

---

## STEP 9 — Output Summary

### 1. Super Admin Architecture Design

- **Single admin API** at `/api/admin/**`, enforced by gateway (JWT with `ROLE_SUPER_ADMIN`).
- **Recommended:** Dedicated **admin-service** that orchestrates existing microservices via internal APIs and writes all admin actions to audit-service.
- **Identity:** New global role `ROLE_SUPER_ADMIN` in identity-service (no tenant); JWT includes it for gateway and admin-service.
- **Frontend:** Separate Internal Admin Dashboard (or module) with sections: Overview, Users, Organizations, Subscriptions, Payments, Bots, Conversations, Webhooks, Events, API Keys, Knowledge, Health/Observability.

### 2. Required Endpoints (Summary)

- **Overview:** `GET /api/admin/overview`
- **Users:** `GET/PATCH/POST` as in table above (list, detail, status, reset-password, verify-email, impersonate).
- **Organizations:** `GET /api/admin/organizations`, `GET/PATCH /api/admin/organizations/{id}`.
- **Subscriptions:** `GET /api/admin/subscriptions`, `GET/PATCH /api/admin/subscriptions/{id}`.
- **Payments:** `GET /api/admin/payments`, `GET /api/admin/payments/callbacks`, `POST .../sync`.
- **Bots:** `GET /api/admin/bots`, `GET/PATCH /api/admin/bots/{id}`, `PATCH .../active`.
- **Conversations:** `GET /api/admin/conversations`, `GET /api/admin/conversations/{id}`.
- **Webhooks:** `GET /api/admin/webhooks/endpoints`, `GET /api/admin/webhooks/deliveries`, `POST .../deliveries/{id}/retry`.
- **Events:** `GET /api/admin/events`, `GET /api/admin/events/export`.
- **API Keys:** `GET /api/admin/api-keys`, `DELETE /api/admin/api-keys/{id}`.
- **Knowledge:** `GET /api/admin/knowledge/bots/{botId}/chunks`, `POST .../reprocess`.
- **Health:** `GET /api/admin/health`, `GET /api/admin/health/services`.

### 3. Required UI Sections

- Overview (metrics + alerts).
- Users, Organizations, Subscriptions, Payments, Bots, Conversations, Webhooks, Events, API Keys, Knowledge (each with list, filters, detail, and safe actions as above).
- Observability: system health, service status, failed webhooks/payments, rate limits.

### 4. Security Considerations

- **Strict authorization:** Only `ROLE_SUPER_ADMIN`; gateway and admin-service both enforce.
- **No tenant mixing:** Super admin is global; do not scope admin APIs by organization for access control (only for filtering).
- **Audit:** All admin mutations logged with admin user id, action, resource, metadata.
- **Secrets:** Never expose raw passwords, API keys, or webhook secrets; mask or show “last used”.
- **Impersonation:** If supported, short-lived token, mandatory audit, and optional extra confirmation.
- **Production:** Admin URL separate or VPN-only; rate limit and IP allowlist; strong credentials and MFA for super admin accounts.

### 5. Implementation Roadmap

| Phase | Scope | Deliverables |
|-------|--------|--------------|
| **1. Identity & gateway** | Add `ROLE_SUPER_ADMIN`, assign to seed user; gateway route `/api/admin/**` + JWT check | identity-service: role/flag + internal admin user list; gateway: route + filter |
| **2. Admin-service skeleton** | New service, security (only super admin), health aggregate | admin-service repo, `/api/admin/health`, `/api/admin/overview` (stub), docker/gateway |
| **3. Read-only admin APIs** | Users, orgs, subscriptions (read), bots, webhooks, events, API keys, knowledge (read) | Internal endpoints in each service or admin-service clients; GET list/detail for all sections. **Done (core):** identity `/api/internal/admin/users`, `/organizations`; subscription `/api/internal/admin/subscriptions`; bot-catalog `/api/internal/admin/bots`; admin-service proxies at `/api/admin/users`, `/organizations`, `/subscriptions`, `/bots`. Webhooks, events, API keys, knowledge (read) pendientes. |
| **4. Safe write actions** | User status, verify email, reset password; org edit; subscription plan/credits; bot active; webhook retry; revoke API key | PATCH/POST/DELETE in admin-service (or services) + audit for each. **Done (core):** identity PATCH/POST users status, verify-email, reset-password + audit; subscription PATCH plan + audit; bot-catalog PATCH bot active + audit; gateway añade X-Admin-User-Id desde JWT. Org edit, webhook retry, revoke API key pendientes. |
| **5. Payments & debugging** | Payment list (and callbacks if stored), “trigger subscription sync” | payment-service read model or MP + subscription sync endpoint. **Done:** GET /api/admin/payments/status; POST /api/admin/subscriptions/trigger-activation; payment GET /api/internal/admin/status; subscription trigger-activation + audit. |
| **6. Admin dashboard UI** | Login + guard; Overview; list/detail/filters for each section; safe action buttons | **Done:** Angular dashboard: guard `superAdminGuard`; `AuthService.isSuperAdmin()` + persistencia en login/me; sidebar link "Super Admin" solo si super admin; rutas `/admin`, `/admin/users`, `/admin/users/:id`, `/admin/organizations`, `/admin/subscriptions`, `/admin/bots`, `/admin/payments`; Overview con métricas y health; listados con paginación y filtros (usuarios); detalle usuario con acciones (cambio estado, verificar email, reset password); suscripciones con disparo manual de activación; estilos admin compartidos. |
| **7. Observability & audit** | Health in UI, failed webhooks/payments widgets, rate limits; audit events with `admin_` prefix | Dashboard widgets; audit-service query; docs |
| **8. Optional** | Impersonation, knowledge reprocess, export events | Implement and document |

---

*This document is the single source of truth for the Internal Super Admin System. Implementation should follow this design and update the doc for any approved deviations.*
