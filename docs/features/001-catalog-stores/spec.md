# 001 Catalog stores: Spec

- **Status:** Approved
- **Date:** 2026-11-30
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | high | **Package root contradicts CLAUDE.md.** CLAUDE.md and the intent put code in `com.bakeby.catalog`, `com.bakeby.common`. The app class is `com.bakeby.bakebybackend.BakebybackendApplication`, so Spring scans only `com.bakeby.bakebybackend.**`; entities and repositories in `com.bakeby.catalog` would never be found. **User chose to create everything under `com.bakeby.bakebybackend`.** This spec uses `com.bakeby.bakebybackend.catalog` and `com.bakeby.bakebybackend.common`. CLAUDE.md "Architecture", README.md and the intent's package names were updated to match. **Resolved.** | Sections 2, 4, 8 (AC-9) | Answered (user) |
| C-2 | high | **Resolved.** `scripts/check-api-rules.sh` and `scripts/check-schema-rules.sh` were missing when this spec was drafted; they now exist (staged in git, not yet committed). Both end with `OK` on the current tree (1 Java file, 0 migrations). They must be committed before 001's PR so CI can run them. | AC-14, Section 7 | Answered (repo owner added them) |
| C-3 | medium | **Testcontainers is not in `pom.xml`**, but CLAUDE.md requires Testcontainers (no H2) and says no new dependency unless asked. **User approved** adding test-scope `spring-boot-testcontainers`, `testcontainers-postgresql` and `testcontainers-junit-jupiter` (versions from the Spring Boot BOM). No runtime dependency is added. | Sections 2, 7 | Answered (user) |
| C-4 | medium | **Existing `BakebybackendApplicationTests` (`@SpringBootTest`) connects to a live Postgres on `localhost:5434`** (docker-compose). Once migrations exist it also runs them there, and fails when compose is down, which contradicts "`./mvnw verify` needs Docker for Testcontainers". **Resolved (user):** no test depends on docker-compose. All tests, including `contextLoads`, share one `@TestConfiguration` that declares a `@ServiceConnection` PostgreSQL 18 Testcontainer, so nothing connects to `localhost:5434`. docker-compose stays for running the app locally only. | AC-12 | Answered (user) |
| C-5 | low | `updated_at` has only a `DEFAULT now()`, no trigger. It is refreshed by Hibernate (`@UpdateTimestamp`) only on JPA updates; raw SQL updates will not change it. Acceptable while the catalog is read-only; revisit with any write path. | Section 4, AC-10 | Repo owner |
| C-6 | low | **Resolved (user): `idx_stores_active` dropped.** The table has 3 rows, `active` has two values and no query uses it; the `data-schema` skill says not to add indexes nobody queries. The intent's [Should] was removed. A later migration adds an index when a real query needs one. | R-8 | Answered (user) |
| C-7 | low | **Resolved (user).** Added `ck_stores_slug_lowercase` (`slug = lower(slug)`), the one schema rule the data-schema skill states that was not yet enforced. **Not added:** a check that latitude and longitude are both set or both null; nothing can write coordinates in the MVP and the seed is tested (AC-6). The later API must validate that pair. | Section 4, AC-3, AC-15 | Answered (user) |
| C-8 | low | `ResourceNotFoundException` is created now but nothing maps it to a 404 until `GlobalExceptionHandler` and `ErrorDetails` exist (next steps, with the read API). It is not reachable over HTTP in this feature. | Section 5 | None needed; carried to the catalog read API spec |
| C-9 | low | The intent still says `Status: draft`. The user reviewed it and ran `/spec`, treated here as acceptance. | Header | User |

## 2. Overview
Adds the first catalog table, `stores`, through two Flyway migrations (schema `V001`, seed `V010`) and the JPA
code that maps it. New shared classes in `common` (`BaseEntity`, `BaseRepository`, `ResourceNotFoundException`,
`ErrorCode`), and `Store` and `StoreRepository` in `catalog`. All Java lives under
`com.bakeby.bakebybackend` (C-1). No endpoint, DTO, mapper, service or controller is added. Test-scope
Testcontainers dependencies are added to `pom.xml` (C-3). Tables touched: `stores` (new).

## 3. API contract
None. This feature adds no endpoint (the read API is a later step in the build order).

