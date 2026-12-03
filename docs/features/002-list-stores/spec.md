# 002 List stores: Spec

- **Status:** approved
- **Date:** 2026-12-02
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | blocker | **Policy conflict: "never change a test to make it pass" (CLAUDE.md) vs. the schema rework.** The feature-001 tests (`StoreSeedTest`, `StoresSchemaTest`, `StoreRepositoryTest`) assert the old schema: `BIGINT` ids, 3 Mumbai/Delhi/Bengaluru stores, seed at `V010`, columns `active`/`pickup_enabled`/`delivery_enabled`. They fail against the reworked `stores` table. **Decided 2026-12-02 by rtyagi412:** the rework supersedes the feature-001 spec, and this feature rewrites those tests to the new schema (section 4). This is a deliberate requirement change, not a weaker test. The rewritten tests must check at least as much as the old ones (columns, named constraints, defaults, check constraints, seed content). **Confirmed 2026-12-02 by rtyagi412: fix all the tests.** The whole suite (`BakebybackendApplicationTests`, `ResourceNotFoundExceptionTest` and the three store tests) passes on the new schema. | 4, AC-14, AC-16..AC-19 | rtyagi412 (decided) |
| C-2 | high | **Policy conflict: the data-schema standard vs. the reworked schema.** The `data-schema` skill (deleted in the working tree, still on `HEAD`) requires `id BIGINT GENERATED ALWAYS AS IDENTITY` and seeds from `V010`. The new schema uses `UUID DEFAULT uuidv7()`, and CLAUDE.md now names the seed `V001__seed_stores.sql`, the same version as the schema file. **Decided by rtyagi412:** UUIDv7 ids are accepted, the seed becomes `V002__seed_stores.sql` (renumbered to `V012` by C-4), the `data-schema` skill is restored and updated (UUIDv7 PK, seed numbering), and CLAUDE.md's migration line is corrected to `V012__seed_stores.sql`. | 4, 7, AC-15 | rtyagi412 (decided) |
| C-3 | high | **New dependency: MapStruct.** CLAUDE.md requires MapStruct mappers with `CentralMapperConfig`, but MapStruct is not in `pom.xml`. **Approved by rtyagi412:** add `org.mapstruct:mapstruct`, `mapstruct-processor` and `lombok-mapstruct-binding` to the annotation processor paths. No other new dependency. | 2, 7 | rtyagi412 (approved) |
| C-4 | medium | **Edited migration on a pushed branch.** `V001__create_stores.sql` changed after it was pushed to `origin/feat/001-catalog-stores`, so any database that already ran the old V001 fails Flyway validation (checksum mismatch). There is no `main` yet, so the "never edit a migration on main" rule is not broken, but every local DB must be reset (`docker compose down -v && docker compose up -d`). Nothing is deployed. **Decided by rtyagi412:** reset the local Docker database. **Update 2026-12-02:** PR #1 has since merged feature 001 into `main`, so `V001__create_stores.sql` and `V010__seed_stores.sql` are now on `main`. **rtyagi412 decided to implement the latest changes anyway.** This PR changes `main`'s V001 and replaces V010 with V002. ~~That is a deliberate exception to "never edit a migration on main".~~ **Superseded 2026-12-03 by rtyagi412: no exception.** `main`'s `V001__create_stores.sql` and `V010__seed_stores.sql` stay byte-for-byte unchanged. The reworked table arrives as a new `V011__recreate_stores.sql` (drops the seed-only feature-001 table and creates the new design), and its seed is `V012__seed_stores.sql`. Both sit above `V010`, so databases that already ran `main` upgrade with no reset or checksum error. | 4 | rtyagi412 (decided) |
| C-5 | medium | **First public route and the first `SecurityConfig`.** `spring-boot-starter-security` is already in `pom.xml` (the `auth-security` skill wrongly says it is not), so today every route needs HTTP Basic with a generated password. This feature adds a default-deny `SecurityConfig` with a one-entry public allow-list (`GET /api/v1/stores`), which `auth-security` allows for read-only catalog endpoints "if the spec makes them public". The intent makes it public. JWT is **not** added; every other route answers 401 `UNAUTHENTICATED`. The `auth-security` skill's "not in pom.xml yet" line should be corrected. **Accepted by rtyagi412.** | 3, 5, AC-12 | rtyagi412 (accepted) |
| C-6 | low | **Intent said "3 seed stores"; the reworked seed has 5** (`BB-GGN-001`..`005`, all Gurugram, all active). **Decided by rtyagi412:** 5 stores; intent.md corrected. | 4, AC-1 | rtyagi412 (decided) |
| C-7 | low | **Unused index.** `idx_stores_postal_code` serves no query in this feature. The data-schema standard says "do not add indexes nobody queries". **Deferred by rtyagi412:** leave it as is and review it later. | 4 | rtyagi412 (deferred) |
| C-8 | low | **Branch.** **Decided by rtyagi412:** the work moved to the new branch `feat/002-list-stores`, created from `feat/001-catalog-stores` with the working tree as it was. Still open: whether the feature-001 docs (`docs/features/001-catalog-stores/`, staged as deleted) are restored as history. | Plan | rtyagi412 |

