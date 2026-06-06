# bookstore-panache-graphql

A **reactive GraphQL bookstore service** built with [Quarkus](https://quarkus.io/), demonstrating the fusion of **Hibernate Reactive + Panache** for non-blocking database access and **SmallRye GraphQL** (MicroProfile GraphQL) for the code-first API layer. Every operation from the HTTP endpoint down to the database runs on the **Vert.x event loop** via [Mutiny](https://smallrye.io/smallrye-mutiny/) `Uni<T>`, making the service fully reactive end-to-end.

---

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Domain Model](#domain-model)
- [GraphQL API](#graphql-api)
  - [Queries](#queries)
  - [Mutations](#mutations)
- [Reactive Persistence Layer](#reactive-persistence-layer)
  - [Entity Design](#entity-design)
  - [Repository Pattern](#repository-pattern)
  - [Session & Transaction Management](#session--transaction-management)
- [Key Patterns Demonstrated](#key-patterns-demonstrated)
- [Configuration](#configuration)
- [Seed Data](#seed-data)
- [Running the Application](#running-the-application)
  - [Dev Mode](#dev-mode)
  - [Packaging](#packaging)
  - [Native Image](#native-image)
  - [Docker Containers](#docker-containers)
- [Testing](#testing)
- [Related Guides](#related-guides)

---

## Architecture Overview

```
┌──────────────────────────────────────────────────┐
│                  GraphQL Client                    │
│           (HTTP POST /graphql)                     │
└─────────────────┬────────────────────────────────┘
                  │ JSON
┌─────────────────▼────────────────────────────────┐
│         SmallRye GraphQL (code-first)             │
│    @GraphQLApi  →  @Query  /  @Mutation           │
│    Returns Uni<T> — non-blocking on event loop     │
└─────────────────┬────────────────────────────────┘
                  │ Mutiny Uni<T>
┌─────────────────▼────────────────────────────────┐
│     GraphQLAuthorService / GraphQLBookService     │
│    @WithSession / @WithTransaction / Panache.withSession() │
└─────────────────┬────────────────────────────────┘
                  │ PanacheRepository.Reactive
┌─────────────────▼────────────────────────────────┐
│     Hibernate Reactive + Panache Entities          │
│    Author extends PanacheEntity                   │
│    Book extends WithId.AutoLong                    │
└─────────────────┬────────────────────────────────┘
                  │ Reactive SQL Client
┌─────────────────▼────────────────────────────────┐
│              PostgreSQL Database                   │
└──────────────────────────────────────────────────┘
```

All layers are **non-blocking**: the GraphQL endpoint returns `Uni<T>`, which SmallRye GraphQL subscribes to on the Vert.x event loop. Hibernate Reactive executes SQL via the reactive PostgreSQL client without blocking worker threads.

---

## Technology Stack

| Layer | Technology | Quarkus Extension |
|---|---|---|
| **GraphQL API** | SmallRye GraphQL (MicroProfile GraphQL) | [`quarkus-smallrye-graphql`](https://quarkus.io/guides/smallrye-graphql) |
| **GraphQL Client** | SmallRye GraphQL Client | [`quarkus-smallrye-graphql-client`](https://quarkus.io/guides/smallrye-graphql-client) |
| **Reactive ORM** | Hibernate Reactive | [`quarkus-hibernate-reactive`](https://quarkus.io/guides/hibernate-reactive) |
| **Simplified Data Access** | Hibernate Reactive Panache | [`quarkus-hibernate-reactive-panache`](https://quarkus.io/guides/hibernate-reactive-panache) |
| **Reactive DB Driver** | Vert.x Reactive PostgreSQL Client | [`quarkus-reactive-pg-client`](https://quarkus.io/guides/reactive-sql-clients) |
| **JDBC Driver** (dev schema management) | PostgreSQL JDBC | [`quarkus-jdbc-postgresql`](https://quarkus.io/guides/datasource) |
| **REST / JSON** | Quarkus REST + Jackson | [`quarkus-rest`](https://quarkus.io/guides/rest) |
| **Reactive Programming** | Mutiny | (included with Quarkus) |
| **CDI** | ArC | [`quarkus-arc`](https://quarkus.io/guides/cdi-reference) |
| **Testing** | JUnit 5, REST Assured, Vert.x Test, WireMock | `quarkus-junit`, `quarkus-test-vertx` |
| **Java** | 21 | — |
| **Quarkus Platform** | 3.33.2 | — |

---

## Project Structure

```
src/
├── main/
│   ├── docker/
│   │   ├── Dockerfile.jvm              # JVM-mode container (UBI9 + OpenJDK 21)
│   │   ├── Dockerfile.legacy-jar       # Legacy JAR packaging container
│   │   ├── Dockerfile.native           # Native executable container (UBI9 minimal)
│   │   └── Dockerfile.native-micro     # Native with micro base image (smallest)
│   ├── java/org/acme/
│   │   ├── entity/
│   │   │   ├── Author.java             # Author entity + reactive repositories
│   │   │   └── Book.java               # Book entity + reactive repository
│   │   └── service/
│   │       ├── GraphQLAuthorService.java  # GraphQL queries & mutations for Author
│   │       └── GraphQLBookService.java    # GraphQL queries & mutations for Book
│   └── resources/
│       ├── application.properties      # Datasource, Hibernate, logging config
│       └── import.sql                  # Seed data (6 authors, 12 books)
└── test/
    └── java/org/acme/
        └── GraphQLEndpointsEmulation.java  # Integration tests with WireMock
```

---

## Domain Model

### `Author` Entity

[`src/main/java/org/acme/entity/Author.java`](src/main/java/org/acme/entity/Author.java:16)

Extends [`PanacheEntity`](https://javadoc.io/doc/io.quarkus/quarkus-hibernate-panache/latest/io/quarkus/hibernate/panache/PanacheEntity.html) which provides an auto-generated `Long id` field. The entity is mapped to the `authors` table.

| Field | Type | Constraints |
|---|---|---|
| `id` | `Long` | Auto-generated (inherited from `PanacheEntity`) |
| `name` | `String` | `NOT NULL`, `UNIQUE` |
| `country` | `String` | — |

**Embedded Repositories** (inner interfaces):

| Repository | Interface Extended | Use Case |
|---|---|---|
| [`Repo`](src/main/java/org/acme/entity/Author.java:25) | `PanacheRepository.Reactive<Author, Long>` | General CRUD with managed sessions |
| [`ReadRepo`](src/main/java/org/acme/entity/Author.java:35) | `PanacheRepository.Reactive.Stateless<Author, Long>` | Read-heavy endpoints (stateless session) |

### `Book` Entity

[`src/main/java/org/acme/entity/Book.java`](src/main/java/org/acme/entity/Book.java:12)

Extends [`WithId.AutoLong`](https://javadoc.io/doc/io.quarkus/quarkus-hibernate-panache/latest/io/quarkus/hibernate/panache/WithId.AutoLong.html) — an alternative to `PanacheEntity` that provides the same auto-generated `Long id` without the full entity base class. Mapped to the `books` table.

| Field | Type | Constraints |
|---|---|---|
| `id` | `Long` | Auto-generated (from `WithId.AutoLong`) |
| `title` | `String` | `NOT NULL` |
| `year` | `int` | — |
| `author` | `Author` | `@ManyToOne`, `LAZY` fetch, cascade PERSIST+MERGE |

**Embedded Repository**:

| Repository | Interface Extended | Use Case |
|---|---|---|
| [`Repo`](src/main/java/org/acme/entity/Book.java:27) | `PanacheRepository.Reactive<Book, Long>` | CRUD + custom `findBooksWithAuthors()` with join fetch |

---

## GraphQL API

The GraphQL endpoint is available at **`http://localhost:8080/graphql`**. The interactive **GraphQL UI** (Dev UI) is available at **`http://localhost:8080/q/graphql-ui`** in dev mode.

### Queries

| Query Name | Method | Return Type | Description |
|---|---|---|---|
| `authors` | [`authors()`](src/main/java/org/acme/service/GraphQLAuthorService.java:23) | `Uni<List<Author>>` | Get all authors with all fields |
| `getAuthor` | [`authorByName(authorName)`](src/main/java/org/acme/service/GraphQLAuthorService.java:30) | `Uni<Author>` | Get a single author by name; returns `null` if not found |
| `allBooks` | [`books()`](src/main/java/org/acme/service/GraphQLBookService.java:33) | `Uni<List<Book>>` | Get all books eagerly fetching their authors |

**Example GraphQL query:**

```graphql
query {
  allBooks {
    title
    year
    author {
      name
      country
    }
  }
}
```

**Example response:**

```json
{
  "data": {
    "allBooks": [
      {
        "title": "Pride and Prejudice",
        "year": 1813,
        "author": {
          "name": "Jane Austen",
          "country": "UK"
        }
      },
      ...
    ]
  }
}
```

### Mutations

| Mutation Name | Method | Return Type | Description |
|---|---|---|---|
| `add` | [`add(author)`](src/main/java/org/acme/service/GraphQLAuthorService.java:42) | `Uni<Author>` | Add a new author (idempotent — if name exists, returns existing) |
| `register` | [`register(book)`](src/main/java/org/acme/service/GraphQLBookService.java:42) | `Uni<Book>` | Register a new book; resolves or creates the author automatically |

**Example mutation:**

```graphql
mutation {
  add(author: { name: "George Orwell", country: "UK" }) {
    id
    name
    country
  }
}
```

---

## Reactive Persistence Layer

### Entity Design

Two entity base-class strategies are demonstrated side by side:

1. **`PanacheEntity`** (in [`Author`](src/main/java/org/acme/entity/Author.java:16)) — the classic Panache approach that bundles the `id` field and common CRUD methods directly on the entity.

2. **`WithId.AutoLong`** (in [`Book`](src/main/java/org/acme/entity/Book.java:12)) — a lighter alternative from Panache Next that provides only the auto-generated `Long id` without pulling in the full `PanacheEntity` API surface.

### Repository Pattern

Both entities define their repositories as **inner interfaces** for clean co-location:

- [`PanacheRepository.Reactive<Entity, Long>`](src/main/java/org/acme/entity/Author.java:25) — managed sessions, full CRUD. All methods return `Uni<T>`.

- [`PanacheRepository.Reactive.Stateless<Entity, Long>`](src/main/java/org/acme/entity/Author.java:35) — **stateless sessions** for read-heavy workloads. Stateless sessions skip the persistence context overhead, improving throughput for read-only queries.

Custom query methods use Hibernate's compile-time query validation annotations:

```java
@Find
Uni<Author> findByName(String name);          // Generated from method name

@HQL("where country = :country order by name")
Uni<List<Author>> findByCountry(String country);  // Explicit HQL
```

### Session & Transaction Management

Three patterns are used for session/transaction demarcation in the reactive stack:

| Pattern | Where Used | Purpose |
|---|---|---|
| [`@WithSession`](src/main/java/org/acme/service/GraphQLAuthorService.java:29) | Read queries | Opens a reactive Hibernate session for the method duration |
| [`@WithTransaction`](src/main/java/org/acme/service/GraphQLAuthorService.java:40) | Mutations (write) | Opens a session **and** wraps the method in a transaction; commits on success, rolls back on failure |
| [`Panache.withSession()`](src/main/java/org/acme/service/GraphQLAuthorService.java:24) | `authors()` query | Programmatic alternative to `@WithSession` — opens a session, executes a lambda, closes |

> **Important:** In Hibernate Reactive, you must use `@WithTransaction` (not `@Transactional`) because the reactive variant uses Vert.x context propagation instead of Java's thread-local transaction management.

---

## Key Patterns Demonstrated

| Pattern | File | Highlights |
|---|---|---|
| **Code-first GraphQL** | [`GraphQLAuthorService.java`](src/main/java/org/acme/service/GraphQLAuthorService.java:15) | `@GraphQLApi`, `@Query`, `@Mutation`, `@Name`, `@Description` |
| **Reactive return types** | All service methods | `Uni<List<T>>`, `Uni<T>` — non-blocking all the way down |
| **Error recovery** | [`GraphQLAuthorService.java`](src/main/java/org/acme/service/GraphQLAuthorService.java:33) | `onFailure(NoResultException.class).recoverWithUni(...)` |
| **Idempotent mutation** | [`GraphQLAuthorService.java`](src/main/java/org/acme/service/GraphQLAuthorService.java:43) | Check existence → return existing or persist new |
| **Orphan resolution** | [`GraphQLBookService.java`](src/main/java/org/acme/service/GraphQLBookService.java:43) | Lookup author by name; if found, re-attach; if not, cascade-persist |
| **Join fetch** | [`Book.java`](src/main/java/org/acme/entity/Book.java:29) | `left join fetch b.author` to avoid N+1 queries |
| **Compile-time query validation** | [`Author.java`](src/main/java/org/acme/entity/Author.java:27) | `@Find` and `@HQL` with Hibernate Processor |
| **Stateless repositories** | [`Author.java`](src/main/java/org/acme/entity/Author.java:35) | `PanacheRepository.Reactive.Stateless` for read-heavy paths |
| **Seed data** | [`import.sql`](src/main/resources/import.sql:1) | SQL script loaded on startup to populate the database |
| **Docker multi-mode packaging** | [`src/main/docker/`](src/main/docker/) | JVM, legacy JAR, native, and native-micro containers |

---

## Configuration

[`src/main/resources/application.properties`](src/main/resources/application.properties:1)

```properties
# Database
quarkus.datasource.db-kind=postgresql

# Schema management — recreates tables on startup (dev only!)
quarkus.hibernate-orm.schema-management.strategy=drop-and-create

# Log all SQL statements
quarkus.hibernate-orm.log.sql=true

# Load seed data after schema creation
quarkus.hibernate-orm.sql-load-script=import.sql
```

> **Note:** `drop-and-create` is suitable for development and demos. For production, use a migration tool like [Flyway](https://quarkus.io/guides/flyway) or set the strategy to `none`.

---

## Seed Data

The [`import.sql`](src/main/resources/import.sql:1) script populates the database with **6 authors** and **12 books**:

| Author | Country | Books |
|---|---|---|
| Jane Austen | UK | *Pride and Prejudice* (1813), *Sense and Sensibility* (1811) |
| Charles Dickens | UK | *Great Expectations* (1861), *A Tale of Two Cities* (1859) |
| Gabriel Garcia Marquez | Colombia | *One Hundred Years of Solitude* (1967), *Love in the Time of Cholera* (1985) |
| Haruki Murakami | Japan | *Norwegian Wood* (1987), *Kafka on the Shore* (2002) |
| Leo Tolstoy | Russia | *War and Peace* (1869), *Anna Karenina* (1877) |
| Mark Twain | USA | *The Adventures of Tom Sawyer* (1876), *Adventures of Huckleberry Finn* (1884) |

Sequences are restarted at `1000` to avoid conflicts with seed data IDs.

---

## Running the Application

### Prerequisites

- **Java 21+**
- **PostgreSQL** running on `localhost:5432` (default port) with a database named after the application or configured via `quarkus.datasource.jdbc.url`
- For native builds: **GraalVM** or a container runtime (Docker/Podman)

### Dev Mode

```shell
./mvnw quarkus:dev
```

- Hot-reload on code changes
- Dev UI at [`http://localhost:8080/q/dev/`](http://localhost:8080/q/dev/)
- GraphQL UI at [`http://localhost:8080/q/graphql-ui/`](http://localhost:8080/q/graphql-ui/)
- GraphQL endpoint at [`http://localhost:8080/graphql`](http://localhost:8080/graphql)

### Packaging

**Standard JAR (fast-jar):**
```shell
./mvnw package
java -jar target/quarkus-app/quarkus-run.jar
```

**Über-JAR:**
```shell
./mvnw package -Dquarkus.package.jar.type=uber-jar
java -jar target/bookstore-panache-graphql-1.0.0-SNAPSHOT-runner.jar
```

### Native Image

```shell
# Requires GraalVM
./mvnw package -Dnative

# Or build in a container (no GraalVM required locally)
./mvnw package -Dnative -Dquarkus.native.container-build=true

./target/bookstore-panache-graphql-1.0.0-SNAPSHOT-runner
```

### Docker Containers

Four Dockerfiles are provided for different deployment strategies:

| Dockerfile | Base Image | Build Command |
|---|---|---|
| [`Dockerfile.jvm`](src/main/docker/Dockerfile.jvm) | UBI9 OpenJDK 21 Runtime | `docker build -f src/main/docker/Dockerfile.jvm -t bookstore-jvm .` |
| [`Dockerfile.legacy-jar`](src/main/docker/Dockerfile.legacy-jar) | UBI9 OpenJDK 21 Runtime | `docker build -f src/main/docker/Dockerfile.legacy-jar -t bookstore-legacy .` |
| [`Dockerfile.native`](src/main/docker/Dockerfile.native) | UBI9 Minimal | `docker build -f src/main/docker/Dockerfile.native -t bookstore-native .` |
| [`Dockerfile.native-micro`](src/main/docker/Dockerfile.native-micro) | Quarkus Micro Image | `docker build -f src/main/docker/Dockerfile.native-micro -t bookstore-native-micro .` |

**Example:**
```shell
./mvnw package -Dnative
docker build -f src/main/docker/Dockerfile.native-micro -t bookstore-native-micro .
docker run -i --rm -p 8080:8080 bookstore-native-micro
```

---

## Testing

The project uses **WireMock** with a GraphQL extension to emulate GraphQL endpoints in integration tests, combined with **Quarkus JUnit** and **REST Assured**.

```shell
./mvnw test
```

Key test dependencies:

- [`quarkus-junit`](https://quarkus.io/guides/getting-started-testing) — Quarkus test framework
- [`rest-assured`](https://rest-assured.io/) — Fluent HTTP assertions
- [`quarkus-test-vertx`](https://quarkus.io/guides/vertx) — Vert.x test utilities
- [`quarkus-wiremock-test`](https://quarkiverse.github.io/quarkiverse-docs/quarkus-wiremock/dev/) — WireMock for Quarkus
- [`wiremock-graphql-extension`](https://github.com/nilwurtz/wiremock-graphql-extension) — GraphQL response stubbing

---

## Related Guides

- [SmallRye GraphQL](https://quarkus.io/guides/smallrye-graphql) — Code-first GraphQL endpoints
- [SmallRye GraphQL Client](https://quarkus.io/guides/smallrye-graphql-client) — Type-safe GraphQL clients
- [Hibernate Reactive with Panache](https://quarkus.io/guides/hibernate-reactive-panache) — Simplified reactive data access
- [Hibernate Panache Next](https://quarkus.io/guides/hibernate-panache-next) — Experimental next-gen Panache API
- [Reactive SQL Clients](https://quarkus.io/guides/reactive-sql-clients) — Reactive PostgreSQL driver
- [Hibernate ORM](https://quarkus.io/guides/hibernate-orm) — Standard JPA with Quarkus
- [Mutiny Guide](https://smallrye.io/smallrye-mutiny/) — Reactive programming with Uni and Multi
- [Quarkus REST](https://quarkus.io/guides/rest) — Reactive REST endpoints
- [Container Image Guide](https://quarkus.io/guides/container-image) — Building Docker images
- [Building Native Images](https://quarkus.io/guides/building-native-image) — Native compilation