## 4. Data model
Table `stores`, in `V001__create_stores.sql`:

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| stores | id | BIGINT GENERATED ALWAYS AS IDENTITY | NOT NULL | identity | `pk_stores` PRIMARY KEY |
| stores | name | VARCHAR(120) | NOT NULL | | |
| stores | slug | VARCHAR(120) | NOT NULL | | `uq_stores_slug` UNIQUE; `ck_stores_slug_lowercase` CHECK (slug = lower(slug)) |
| stores | phone | VARCHAR(20) | NOT NULL | | |
| stores | address_line_1 | VARCHAR(255) | NOT NULL | | |
| stores | address_line_2 | VARCHAR(255) | NULL | | |
| stores | city | VARCHAR(100) | NOT NULL | | |
| stores | state | VARCHAR(100) | NOT NULL | | |
| stores | postal_code | VARCHAR(10) | NOT NULL | | |
| stores | latitude | NUMERIC(9,6) | NULL | | `ck_stores_latitude` CHECK (latitude BETWEEN -90 AND 90) |
| stores | longitude | NUMERIC(9,6) | NULL | | `ck_stores_longitude` CHECK (longitude BETWEEN -180 AND 180) |
| stores | pickup_enabled | BOOLEAN | NOT NULL | TRUE | |
| stores | delivery_enabled | BOOLEAN | NOT NULL | TRUE | |
| stores | active | BOOLEAN | NOT NULL | TRUE | |
| stores | created_at | TIMESTAMPTZ | NOT NULL | now() | |
| stores | updated_at | TIMESTAMPTZ | NOT NULL | now() | |

A NULL latitude passes its CHECK (SQL semantics), which is what allows stores without coordinates.

- **Migrations:**
  - `V001__create_stores.sql`: `CREATE TABLE stores` as above, one constraint per line. No extra index
    (C-6); the only indexes are the ones behind `pk_stores` and `uq_stores_slug`. Schema only, no data.
  - `V010__seed_stores.sql`: three `INSERT` rows, no `id`, `created_at` or `updated_at` given (defaults apply).
    Data only, no DDL. Never edited after it reaches `main`; corrections go in a new migration.
  - No other migration exists, so `V001` is the next free schema number and `V010` is the first seed number
    (data-schema skill).
- **Seed data:** fictional bakeries; phone numbers and addresses are invented placeholders; nothing real.
  All three are `active = TRUE`.

  | slug | name | address_line_1 | address_line_2 | city | state | postal_code | phone | lat / long | pickup | delivery |
  |------|------|----------------|----------------|------|-------|-------------|-------|-----------|--------|----------|
  | `bakeby-indiranagar` | Bakeby Indiranagar | 12, 100 Feet Road | Indiranagar | Bengaluru | Karnataka | 560038 | +91 80 5550 0101 | 12.978400 / 77.640800 | true | true |
  | `bakeby-bandra` | Bakeby Bandra | 24, Hill Road | NULL | Mumbai | Maharashtra | 400050 | +91 22 5550 0102 | 19.059600 / 72.829500 | true | false |
  | `bakeby-connaught-place` | Bakeby Connaught Place | 8, Block F, Connaught Place | NULL | New Delhi | Delhi | 110001 | +91 11 5550 0103 | NULL / NULL | false | true |

  These rows give the intent's variants: one store with delivery off (Bandra), one with pickup off
  (Connaught Place), one with no coordinates (Connaught Place), one with `address_line_2` (Indiranagar).
- **Existing data impact:** none. No migrations or tables exist yet.

Java classes (all in `com.bakeby.bakebybackend`):

