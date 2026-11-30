# Intent: catalog stores table and seed data
Author: rtyagi412. Status: Approved.

## Problem
The catalog has no stores yet. Every later catalog table (per-store availability) and the customer
flow (cart, checkout, orders) depends on a `stores` table with real-looking data to build and test against.

## Proposed outcome
A `stores` table exists, created by a Flyway schema migration, and is filled with 3 fictional bakery stores
in Indian cities by a separate seed migration. A `Store` entity and `StoreRepository` map the table. The app
starts with `ddl-auto: validate` and the data is present on an empty database.

## Scope
In: schema migration for `stores`, seed migration for 3 stores, the shared `BaseEntity` and `BaseRepository`
in `common.persistence`, the `Store` entity, `StoreRepository`, and `@DataJpaTest` + Testcontainers tests that
prove the migrations and the entity mapping.
Out: DTOs, mapper, service, controller or any read API, categories/products/availability, opening hours,
admin/write API.

## Requirements
- [Must] `V001__create_stores.sql` creates `stores` with: `id` (identity PK), `name` VARCHAR(120) NOT NULL,
  `slug` VARCHAR(120) NOT NULL UNIQUE, `phone` VARCHAR(20) NOT NULL, `address_line_1` VARCHAR(255) NOT NULL,
  `address_line_2` VARCHAR(255) NULL, `city` VARCHAR(100) NOT NULL, `state` VARCHAR(100) NOT NULL,
  `postal_code` VARCHAR(10) NOT NULL, `latitude` NUMERIC(9,6) NULL, `longitude` NUMERIC(9,6) NULL,
  `pickup_enabled`, `delivery_enabled`, `active` BOOLEAN NOT NULL DEFAULT TRUE,
  `created_at` and `updated_at` TIMESTAMPTZ NOT NULL DEFAULT now() (BaseEntity columns).
- [Must] Named constraints: `pk_stores`, `uq_stores_slug`, `ck_stores_latitude` (-90..90),
  `ck_stores_longitude` (-180..180), `ck_stores_slug_lowercase` (`slug = lower(slug)`). No constraint
  requiring latitude and longitude to be set together.
- [Must] `V010__seed_stores.sql` inserts 3 stores in different Indian cities (e.g. Bengaluru, Mumbai, Delhi),
  fictional names, slugs, phone numbers and addresses. No generated ids hard-coded. Reference data only.
- [Must] Seed has no DDL; schema has no data (one concern per file).
- [Must] `com.bakeby.bakebybackend.common.persistence.BaseEntity` (`@MappedSuperclass`: `id`, `createdAt`, `updatedAt`) and
  `BaseRepository<T, ID>`: a `@NoRepositoryBean` interface extending `JpaRepository<T, ID>` with a
  `default T getRequired(ID id, String name)` that calls `findById` and throws `ResourceNotFoundException`
  (it and its `ErrorCode` entry are added if missing). No custom base class and no `repositoryBaseClass` config.
- [Must] `com.bakeby.bakebybackend.catalog.entity.Store` extends `BaseEntity`, `@Table(name = "stores")`, one field per
  column with matching `@Column(length, nullable)`, `BigDecimal` for latitude/longitude, `@Getter`, `@Setter`,
  `@NoArgsConstructor(access = PROTECTED)`; no `@Data`, `@EqualsAndHashCode` or `@ToString`.
- [Must] `com.bakeby.bakebybackend.catalog.repository.StoreRepository` extends `BaseRepository`.
- [Should] At least one seeded store has `pickup_enabled` or `delivery_enabled` false and one has
  latitude/longitude null, to exercise the variants in tests; and none has `active = false`
  unless the test needs it.
- [Could] Seed `address_line_2` on some stores only.

## Constraints
- Follow the `data-schema` skill: snake_case plural table, named constraints, `ddl-auto` stays `validate`,
  next free migration numbers, forward-only.
- No new dependency. No real personal or business data in the seed.
- `bash scripts/check-schema-rules.sh` must end with `OK`; `./mvnw verify` must pass.

## Success criteria
- [ ] Migrations apply on an empty PostgreSQL 18 (Testcontainers) with no errors.
- [ ] `stores` has exactly the columns, types, nullability and defaults listed above.
- [ ] A test shows the unique slug, latitude and longitude checks reject bad rows.
- [ ] A test shows 3 seeded stores with unique slugs and the expected boolean/geo variants.
- [ ] A `@DataJpaTest` loads the seeded stores through `StoreRepository` (proving the entity validates against
  the table), and `getRequired` on a missing id throws `ResourceNotFoundException`.
- [ ] `./mvnw verify` ends with `BUILD SUCCESS` and 0 failures/errors; `check-schema-rules.sh` ends with `OK`.

## Risks and edge cases
- Seed data is never edited once on `main`; any later correction needs a new migration, so get the 3 rows right.
- `postal_code` VARCHAR(10) fits Indian 6-digit PINs; confirm if non-Indian stores are ever expected.
- `phone` VARCHAR(20) format is not enforced in the DB; the API validates it later.

## Assumptions
- Seed stores are fictional, in Bengaluru, Mumbai and Delhi. Exact names, slugs, phone numbers and addresses
  are chosen when the seed migration is written.
- Booleans are `NOT NULL DEFAULT TRUE` (standard requires NOT NULL; the request only listed DEFAULT TRUE).
- Lat/long range CHECKs were added per the data-schema standard.
- No index on `active`: the table is tiny and no query uses it yet. Add one in a later migration when a real
  query needs it.
- `BaseEntity`, `BaseRepository`, `ResourceNotFoundException` and `ErrorCode` do not exist yet, so 001 creates
  the minimal versions it needs. Later features extend them.
- Migration number V001 is the next free schema number (no migrations exist yet).

