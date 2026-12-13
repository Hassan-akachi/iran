# Ìran API

**A private family-history platform.** Families build their lineage together on an interactive tree, and keep memories, photos and life stories attached to the people in it.

This repository is the backend: a Spring Boot 3 REST API on PostgreSQL. It's built as a modular monolith with JWT authentication, per-family role-based access, graph algorithms for kinship, and direct-to-storage media uploads.

| | |
|---|---|
| **Live API** | https://iran-9y74.onrender.com/swagger-ui.html |
| **Demo login** | `demo@iran.app` / `Ogunleye2026!`. Owner of a sample four-generation family. |
| **Client** | Flutter app for Android, iOS and web (`iran_app/`) |

> The live instance runs on a free tier and sleeps after 15 minutes idle. The first request can take about a minute.

---

## Features

- **Family graph:** people connected by parent and spouse relationships. Generations are computed automatically, and cycles are rejected.
- **Kinship engine:** "How are we related?" returns the exact term, such as *first cousin once removed* or *aunt's husband*, and the path between two people.
- **Profiles without accounts:** add ancestors and newborns who will never log in. Relatives claim their profile when they join, and everything already linked stays.
- **Accounts and security:** JWT access tokens, rotating refresh tokens with reuse detection, BCrypt passwords.
- **Per-family roles:** Owner, Admin, Editor, Contributor, Viewer, enforced on every endpoint.
- **Invites:** human-friendly codes (`K7MQ-4XPA`) with expiry, use limits and optional profile linking.
- **Memories library:** personal, generation and whole-family memories with photos, videos and voice notes. Cursor pagination and idempotent creation.
- **Rich profiles:** biography, education, place of birth, contact details, social links (normalised and validated), profile photo.
- **Family details:** description, origin, motto and logo.
- **Reminders:** an hourly job finds each user's birthdays, anniversaries and events at the hour they chose, in their own time zone. It delivers them as push notifications (Firebase Cloud Messaging) and to an in-app inbox, exactly once, through a retrying background queue with a dead-letter store.
- **Health history with per-record privacy:**
  - Conditions, allergies, medication, surgeries, genotype, blood group and cause of death.
  - Each record is *only me*, *close family* or *whole family*.
  - "Runs in the family" patterns, such as hypertension in your father, grandfather and uncle, are built only from records you're allowed to see.
  - Genotype odds for a couple's children flag sickle-cell risk (AS + AS → 25% SS).
- **Family calendar:** birthdays, wedding anniversaries and remembrance days are computed from the tree, so nobody types them in. They're merged with member-created events (reunions, naming ceremonies, meetings) that have RSVPs and guest counts.

## Tech stack

| Area | Technology |
|---|---|
| Language and framework | Java 21, Spring Boot 3.5 (Web, Data JPA, Security, Validation, Actuator) |
| Database | PostgreSQL 16 (Neon in production), Flyway migrations |
| Authentication | Spring Security OAuth2 Resource Server (JWT, HS256), BCrypt |
| Media | Cloudinary (signed direct uploads, on-the-fly transformations) |
| API docs | springdoc-openapi (Swagger UI) |
| Testing | JUnit 5, AssertJ, Mockito |
| Delivery | Docker (multi-stage), GitHub Actions CI, Render |

## Architecture

```mermaid
flowchart LR
    App[Flutter app<br/>Android · iOS · Web] -->|HTTPS + JWT| API
    App -->|signed upload| CDN[(Cloudinary)]
    subgraph API[Spring Boot API]
        direction TB
        F[Security filter<br/>JWT validation] --> C[Controllers]
        C --> A[FamilyAccess<br/>role check]
        A --> S[Services<br/>rules + transactions]
        S --> R[Repositories]
    end
    R --> DB[(PostgreSQL)]
    S -. builds URLs .-> CDN
```

Each product area is its own package: `auth`, `member`, `invite`, `family`, `person`, `relationship`, `kinship`, `memory`, `media`, `common`. Each one follows Controller → Service → Repository. The kinship algorithms and business rules are plain Java with no Spring, so they're fast to unit-test.