| Class | Package | Shape |
|-------|---------|-------|
| `BaseEntity` | `common.persistence` | `@MappedSuperclass`, `@Getter`. `Long id` (`@Id`, `@GeneratedValue(strategy = IDENTITY)`); `Instant createdAt` (`@Column(name = "created_at", nullable = false, updatable = false)`, `@CreationTimestamp`); `Instant updatedAt` (`@Column(name = "updated_at", nullable = false)`, `@UpdateTimestamp`). No setters, no `@Data`, `@EqualsAndHashCode` or `@ToString`. |
| `BaseRepository<T, ID>` | `common.persistence` | `@NoRepositoryBean`, extends `JpaRepository<T, ID>`, with `default T getRequired(ID id, String name)` = `findById(id).orElseThrow(() -> new ResourceNotFoundException(name, id))`. No custom base class, no `repositoryBaseClass`. |
| `ResourceNotFoundException` | `common.exception` | `RuntimeException`; constructor `(String resource, Object id)`; message `"<resource> <id> not found"`; exposes `ErrorCode getCode()` = `RESOURCE_NOT_FOUND`. |
| `ErrorCode` | `common.exception` | enum, initially one value `RESOURCE_NOT_FOUND`. Later features add values. |
| `Store` | `catalog.entity` | Extends `BaseEntity`, `@Entity`, `@Table(name = "stores")`, `@Getter`, `@Setter`, `@NoArgsConstructor(access = PROTECTED)`. Fields (camelCase, `@Column(name = ..., length = n, nullable = ...)` matching the table): `String name` (120), `String slug` (120), `String phone` (20), `String addressLine1`, `String addressLine2` (255, nullable), `String city` (100), `String state` (100), `String postalCode` (10), `BigDecimal latitude` and `longitude` (`precision = 9, scale = 6`, nullable), `boolean pickupEnabled`, `boolean deliveryEnabled`, `boolean active`. No `@Data`, `@EqualsAndHashCode`, `@ToString`. |
| `StoreRepository` | `catalog.repository` | `interface StoreRepository extends BaseRepository<Store, Long>`, no methods. |

`pom.xml` gains test-scope `spring-boot-testcontainers`, `testcontainers-postgresql`,
`testcontainers-junit-jupiter`. Nothing else changes in `pom.xml` (Spotless config untouched).

## 5. Behaviour and business rules
- Only the database enforces store data rules in this feature: NOT NULL, `uq_stores_slug`, the two range
  CHECKs. A violation surfaces as `DataIntegrityViolationException` (data-schema skill), which a later
  `GlobalExceptionHandler` turns into a 409. Nothing is caught in a service.
- `getRequired(id, "Store")` returns the entity when present and throws `ResourceNotFoundException`
  (`ErrorCode.RESOURCE_NOT_FOUND`) when absent. Mapping to HTTP 404 is out of scope (C-8).
- `ddl-auto` stays `validate`: application startup fails if `Store` and `stores` disagree, so the entity mapping
  is proven by the context starting.
- `createdAt` is set by Hibernate on insert; `updatedAt` on insert and on each JPA update (C-5). Rows inserted
  by SQL use the column defaults.
- Entity identity is the default (object) identity; no `equals`/`hashCode` is defined.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-2 | Insert a second store with an existing slug | `uq_stores_slug` rejects it | `DataIntegrityViolationException` |
| R-2 | Latitude outside -90..90 or longitude outside -180..180 | `ck_stores_latitude` / `ck_stores_longitude` reject it | `DataIntegrityViolationException` |
| R-2 | Latitude 90 / -90 and longitude 180 / -180 (boundaries) | Accepted | row saved |
| R-2 | Slug with an uppercase letter (e.g. `Bakeby-Bandra`) | `ck_stores_slug_lowercase` rejects it | `DataIntegrityViolationException` |
| R-1 | Latitude set and longitude NULL (or the reverse) | Accepted; no pair constraint (C-7) | row saved |
| R-1 | Latitude and longitude both NULL | Accepted (CHECK passes on NULL) | row saved |
| R-1 | NULL in a NOT NULL column (e.g. `name`, `phone`, `postal_code`) | Database rejects it | `DataIntegrityViolationException` |
| R-1 | Insert omitting the boolean columns | Defaults apply | all three `true` |
| R-5 | `getRequired` with an id that does not exist | Throws | `ResourceNotFoundException`, code `RESOURCE_NOT_FOUND` |
| R-11 | `Store` field out of step with the table (name, type, length) | Context fails to start under `validate` | test failure |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Next free migration numbers; seed from `V010`; no DDL mixed with seed | data-schema, CLAUDE.md | `V001` schema, `V010` seed, one concern per file |
| snake_case plural table, named constraints one per line | data-schema | `stores`; `pk_`, `uq_`, `ck_`, `idx_` names (Section 4) |
| Booleans `NOT NULL DEFAULT ...` | data-schema | three booleans `NOT NULL DEFAULT TRUE` (intent assumption) |
| Time is `TIMESTAMPTZ` / `Instant` (UTC) | CLAUDE.md, data-schema | `created_at`, `updated_at` TIMESTAMPTZ, `Instant` fields |
| `VARCHAR(n)` equals the future `@Size(max = n)` | data-schema | later `StoreResponse`/requests must use 120 / 120 / 20 / 255 / 255 / 100 / 100 / 10 |
| `ddl-auto: validate` | CLAUDE.md | unchanged in `application.yaml` |
| Seed is reference data only, no ids hard-coded | data-schema | three fictional stores, no `id` column in the `INSERT` |
| Entity rules: extends `BaseEntity`, Lombok `@Getter/@Setter/@NoArgsConstructor(PROTECTED)`, no `@Data/@EqualsAndHashCode/@ToString` | CLAUDE.md, data-schema | Section 4 class table |
| Controller -> service -> repository; no entities in responses | api-endpoint | not applicable: no controller or response in this feature |
| Auth on every endpoint, no new public route | auth-security | not applicable: no endpoint, no new route |
| No secrets, no PII | CLAUDE.md, intent | datasource config is untouched; seed is fictional placeholder data |
| No new dependency unless asked | CLAUDE.md | only test-scope Testcontainers, approved by the user (C-3) |
| Tests: `@DataJpaTest` + Testcontainers, no H2 | CLAUDE.md | Section 8; tests mirror main packages |
| `check-schema-rules.sh` / `check-api-rules.sh` end with `OK` | CLAUDE.md, intent | scripts exist and pass on the current tree (C-2); re-run after the build |
| Package layout | CLAUDE.md "Architecture" | adapted to `com.bakeby.bakebybackend` by the user's decision (C-1) |

