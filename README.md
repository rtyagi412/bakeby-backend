# Bakeby API

Backend for Bakeby, a multi-store bakery ordering app. Java 25, Spring Boot 4.2, Maven, PostgreSQL.

## Run locally

```bash
docker compose up -d        # PostgreSQL 18 on localhost:5434 (db/user/password: bakeby)
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
./mvnw verify               # format check + tests (the app context test needs Docker)
./mvnw spotless:apply       # format code
```

DB settings can be overridden with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.

## Structure: a modular monolith

```
com.bakeby.bakebybackend
├── BakebybackendApplication
├── catalog/                stores, categories, products, variants, allergens (seed data only)
│   ├── controller/         REST endpoints  ──┐
│   ├── service/            business logic  <─┘ ──┐
│   ├── repository/         Spring Data JPA   <───┘
│   ├── entity/             JPA entities (extend BaseEntity)
│   ├── dto/                request/response records
│   └── mapper/             MapStruct mappers
├── customer/               login, cart, orders, order tracking (same layers as catalog)
└── common/                 shared by both modules
    ├── exception/          GlobalExceptionHandler, sealed BakebyException hierarchy, ErrorCode
    ├── config/             JpaConfig (auditing), CentralMapperConfig (MapStruct defaults)
    ├── persistence/        BaseEntity (id + audit timestamps), BaseRepository (getRequired -> 404)
    ├── dto/                ApiResponse
    └── web/                ApiPaths (/api/v1)
```

Rules:
- A request goes **controller -> service -> repository**. Controllers never call repositories or return entities.
- `customer` may use `catalog` only through `catalog.service` and `catalog.dto`. `catalog` never depends on `customer`.
  `common` depends on neither.
- DTOs are records; request records carry Bean Validation annotations and are taken with `@Valid @RequestBody`.
- Mappers use `@Mapper(config = CentralMapperConfig.class)`: Spring beans, constructor injection, and an
  unmapped target field fails the build.
- Throw `ResourceNotFoundException` (404), `BusinessRuleException` (422) or `ConflictException` (409), or a
  subclass of one. `GlobalExceptionHandler` turns every error into `ErrorDetails` with a `code`
  field, plus an `errors` list for validation failures.
- Schema changes are Flyway migrations in `src/main/resources/db/migration`; Hibernate only validates.