### Data model

```mermaid
erDiagram
    FAMILIES ||--o{ PERSONS : contains
    FAMILIES ||--o{ RELATIONSHIPS : contains
    PERSONS ||--o{ RELATIONSHIPS : "from / to"
    FAMILIES ||--o{ FAMILY_MEMBERS : has
    USERS ||--o{ FAMILY_MEMBERS : joins
    PERSONS |o--o| FAMILY_MEMBERS : "claimed by"
    FAMILIES ||--o{ INVITES : issues
    FAMILIES ||--o{ MEMORIES : holds
    MEMORIES ||--o{ MEMORY_MEDIA : has
    MEMORIES }o--o{ PERSONS : tags
    PERSONS ||--o{ PERSON_SOCIAL_LINKS : has
```

Only two relationship types are stored: `PARENT_OF` and `SPOUSE_OF`. Everything else (siblings, cousins, in-laws) is derived, so it can never go out of sync.

## Getting started

**Prerequisites:** Java 21, Maven 3.9+, and PostgreSQL 13+ (Docker or a local install).

```bash
git clone <this-repo> && cd iran-backend
docker compose up -d        # PostgreSQL on localhost:5432
mvn test                    # unit tests
mvn spring-boot:run         # API on http://localhost:8080
```

On startup, Flyway creates the schema and seeds a demo family. Open http://localhost:8080/swagger-ui.html, call `POST /api/v1/auth/login` with the demo account, click **Authorize**, and paste the `accessToken`. `requests.http` has a full walkthrough you can run from IntelliJ.

### Configuration

| Variable | Purpose | Default (local) |
|---|---|---|
| `DB_URL` | JDBC URL, e.g. `jdbc:postgresql://host/db?sslmode=require` | `jdbc:postgresql://localhost:5432/iran` |
| `DB_USERNAME` / `DB_PASSWORD` | Database credentials | `iran` / `iran` |
| `JWT_SECRET` | HMAC secret, at least 32 characters (`openssl rand -base64 48`) | dev-only value |
| `JWT_ACCESS_TTL` / `JWT_REFRESH_TTL` | Token lifetimes | `15m` / `30d` |
| `CLOUDINARY_CLOUD_NAME` / `_API_KEY` / `_API_SECRET` | Media uploads. Optional: everything else works without them. | empty |
| `CORS_ORIGINS` | Allowed web origins, comma-separated | `http://localhost:5000,http://localhost:8081` |
| `FCM_SERVICE_ACCOUNT` | Firebase service-account JSON (raw or base64). Optional: without it, reminders go to the inbox only. | empty |
| `FCM_PROJECT_ID` | Firebase project id (defaults to the one in the service account) | empty |
| `QUEUE_MODE` | `memory` (background thread) or `rabbit` (durable RabbitMQ queue with dead-letter queue) | `memory` |
| `RABBITMQ_URL` | e.g. a free CloudAMQP `amqps://…` URL, when `QUEUE_MODE=rabbit` | `amqp://guest:guest@localhost:5672` |
| `PORT` | HTTP port (set by Render) | `8080` |

## API overview

All routes are under `/api/v1`. Errors use [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) `ProblemDetail` JSON. The full reference is in Swagger UI.