## 8. Acceptance criteria
Tests run against PostgreSQL 18 from Testcontainers with `@DataJpaTest` and
`@AutoConfigureTestDatabase(replace = NONE)`, so Flyway runs the real migrations.

- **AC-1** (R-1, R-3, R-11) Given an empty PostgreSQL 18 database, when the application context starts,
  then Flyway applies `V001` and `V010` successfully (`flyway_schema_history` has two rows, both `success`).
- **AC-2** (R-1) Given the migrated database, when `information_schema.columns` is read for `stores`, then it
  has exactly the 16 columns in Section 4 with the listed data types, lengths, nullability and defaults.
- **AC-3** (R-2) Given the migrated database, when `pg_constraint` is read, then `pk_stores`,
  `uq_stores_slug`, `ck_stores_slug_lowercase`, `ck_stores_latitude` and `ck_stores_longitude` exist, and `pg_indexes` for `stores` lists
  only the indexes behind `pk_stores` and `uq_stores_slug`.
- **AC-4** (R-2) Given a seeded store with slug `bakeby-bandra`, when another store with that slug is inserted,
  then `DataIntegrityViolationException` is thrown and the message names `uq_stores_slug`.
- **AC-5** (R-2) Given the table, when a store with latitude 90.000001, latitude -90.000001, longitude
  180.000001 or longitude -180.000001 is inserted, then each insert is rejected naming the matching `ck_`
  constraint; and when latitude 90 / longitude 180 and latitude -90 / longitude -180 are inserted, then they
  succeed.
- **AC-6** (R-3, R-9, R-10) Given the migrated database, when all stores are read, then there are exactly 3,
  with the slugs, names, cities, states, boolean flags and coordinates in the Section 4 seed table; all slugs
  are lowercase and unique; `address_line_2` is non-null for exactly one store; all three have `active = true`.
- **AC-7** (R-6, R-7) Given the seeded database, when `StoreRepository.findAll()` runs, then it returns 3
  `Store` entities whose fields equal the seed values (including `BigDecimal` latitude/longitude and null
  coordinates), and the context started under `ddl-auto: validate`.
- **AC-8** (R-1) Given the table, when a row is inserted with SQL giving only the NOT NULL columns without
  defaults, then `pickup_enabled`, `delivery_enabled` and `active` are `true` and `created_at` and
  `updated_at` are not null; and when `name`, `phone` or `postal_code` is null, then the insert is rejected.
- **AC-9** (R-5, R-6) Given the classes, when the context is inspected, then they are in
  `com.bakeby.bakebybackend.common.persistence`, `...common.exception` and `...catalog.{entity,repository}`;
  `BaseRepository` is not registered as a repository bean; `Store` has no `equals`, `hashCode` or `toString`
  override.
- **AC-10** (R-5, R-6) Given a new `Store` saved through `StoreRepository` and flushed, when it is read back,
  then `id` is assigned, `createdAt` and `updatedAt` are not null and `updatedAt` is not before `createdAt`
  (Hibernate may set the two separately, so exact equality is not required); and after changing `name` and
  flushing, `updatedAt` is later than `createdAt` and `createdAt` is unchanged.