## 2. Overview
A public, read-only `GET /api/v1/stores` returns the active stores as a paged list of store summaries. It can be filtered by city, locality and fulfilment type (pickup or delivery). The service capability is `StoreService.listStores(StoreQuery)`, named so it can later be exposed as the `list_stores` MCP tool.

To make the app start again, this feature also:
- recreates the table in `V011` and moves the seed to `V012` (C-4),
- rebuilds the persistence layer for the reworked UUID schema (`BaseEntity`, `BaseRepository`, `Store`, `StoreRepository`),
- adds the shared web plumbing that does not exist yet: `ApiPaths`, `ApiResponse`, `PageInfo`, `ErrorDetails`, `ErrorCode`, `GlobalExceptionHandler`, `@SafeText`, `CentralMapperConfig` and `SecurityConfig`.

**Components:**
- `catalog.controller`, `catalog.service`, `catalog.repository`, `catalog.entity`, `catalog.dto` and `catalog.mapper`
- `common.dto`, `common.exception`, `common.persistence`, `common.web`, `common.validation` and `common.config`
- the `stores` table
- `pom.xml` (MapStruct)

## 3. API contract
### `GET /api/v1/stores`
- **Purpose:** List the active stores a customer (or agent) can order from, optionally narrowed by city, locality and fulfilment type. (R-1, R-2, R-3, R-4)
- **Auth:** none (public; the only entry in the `SecurityConfig` allow-list).
- **Path / query params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `city` | string | no | none | 1..100 chars, not blank, `@SafeText`; exact, case-insensitive match on `stores.city` |
  | `locality` | string | no | none | 1..100 chars, not blank, `@SafeText`; exact, case-insensitive match on `stores.locality` |
  | `fulfilment` | enum | no | none | `PICKUP` or `DELIVERY` (uppercase). `PICKUP` keeps stores with `supports_pickup = true`; `DELIVERY` keeps stores with `supports_delivery = true` |
  | `page` | integer | no | `0` | zero-based, `>= 0` |
  | `size` | integer | no | `20` | `1..100` |

  The filters combine with AND. Leading and trailing spaces in `city`/`locality` are not trimmed, so `" Gurugram"` does not match. The sort order is fixed: `name` ascending, then `id` ascending. There is no `sort` parameter, and unknown query parameters are ignored.
- **Response 200:** `Content-Type: application/json`
  ```json
  {
    "data": [
      {
        "id": "0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d9e",
        "name": "Bake By – Cyber City",
        "slug": "bake-by-cyber-city",
        "addressLine1": "Unit G-07, Tower B",
        "addressLine2": "DLF Cyber City",
        "locality": "Cyber City",
        "city": "Gurugram",
        "phone": "+91 124 5550 0102",
        "supportsPickup": true,
        "supportsDelivery": true,
        "latitude": 28.495000,
        "longitude": 77.089000
      }
    ],
    "page": { "number": 0, "size": 20, "totalElements": 5, "totalPages": 1 }
  }
  ```
  | Field | JSON type | Null | Source column |
  |-------|-----------|------|---------------|
  | `id` | string (UUID) | no | `id` |
  | `name` | string | no | `name` |
  | `slug` | string | no | `slug` |
  | `addressLine1` | string | no | `address_line_1` |
  | `addressLine2` | string | yes (sent as `null`) | `address_line_2` |
  | `locality` | string | no | `locality` |
  | `city` | string | no | `city` |
  | `phone` | string | no | `phone` |
  | `supportsPickup` | boolean | no | `supports_pickup` |
  | `supportsDelivery` | boolean | no | `supports_delivery` |
  | `latitude` | number (6 dp) | no | `latitude` |
  | `longitude` | number (6 dp) | no | `longitude` |

  **Never in the response:** `code`, `description`, `email`, `state`, `postalCode`, `countryCode`, `timezone`, `isActive`/`active`, `openedOn`, `createdAt`, `updatedAt` (R-6).
  `page`: `number` and `size` echo the request, `totalElements` counts all matching stores, `totalPages = ceil(totalElements / size)` (0 when there is no match). An empty result is `"data": []` with status 200.