| Area | Endpoints | Minimum role |
|---|---|---|
| Auth | `POST /auth/register`, `/login`, `/refresh`, `/logout` · `GET /me` | none / logged in |
| Families | `GET /families` · `POST /families` · `GET /families/{id}` · `PUT /families/{id}` · `DELETE /families/{id}` | member / any / Viewer / Admin / Owner |
| Tree | `GET /families/{id}/graph` · `GET /families/{id}/kinship?from=&to=` | Viewer |
| People | `GET`, `POST /families/{id}/persons` · `GET`, `PUT`, `DELETE /families/{id}/persons/{personId}` | Viewer to read, Editor to change |
| Relationships | `POST`, `DELETE /families/{id}/relationships` | Editor |
| Members | `GET /families/{id}/members` · `PATCH`, `DELETE …/members/{memberId}` · `PUT …/members/me/person` | Viewer / Admin / Viewer |
| Invites | `GET`, `POST`, `DELETE /families/{id}/invites` · `GET /invites/{code}` · `POST /invites/{code}/accept` | Admin / logged in |
| Memories | `GET`, `POST /families/{id}/memories` · `GET`, `PUT`, `DELETE …/memories/{memoryId}` · `GET /families/{id}/generations` | Viewer / Contributor / creator or Editor |
| Calendar | `GET /families/{id}/calendar?from=&to=` (max 400 days) | Viewer |
| Events | `POST /families/{id}/events` · `GET`, `PUT`, `DELETE …/events/{eventId}` · `PUT …/events/{eventId}/rsvp` | Contributor / Viewer / creator or Editor / Viewer |
| Notifications | `POST /me/devices`, `/me/devices/remove` · `GET`, `PUT /me/reminder-settings` · `GET /me/notifications` · `POST /me/notifications/read-all`, `/me/notifications/test` | logged in |
| Health | `GET`, `POST /families/{id}/persons/{personId}/health` · `PUT`, `DELETE …/health/{recordId}` | Viewer, then filtered by each record's privacy. Owner of the profile, or Contributor for an unclaimed profile |
| Uploads | `POST /families/{id}/uploads/signature` | Contributor |

### Roles

| Role | Can |
|---|---|
| Viewer | See the tree, profiles, members and memories |
| Contributor | + add memories, and edit their own |
| Editor | + add, edit and remove people and relationships |
| Admin | + invite, manage members up to Editor, edit family details |
| Owner | + manage Admins, delete the family (one per family) |

## Engineering highlights

- **Graph algorithms:** breadth-first search for kinship paths and cycle detection; lowest-common-ancestor mapping for relationship terms; memoised generation numbering.
- **Stateless auth with real revocation:** short-lived JWTs, plus one-time refresh tokens stored only as SHA-256 hashes. Reusing a token revokes every session for that user.
- **Authorization that doesn't leak:** non-members get `404`, not `403`.
- **Concurrency control:** optimistic locking (`@Version`) for profile edits; pessimistic row locks (`SELECT … FOR UPDATE`) for single-use invites.
- **Keyset pagination:** an opaque cursor over `(created_at, id)`, backed by an index that matches the `ORDER BY` exactly.
- **Idempotent writes:** an `Idempotency-Key` header plus a unique constraint stop duplicate memories when the app retries.
- **No N+1 queries:** the tree loads in two queries, and feeds load media and creators with `IN (…)` queries and batch fetching.
- **Defence in depth:** rules are checked in Java (for clear errors) and again by database `CHECK`, `UNIQUE` and foreign-key constraints.
- **Safe user links:** social profiles are normalised server-side, and only `http(s)` URLs are stored, which prevents stored XSS.
- **Direct-to-storage uploads:** the API signs uploads scoped to the family's folder, so files never pass through the 512 MB server.
- **Computed, not stored:** yearly occurrences come from birth, death and wedding dates, so they can't drift. 29 February birthdays fall on 28 February in other years. All-day events are stored at 12:00 UTC, so the date is the same for relatives from UTC−11 to UTC+11. Timed events keep their instant, and each relative sees them in local time.
- **Exactly-once reminders:** before queueing, the scheduler inserts `(user, item, date)` into `reminder_log` with `ON CONFLICT DO NOTHING`. A re-run, or two server instances, can't send the same reminder twice. Delivery is retry-safe too: the inbox row's id is the job id.
- **Queue behind an interface:** `ReminderQueue` has an in-memory implementation (retries with backoff, then `dead_letters`) and a RabbitMQ one (durable queue, retry, dead-letter exchange). They're switched by configuration, with no code change.
- **FCM without the Firebase SDK:** the server signs its own RS256 JWT with the service-account key (OAuth 2.0 JWT-bearer flow), swaps it for an access token cached for about an hour, and calls the FCM HTTP v1 API with the JDK `HttpClient`. That keeps dozens of Google libraries off a 512 MB server. Expired device tokens are removed automatically.
- **Privacy by data owner, not by role:**
  - Health records belong to the person, not the family. An Admin can't read your *only me* allergy, but your sister can read your *close family* genotype.
  - Records you can't see are filtered out *before* patterns and genotype odds are computed, so a pattern can't leak a private record.
  - A hidden record returns `404`, the same as a missing one, so it can't be probed for.
  - The database enforces one genotype and one blood group per person with a partial unique index, and only valid values with `CHECK`s.