- **AC-11** (R-5) Given a seeded store id, when `getRequired(id, "Store")` is called, then it returns that
  store; and given an id that does not exist, then it throws `ResourceNotFoundException` with code
  `RESOURCE_NOT_FOUND` and a message containing `Store` and the id.
- **AC-12** (R-11) Given the existing `BakebybackendApplicationTests.contextLoads`, when it runs, then it
  starts against the Testcontainers database, not `localhost:5434` (C-4).
- **AC-13** (R-11) Given `pom.xml`, when dependencies are read, then the only additions are the three
  test-scope Testcontainers artifacts and Spotless config is unchanged.
- **AC-14** (R-11) Given the branch, when `./mvnw verify` runs with Docker up, then it ends with
  `BUILD SUCCESS`, 0 failures, 0 errors, and `spotless:check` is clean; and
  `bash scripts/check-schema-rules.sh` and `bash scripts/check-api-rules.sh` end with `OK`.
- **AC-15** (R-2) Given the table, when a store with slug `Bakeby-Test` is inserted, then it is rejected naming
  `ck_stores_slug_lowercase`; and when a store with slug `bakeby-test` is inserted, then it succeeds.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 | Requirements: [Must] `V001__create_stores.sql` creates `stores` ...; Proposed outcome | 4, 6 | AC-1, AC-2, AC-8 |
| R-2 | Requirements: [Must] Named constraints | 4, 5, 6 | AC-3, AC-4, AC-5, AC-15 |
| R-3 | Requirements: [Must] `V010__seed_stores.sql` ...; Problem | 4 | AC-1, AC-6 |
| R-4 | Requirements: [Must] Seed has no DDL; schema has no data | 4 | AC-1, AC-6 |
| R-5 | Requirements: [Must] `BaseEntity` and `BaseRepository` ... | 4, 5 | AC-9, AC-10, AC-11 |
| R-6 | Requirements: [Must] `Store` extends `BaseEntity` ... | 4, 5 | AC-7, AC-9, AC-10 |
| R-7 | Requirements: [Must] `StoreRepository` extends `BaseRepository` | 4 | AC-7, AC-9 |
| R-8 | Requirements: [Should] `idx_stores_active` (removed from the intent by the user, C-6) | 4 | AC-3 (asserts no extra index) |
| R-9 | Requirements: [Should] seeded store variants | 4 | AC-6 |
| R-10 | Requirements: [Could] `address_line_2` on some stores | 4 | AC-6 |
| R-11 | Constraints (data-schema, `validate`, no new dependency, scripts, `verify`); Success criteria | 2, 4, 5, 7 | AC-1, AC-12, AC-13, AC-14 |
| R-12 | Scope: Out (DTOs, mapper, service, controller, read API, other catalog tables, opening hours, write API) | 10 | n/a (non-goals) |

Intent Success criteria map as: migrations apply -> AC-1; exact columns -> AC-2; constraint rejections -> AC-4,
AC-5; seed variants -> AC-6; repository loads seeded stores and `getRequired` throws -> AC-7, AC-11;
`verify` and scripts -> AC-14.

## 10. Non-goals
- No DTOs, mapper, service, controller, endpoint, `GlobalExceptionHandler` or `ErrorDetails`.
- No categories, products, variants, allergens, availability, opening hours or other tables.
- No admin or write API, no customer, auth or JWT code, no MapStruct.
- No custom repository base class, `repositoryBaseClass` config, auditing config, or database trigger.
- No DB-level slug-format (regex) or coordinate-pair constraints (C-7); only the lowercase check.
- No change to `application.yaml`, Spotless config or runtime dependencies.
- No creation or change of `scripts/check-*.sh`.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| Exact seed store names, cities, addresses (was an open question; later recorded as an assumption: fictional, Bengaluru/Mumbai/Delhi) | answered | Fixed in Section 4 seed table: Bengaluru, Mumbai, New Delhi. Proposed by Claude, to be confirmed with this spec by the user |
| `BaseRepository`: `@NoRepositoryBean` interface with default `getRequired`, or custom base class | answered | Interface with default method. Decided by the user (before this spec) |
| Is `postal_code` VARCHAR(10) enough if non-Indian stores appear (Risks and edge cases) | carried forward | User; not needed for the 3 seeded Indian stores. Widening needs a new migration |