- **Errors:** body is `ErrorDetails`, `Content-Type: application/json`:
  ```json
  { "status": 400, "title": "Bad Request", "detail": "Request has invalid parameters.",
    "code": "VALIDATION_FAILED", "errors": [ { "field": "size", "message": "must be less than or equal to 100" } ] }
  ```
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `city` or `locality` has `<`, `>` or a control character, is empty or whitespace-only, or is longer than 100 chars | `VALIDATION_FAILED` |
  | 400 | `fulfilment` is not `PICKUP` or `DELIVERY` (including lowercase) | `VALIDATION_FAILED` |
  | 400 | `page` < 0 or not an integer; `size` < 1, > 100 or not an integer | `VALIDATION_FAILED` |
  | 401 | any method other than GET on `/api/v1/stores` (the public allow-list is GET-only) | `UNAUTHENTICATED` |
  | 500 | unexpected error; fixed `detail` "An unexpected error occurred.", no stack trace or SQL | `INTERNAL_ERROR` |

  `errors[]` names the parameter (`field`) and a generic message. It never echoes the rejected value.

## 4. Data model
`stores` as reworked in `V011__recreate_stores.sql`. This feature makes **no** column change.
The columns this feature reads:

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| stores | id | UUID | no | `uuidv7()` | `pk_stores` |
| stores | name | VARCHAR(150) | no | | `ck_stores_name_not_blank`; sort key |
| stores | slug | VARCHAR(150) | no | | `uq_stores_slug`, `ck_stores_slug_format` |
| stores | address_line_1 | VARCHAR(255) | no | | |
| stores | address_line_2 | VARCHAR(255) | yes | | |
| stores | locality | VARCHAR(100) | no | | `idx_stores_active_locality` (`lower(locality)` WHERE `is_active`) |
| stores | city | VARCHAR(100) | no | | `idx_stores_active_city` (`lower(city)` WHERE `is_active`) |
| stores | phone | VARCHAR(20) | no | | |
| stores | supports_pickup | BOOLEAN | no | TRUE | |
| stores | supports_delivery | BOOLEAN | no | TRUE | |
| stores | is_active | BOOLEAN | no | TRUE | filter (always `= TRUE`) |
| stores | latitude / longitude | NUMERIC(9,6) | no | | `ck_stores_latitude`, `ck_stores_longitude` |

The other columns (`code`, `description`, `email`, `state`, `postal_code`, `country_code`, `timezone`, `opened_on`, `created_at`, `updated_at`) are mapped on the entity, because `ddl-auto: validate` and the "entity matches the table" rule require it. They are not exposed.

- **Migrations:**
  - `V001__create_stores.sql` and `V010__seed_stores.sql`: unchanged from `main` (C-4).
  - **`V011__recreate_stores.sql`** (new): `DROP TABLE stores` (marked `allow-destructive`), then the reworked `CREATE TABLE` and its indexes.
  - **`V012__seed_stores.sql`** (new): the five Gurugram stores.
- **Entity:**
  - `BaseEntity.id` becomes `UUID`, generated by the database default `uuidv7()`. Hibernate must not generate ids in Java; the plan picks the mapping.
  - `Store` maps every column with matching `@Column(name, length, nullable)`. The `is_active`, `supports_pickup` and `supports_delivery` columns map to `active`, `supportsPickup` and `supportsDelivery`.
  - `StoreRepository extends BaseRepository<Store, UUID>`.
- **Query:**
  - active stores only;
  - optional `lower(city) = lower(:city)`, optional `lower(locality) = lower(:locality)`, optional `supports_pickup`/`supports_delivery = true`;
  - `ORDER BY name, id`, paged, plus a count query.
  - Parameters are bound by name, never concatenated.
  - The predicates use `lower(...)` so the partial indexes can apply.
- **Seed data:** 5 fictional Gurugram stores, all active:

  | code | name | locality | pickup | delivery |
  |------|------|----------|--------|----------|
  | BB-GGN-001 | Bake By – Sector 29 | Sector 29 | yes | yes |
  | BB-GGN-002 | Bake By – Cyber City | Cyber City | yes | yes |
  | BB-GGN-003 | Bake By – Golf Course Road | Golf Course Road | yes | yes |
  | BB-GGN-004 | Bake By – Sector 56 | Sector 56 | yes | **no** |
  | BB-GGN-005 | Bake By – Sohna Road | Sohna Road | **no** | yes |
