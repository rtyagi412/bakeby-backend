# Plan: Catalog stores table, seed data and entity (from intent.md 2026-11-30)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/001-catalog-stores`

Context: no migrations or entities exist yet (only `BakebybackendApplication`, `application.yaml` and one
`contextLoads` test). 001 adds the first table, its seed, the shared persistence base classes and the `Store`
entity, with Testcontainers tests. No endpoint. All Java is under `com.bakeby.bakebybackend` (spec C-1).
`ddl-auto` stays `validate`.

## Files that change
Config and test infrastructure
- `pom.xml` (changed): add test-scope `spring-boot-testcontainers`, `testcontainers-postgresql`,
  `testcontainers-junit-jupiter` (versions from the Boot BOM). Nothing else, Spotless untouched.
- `src/test/java/com/bakeby/bakebybackend/PostgresTestConfiguration.java` (new): `@TestConfiguration(proxyBeanMethods = false)` with a
  `@Bean @ServiceConnection` PostgreSQL container, image `postgres:18`.
- `src/test/java/com/bakeby/bakebybackend/BakebybackendApplicationTests.java` (changed): `@Import` the configuration.

Shared main code (`src/main/java/com/bakeby/bakebybackend/`)
- `common/exception/ErrorCode.java` (new): enum, `RESOURCE_NOT_FOUND`.
- `common/exception/ResourceNotFoundException.java` (new): `(String resource, Object id)`, `getCode()`.
- `common/persistence/BaseEntity.java` (new): `@MappedSuperclass`, `id`, `createdAt`, `updatedAt`.
- `common/persistence/BaseRepository.java` (new): `@NoRepositoryBean`, `default getRequired(id, name)`.

Catalog
- `src/main/resources/db/migration/V001__create_stores.sql` (new): schema only.
- `src/main/resources/db/migration/V010__seed_stores.sql` (new): 3 rows only.
- `catalog/entity/Store.java` (new)
- `catalog/repository/StoreRepository.java` (new)

Tests (`src/test/java/com/bakeby/bakebybackend/`)
- `common/exception/ResourceNotFoundExceptionTest.java` (new)
- `catalog/repository/StoresSchemaTest.java` (new): schema checks over JDBC, `@DataJpaTest`.
- `catalog/repository/StoreSeedTest.java` (new): seed checks over JDBC, `@DataJpaTest`.
- `catalog/repository/StoreRepositoryTest.java` (new): entity mapping and `getRequired`.

Docs
- `docs/features/001-catalog-stores/plan.md` (new, updated per block).
- `docs/features/001-catalog-stores/{intent,spec}.md` (new).

Also on the branch, from the two `chore` commits made before B1 (not part of the feature code):
- `scripts/check-api-rules.sh`, `scripts/check-schema-rules.sh` (new)
- `.claude/agents/{implementer,tester,reviewer,verifier}.md` (new)
- `.claude/skills/intent/SKILL.md`, `CLAUDE.md`, `README.md` (changed: package root and intent location)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Testcontainers dependency and shared container config | AC-12, AC-13 | - | done |
| B2 | Shared exception and persistence base classes | (groundwork) | B1 | done |
| B3 | `stores` schema migration | AC-2, AC-3, AC-5, AC-8, AC-15 | B1 | done |
| B4 | Seed migration | AC-1, AC-4, AC-6 | B3 | done |
| B5 | `Store` entity and repository | AC-7, AC-9, AC-10, AC-11 | B2, B4 | done |
| B6 | Full proof run | AC-14 | B1-B5 | done |

Start (before B1): create branch `feat/001-catalog-stores` from the current tree. The working tree already has
uncommitted `scripts/check-*.sh`, the CLAUDE.md/README package edit, the intent skill edit and `docs/`.
Commit them first as `chore: add rule scripts and feature 001 docs` (ask the user before committing).

---

