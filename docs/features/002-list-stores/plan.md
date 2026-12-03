# Plan: List stores for customers and agents (from intent.md 2026-12-02)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/002-list-stores` (already created from `feat/001-catalog-stores`, with the owner's working-tree rework carried over)

## Files that change
Paths below `src/main/java/com/bakeby/bakebybackend/` are written as `…/`, and test paths mirror them under `src/test/java/…`.

**Migrations**
- `src/main/resources/db/migration/V001__create_stores.sql` and `V010__seed_stores.sql` (unchanged from `main`, see the 2026-12-03 assumption)
- `src/main/resources/db/migration/V011__recreate_stores.sql` (new: drops the feature-001 table, creates the owner's reworked design)
- `src/main/resources/db/migration/V012__seed_stores.sql` (new: the owner's seed, content unchanged)

**Build**
- `pom.xml` (changed: MapStruct)

**common**
- `…/common/persistence/BaseEntity.java` (changed: UUID id, DB-default timestamps)
- `…/common/persistence/BaseRepository.java` (unchanged; the staged deletion was undone)
- `…/common/exception/ErrorCode.java` (changed in B2)
- `…/common/exception/ResourceNotFoundException.java` (unchanged; the staged deletion was undone)
- `…/common/exception/ErrorDetails.java` (new)
- `…/common/exception/GlobalExceptionHandler.java` (new)
- `…/common/config/SecurityConfig.java` (new)
- `…/common/config/RestAuthenticationEntryPoint.java` (new)
- `…/common/config/CentralMapperConfig.java` (new)
- `…/common/web/ApiPaths.java` (new)
- `…/common/dto/ApiResponse.java` (new)
- `…/common/dto/PageInfo.java` (new)
- `…/common/validation/SafeText.java` (new)
- `…/common/validation/SafeTextValidator.java` (new)

**catalog**
- `…/catalog/entity/Store.java` (changed: new schema, `@Immutable`)
- `…/catalog/repository/StoreRepository.java` (changed: `UUID` id)
- `…/catalog/repository/StoreSpecifications.java` (new)
- `…/catalog/dto/StoreQuery.java` (new)
- `…/catalog/dto/StoreResponse.java` (new)
- `…/catalog/dto/Fulfilment.java` (new)
- `…/catalog/mapper/StoreMapper.java` (new)
- `…/catalog/service/StoreService.java` (new)
- `…/catalog/controller/StoreController.java` (new)

**Tests**
- `catalog/repository/StoresSchemaTest.java` (changed: rewritten for the new schema)
- `catalog/repository/StoreSeedTest.java` (changed: rewritten)
- `catalog/repository/StoreRepositoryTest.java` (changed: rewritten)
- `catalog/repository/StoreSpecificationsTest.java` (new)
- `catalog/controller/StoreControllerTest.java` (new)
- `catalog/service/StoreServiceTest.java` (new)
- `catalog/StoreListFlowTest.java` (new)
- `common/config/SecurityConfigTest.java` (new)
- `common/exception/GlobalExceptionHandlerTest.java` (new)
- `common/validation/SafeTextValidatorTest.java` (new)
- `common/exception/ResourceNotFoundExceptionTest.java` (unchanged; must still pass)
- `BakebybackendApplicationTests.java` (unchanged; must still pass)

**Docs and policy**
- `CLAUDE.md` (changed: seed line becomes `V012__seed_stores.sql`)
- `.claude/skills/data-schema/SKILL.md` (restored from `HEAD` and updated: UUIDv7 PK, seeds numbered right after their schema)
- `.claude/skills/auth-security/SKILL.md` (changed: Spring Security *is* in `pom.xml`; the public catalog allow-list starts with `GET /api/v1/stores`)
- `.claude/skills/api- /SKILL.md` (changed, the owner's MCP-naming edit, kept)
- `docs/features/001-catalog-stores/{intent,spec,plan}.md` (deleted, as decided by the owner)
- `docs/features/002-list-stores/{intent,spec,plan}.md` (new)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B0 | Commit the docs and the owner's rework baseline | - | - | done |
| B1 | Migrations and read-only persistence on the UUID schema; old tests rewritten | AC-15, AC-16, AC-17, AC-18, AC-19 | B0 | done |
| B2 | Error envelope and default-deny security | - (groundwork, own checks) | B1 | done |
| B3 | List active stores, paged, end to end | AC-1, AC-2, AC-3, AC-9, AC-11, AC-12, AC-13 | B2 | done |
| B4 | Filters: city, locality, fulfilment | AC-4, AC-5, AC-6, AC-7, AC-8, AC-10 | B3 | done |
| B5 | Full proof run and app check | AC-14 | B4 | done |

---

### B0 Commit the docs and the owner's rework baseline
**Goal:** The branch history holds the approved intent, spec and plan before any code changes.
**Covers:** none (process)
**Depends on:** none

**Changes**
- Commit `docs/features/002-list-stores/{intent,spec,plan}.md` and the deletion of `docs/features/001-catalog-stores/*` as `docs(catalog): intent, spec and plan for 002 list stores`.
- Commit only by pathspec. The staged `src/main` deletions and the migration and skill edits belong to B1 and stay staged for it.

**Done when**
- [x] `git log -1 --stat` shows only `docs/features/**` files

---

### B1 Migrations and read-only persistence on the UUID schema; old tests rewritten
**Goal:** On an empty database, Flyway applies V001, V010, V011 and V012, the app starts under `ddl-auto: validate`, and `StoreRepository` loads the 5 seeded stores with UUID ids.
**Covers:** AC-15, AC-16, AC-17, AC-18, AC-19 (R-8)
**Depends on:** B0

This block cannot be split. The old tests reference classes that are deleted, so the test tree does not compile until both the classes and the tests are back.

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreSeedTest.flywayAppliedSchemaAndSeed` | `@DataJpaTest` + Testcontainers (`PostgresTestConfiguration`) | AC-15: history versions exactly `001`, `010`, `011`, `012`, all successful |
| `StoreSeedTest.seedHoldsTheFiveGurugramStores` | same | AC-18: count 5; per store: code, name, slug, locality, city 'Gurugram', state 'Haryana', postal code, phone, email, lat/long, pickup/delivery flags (spec section 4 and the seed file), `is_active` all true |
| `StoreSeedTest.duplicateSlugAndCodeAreRejected` | same, `@Transactional(NOT_SUPPORTED)` | AC-18: duplicate `bake-by-sector-29` → `uq_stores_slug`; duplicate `BB-GGN-001` → `uq_stores_code`; count stays 5 |
| `StoresSchemaTest.hasExactlyTheExpectedColumns` | same | AC-16: the 23 columns of V011 with `data_type`, `character_maximum_length`, `is_nullable` and `numeric_precision/scale` from `information_schema.columns` |
| `StoresSchemaTest.hasNamedConstraintsAndIndexes` | same | AC-16: the 10 named constraints in the spec, plus `idx_stores_active_city`, `idx_stores_active_locality`, `idx_stores_postal_code` in `pg_indexes`, and no other non-constraint index |
| `StoresSchemaTest.appliesDefaults` | same | AC-17: an insert of only the required columns gets `uuid_extract_version(id) = 7`, `country_code = 'IN'`, `timezone = 'Asia/Kolkata'`, the three booleans TRUE, and `created_at`/`updated_at` set; deletes its own rows |
| `StoresSchemaTest.checkConstraintsRejectBadRows` | same | AC-17: one rejected insert each: uppercase slug → `ck_stores_slug_format`; `bb-ggn-9` code → `ck_stores_code_format`; postal `12345` → `ck_stores_postal_code`; `US` → `ck_stores_country_code`; name `'   '` → `ck_stores_name_not_blank`; latitude 91 → `ck_stores_latitude`; longitude 181 → `ck_stores_longitude`. Also the boundaries ±90/±180 are accepted |
| `StoreRepositoryTest.findAllReturnsTheFiveSeededStores` | `@DataJpaTest` + Testcontainers | AC-19: 5 stores keyed by slug, `getId()` is a `UUID` of version 7, field values match the seed (incl. `active`, `supportsPickup`, `supportsDelivery`, `openedOn`, `countryCode`, `timezone`) |
| `StoreRepositoryTest.getRequiredReturnsStoreOrThrows` | same | AC-19: returns the store for a seeded id; a random `UUID` → `ResourceNotFoundException` with `ErrorCode.RESOURCE_NOT_FOUND` |
| `StoreRepositoryTest.packagesAndNoEqualsHashCodeToString` | same | AC-19: packages as before; `Store`/`BaseEntity` declare no `equals`/`hashCode`/`toString`; `Store` is annotated `@Immutable` |
| `ResourceNotFoundExceptionTest`, `BakebybackendApplicationTests` | unchanged | still green |

The old AC-10 test ("save assigns id and timestamps") is replaced, not dropped: ids and timestamps now come from database defaults. `appliesDefaults` proves them, and `@Immutable` proves the entity cannot write.

**Changes**
- `git mv V001__seed_stores.sql V002__seed_stores.sql`. Nothing is on `origin/main`, so `protect-migrations.sh` allows it. (Superseded 2026-12-03: now `V011` + `V012`, see Assumptions.)
- `BaseEntity` (`@MappedSuperclass`, `@Getter`):
  - `@Id @Column(name = "id", nullable = false, updatable = false) private UUID id;` with no `@GeneratedValue`.
  - `createdAt` and `updatedAt` are `Instant` with `@Column(..., insertable = false, updatable = false)`.
  - No `@CreationTimestamp`/`@UpdateTimestamp`, because the database owns those values.
- `BaseRepository`: same as the deleted file. `ResourceNotFoundException`: same as the deleted file. `ErrorCode`: `RESOURCE_NOT_FOUND` only for now.
- `Store`:
  - Annotations: `@Entity @Table(name = "stores") @Immutable @Getter @NoArgsConstructor(access = PROTECTED)`. No `@Setter`, because nothing changes.
  - One field per non-base column with `@Column(name, length, nullable)`:
    - `description` uses `columnDefinition = "TEXT"`;
    - `countryCode` uses `columnDefinition = "CHAR(2)"`;
    - `latitude`/`longitude` are `BigDecimal` with `precision = 9, scale = 6`;
    - `openedOn` is a `LocalDate`;
    - `is_active` → `active`, `supports_pickup` → `supportsPickup`, `supports_delivery` → `supportsDelivery`.
- `StoreRepository extends BaseRepository<Store, UUID>`. B3 adds `JpaSpecificationExecutor<Store>`.
- `CLAUDE.md`: seed line → `V012__seed_stores.sql`.
- `data-schema` skill: restore it from `HEAD` (`git restore --staged --worktree`) and change two rules:
  - PK becomes `id UUID NOT NULL DEFAULT uuidv7()`;
  - the seed comes right after its schema (`V012__seed_stores.sql` after `V011`), not from a separate range.
- `auth-security` skill: fix the "Spring Security not in pom.xml yet" line (C-5).
- Tests: rewrite the three store tests as above. Reset the local database (`docker compose down -v && docker compose up -d`, C-4) before running the app.

**Deviation (accepted, the planned fallback):** with only `columnDefinition = "CHAR(2)"`, Hibernate validation failed: `found [bpchar (Types#CHAR)], but expecting [char(2) (Types#VARCHAR)]`. `Store.countryCode` therefore also carries `@JdbcTypeCode(SqlTypes.CHAR)`. Also note that a stale `target/classes/db/migration` holding the old seed files causes "more than one migration with version 001", so run `./mvnw clean` once after pulling.

**Done when**
- [x] Tests above written and passing (12 tests, 0 failures; review APPROVED in 1 round)
- [x] `bash scripts/check-schema-rules.sh` and `bash scripts/check-api-rules.sh` end with `OK`
- [x] `./mvnw verify` green

---

### B2 Error envelope and default-deny security
**Goal:** Every error, including a 401 from Spring Security, is returned as an `ErrorDetails` JSON body with a `code`, and every route needs authentication by default.
**Covers:** none directly (groundwork for AC-10, AC-11, AC-12), with its own checks
**Depends on:** B1

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `SecurityConfigTest.unknownRouteWithoutTokenIs401ErrorDetails` | `@WebMvcTest` + `@Import({SecurityConfig, RestAuthenticationEntryPoint, GlobalExceptionHandler})` | `GET /api/v1/anything` → 401, `application/json`, `code` `UNAUTHENTICATED`, no `WWW-Authenticate: Basic`, no session cookie |
| `GlobalExceptionHandlerTest.unexpectedErrorIsGeneric500` | plain unit test of the handler | `RuntimeException("SQL secret detail")` → 500, `code` `INTERNAL_ERROR`, detail "An unexpected error occurred.", and the message is not echoed |
| `GlobalExceptionHandlerTest.notFoundIs404` | same | `ResourceNotFoundException` → 404 `RESOURCE_NOT_FOUND` |

**Changes**
- `ErrorCode`: add `VALIDATION_FAILED`, `UNAUTHENTICATED`, `INTERNAL_ERROR`.
- `ErrorDetails` record: `int status, String title, String detail, String code, List<FieldViolation> errors`, with a nested record `FieldViolation(String field, String message)`. Mark `errors` `@JsonInclude(NON_EMPTY)`; use the `com.fasterxml.jackson.annotation` package, which Jackson 3 still uses for annotations.
- `GlobalExceptionHandler` (`@RestControllerAdvice`, `@Slf4j`) is the only place that builds `ErrorDetails`:
  - `ResourceNotFoundException` → 404;
  - `MethodArgumentNotValidException`/`BindException`, `HandlerMethodValidationException` and `MethodArgumentTypeMismatchException` → 400 `VALIDATION_FAILED`, detail "Request has invalid parameters.", one `FieldViolation` per field. For a type-mismatch (`typeMismatch` code) the message is the fixed text "has an invalid value". The rejected value is never included;
  - `AuthenticationException` → 401 `UNAUTHENTICATED`, detail "Authentication is required.";
  - `Exception` → 500 `INTERNAL_ERROR`, fixed detail, logged at error level with the exception.
- `RestAuthenticationEntryPoint` (`@Component`): delegates to `@Qualifier("handlerExceptionResolver") HandlerExceptionResolver.resolveException(req, res, null, ex)`.
- `SecurityConfig` (`@Configuration`, `@EnableWebSecurity`), one `SecurityFilterChain`:
  - CSRF off, `SessionCreationPolicy.STATELESS`, `httpBasic` and `formLogin` disabled, the entry point above;
  - `authorizeHttpRequests`: the one allow-list `PUBLIC_GET = { ApiPaths.V1 + "/stores" }` for `HttpMethod.GET` (no controller exists yet, so it is a 401→404 path until B3), then `anyRequest().authenticated()`.
- `ApiPaths`: `public static final String V1 = "/api/v1";`.

**Deviations (accepted):**
1. The `ResourceNotFoundException` 404 uses the fixed detail "The requested resource was not found." and does not echo the message or the id (api-endpoint: no ids in error text).
2. Fix round 2 added `@ExceptionHandler({NoResourceFoundException, NoHandlerFoundException})` → 404 `RESOURCE_NOT_FOUND`, logged at debug level. Without it, the catch-all turned unknown routes into 500.
3. The tester added extra tests: `SecurityConfigTest.postToStoresWithoutTokenIs401`, `SecurityConfigTest.publicStoresRouteIsNotBlockedWithoutToken` (404 until B3; B3 changes it to 200), and `GlobalExceptionHandlerTest.authenticationErrorIs401`, `typeMismatchBindErrorIs400WithoutRejectedValue` and `constraintBindErrorIs400WithConstraintMessage`.

**Known follow-ups (not in this feature's spec):**
- 405, 415 and unreadable-body errors still return 500 `INTERNAL_ERROR`.
- The entry point ignores a null `ModelAndView` (for example `Accept: text/html` only).
- The generated in-memory user is still logged.
- There is no `AccessDeniedHandler`/`FORBIDDEN` yet; that belongs with JWT.

**Done when**
- [x] Tests above written and passing (20 tests, 0 failures; 2 implement rounds, review APPROVED)
- [x] `check-api-rules.sh` `OK`; `./mvnw verify` green

---

### B3 List active stores, paged, end to end
**Goal:** `GET /api/v1/stores` without a token returns the active stores as `StoreResponse` summaries, sorted by name, paged, inside `ApiResponse`.
**Covers:** AC-1, AC-2, AC-3, AC-9, AC-11, AC-12, AC-13 (R-1, R-4, R-5, R-6, R-7, R-9)
**Depends on:** B2

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreListFlowTest.listsAllFiveActiveStoresWithoutToken` | `@SpringBootTest` + `@AutoConfigureMockMvc` + Testcontainers | AC-1: 200 JSON, 5 items, `page {0,20,5,1}` |
| `StoreListFlowTest.sortsByName` | same | AC-2: exact name order from the spec |
| `StoreListFlowTest.pagesThroughResults` | same | AC-9: `size=2` → 2 items, `page {0,2,5,3}`; `page=2&size=2` → only "Bake By – Sohna Road"; `page=5` → `data` empty, `totalElements` 5 |
| `StoreListFlowTest.postAndOtherRoutesAre401` | same | AC-12: GET `/api/v1/stores` 200; `POST /api/v1/stores` and `GET /api/v1/unknown` → 401 `UNAUTHENTICATED` |
| `StoreControllerTest.itemHasExactlyTheSummaryFields` | `@WebMvcTest(StoreController)` + `@Import` B2 config, `@MockitoBean StoreService` | AC-3: each item has exactly the 12 field names, with Cyber City values (`addressLine2` "DLF Cyber City", `latitude` 28.495000), and none of the 12 forbidden names appear in the body |
| `StoreControllerTest.rejectsBadPaging` | same | AC-11: `size=0`, `size=101`, `page=-1`, `page=abc` → 400 `VALIDATION_FAILED`, `errors[0].field` is `size`/`page`, and the body does not contain `abc` |
| `StoreServiceTest.listStoresIsAReadOnlyCapability` | unit (reflection) | AC-13: public `listStores(StoreQuery)` returning `Page<StoreResponse>` with `@Transactional(readOnly = true)`; `StoreController` has a method named `listStores` |
| `StoreServiceTest.mapsAndSortsByNameThenId` | unit, mocked repository | `PageRequest` passed is `(page, size, Sort.by("name", "id"))`, and the result is mapped through `StoreMapper` |

**Changes**
- `pom.xml`:
  - add the property `mapstruct.version` `1.6.3`;
  - add the dependency `org.mapstruct:mapstruct:${mapstruct.version}`;
  - in **both** compiler executions' `annotationProcessorPaths`, list `lombok`, then `org.projectlombok:lombok-mapstruct-binding:0.2.0`, then `org.mapstruct:mapstruct-processor:${mapstruct.version}`.
- `CentralMapperConfig`: `@MapperConfig(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)`.
- `PageInfo(int number, int size, long totalElements, int totalPages)` with `static PageInfo from(Page<?>)`.
- `ApiResponse<T>(T data, @JsonInclude(NON_NULL) PageInfo page)` with `static of(T)` and `static <T> ApiResponse<List<T>> ofPage(Page<T>)`.
- `StoreResponse` record: `UUID id, String name, String slug, String addressLine1, String addressLine2, String locality, String city, String phone, boolean supportsPickup, boolean supportsDelivery, BigDecimal latitude, BigDecimal longitude`. `addressLine2` is serialized as `null` when empty, not omitted.
- `StoreQuery` record, bound with `@Valid @ModelAttribute`, with Javadoc on each component (it becomes the tool's parameter text):
  - `@Min(0) Integer page`, `@Min(1) @Max(100) Integer size`;
  - the compact constructor defaults `null` → `0` / `20`.
- `StoreMapper` (`@Mapper(config = CentralMapperConfig.class)`): `StoreResponse toResponse(Store store)`.
- `StoreSpecifications.isActive()`: `cb.isTrue(root.get("active"))`. `StoreRepository` adds `JpaSpecificationExecutor<Store>`.
- `StoreService` (`@Service @RequiredArgsConstructor @Slf4j`):
  - `@Transactional(readOnly = true) public Page<StoreResponse> listStores(StoreQuery query)`, with Javadoc from spec section 5;
  - body: `storeRepository.findAll(where(isActive()), PageRequest.of(query.page(), query.size(), Sort.by("name", "id"))).map(storeMapper::toResponse)`;
  - debug log: page, size and result count only.
- `StoreController` (`@RestController @RequestMapping(ApiPaths.V1 + "/stores")`): `@GetMapping public ApiResponse<List<StoreResponse>> listStores(@Valid @ModelAttribute StoreQuery query)` returns `ApiResponse.ofPage(storeService.listStores(query))`.

**Done when**
- [x] Tests above written and passing (commit `4acf4e5`: 35 tests, 0 failures, review APPROVED; marked done from that evidence by owner decision on resume)
- [x] `check-api-rules.sh` `OK`; `./mvnw verify` green

---

### B4 Filters: city, locality, fulfilment
**Goal:** Customers can narrow the list by exact, case-insensitive city and locality and by `fulfilment=PICKUP|DELIVERY`. Bad filter values are rejected with 400.
**Covers:** AC-4, AC-5, AC-6, AC-7, AC-8, AC-10 (R-2, R-3, R-5)
**Depends on:** B3

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreSpecificationsTest.excludesInactiveStores` | `@DataJpaTest` + Testcontainers; inserts an inactive Gurugram store via `JdbcTemplate` (rolled back) | AC-4: city=Gurugram → 5, the inactive store is absent |
| `StoreSpecificationsTest.cityMatchesExactlyIgnoringCase` | same | AC-5: `gurugram` → 5; `Mumbai` → 0; `Guru` → 0 |
| `StoreSpecificationsTest.localityMatchesExactlyIgnoringCase` | same | AC-6: `sector 29` → only Sector 29 |
| `StoreSpecificationsTest.fulfilmentFilters` | same | AC-7: PICKUP → 4 without Sohna Road; DELIVERY → 4 without Sector 56 |
| `StoreSpecificationsTest.filtersCombineWithAnd` | same | AC-8: Gurugram + Sector 56 + DELIVERY → 0 |
| `StoreListFlowTest.emptyFilterResultIs200` | `@SpringBootTest` (extends B3's class) | AC-5 at HTTP level: `city=Mumbai` → 200, `data []`, `page {0,20,0,0}` |
| `StoreControllerTest.rejectsBadFilters` | `@WebMvcTest` | AC-10: `city=<script>alert(1)</script>`, a 101-char `locality`, `city=`, `city=%20%20`, `fulfilment=pickup` → 400 `VALIDATION_FAILED`, the field is named, and the body does not contain `<script>` or `pickup` |
| `SafeTextValidatorTest` | unit | null and plain text are valid; `<`, `>`, `\u0000`, `\n` and `\u007f` are rejected |

**Changes**
- `SafeText` (`@Constraint(validatedBy = SafeTextValidator.class)`, target `FIELD`/`PARAMETER`/`RECORD_COMPONENT`, message "contains characters that are not allowed") and `SafeTextValidator`: the value is valid when it is null or has no match for `[<>\p{Cntrl}]`.
- `Fulfilment` enum: `PICKUP`, `DELIVERY`.
- `StoreQuery`: add
  - `@Size(min = 1, max = 100) @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank") @SafeText String city`;
  - the same constraints on `String locality`;
  - `Fulfilment fulfilment`.

  The component order is `city, locality, fulfilment, page, size`.
- `StoreSpecifications`: add `cityIs(String)` and `localityIs(String)`, written as `cb.equal(cb.lower(root.get(..)), value.toLowerCase(Locale.ROOT))` so the SQL predicate is `lower(city) = ?` and matches the partial indexes, and `offers(Fulfilment)` (`supportsPickup`/`supportsDelivery` is true). Each returns `null` for a null argument so it drops out of `Specification.allOf(...)`.
- `StoreService.listStores`: `Specification.allOf(isActive(), cityIs(q.city()), localityIs(q.locality()), offers(q.fulfilment()))`. Update the Javadoc to mention the filters.

**Deviations (accepted):**
1. `StoreService` drops null specifications before `Specification.allOf(...)`, because Spring Data JPA 4.2's `allOf` rejects null elements.
2. `SafeTextValidator` is typed on `CharSequence`.
3. `offers(Fulfilment)` uses an exhaustive switch.
4. Existing tests were updated to the 5-argument `StoreQuery`, with the filters passed as `null`.
5. `StoreSpecificationsTest` runs the real `StoreService` against the repository, so dropping `isActive()` fails a test.
6. Final-review fix (round 1): the `StoreService` debug log now records the names of the filters that are set, the `fulfilment` value, page, size and count. This follows spec section 5 and replaces B3's "page, size and count only". City and locality values are never logged. The `StoreController.listStores` Javadoc names the filters.

**Done when**
- [x] Tests above written and passing (60 tests, 0 failures; 1 round, review APPROVED)
- [x] `check-api-rules.sh` `OK`; `./mvnw verify` green

---

### B5 Full proof run and app check
**Goal:** The whole feature passes every gate and works in the running app.
**Covers:** AC-14 (R-1)
**Depends on:** B4

**Checks**
- `./mvnw verify` → `BUILD SUCCESS`, `Tests run: N, Failures: 0, Errors: 0`. `./mvnw spotless:check` is clean.
- `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` → `OK`.
- `docker compose down -v && docker compose up -d`, then `./mvnw spring-boot:run`, then call with curl and show status and body:
  - `GET /api/v1/stores` → 200, 5 stores;
  - `?city=gurugram&fulfilment=PICKUP&size=2` → 200, 2 items, `totalElements` 4;
  - `?size=101` → 400 `VALIDATION_FAILED`;
  - `?city=<script>` → 400;
  - `GET /api/v1/orders` → 401 `UNAUTHENTICATED`.
- `/build-feature` final reviewer pass over `git diff origin/main...HEAD` and the verifier run.

**Deviation (accepted):** the app check ran against a throwaway `postgres:18` container (port 55470, app on 8097), not the reset compose database. Resetting the compose database deletes the owner's local data, and port 8080 was held by another process. The proof is the same: Flyway applied 001 and 002 on an empty database, and all 11 calls matched spec sections 3 and 6.

**Done when**
- [x] All output pasted in the PR description. Evidence:
  - `./mvnw -B clean verify`: 60 tests, 0 failures, BUILD SUCCESS.
  - Both rule scripts end with `OK`.
  - The verifier's 11 live checks pass.
  - The final review was APPROVED in round 2.

## Risks
- **What could break:**
  - Every existing store test and the app start. The old tests target a schema that no longer exists, which is why B1 rewrites them and blocks on everything being green.
  - Nothing outside `catalog`/`common` exists, so no other module can break.
  - Local databases that ran the old V001 fail the Flyway checksum, so reset them (C-4).
- **Riskiest step: B1's entity mapping under `ddl-auto: validate`.** Hibernate 7 compares Java types with column types. `CHAR(2)`, `TEXT`, `UUID` and `DATE` are the likely mismatches, so the plan pins `columnDefinition` for `CHAR(2)` and `TEXT`. If validation still complains, the fallback is `@JdbcTypeCode(SqlTypes.CHAR / LONGVARCHAR)`. Reduce the risk by running `BakebybackendApplicationTests` first in B1.
- **Read-only ids.** `BaseEntity` has no id generator, so any future writable entity (cart, orders) must add one (Hibernate `@UuidGenerator(style = VERSION_7)` or DB-generated). `@Immutable` on `Store` makes an accidental write fail loudly instead of silently.
- **Error bodies leaking input.** By default, Spring's bind and type-mismatch messages include the rejected value. `GlobalExceptionHandler` must use fixed messages for `typeMismatch`, and the tests assert that the body does not contain the raw input (AC-10, AC-11).
- **Security 401 bodies.** The 401 comes from the filter chain, not from MVC. Without the entry point, Spring would send an empty 401 with `WWW-Authenticate: Basic`. B2's test asserts the JSON body and that the header is absent.
- **MapStruct on Java 25 with Lombok.** The processor order matters: lombok, then the binding, then mapstruct. If 1.6.3 fails on Java 25, raise the version, but not past what the approval covers (MapStruct only).
- **Jackson 3 (Boot 4).** The annotations stay in `com.fasterxml.jackson.annotation`; databind is `tools.jackson`. Don't import the old databind.
- **Collation and sorting.** `ORDER BY name` depends on the database collation. The 5 seed names sort the same under `C` and `en_US`, and AC-2 runs on `postgres:18` via Testcontainers, the same image as the local Docker database.

## Alternatives not taken
- **A JPQL `@Query` with `(:city IS NULL OR ...)`.** Rejected: null-typed parameters on PostgreSQL can fail with "could not determine data type of parameter", and the optional-predicate SQL is harder to match to the partial indexes. Specifications build only the predicates that are needed.
- **Binding `Pageable` from the request.** Rejected: it would accept a client `sort` and its own size defaults. The spec fixes the sort and caps the size.
- **Hibernate `@UuidGenerator(VERSION_7)` so JPA can insert.** The owner chose the read-only entity, because the catalog is read-only (spec section 4, non-goals).
- **One combined block for the plumbing and the endpoint.** Rejected: about 18 files. It is split into B2 (errors and security) and B3/B4 (the endpoint first, then the filters).
- **Splitting B1** (schema tests vs. entity tests). Not possible: the test tree does not compile until the deleted classes and their tests come back together.
- **`405` for `POST /api/v1/stores`.** The spec pins 401, because the allow-list is GET-only.

## Proof
- AC-15..AC-19: the B1 repository/schema/seed tests.
- AC-1..AC-13: the B3/B4 controller, flow, service and specification tests.
- AC-14: B5's `./mvnw verify`, the rule scripts, the curl run against the started app, then the reviewer (final) and the verifier.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B3 |
| AC-2 | B3 |
| AC-3 | B3 |
| AC-4 | B4 |
| AC-5 | B4 |
| AC-6 | B4 |
| AC-7 | B4 |
| AC-8 | B4 |
| AC-9 | B3 |
| AC-10 | B4 |
| AC-11 | B3 |
| AC-12 | B3 |
| AC-13 | B3 |
| AC-14 | B5 |
| AC-15 | B1 |
| AC-16 | B1 |
| AC-17 | B1 |
| AC-18 | B1 |
| AC-19 | B1 |

## Assumptions
- **Changed 2026-12-02 (before B1):** `origin/main` now contains feature 001 (PR #1), including `V001__create_stores.sql` and `V010__seed_stores.sql`. rtyagi412 decided to proceed with the reworked schema anyway (spec C-4). ~~The PR therefore modifies `main`'s V001 and replaces V010 with V002, as a deliberate exception to the "never edit a migration on main" rule. The owner's V001 edit is already in the tree, so agents do not edit V001. The seed rename is a `git mv` of a branch-only file. ~~ Superseded by the 2026-12-03 entry below. The PR targets `origin/main`.
- MapStruct `1.6.3` and `lombok-mapstruct-binding` `0.2.0` are the versions covered by the approved dependency (C-3).
- Spring Boot 4.2's default `InMemoryUserDetailsManager` stays. With HTTP Basic and form login disabled it is unused, and excluding it is out of scope.
- `ApiPaths`, `ApiResponse`, `ErrorDetails` and the other common classes don't exist anywhere yet (checked), so they are created here rather than reused.
- One Conventional Commit per block, e.g. `feat(catalog): B3 list active stores paged`, with `plan.md` updated in the same commit (`git-gate.sh`).
- **Changed 2026-12-03 (after B5), by rtyagi412: no migration exception.** Editing `main`'s V001 and deleting V010 would break Flyway validation on any database that ran `main`, and a new `V002` would sit below the applied `V010`. So `V001` and `V010` are restored from `origin/main`; the reworked table is `V011__recreate_stores.sql` (drop and recreate, safe because the catalog is seed-only and nothing references `stores`), and the seed is `V012__seed_stores.sql`. `StoreSeedTest` AC-15 now expects history `001, 010, 011, 012`, matching the changed spec AC-15. Databases that ran `main` upgrade without a reset; a local database from this branch's old V001/V002 still needs `docker compose down -v`.