- **Existing data impact:** nothing is deployed. Local databases that ran the old migrations must be reset (C-4). The feature-001 tests are rewritten to the new schema (C-1).

## 5. Behaviour and business rules
- **Only active stores are listed.** The repository query always has `is_active = TRUE`, and no parameter can turn it off. (R-2)
- **Filters are optional and combine with AND.** An absent filter means no restriction. `city` and `locality` match exactly, ignoring case. `fulfilment` restricts on the matching capability column. (R-3)
- **Paging and order.** The order is fixed: `name ASC, id ASC`, so it is stable when names tie. `size` is capped at 100. A page past the end returns 200 with an empty `data` and the true `totalElements`. (R-4)
- **Validation is rejection, never cleaning.** The query parameters bind to a `StoreQuery` record (more than three filters, per the `api-endpoint` standard) that has bean-validation constraints. A violation or a type mismatch becomes `400 VALIDATION_FAILED`, built only in `GlobalExceptionHandler`. (R-5)
- **Service capability:** `StoreService.listStores(StoreQuery query)`, with `@Transactional(readOnly = true)` and Javadoc written as a tool description ("Lists the active Bake By stores a customer can order from, optionally filtered by city, locality and pickup or delivery support, a page at a time."). It does not throw for "no match". The controller method is also called `listStores`. The service takes no web types and does not read the security context. (R-7)
- **Mapping:** `StoreMapper` (`@Mapper(config = CentralMapperConfig.class)`) maps `Store -> StoreResponse`. `CentralMapperConfig` sets `unmappedTargetPolicy = ERROR`. No hand-built response objects. (R-6)
- **Envelope:**
  - `ApiResponse<T>(T data, PageInfo page)` in `common.dto`. `page` is left out of the JSON when null (non-list responses).
  - `PageInfo(int number, int size, long totalElements, int totalPages)`.
- **Security:**
  - `SecurityConfig` is stateless, has CSRF off (stateless, no cookies), and has no form login or HTTP Basic.
  - `permitAll` applies only to `GET /api/v1/stores`. Every other request needs authentication.
  - Unauthenticated access to any other route returns `401 UNAUTHENTICATED` `ErrorDetails` through an `AuthenticationEntryPoint` that delegates to the global handler. (R-1, C-5)
