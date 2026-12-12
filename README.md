# Ìran API (v0.4)

**Live:** https://iran-9y74.onrender.com/swagger-ui.html · demo login `demo@iran.app` / `Ogunleye2026!`

Spring Boot backend for **Ìran**, a private family-tree app: lineage, memories, health history and events.

- **v0.1:** families, people, relationships, the tree graph, "how are we related?"
- **v0.2:** accounts (JWT login), family roles, permission checks on every endpoint, invites
- **v0.4:** richer profiles (middle name, place of birth, biography, education, photo, phone, address, social links, explicit living status) and family details (description, origin, motto, logo)
- **v0.3:** memories library (personal, generation, whole family) with photo, video and voice-note uploads, cursor pagination, idempotent creates, CI

## Run it locally

You need **Java 21**, **Maven 3.9+** and PostgreSQL 13+ (via Docker, or installed locally).

```bash
docker compose up -d          # PostgreSQL on localhost:5432 (or use your local Postgres)
mvn test                      # unit tests (stop the app first)
mvn spring-boot:run           # API on http://localhost:8080
```

Flyway creates the tables and loads the demo data on startup:

- `V1`: the schema
- `V2`: the Ogunleye family
- `V3`: accounts, members, invites, and a demo login

**Demo login:** `demo@iran.app` / `Ogunleye2026!`. It is the OWNER of the Ogunleye family, linked to Tolulope on the tree.

Other useful links:

- **Swagger UI:** http://localhost:8080/swagger-ui.html. Call `/auth/login`, click **Authorize**, then paste the `accessToken`.
- **`requests.http`:** a full walkthrough from login to invite to accept, with a second account.

## People are not accounts

A **person** is someone on the tree. A **user** is a login. They're separate tables on purpose:

- You can add your great-grandfather, or a baby born yesterday, and connect them to parents and children. Neither ever needs an account.
- When a relative joins later, their account **claims** their existing profile. There are two ways:
  1. An admin creates an invite for that person (`POST /invites` with `personId`). Accepting it links the account to the profile automatically.
  2. A member taps "That's me" (`PUT /families/{id}/members/me/person`).
- Claiming is the merge. Nothing is copied or lost: the relationships and memories already on the profile stay, and the account simply points at it. A profile can be claimed by only one account (`UNIQUE (family_id, person_id)`).

## How login works

```
1. POST /auth/login           → { accessToken (15 min), refreshToken (30 days) }
2. Every request              → header  Authorization: Bearer <accessToken>
3. Access token expired (401) → POST /auth/refresh with the refreshToken → a NEW pair
4. Log out                    → POST /auth/logout with the refreshToken
```

- **Access token:** a signed JWT (HS256). Its `sub` claim is the user id. The API validates it on every request and keeps no server-side session.
- **Refresh token:** 256 random bits. Only its SHA-256 hash is stored. Each one works **once** (rotation). If a used token is presented again, it was probably stolen, so the user is logged out everywhere (reuse detection).
- **Passwords:** hashed with BCrypt. Login gives the same message, and takes the same time, for an unknown email and a wrong password. That stops attackers from finding out which emails have accounts.

## Roles (per family)

| Role | Can do |
|---|---|
| VIEWER | See the tree, people, members |
| CONTRIBUTOR | + add memories (coming next) |
| EDITOR | + add, edit and delete people and relationships |
| ADMIN | + invite, change roles of editors and below, remove members |
| OWNER | + manage admins, delete the family (one per family) |

The rules are in `member/MembershipRules.java` (pure Java, fully unit-tested):

- Nobody can become OWNER through an invite or a role change.
- Only the OWNER can create, promote or demote ADMINs.
- Nobody can change their own role.
- Anyone except the owner can leave a family.
- **Non-members get 404, not 403**, so outsiders can't even tell that a family exists.

## Endpoints