### B1 Testcontainers dependency and shared container config
**Goal:** The existing context test runs against a throwaway PostgreSQL 18 container, not docker-compose.
**Covers:** AC-12, AC-13 (R-11)
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `BakebybackendApplicationTests.contextLoads` | `@SpringBootTest` + Testcontainers | AC-12: starts with `docker compose down` and nothing on port 5434 |
| `git diff pom.xml` review | manual check | AC-13: only the three test-scope artifacts added |

**Changes**
- `pom.xml`: three dependencies, `<scope>test</scope>`.
- `PostgresTestConfiguration`: container bean with `@ServiceConnection`.
- `BakebybackendApplicationTests`: `@Import(PostgresTestConfiguration.class)`.

**Done when**
- [x] `contextLoads` passes against the Testcontainers database (JDBC URL on random port 53786, not :5434; the compose database was left running, since the URL proves it is unused)
- [x] `./mvnw verify` green (Tests run: 1, Failures: 0, Errors: 0, BUILD SUCCESS)

---

### B2 Shared exception and persistence base classes
**Goal:** `BaseEntity`, `BaseRepository`, `ErrorCode` and `ResourceNotFoundException` exist and compile, ready for `Store`.
**Covers:** groundwork for AC-9, AC-10, AC-11 (R-5). No AC of its own.
**Depends on:** B1

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `ResourceNotFoundExceptionTest.carriesCodeAndMessage` | JUnit | message contains resource and id, `getCode()` is `RESOURCE_NOT_FOUND` |

**Changes**
- `ErrorCode`, `ResourceNotFoundException`, `BaseEntity`, `BaseRepository` as in spec section 4. `BaseEntity` uses
  Hibernate `@CreationTimestamp` and `@UpdateTimestamp` on `Instant` fields, `@GeneratedValue(strategy = IDENTITY)`
  on `Long id`, `@Getter` only. `BaseRepository<T, ID>` extends `JpaRepository<T, ID>` with the default method.
  Departure: `BaseEntity` is declared `abstract` so it cannot be instantiated; accepted by the reviewer.

**Done when**
- [x] Test above passing
- [x] `./mvnw verify` green (Tests run: 2, Failures: 0, Errors: 0), `bash scripts/check-api-rules.sh` ends with `OK` (5 files checked)

---

### B3 `stores` schema migration
**Goal:** An empty database gets a `stores` table with the exact columns, named constraints and defaults of spec section 4.
**Covers:** AC-2, AC-3, AC-5, AC-8, AC-15 (R-1, R-2, R-4)
**Depends on:** B1

**Tests** (`StoresSchemaTest`, `@DataJpaTest`, `@AutoConfigureTestDatabase(replace = NONE)`, `@Import(PostgresTestConfiguration.class)`, `JdbcTemplate`)
| Test | Type | Proves |
|------|------|--------|
| `hasExactlyTheExpectedColumns` | `@DataJpaTest` + Testcontainers | AC-2: `information_schema.columns` (16 columns, types, lengths, nullability, defaults) |
| `hasNamedConstraintsAndNoExtraIndex` | same | AC-3: `pk_stores`, `uq_stores_slug`, `ck_stores_slug_lowercase`, `ck_stores_latitude`, `ck_stores_longitude`; indexes only for pk and unique |
| `rejectsOutOfRangeCoordinatesAndAcceptsBoundaries` | same | AC-5 |
| `appliesDefaultsAndRejectsNulls` | same | AC-8 |
| `rejectsUppercaseSlug` | same | AC-15 |

**Changes**
- `V001__create_stores.sql`: `CREATE TABLE stores (...)`, one constraint per line, naming per the data-schema
  skill, no data, no extra index. Table has no seed rows yet, so tests insert their own rows.
  Departure: `StoresSchemaTest` runs with `@Transactional(propagation = NOT_SUPPORTED)` and deletes its own
  slugs in `@AfterEach`, instead of relying on `@DataJpaTest` rollback, because a failed INSERT aborts the
  PostgreSQL transaction and breaks the next assertion in the same test. The constraint query ignores
  PostgreSQL 18's NOT NULL entries (`contype <> 'n'`).