- **Logging:** log the filter keys and result count at debug level. Never log phone numbers or addresses.
- **Startup:** the app starts on an empty database. Flyway applies V001, V010, V011 and V012, and Hibernate `validate` passes. (R-8)

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-3 | `city=Mumbai` (no store there) | empty page | 200, `data: []`, `totalElements: 0`, `totalPages: 0` |
| R-3 | `city=GURUGRAM` | case-insensitive match | 200, 5 stores |
| R-3 | `city=Guru` | partial text does not match | 200, `data: []` |
| R-3 | `fulfilment=pickup` | lowercase is not a valid enum value | 400 `VALIDATION_FAILED`, field `fulfilment` |
| R-5 | `city=<script>` | `@SafeText` rejects it | 400 `VALIDATION_FAILED`, field `city` |
| R-5 | `city=` or `city=%20%20` | blank is rejected | 400 `VALIDATION_FAILED`, field `city` |
| R-5 | `locality` of 101 chars | `@Size(max = 100)` | 400 `VALIDATION_FAILED`, field `locality` |
| R-4 | `size=101`, `size=0`, `page=-1`, `page=abc` | constraint or type mismatch | 400 `VALIDATION_FAILED`, field named |
| R-4 | `page=5&size=20` (past the end) | empty page, true total | 200, `data: []`, `totalElements: 5` |
| R-2 | an inactive store matches the filters | excluded | not in `data`, not counted |
| R-9 | `POST /api/v1/stores` without a token | the allow-list is GET-only, so default deny answers first | 401 `UNAUTHENTICATED` |
| R-1 | `GET /api/v1/unknown` without a token | default deny | 401 `UNAUTHENTICATED` |
| R-8 | an unexpected exception in the service | generic handler | 500 `INTERNAL_ERROR`, fixed detail |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| controller -> service -> repository; no entities out of the service | CLAUDE.md, api-endpoint | `StoreController.listStores` calls `StoreService.listStores`, which returns DTOs |
| MCP-ready naming, Javadoc, `*Query` record for more than 3 filters | api-endpoint | `listStores(StoreQuery)`, Javadoc as a tool description |
| DTOs are records `*Request`/`*Response`; MapStruct with `CentralMapperConfig` | CLAUDE.md | `StoreQuery`, `StoreResponse` records; `StoreMapper` (C-3) |
| String input `@Size` + `@SafeText`; 400 by rejection | CLAUDE.md, api-endpoint | `city`, `locality` |
| List: capped size, no client-controlled sort | api-endpoint | `size <= 100`; fixed sort |
| No sensitive or internal fields in responses | api-endpoint | allow-listed fields only (section 3) |
| Errors are `ErrorDetails` from `GlobalExceptionHandler` only; codes in `ErrorCode` | CLAUDE.md | adds `VALIDATION_FAILED`, `UNAUTHENTICATED`, `INTERNAL_ERROR` (keeps `RESOURCE_NOT_FOUND`) |
| Default-deny, single public allow-list, stateless | auth-security | `SecurityConfig` (C-5) |
| Responses wrapped in `ApiResponse`; `ApiPaths.V1 + "/stores"` | CLAUDE.md | section 3 |
| Parameterized queries; index for every filter column | data-schema | named params; `idx_stores_active_city`, `idx_stores_active_locality` |
| Flyway `V<NNN>`, next free number, `ddl-auto: validate` | CLAUDE.md, data-schema | `V011__recreate_stores.sql`, `V012__seed_stores.sql` (C-2, C-4) |
| No new dependency without approval | CLAUDE.md | only MapStruct, approved (C-3) |
| Tests: `@WebMvcTest` happy and error paths, `@DataJpaTest` + Testcontainers | CLAUDE.md | section 8 |
| Read-only catalog, no admin API | CLAUDE.md, intent | GET only |
| Performance | data-schema | single paged query plus count; the partial indexes serve the city and locality filters; 5 rows today |

