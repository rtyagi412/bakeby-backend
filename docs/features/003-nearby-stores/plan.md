# Plan: Find stores near a location (from intent.md 2026-12-03)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/003-nearby-stores` (at `main` `6d71ff5`, PR #2 merged; spec C-6 resolved)

Context: customers and the future AI agent can list stores by city, but cannot ask "which stores are near me".
This adds a public `GET /api/v1/stores/nearby` (spec section 3) on top of 002's store listing. No schema change,
no new dependency.

## Files that change
Paths below `src/main/java/com/bakeby/bakebybackend/` are written as `…/`; tests mirror them under `src/test/java/…`.

**catalog**
- `…/catalog/repository/StoreDistance.java` (new): read-only projection, `UUID getId()`, `BigDecimal getDistanceKm()`
- `…/catalog/repository/StoreRepository.java` (changed): native `findNearby(...)` query + count query
- `…/catalog/dto/NearbyStoreQuery.java` (new)
- `…/catalog/dto/NearbyStoreResponse.java` (new)
- `…/catalog/mapper/StoreMapper.java` (changed): `toNearbyResponse(Store, BigDecimal)`
- `…/catalog/service/StoreService.java` (changed): `listNearbyStores(NearbyStoreQuery)`
- `…/catalog/controller/StoreController.java` (changed): `@GetMapping("/nearby") listNearbyStores`

**common**
- `…/common/config/SecurityConfig.java` (changed): `PUBLIC_GET` gains `ApiPaths.V1 + "/stores/nearby"`