**Done when**
- [x] Tests above written and passing
- [x] `./mvnw verify` green (Tests run: 7, Failures: 0, Errors: 0), `bash scripts/check-schema-rules.sh` ends with `OK` (1 migration)

---

### B4 Seed migration
**Goal:** An empty database ends up with exactly the three seed stores from spec section 4.
**Covers:** AC-1, AC-4, AC-6 (R-3, R-9, R-10)
**Depends on:** B3

**Tests** (`StoreSeedTest`, same setup as B3)
| Test | Type | Proves |
|------|------|--------|
| `flywayAppliedBothMigrations` | `@DataJpaTest` + Testcontainers | AC-1: `flyway_schema_history` has V001 and V010, both `success` |
| `seedMatchesTheSpecTable` | same | AC-6: 3 rows, exact values, lowercase unique slugs, one `address_line_2`, all active |
| `duplicateSlugIsRejected` | same | AC-4: insert `bakeby-bandra` again, message names `uq_stores_slug` |

**Changes**
- `V010__seed_stores.sql`: one multi-row `INSERT` of the three stores, columns named explicitly, no `id`,
  timestamps or `active`, data only. `StoreSeedTest` also runs without a transaction (like `StoresSchemaTest`), so
  any later test that commits rows to `stores` must clean up, or the "exactly 3 stores" assertion breaks.

**Done when**
- [x] Tests above written and passing
- [x] `./mvnw verify` green (Tests run: 10, Failures: 0, Errors: 0), `bash scripts/check-schema-rules.sh` ends with `OK` (2 migrations)

---

### B5 `Store` entity and repository
**Goal:** The application maps and loads `stores` through `StoreRepository` under `ddl-auto: validate`.
**Covers:** AC-7, AC-9, AC-10, AC-11 (R-5, R-6, R-7)
**Depends on:** B2, B4

**Tests** (`StoreRepositoryTest`, same setup as B3)
| Test | Type | Proves |
|------|------|--------|
| `findAllReturnsTheThreeSeededStores` | `@DataJpaTest` + Testcontainers | AC-7 (the context starting is the `validate` proof) |
| `classesLiveInTheExpectedPackagesAndStoreHasNoEqualsHashCodeToString` | `@DataJpaTest` (reflection) | AC-9, plus no bean for `BaseRepository` itself |
| `savingSetsIdAndTimestampsAndUpdateMovesUpdatedAt` | `@DataJpaTest` | AC-10 |
| `getRequiredReturnsStoreOrThrows` | `@DataJpaTest` | AC-11 |

**Changes**
- `Store`: fields and annotations per spec section 4 (primitive `boolean` for the flags, `BigDecimal` with
  `precision = 9, scale = 6` for coordinates, Lombok `@Getter`, `@Setter`, `@NoArgsConstructor(access = PROTECTED)`).
- `StoreRepository extends BaseRepository<Store, Long>`.
- Departures: the three boolean fields have `= true` initialisers so a new `Store` matches the DB defaults;
  spec AC-10 was relaxed from "`createdAt` and `updatedAt` equal" to "`updatedAt` not before `createdAt`"
  because Hibernate sets the two timestamps separately; `StoreRepositoryTest` builds `Store` by reflection
  because its constructor is protected.

**Done when**
- [x] Tests above written and passing
- [x] `./mvnw verify` green (Tests run: 14, Failures: 0, Errors: 0), `bash scripts/check-api-rules.sh` ends with `OK` (7 files)

---

### B6 Full proof run
**Goal:** The whole branch meets the build and rule criteria.
**Covers:** AC-14
**Depends on:** B1-B5

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `./mvnw verify` | full build | `BUILD SUCCESS`, `Tests run: N, Failures: 0, Errors: 0`, spotless clean |
| `bash scripts/check-schema-rules.sh`, `bash scripts/check-api-rules.sh` | scripts | both end with `OK` over both migrations and all new Java |

