# Ìran API (v0.2)

Spring Boot backend for **Ìran**, a private family-tree app: lineage, memories, health history and events.

- **v0.1:** families, people, relationships, the tree graph, "how are we related?"
- **v0.2:** accounts (JWT login), family roles, permission checks on every endpoint, invites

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
| GET / POST | `/api/v1/families/{id}/invites` | ADMIN |
| DELETE | `/api/v1/families/{id}/invites/{inviteId}` | ADMIN (revoke) |
| GET | `/api/v1/invites/{code}` | logged in (preview) |
| POST | `/api/v1/invites/{code}/accept` | logged in |

## How the code is organised

```
com.iran
├── auth/          users, login, JWT + refresh tokens, SecurityConfig
├── member/        roles, membership rules, FamilyAccess (the permission check)
├── invite/        invite codes, accept with row locking
├── family/        families, /graph, /kinship
├── person/        people on the tree
├── relationship/  links between people + family rules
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
- [ ] Memories (personal, generation, whole family) with photo upload
- [ ] GitHub Actions: run `mvn test` on every pull request
