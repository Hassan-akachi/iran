# Ìran API (v0.1)

Spring Boot backend for **Ìran**, a private family-tree app: lineage, memories, health history and events.
This is v0.1: families, people, relationships, the tree graph, and "how are we related?".

## Run it locally

You need **Java 21**, **Maven 3.9+** and **Docker**.

```bash
docker compose up -d          # starts PostgreSQL on localhost:5432
mvn spring-boot:run           # starts the API on http://localhost:8080
mvn test                      # runs the unit tests
```

On startup Flyway creates the tables (`V1__init.sql`) and loads the demo **Ogunleye family** (`V2__seed_demo_family.sql`).

- Swagger UI: http://localhost:8080/swagger-ui.html
- Health check: http://localhost:8080/actuator/health
- Ready-made requests: `requests.http`

Optional: run `mvn wrapper:wrapper` once to add `./mvnw`, so others can build without installing Maven.

## Endpoints

| Method | Path | What it does |
|---|---|---|
| POST | `/api/v1/families` | Create a family |
| GET | `/api/v1/families/{id}` | Get a family |
| GET | `/api/v1/families/{id}/graph` | All people (with generation numbers) and relationships, for the tree screen |
| GET | `/api/v1/families/{id}/kinship?from=&to=` | "How are we related?", with the path between them |
| POST | `/api/v1/families/{id}/persons` | Add a person |
| GET / PUT / DELETE | `/api/v1/families/{id}/persons/{personId}` | Read, update, delete a person |
| POST | `/api/v1/families/{id}/relationships` | Link two people (`PARENT_OF` or `SPOUSE_OF`) |
| DELETE | `/api/v1/families/{id}/relationships/{relId}` | Remove a link |

## How the code is organised

A **modular monolith**: one app, one package per area of the product.

```
com.iran
├── common/        errors (ProblemDetail JSON), CORS
├── family/        Family entity, /graph and /kinship endpoints
├── person/        Person entity, CRUD
├── relationship/  Relationship entity, family rules (no cycles, max 2 parents)
└── kinship/       pure-Java graph algorithms (no Spring) → easy to unit test
```

Each area follows the same layers: **Controller** (HTTP) → **Service** (rules, transactions) → **Repository** (database).

## Key engineering decisions

- **A family is a graph, not a tree.** Only two edge types are stored (`PARENT_OF`, `SPOUSE_OF`). Words like "aunt" or "first cousin once removed" are calculated, never stored, so they can't go out of sync.
- **Kinship uses breadth-first search.** It finds each person's ancestors with their distance, picks the closest shared ancestor, and turns `(generations up, generations down)` into a word. A second BFS returns the shortest path between the two people.
- **Cycle detection on insert.** Before saving `A PARENT_OF B`, a BFS checks that A isn't already B's descendant.
- **Generations are computed.** A child sits one generation below their parents. A married-in spouse takes their partner's generation.
- **Two queries per tree load.** The graph endpoint loads all people and all relationships at once and builds the graph in memory. That avoids the N+1 query problem.
- **Flyway owns the schema.** Hibernate only validates it (`ddl-auto: validate`).
- **Optimistic locking** (`@Version`) on people. Two relatives editing the same person get a 409 instead of silently overwriting each other.
- **Consistent errors.** All errors use RFC 9457 `ProblemDetail`: 400 for validation, 404 for not found, 409 for conflicts, 422 for broken family rules.

## Deploy (free)

1. **Database: [Neon](https://neon.com).** Create a project and copy the connection details. In the JDBC URL, keep `?sslmode=require`.
2. **API: [Render](https://render.com).** Create a new Web Service from this GitHub repo, choose the Docker runtime, and set these environment variables:
   - `DB_URL` = `jdbc:postgresql://<neon-host>/<db>?sslmode=require`
   - `DB_USERNAME`, `DB_PASSWORD`
   - `CORS_ORIGINS` = your Flutter web URL
   - Health check path: `/actuator/health`
3. The free instance sleeps after 15 minutes idle. The first request after that takes about a minute.

## What's next (v0.1 → v0.2)

- [ ] Integration tests with Testcontainers (real Postgres)
- [ ] Sign-up and login with Spring Security and JWT
- [ ] Family members and roles (OWNER, ADMIN, EDITOR, CONTRIBUTOR, VIEWER), and permission checks on every endpoint
- [ ] Invites with expiring codes
- [ ] Nuclear and extended view endpoints
- [ ] GitHub Actions: run `mvn test` on every pull request