**Changes**
- None to code. Update block statuses and Done-when boxes in `plan.md`.

**Done when**
- [x] Output of the four commands pasted in the PR description (verify: Tests run: 14, Failures: 0, Errors: 0, BUILD SUCCESS, spotless clean; both rule scripts `OK`; final whole-branch review APPROVED)

## Risks
- **Riskiest: Hibernate `validate` against the hand-written table (B5).** A length, precision or type mismatch
  fails context startup. Reduced by writing the entity straight from the spec table, and by B3 asserting the
  exact columns so a mismatch is caught on the schema side first.
- **Boot 4 / Testcontainers 2 API names.** Package and class names changed from Boot 3 (`PostgreSQLContainer`
  is now in `org.testcontainers.postgresql`, `@DataJpaTest` and `@AutoConfigureTestDatabase` have module-specific
  packages). Reduced by doing B1 first and compiling immediately; if a name differs, fix it there once.
- **`@UpdateTimestamp` precision (AC-10).** Hibernate may generate `createdAt` and `updatedAt` as separate
  `Instant`s on insert, so "equal" can fail by nanoseconds, and an immediate update can tie with `createdAt`.
  The test therefore asserts not-null and `updatedAt` not before `createdAt` on insert, and sleeps a few
  milliseconds before the update. If AC-10's "equal" wording cannot hold, relax the spec wording in the same
  commit and note why.
- **Full-context test with Spring Security on the classpath (B1).** `contextLoads` loads default security
  config. Expected to pass; confirmed by running B1 before anything else.
- **Flyway with no migrations at B1.** `db/migration` does not exist yet; Boot does not fail on a missing
  location by default. Confirmed by B1's run.
- **Seed is permanent once on `main`.** The three rows are fixed in the spec and checked by `seedMatchesTheSpecTable`,
  so a typo is caught before merge. A later fix would need a new migration.
- **Existing data:** none; nothing else in the repo depends on `stores`.

## Alternatives not taken
- **Custom repository base class (`repositoryBaseClass`)**: more machinery than a one-line helper needs.
- **Plain `JpaRepository` without `BaseRepository`**: contradicts CLAUDE.md's `getRequired` convention.
- **H2 or the docker-compose database in tests**: forbidden by CLAUDE.md, and cannot prove an empty-database migration.
- **One `@Container` per test class**: repeats setup and can start several containers; the shared
  `@TestConfiguration` is simpler.
- **Entity before seed (or all in one block)**: would put 15 files in one block; schema, seed and entity are
  each independently green and testable.
- **Auditing (`@EnableJpaAuditing`)** for timestamps: needs config for no gain over Hibernate annotations.

## Proof
`./mvnw verify` ends with `BUILD SUCCESS` and 0 failures/errors, `spotless:check` clean, both rule scripts end
with `OK`, and each of AC-1 to AC-15 maps to a named test above. No endpoint is added, so there is nothing to
call with curl or Postman.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B4 |
| AC-2 | B3 |
| AC-3 | B3 |
| AC-4 | B4 |
| AC-5 | B3 |
| AC-6 | B4 |
| AC-7 | B5 |
| AC-8 | B3 |
| AC-9 | B5 |
| AC-10 | B5 |
| AC-11 | B5 |
| AC-12 | B1 |
| AC-13 | B1 |
| AC-14 | B6 |
| AC-15 | B3 |

## Assumptions
- Spec and intent are Approved (the user approved the spec and seed rows when running `/plan`).
- The feature branch is created from the current working tree after the user agrees to a first `chore` commit
  for the already-written scripts and docs.
- Commits are Conventional, one per block (for example `feat(catalog): add stores schema migration`); each
  `feat/*` commit that changes `src/main` also updates `plan.md`, as the git hook requires.
- Docker is running for every `./mvnw verify`.
- The test-only `PostgresTestConfiguration` sits at the test root package rather than mirroring a main package,
  because it has no main counterpart.