| Method | Path | Who |
|---|---|---|
| POST | `/api/v1/auth/register`, `/login`, `/refresh`, `/logout` | anyone |
| GET | `/api/v1/me` | logged in |
| GET / POST | `/api/v1/families` | my families / create one (you become OWNER) |
| GET / DELETE | `/api/v1/families/{id}` | VIEWER / OWNER |
| GET | `/api/v1/families/{id}/graph` | VIEWER |
| GET | `/api/v1/families/{id}/kinship?from=&to=` | VIEWER |
| GET / POST | `/api/v1/families/{id}/persons` | VIEWER / EDITOR |
| GET / PUT / DELETE | `/api/v1/families/{id}/persons/{personId}` | VIEWER / EDITOR / EDITOR |
| POST / DELETE | `/api/v1/families/{id}/relationships[/{relId}]` | EDITOR |
| GET | `/api/v1/families/{id}/members` | VIEWER |
| PATCH / DELETE | `/api/v1/families/{id}/members/{memberId}` | ADMIN (DELETE yourself = leave) |
| PUT | `/api/v1/families/{id}/members/me/person` | VIEWER ("that's me on the tree") |
| PUT | `/api/v1/families/{id}` | ADMIN (name, description, origin, motto, logo) |
| POST | `/api/v1/families/{id}/uploads/signature` | CONTRIBUTOR (any upload: photos, profile pictures, logos) |
| GET / POST | `/api/v1/families/{id}/invites` | ADMIN |
| DELETE | `/api/v1/families/{id}/invites/{inviteId}` | ADMIN (revoke) |
| GET | `/api/v1/invites/{code}` | logged in (preview) |
| POST | `/api/v1/invites/{code}/accept` | logged in |
| GET | `/api/v1/families/{id}/memories?scope=&generation=&personId=&year=&cursor=&size=` | VIEWER |
| GET | `/api/v1/families/{id}/memories/{memoryId}` | VIEWER |
| POST | `/api/v1/families/{id}/memories` (optional `Idempotency-Key` header) | CONTRIBUTOR |
| PUT / DELETE | `/api/v1/families/{id}/memories/{memoryId}` | creator, or EDITOR |
| POST | `/api/v1/families/{id}/memories/upload-signature` | CONTRIBUTOR |
| GET | `/api/v1/families/{id}/generations` | VIEWER (album cards) |

## How the code is organised

```
com.iran
├── auth/          users, login, JWT + refresh tokens, SecurityConfig
├── member/        roles, membership rules, FamilyAccess (the permission check)
├── invite/        invite codes, accept with row locking
├── family/        families, /graph, /kinship
├── person/        people on the tree
├── relationship/  links between people + family rules
├── memory/        memories, feed query, cursor, idempotency keys
├── media/         Cloudinary signing and delivery URLs
├── kinship/       pure-Java graph algorithms
└── common/        errors (ProblemDetail), CORS, Swagger
```

## Key engineering decisions

**Tree and data**
- **A family is a graph, not a tree.** Only `PARENT_OF` and `SPOUSE_OF` are stored. Words like "aunt" are calculated with breadth-first search over a lowest common ancestor.
- **Cycle detection on insert**, so nobody becomes their own ancestor.
- **Two queries per tree load**, joined in memory, to avoid N+1 queries.
- **Flyway owns the schema.** Hibernate only validates it.
- **Optimistic locking** (`@Version`) on people, and consistent RFC 9457 errors.

**Security**
- **Authentication vs authorization.** Spring Security answers *who are you?* (JWT). `FamilyAccess.require(familyId, role)` answers *what may you do in this family?*.
- **Pessimistic locking on invite accept.** `SELECT … FOR UPDATE` stops two people using a single-use code at the same moment, which would otherwise be a race condition.
- **Invite codes** look like `K7MQ-4XPA`: no 0/O/1/I/L, easy to read out over the phone or WhatsApp.