- **Runs in 512 MB:** the JVM is tuned (heap, metaspace, code cache, thread stacks, GC) and the connection and thread pools are sized for the free tier.

A detailed technical guide, with design decisions, trade-offs and interview Q&A mapped to backend engineering topics, is kept alongside this project.

## Testing

```bash
mvn test
```

Unit tests cover the kinship engine and graph rules on a seeded four-generation family, role and membership rules, memory rules, cursor encoding, Cloudinary signing (against Cloudinary's documented example), social-link normalisation (including rejecting `javascript:` links), calendar date rules (leap-day birthdays, year windows), reminder planning (time zones, days-before, stable keys), the FCM JWT assertion, invite codes, token hashing, and health privacy rules (close family, who may add and edit, blood-relative degrees), family-pattern grouping and genotype odds. CI runs the full suite on every push.

## Deployment

The production setup costs nothing:

- **Database:** [Neon](https://neon.com) PostgreSQL. Use the direct (non-pooled) host with `?sslmode=require`.
- **API:** [Render](https://render.com) web service from this repo, Docker runtime, health check `/actuator/health`. Set the variables listed under Configuration.
- **Memory:** on the 512 MB free instance, set `JAVA_OPTS=-Xmx220m -Xss512k -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:TieredStopAtLevel=1`, `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=3` and `SERVER_TOMCAT_THREADS_MAX=20`.
- **CI gate:** `.github/workflows/ci.yml` runs on every push. In Render, set Auto-Deploy to **After CI Checks Pass**.

Flyway applies new migrations automatically on each deploy.

**Push notifications:** in the Firebase console, go to Project settings → Service accounts → **Generate new private key**. Paste the whole JSON into `FCM_SERVICE_ACCOUNT` on Render. Treat it like a password and never commit it. Check it works with `POST /api/v1/me/notifications/test`.

**Build reliability:** the POM lists Google's mirror of Maven Central as a fallback, and the Dockerfile retries downloads. A Maven Central outage or block on the build server no longer fails the deploy.

## Project structure

```
src/main/java/com/iran
├── auth/          accounts, login, JWT and refresh tokens, security config
├── member/        roles, membership rules, FamilyAccess (authorization)
├── invite/        invite codes and acceptance
├── family/        families, tree graph, kinship endpoint
├── person/        profiles, social links
├── relationship/  parent/spouse links and family rules
├── kinship/       graph algorithms (pure Java)
├── memory/        memories, feed search, cursor, idempotency
├── calendar/      computed occurrences, events, RSVPs
├── health/        health records, privacy rules, family patterns, genotype odds
├── notify/        reminder scheduler and planner, queues, FCM client, inbox, devices
├── media/         Cloudinary signing and URLs
└── common/        errors, CORS, OpenAPI
src/main/resources/db/migration   V1–V8 Flyway migrations
```

## Roadmap

- [ ] Integration tests with Testcontainers
- [ ] Rate limiting on login and invite acceptance (Bucket4j)
- [ ] Redis cache for the tree graph, invalidated after commit
- [ ] Email reminders and a weekly family digest
- [ ] Background jobs with RabbitMQ: media cleanup, dead-letter queue, outbox
- [x] Health history with per-record privacy
- [ ] GEDCOM import/export and printable tree PDF
- [ ] Structured logging, Prometheus metrics, tracing