**Tests**
- `catalog/repository/StoreNearbyQueryTest.java` (new)
- `catalog/NearbyStoresFlowTest.java` (new)
- `catalog/NearbyStoresPrivacyTest.java` (new, B3: the AC-12 log-capture test)
- `catalog/controller/StoreControllerTest.java` (changed)
- `catalog/service/StoreServiceTest.java` (changed)
- `common/config/SecurityConfigTest.java` (changed)
- All existing tests unchanged and still passing (002's `/api/v1/stores` behaviour must not move).

**Docs**
- `docs/features/003-nearby-stores/{intent,spec,plan}.md` (new; spec gets one factual correction, see Assumptions)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B0 | Commit intent, spec and plan | - | - | done |
| B1 | Distance query in the repository | AC-4, AC-5, AC-6 | B0 | done |
| B2 | Nearby stores endpoint, end to end | AC-1, AC-2, AC-3, AC-7, AC-8, AC-9, AC-13, AC-14, AC-15 | B1 | done |
| B3 | Input validation and location privacy | AC-10, AC-11, AC-12 | B2 | done |
| B4 | Full proof run and app check | AC-16 | B3 | done |

---

### B0 Commit intent, spec and plan
**Goal:** The branch history holds the approved docs before any code.
**Covers:** none (process)
**Depends on:** none

**Changes**
- Apply the spec correction from Assumptions (scientific notation) to spec section 3.
- Commit `docs/features/003-nearby-stores/{intent,spec,plan}.md` as `docs(catalog): intent, spec and plan for 003 nearby stores`.

**Done when**
- [x] `git log -1 --stat` shows only the three docs

---

### B1 Distance query in the repository
**Goal:** Given a point, radius and fulfilment flags, the database returns the ids of active stores within the radius, nearest first, with their distance rounded to 0.1 km, paged with a correct total.
**Covers:** AC-4, AC-5, AC-6 (R-2, R-3, R-4)
**Depends on:** B0

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreNearbyQueryTest.radiusEdgeIsInclusiveOnUnroundedDistance` | `@DataJpaTest` + Testcontainers (`PostgresTestConfiguration`, `Replace.NONE`, like `StoreRepositoryTest`) | AC-4: point (28.4595, 77.0266), radius 3.705 -> empty; 3.706 -> only Sector 29 |
| `StoreNearbyQueryTest.equalDistancesAreOrderedByName` | same | AC-5: two inserted active stores `TST-B` "TST B" and `TST-A` "TST A" at the same coordinates; "TST A" first |
| `StoreNearbyQueryTest.inactiveStoreAtThePointIsExcluded` | same | AC-6: inserted inactive store at the point; radius 25 -> 5 rows, `totalElements` 5 |
| `StoreNearbyQueryTest.ordersSeedByDistanceWithRoundedKm` | same | support for AC-2: ids in order Sector 29, Sohna Road, Golf Course Road, Cyber City, Sector 56; `distanceKm` 3.7, 5.6, 7.2, 7.3, 8.2 |
| `StoreNearbyQueryTest.fulfilmentFlagsAndPagingCount` | same | support for AC-8/AC-9: pickupOnly drops Sohna Road; deliveryOnly drops Sector 56; `PageRequest.of(1, 2)` returns 2 rows with `totalElements` 5 |

Inserted test rows use codes/slugs `TST-*` / `tst-*` and are deleted in `@AfterEach` (pattern of `StoreSeedTest.deleteOwnRows`), inserted with `JdbcTemplate` because `Store` is `@Immutable`.

**Changes**
- `StoreDistance` (`catalog.repository`): interface projection with `UUID getId()` and `BigDecimal getDistanceKm()`. Javadoc: "A store id and its straight-line distance in km, rounded to 0.1."
- `StoreRepository`: add
  ```java
  @Query(value = NEARBY_SELECT, countQuery = NEARBY_COUNT, nativeQuery = true)
  Page<StoreDistance> findNearby(
      @Param("latitude") BigDecimal latitude, @Param("longitude") BigDecimal longitude,
      @Param("radiusKm") BigDecimal radiusKm, @Param("pickupOnly") boolean pickupOnly,
      @Param("deliveryOnly") boolean deliveryOnly, Pageable pageable);
  ```
  with the SQL as `String` constants on the interface. Shared inner query (`stores s`):
  ```sql
  SELECT s.id, s.name,
         2 * 6371.0 * asin(least(1.0, sqrt(
             power(sin(radians(s.latitude - :latitude) / 2), 2)
           + cos(radians(:latitude)) * cos(radians(s.latitude))
           * power(sin(radians(s.longitude - :longitude) / 2), 2)))) AS distance
  FROM stores s
  WHERE s.is_active = TRUE
    AND (:pickupOnly = FALSE OR s.supports_pickup = TRUE)
    AND (:deliveryOnly = FALSE OR s.supports_delivery = TRUE)
  ```
  - `NEARBY_SELECT`: `SELECT n.id AS id, round(CAST(n.distance AS numeric), 1) AS "distanceKm" FROM (<inner>) n WHERE n.distance <= :radiusKm ORDER BY n.distance, n.name, n.id`
  - `NEARBY_COUNT`: `SELECT count(*) FROM (<inner>) n WHERE n.distance <= :radiusKm`
  - Named parameters only, nothing concatenated (data-schema). The alias `"distanceKm"` is quoted so PostgreSQL keeps the case the projection getter needs. `least(1.0, …)` guards `asin` against floating-point values a hair above 1. PostgreSQL `round(numeric, 1)` rounds half away from zero, which is half-up for distances (spec section 3). The `<=` on the unrounded `n.distance` is the radius-edge rule (spec C-5).
  - The two booleans replace a nullable enum parameter on purpose: they are never null, so PostgreSQL never sees an untyped null parameter (the 002 plan's JPQL risk).

**Note:** the select and count queries share one `NEARBY_INNER` constant (no behaviour change).

**Done when**
- [x] Tests above written and passing
- [x] `./mvnw verify` green, `check-api-rules.sh` and `check-schema-rules.sh` `OK`

---

### B2 Nearby stores endpoint, end to end
**Goal:** Anyone without a token can call `GET /api/v1/stores/nearby?latitude=…&longitude=…` and get the active stores within the radius (default 5 km), nearest first, each with `distanceKm`, paged and optionally filtered by fulfilment.
**Covers:** AC-1, AC-2, AC-3, AC-7, AC-8, AC-9, AC-13, AC-14, AC-15 (R-1, R-3..R-8, R-11..R-14)
**Depends on:** B1

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `NearbyStoresFlowTest.defaultRadiusReturnsSector29Only` | `@SpringBootTest` + `@AutoConfigureMockMvc` + `PostgresTestConfiguration` (like `StoreListFlowTest`) | AC-1: 200 JSON, only Sector 29 with `distanceKm` 3.7, page {0,20,1,1}, no token |
| `NearbyStoresFlowTest.radius25ListsAllFiveNearestFirst` | same | AC-2: names and `distanceKm` in spec order |
| `NearbyStoresFlowTest.smallerRadiusAndFarPointNarrowTheResult` | same | AC-3: radius 6 -> Sector 29, Sohna Road; radius 2.5 and Mumbai point -> 200, `data: []`, page {0,20,0,0} |
| `NearbyStoresFlowTest.fulfilmentFilterKeepsDistanceOrder` | same | AC-8 |
| `NearbyStoresFlowTest.pagesThroughNearbyStores` | same | AC-9 |
| `NearbyStoresFlowTest.cityAndLocalityAreIgnored` | same | AC-14: body equal to the AC-1 body |
| `NearbyStoresFlowTest.nearbyIsPublicGetOnly` | same | AC-13: GET nearby 200, GET `/api/v1/stores` 200, POST nearby 401 `UNAUTHENTICATED` |
| `StoreControllerTest.nearbyItemHasExactFieldsAndNoCoordinatesEcho` | `@WebMvcTest` (existing class, `StoreService` mocked) | AC-7: 13 fields (12 `SUMMARY_FIELDS` + `distanceKm`), none of `FORBIDDEN_FIELDS`, `distanceKm` a number with at most 1 decimal, body does not contain `28.4595`/`77.0266` |
| `StoreServiceTest.listNearbyStoresIsAReadOnlyCapability` | unit (Mockito) | AC-15: public `listNearbyStores(NearbyStoreQuery)`, returns `Page<NearbyStoreResponse>`, `@Transactional(readOnly = true)`, controller method `listNearbyStores` exists |
| `StoreServiceTest.keepsDistanceOrderAndMapsEachStore` | unit | the service keeps the repository's order when joining `findAllById` results, passes `pickupOnly`/`deliveryOnly` from `fulfilment`, and maps through `StoreMapper.toNearbyResponse` |
| `SecurityConfigTest.nearbyIsPublicForGetOnly` | `@WebMvcTest` (existing class) | AC-13 at the security layer |

**Changes**
- `NearbyStoreQuery` (record, `catalog.dto`), Javadoc per parameter like `StoreQuery`:
  `(BigDecimal latitude, BigDecimal longitude, BigDecimal radiusKm, Fulfilment fulfilment, Integer page, Integer size)`.
  - In this block: `@NotNull` on `latitude` and `longitude` (so a null never reaches SQL); `@Min(0) page`; `@Min(1) @Max(100) size`.
  - Compact constructor defaults: `radiusKm` -> `DEFAULT_RADIUS_KM = new BigDecimal("5")`, `page` -> `StoreQuery.DEFAULT_PAGE`, `size` -> `StoreQuery.DEFAULT_SIZE` (reuse, don't duplicate).
- `NearbyStoreResponse` (record, `catalog.dto`): the 12 components of `StoreResponse` in the same order and types, then `BigDecimal distanceKm`. Javadoc per component (copy `StoreResponse`'s, plus "the straight-line distance from the searched location in km, rounded to 0.1").
- `StoreMapper`: add `NearbyStoreResponse toNearbyResponse(Store store, BigDecimal distanceKm);`. MapStruct takes the 12 store fields from `store` and `distanceKm` from the parameter; `CentralMapperConfig`'s `unmappedTargetPolicy = ERROR` catches any missed field at compile time.
- `StoreService.listNearbyStores(NearbyStoreQuery query)`, `@Transactional(readOnly = true)`, Javadoc exactly as spec section 5:
  1. `Page<StoreDistance> rows = storeRepository.findNearby(lat, lon, radiusKm, fulfilment == PICKUP, fulfilment == DELIVERY, PageRequest.of(page, size))` (unsorted: the order is in the SQL).
  2. `Map<UUID, Store> stores` from `storeRepository.findAllById(ids of rows)`.
  3. `return rows.map(r -> storeMapper.toNearbyResponse(stores.get(r.getId()), r.getDistanceKm()));`
  - No logging in this block (added in B3).
- `StoreController`: `@GetMapping("/nearby") public ApiResponse<List<NearbyStoreResponse>> listNearbyStores(@Valid @ModelAttribute NearbyStoreQuery query)` returning `ApiResponse.ofPage(...)`; Javadoc like `listStores`.
- `SecurityConfig`: `PUBLIC_GET = {ApiPaths.V1 + "/stores", ApiPaths.V1 + "/stores/nearby"}`; update its Javadoc ("the only routes…").

**Note:** the tester added one extra unit test, `StoreServiceTest.defaultRadiusAndDeliveryFlagReachTheRepository` (default radius 5 and the DELIVERY flag reach the repository).

**Done when**
- [x] Tests above written and passing; all 002 tests unchanged and passing
- [x] `./mvnw verify` green, both rule scripts `OK`

---

### B3 Input validation and location privacy
**Goal:** Bad coordinates, radius, fulfilment or paging values return 400 `VALIDATION_FAILED` naming the field without echoing the value; boundary values are accepted; the coordinates never reach a log line or the database.
**Covers:** AC-10, AC-11, AC-12 (R-9, R-10)
**Depends on:** B2

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreControllerTest.nearbyRejectsInvalidInput` (`@ParameterizedTest`, one case per AC-10 input) | `@WebMvcTest` | AC-10: 400 `ErrorDetails`, `code` `VALIDATION_FAILED`, `errors[].field` = the parameter, body does not contain the rejected text; `StoreService` never called |
| `StoreControllerTest.nearbyAcceptsBoundaryValues` (`@ParameterizedTest`) | `@WebMvcTest` | AC-11: `latitude=±90`, `longitude=±180`, `radiusKm=25`, `radiusKm=0.001` -> 200 |
| `NearbyStoresFlowTest.rejectsZeroRadiusEndToEnd` | `@SpringBootTest` | AC-10 end to end, one case |
| `NearbyStoresPrivacyTest.coordinatesNeverLoggedOrStored` (own class, see note) | `@SpringBootTest` + `@ExtendWith(OutputCaptureExtension.class)`, `@TestPropertySource(properties = "logging.level.com.bakeby.bakebybackend=DEBUG")` | AC-12: after one 200 call and one `radiusKm=0` call, captured output contains neither `28.4595` nor `77.0266`, but does contain the debug line's key names; `stores` and `flyway_schema_history` row counts unchanged |

**Changes**
- `NearbyStoreQuery` constraints (spec section 5, C-4):
  - `latitude`: `@DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 8)`
  - `longitude`: `@DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 8)`
  - `radiusKm`: `@DecimalMin(value = "0", inclusive = false) @DecimalMax("25") @Digits(integer = 2, fraction = 3)`
  - Bound violations and type mismatches (`abc`, `NaN`, `Infinity`) already map to 400 in `GlobalExceptionHandler.handleBind` with a fixed message for `typeMismatch`; no handler change expected. If one is needed, it is a deviation recorded here.
- `StoreService.listNearbyStores`: add the debug line, guarded by `log.isDebugEnabled()`, logging only key names and counts: `"Listed nearby stores: params={}, page={}, size={}, count={}"` where `params` is a list of the present parameter names (`latitude`, `longitude`, `radiusKm`, `fulfilment`), never values. Javadoc on the helper says why (spec C-2).

**Deviation (accepted in review):** the AC-12 test lives in its own class `NearbyStoresPrivacyTest`, not in `NearbyStoresFlowTest`. Its `@TestPropertySource` (debug logging) would otherwise give every flow test a new Spring context and Testcontainers container. The tester also added `latitude=1e3` (rejected) and `radiusKm=5e0` (accepted) cases for the spec's scientific-notation rule.

**Done when**
- [x] Tests above written and passing
- [x] `./mvnw verify` green, both rule scripts `OK`

---

### B4 Full proof run and app check
**Goal:** The whole feature passes every gate and works in the running app.
**Covers:** AC-16 (R-1)
**Depends on:** B3

**Checks**
- `./mvnw clean verify` -> `BUILD SUCCESS`, `Tests run: N, Failures: 0, Errors: 0`; `./mvnw spotless:check` clean.
- `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` -> `OK`.
- Start the app against a database at `main` + this branch (no migration is added, so the local compose DB works as is) and show status and body for:
  - `GET /api/v1/stores/nearby?latitude=28.4595&longitude=77.0266` -> 200, Sector 29, 3.7
  - `…&radiusKm=25` -> 200, five stores in AC-2 order
  - `…&radiusKm=0` -> 400 `VALIDATION_FAILED`, field `radiusKm`
  - `POST /api/v1/stores/nearby` -> 401 `UNAUTHENTICATED`
- `/build-feature` final reviewer pass over `git diff origin/main...HEAD` (including the `<=` check from C-5), then the verifier.

**Deviation (accepted):** the live check ran on a throwaway `postgres:18` (port 55472) and app port 8097, because port 8080 runs the owner's own app and the compose database is left untouched. Same migrations, same result.

**Done when**
- [x] All output pasted in the PR description. Evidence:
  - `./mvnw -B clean verify`: `Tests run: 103, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS` (includes `spotless:check`).
  - `check-api-rules.sh`: `OK: 27 file(s) checked`; `check-schema-rules.sh`: `OK: 4 migration(s) checked`.
  - Verifier: 8 live calls PASS (AC-1, AC-2, fulfilment+paging, three 400s, POST 401, `/stores` 200); app log has no `28.4595`/`77.0266`.
  - Final review: APPROVED, no blocking findings.

## Risks
- **What could break**
  - `GET /api/v1/stores`: only `SecurityConfig` and `StoreController`/`StoreService` gain members; `listStores` is untouched. All 002 tests stay as they are and must pass in every block.
  - Migrations and data: none added or changed; the endpoint only reads.
  - Other modules: `customer` does not exist yet; `common` gets one allow-list entry.
  - A future `GET /api/v1/stores/{id}`: Spring matches the literal `/nearby` before a path variable, and ids are UUIDs, so no clash.
- **Riskiest step: B1's native query + projection + paging.** Three things can go wrong: the projection alias casing (`"distanceKm"` must be quoted), Spring Data's handling of a native `Page` with a `countQuery`, and `asin` getting a value just above 1. B1 is a database test of exactly this before anything is built on it. Fallback if the id + distance projection misbehaves: select the 12 summary columns plus the distance into a wider interface projection and map that directly (see Alternatives). Record it as a deviation if used.
- **Join after paging (B2).** The page of ids comes from one query and the stores from `findAllById`. Both run in the same read-only transaction and the catalog is seed-only (`@Immutable`, no write API), so a store cannot vanish in between. The unit test proves the order of the page is kept.
- **Privacy (C-2).** The app logs only key names. `GlobalExceptionHandler` uses fixed messages for type mismatches and never logs request values; `DispatcherServlet` masks request parameters by default (`spring.mvc.log-request-details` is not set). `application.yaml` has no `show-sql` or SQL-parameter logging; turning on Hibernate bind logging would print coordinates, so that stays off (review item). AC-12 guards the app's own logs.
- **Floating point at the edge (C-5).** Proven 1 m either side (3.705 / 3.706 km against 3.7057 km); review confirms `<=`.
- **Performance (C-3).** One query plus a count, each scanning the active stores; 5 rows today.

## Alternatives not taken
- **Single query returning all 12 columns + distance into a projection mapped straight to `NearbyStoreResponse`.** One round trip instead of two, but it duplicates the column list in SQL and bypasses the `Store` entity that `toResponse` already maps. Kept as B1's fallback.
- **HQL/JPQL instead of native SQL.** Hibernate HQL has the math functions, but a derived-table `WHERE distance <= :radiusKm` plus paging and a count is clearer and certain in native PostgreSQL.
- **Rounding `distanceKm` in Java.** SQL `round(numeric, 1)` gives the same half-up result and keeps the mapper free of hand-written logic (CLAUDE.md: no hand-written mapping).
- **A `Specification` for the distance.** Specifications can filter on an expression but cannot sort by a computed alias cleanly with paging; the native query is simpler.
- **PostGIS / earthdistance / bounding-box index.** Rejected in the spec (C-3).
- **Extending `StoreQuery` with coordinates.** It would mix two capabilities in one record and break the "one method, one capability" rule (`api-endpoint`).

## Proof
- AC-4..AC-6: `StoreNearbyQueryTest` (B1).
- AC-1..AC-3, AC-7..AC-9, AC-13..AC-15: `NearbyStoresFlowTest`, `StoreControllerTest`, `StoreServiceTest`, `SecurityConfigTest` (B2).
- AC-10..AC-12: `StoreControllerTest`, `NearbyStoresFlowTest` (B3).
- AC-16: B4's `./mvnw clean verify`, the rule scripts, the live calls, the final reviewer and the verifier.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B2 |
| AC-2 | B2 |
| AC-3 | B2 |
| AC-4 | B1 |
| AC-5 | B1 |
| AC-6 | B1 |
| AC-7 | B2 |
| AC-8 | B2 |
| AC-9 | B2 |
| AC-10 | B3 |
| AC-11 | B3 |
| AC-12 | B3 |
| AC-13 | B2 |
| AC-14 | B2 |
| AC-15 | B2 |
| AC-16 | B4 |

## Assumptions
- **Spec correction (B0).** Spec section 3 says "`1e3`-style values that are not plain numbers are type mismatches". That is wrong: Spring converts `String` to `BigDecimal` with `new BigDecimal(text)`, which accepts scientific notation. So `radiusKm=5e0` binds as 5 and is accepted, and `latitude=1e3` binds as 1000 and is rejected by `@DecimalMax` (400 either way for out-of-range values). Only `NaN`, `Infinity` and other non-numbers are type mismatches. B0 changes that sentence; no AC changes.
- Mean Earth radius 6371.0 km and the haversine formula, as the spec states; the seed distances in spec section 4 were computed with the same formula.
- `OutputCaptureExtension` comes with `spring-boot-starter-test`, already a test dependency; no new dependency.
- One Conventional Commit per block, e.g. `feat(catalog): B2 nearby stores endpoint`, with `plan.md` updated in the same commit (`git-gate.sh`).