**Profiles (v0.4)**
- **Social links are normalised and checked on the server.** A username like `@tolu` becomes `https://www.instagram.com/tolu`, and a WhatsApp number becomes `https://wa.me/234…`. Anything that isn't http(s) is rejected (`javascript:` links would be stored XSS). A database CHECK enforces the same rule.
- **`is_living` is explicit.** Someone can be known to have died without a known date. The rule "has a death date → not living" is enforced in both Java and a CHECK constraint.
- **Profile photos and logos store the Cloudinary `public_id`.** The server builds the URL itself: a face-centred square crop for people (`g_face`), fit-inside for logos.

**Memories (v0.3)**
- **Cursor (keyset) pagination.** The next page is *"older than the last item I saw"* (`created_at`, `id`), not OFFSET. It doesn't slow down deep in the feed, and nothing shifts or duplicates when new memories are posted. The index `(family_id, created_at DESC, id DESC)` matches the ORDER BY exactly.
- **Idempotency-Key on create.** A retry after a network drop returns the same memory (200) instead of a duplicate. A `UNIQUE(user_id, key)` constraint resolves two simultaneous retries.
- **No N+1 queries on the feed.** One query fetches the page, one fetches all its media (`IN (...)`), one fetches the creators, and the tagged people load in batches (`default_batch_fetch_size`).
- **Database CHECK constraints back up the Java rules.** For example, a GENERATION memory must have a generation number, and other kinds must not.
- **Deleting a memory doesn't delete its files from Cloudinary yet.** That becomes a background job with RabbitMQ in Phase 3, so users don't wait on a slow external call.

## Memories and uploads

Three kinds of memory:

- **PERSONAL:** about tagged people. At least one person must be tagged.
- **GENERATION:** a shared album for one generation number.
- **FAMILY:** for the whole family.

**Uploading a photo goes straight from the app to Cloudinary** (direct-to-storage, like S3 pre-signed URLs):

1. The app calls `POST /memories/upload-signature`. The API checks the user's role and returns a signature for the family's folder `iran/<familyId>`.
2. The app uploads the file to the returned `uploadUrl`, sending `api_key`, `timestamp`, `folder` and `signature`.
3. Cloudinary returns a `public_id`. The app sends it in `media: [{ "publicId": "...", "kind": "PHOTO" }]` when it creates the memory.
4. The API accepts only `publicId`s inside that family's folder, and builds the delivery and thumbnail URLs itself.

Why upload this way: files never pass through our 512 MB server, and the Cloudinary secret never leaves the server.

**Cloudinary setup:**

1. Create a free account at cloudinary.com.
2. Copy the cloud name, API key and API secret into `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY` and `CLOUDINARY_API_SECRET`. Locally they go in your run configuration; in production, in Render.

Without these variables, everything except uploads still works.

## Deploy (free)

1. **Database: [Neon](https://neon.com).** Copy the connection details. Keep `?sslmode=require` in the JDBC URL.
2. **API: [Render](https://render.com).** Create a Web Service from this repo with the Docker runtime and this health check path: `/actuator/health`. Set these environment variables:
   - `DB_URL` = `jdbc:postgresql://<neon-host>/<db>?sslmode=require`
   - `DB_USERNAME` and `DB_PASSWORD`
   - `JWT_SECRET`: a long random value, for example from `openssl rand -base64 48`. Never commit it.
   - `CORS_ORIGINS`: your Flutter web URL
3. The free instance sleeps after 15 minutes idle. The first request after that takes about a minute.

## What's next

- [ ] Integration tests with Testcontainers and `spring-security-test`
- [ ] Rate limiting on login and invite accept (Bucket4j)
- [ ] Nuclear and extended view endpoints
- [x] GitHub Actions CI (`.github/workflows/ci.yml`). In Render → Settings, set Auto-Deploy to **After CI Checks Pass**
- [ ] Calendar: birthdays, anniversaries, remembrance days, events with RSVP
- [ ] Background jobs: thumbnail cleanup, reminders (RabbitMQ)