## 8. Acceptance criteria
- **AC-1** (R-1, R-8) Given an empty database and the seeded app, when a client calls `GET /api/v1/stores` with no token and no parameters, then the response is 200 `application/json` with 5 stores in `data` and `page = {number: 0, size: 20, totalElements: 5, totalPages: 1}`.
- **AC-2** (R-4) Given the seed, when listing with no parameters, then `data[*].name` is in this order: "Bake By – Cyber City", "Bake By – Golf Course Road", "Bake By – Sector 29", "Bake By – Sector 56", "Bake By – Sohna Road".
- **AC-3** (R-6) Given any successful list response, then each item has exactly the 12 fields of section 3 with the seed values (for example Cyber City: `addressLine2` "DLF Cyber City", `latitude` 28.495000), and no item contains `code`, `description`, `email`, `state`, `postalCode`, `countryCode`, `timezone`, `active`, `isActive`, `openedOn`, `createdAt` or `updatedAt`.
- **AC-4** (R-2) Given an extra store with `is_active = FALSE` and `city = 'Gurugram'`, when listing with `city=Gurugram`, then it is not in `data` and `totalElements` is 5.
- **AC-5** (R-3) When listing with `city=gurugram`, then 5 stores are returned; with `city=Mumbai` or `city=Guru`, then `data` is empty, `totalElements` 0 and status 200.
- **AC-6** (R-3) When listing with `locality=sector 29`, then exactly "Bake By – Sector 29" is returned.
- **AC-7** (R-3) When listing with `fulfilment=PICKUP`, then 4 stores are returned and "Bake By – Sohna Road" is not among them. With `fulfilment=DELIVERY`, 4 stores are returned without "Bake By – Sector 56".
- **AC-8** (R-3) When listing with `city=Gurugram&locality=Sector 56&fulfilment=DELIVERY`, then `data` is empty (the filters combine with AND).
- **AC-9** (R-4) When listing with `size=2`, then 2 stores are returned and `page = {number: 0, size: 2, totalElements: 5, totalPages: 3}`. With `page=2&size=2`, the only item is "Bake By – Sohna Road". With `page=5`, `data` is empty and `totalElements` is 5.
- **AC-10** (R-5) When `city=<script>alert(1)</script>`, `locality` is 101 chars, `city` is blank or whitespace-only, or `fulfilment=pickup`, then the response is 400 `application/json` `ErrorDetails` with `code` `VALIDATION_FAILED`, an `errors[]` entry whose `field` names the parameter, and a body that does not contain the rejected value.
- **AC-11** (R-4, R-5) When `size=0`, `size=101`, `page=-1` or `page=abc`, then the response is 400 `VALIDATION_FAILED` and `errors[].field` names `size` or `page`.
- **AC-12** (R-1) Given no token, when calling `GET /api/v1/stores`, then the response is 200. When calling any other path, then it is 401 `ErrorDetails` with `code` `UNAUTHENTICATED`. `POST /api/v1/stores` without a token also returns 401 `UNAUTHENTICATED`.
- **AC-13** (R-7) `StoreService` has a public `listStores(StoreQuery)` method with `@Transactional(readOnly = true)` and Javadoc, and the controller method is called `listStores`. This is checked in a unit test or in review.
- **AC-14** (R-1) `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`, and `./mvnw verify` ends with `BUILD SUCCESS`.
- **AC-15** (R-8) Given an empty database, Flyway's history holds exactly versions `001`, `010`, `011` and `012`, all successful, and the context starts with `ddl-auto: validate`.
- **AC-16** (R-8) The rewritten schema test proves that `stores` has exactly the columns of `V011__recreate_stores.sql` with their types and nullability, and the named constraints `pk_stores`, `uq_stores_code`, `uq_stores_slug`, `ck_stores_name_not_blank`, `ck_stores_code_format`, `ck_stores_slug_format`, `ck_stores_postal_code`, `ck_stores_country_code`, `ck_stores_latitude` and `ck_stores_longitude`. It also proves the indexes `idx_stores_active_city`, `idx_stores_active_locality` and `idx_stores_postal_code`.
- **AC-17** (R-8) The rewritten schema test proves that defaults apply (`id` is a UUID version 7; `country_code` 'IN'; `timezone` 'Asia/Kolkata'; booleans TRUE; timestamps set) and that each check constraint rejects a bad row: an uppercase slug, a lowercase code, a 5-digit postal code, `country_code` 'US', a blank name, and latitude 91 or longitude 181.
- **AC-18** (R-8) The rewritten seed test proves that exactly the 5 stores of section 4 exist, with their codes, names, localities and fulfilment flags, all active, and that inserting a duplicate `slug` or `code` is rejected with `uq_stores_slug` / `uq_stores_code`.
- **AC-19** (R-8) The rewritten repository test proves that `StoreRepository` loads all 5 seeded stores with a UUID `id`, that `getRequired` returns one and throws `ResourceNotFoundException` for a random UUID, and that `Store` has no `@Data`/`@EqualsAndHashCode`/`@ToString`.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Anyone, without login, can call `GET /api/v1/stores` | Proposed outcome; Constraints ("Public, no login") | 3, 5 | AC-1, AC-12, AC-14 |
| R-2 Only active stores are shown | Proposed outcome; Constraints ("Inactive stores are never shown") | 4, 5 | AC-4 |
| R-3 Filter by city, locality and pickup/delivery; no match is an empty list | Proposed outcome | 3, 5, 6 | AC-5, AC-6, AC-7, AC-8 |
| R-4 Paged: 20 default, max 100, sorted by name | Proposed outcome | 3, 5 | AC-2, AC-9, AC-11 |
| R-5 A bad filter or paging value returns 400 | Proposed outcome | 3, 6 | AC-10, AC-11 |
| R-6 Summary fields only; no code, audit dates or active flag | Proposed outcome; Constraints | 3 | AC-3 |
| R-7 Usable later as an AI agent "list stores" tool | Problem; Proposed outcome | 5, 7 | AC-13 |
| R-8 App starts on an empty DB with the reworked table and its seed | Problem; Proposed outcome | 4 | AC-1, AC-15..AC-19 |
| R-9 Catalog stays read-only, no admin or write API | Constraints | 3, 10 | AC-12 |

## 10. Non-goals
- No `GET /api/v1/stores/{id}` or slug lookup, and no products, categories or availability.
- No distance sort, geo search, partial/fuzzy text search or client-chosen sort.
- No JWT, sign-up, login or customer data. `SecurityConfig` only sets default-deny plus the one public route.
- No MCP server or tool adapter; only the service shape is made ready for one.
- No schema change beyond renaming the seed's version. No admin or write API, no caching, no CORS config.
- No opening hours, and no exposing of `description`, `email`, `postal_code`, `timezone` or `opened_on`.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| None (the intent lists none) | answered | n/a. The decisions made during the spec are recorded in C-1, C-2, C-3 (rtyagi412, 2026-12-02) |
