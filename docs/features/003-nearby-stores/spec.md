# 003 Nearby stores: Spec

- **Status:** Approved
- **Date:** 2026-12-03
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | medium | **New public route.** `auth-security` says adding a public route "is a spec decision and a review item, never a quiet change". The intent makes this endpoint public ("Anyone, without logging in"). **Decided:** add `/api/v1/stores/nearby` to the GET-only `PUBLIC_GET` allow-list in `SecurityConfig`, next to `/api/v1/stores`. Any other method on it stays 401. **Accepted 2026-12-03 by rtyagi412.** | 3, 5, AC-13 | rtyagi412 (accepted) |
| C-2 | medium | **Customer location in the URL (privacy).** The intent requires that a customer's coordinates are "never logged or stored". The app can guarantee that for its own logs, error bodies and database (section 5, AC-12). But `GET` puts `latitude` and `longitude` in the query string, and things outside the app can record the full URL: a reverse proxy or load balancer access log, a Tomcat access log if someone enables it, browser history. **Decided:** keep `GET`, as the intent says. The app never logs the request URL or the values. Infrastructure logging is out of scope and must be configured without query strings when this is deployed. The alternative, `POST` with a body, keeps coordinates out of URLs but makes a read look like a write and breaks caching. **Accepted 2026-12-03 by rtyagi412.** | 3, 5, 7 | rtyagi412 (accepted) |
| C-3 | low | **Policy deviation: no index serves the distance filter or sort.** `data-schema` asks for an index on every column used to filter or sort a list endpoint. A distance is computed per row, so a B-tree index cannot serve it; only a spatial extension (PostGIS, earthdistance) can. **Decided 2026-12-03 by rtyagi412:** plain SQL with no new index and no extension. Each call scans the active stores (5 today, fine into the hundreds). Revisit if the store count grows a lot. | 4, 7 | rtyagi412 (decided) |
| C-4 | low | **Validation limits the intent did not state.** **Proposed by the spec, accepted:** `latitude` and `longitude` allow at most 8 decimal places (about 1 mm, finer than any phone GPS); `radiusKm` allows at most 3 (1 m). This rejects absurdly long numbers instead of computing with them. **Accepted 2026-12-03 by rtyagi412.** | 3, AC-10 | rtyagi412 (accepted) |
| C-5 | low | **The radius edge cannot be tested at exact equality.** The intent says "a store exactly on the radius edge counts as inside". The query uses `distance <= radiusKm` on the unrounded distance, which satisfies the rule. But a computed distance is never exactly equal to a decimal radius, so AC-4 proves the boundary from 1 m either side, and review checks the `<=`. Also note that `distanceKm` is rounded only for display: a store 4.96 km away shows `5.0` and is inside a 5 km radius; a store 5.04 km away is not returned because it is outside. **Accepted 2026-12-03 by rtyagi412.** | 5, AC-4 | rtyagi412 (accepted) |
| C-6 | low | **Depends on unmerged work.** The endpoint reuses 002's `StoreResponse` fields, `Fulfilment`, `ApiResponse`, `PageInfo`, `ErrorDetails`, `@SafeText` and `SecurityConfig`. Those are in PR #2, not yet on `main`. The `feat/003-nearby-stores` branch starts from `feat/002-list-stores` and must be rebased onto `main` once PR #2 merges, before its own PR. **Resolved 2026-12-03:** PR #2 merged; the branch was fast-forwarded to `main` (`6d71ff5`). | Plan | rtyagi412 (resolved) |

## 2. Overview
A public, read-only `GET /api/v1/stores/nearby` returns the active stores within a radius of a given point, nearest first, each with its straight-line distance in kilometres. It takes the same `fulfilment` filter and paging as `GET /api/v1/stores`. The service capability is `StoreService.listNearbyStores(NearbyStoreQuery)`, named so it can later be exposed as the `list_nearby_stores` MCP tool. The distance is computed in one parameterised SQL query (haversine formula), with no new dependency, extension or schema change.

**Components:**
- `catalog.controller.StoreController` (new method), `catalog.service.StoreService` (new method), `catalog.repository.StoreRepository` (new query)
- `catalog.dto`: new `NearbyStoreQuery`, `NearbyStoreResponse`; `catalog.mapper.StoreMapper` (new mapping)
- `common.config.SecurityConfig` (one allow-list entry)
- the `stores` table (read only, no change)

## 3. API contract
### `GET /api/v1/stores/nearby`
- **Purpose:** List the active stores within `radiusKm` of a point, nearest first, so a customer or agent can pick the closest store to order from. (R-1..R-8, R-12)
- **Auth:** none (public; added to the GET-only allow-list, C-1).
- **Query params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `latitude` | decimal | yes | none | `-90 <= latitude <= 90`, at most 8 decimal places (C-4) |
  | `longitude` | decimal | yes | none | `-180 <= longitude <= 180`, at most 8 decimal places (C-4) |
  | `radiusKm` | decimal | no | `5` | `0 < radiusKm <= 25`, at most 3 decimal places (C-4) |
  | `fulfilment` | enum | no | none | `PICKUP` or `DELIVERY` (uppercase), same meaning as on `/api/v1/stores` |
  | `page` | integer | no | `0` | zero-based, `>= 0` |
  | `size` | integer | no | `20` | `1..100` |

  Decimals bind to `BigDecimal`, so `NaN`, `Infinity` and other non-numbers are type mismatches (400). Scientific notation is a valid number and is then range-checked: `radiusKm=5e0` is 5 and accepted, `latitude=1e3` is 1000 and rejected (corrected 2026-12-03 in the plan, B0). The sort order is fixed: distance ascending (unrounded), then `name`, then `id`. There is no `sort` parameter. Unknown query parameters, including `city` and `locality`, are ignored, as on `/api/v1/stores` (decided by rtyagi412, R-12).
- **Response 200:** `Content-Type: application/json`
  ```json
  {
    "data": [
      {
        "id": "0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d9e",
        "name": "Bake By – Sector 29",
        "slug": "bake-by-sector-29",
        "addressLine1": "Shop 14, Main Market",
        "addressLine2": null,
        "locality": "Sector 29",
        "city": "Gurugram",
        "phone": "+91 124 5550 0101",
        "supportsPickup": true,
        "supportsDelivery": true,
        "latitude": 28.468500,
        "longitude": 77.063100,
        "distanceKm": 3.7
      }
    ],
    "page": { "number": 0, "size": 20, "totalElements": 1, "totalPages": 1 }
  }
  ```
  Each item has the 12 fields of the `GET /api/v1/stores` item (002 spec, section 3, same names, types and nullability) plus:
  | Field | JSON type | Null | Source |
  |-------|-----------|------|--------|
  | `distanceKm` | number, 1 decimal place | no | straight-line distance from (`latitude`, `longitude`) to the store, rounded half-up to 0.1 km |

  **Never in the response:** the same hidden fields as `/api/v1/stores` (`code`, `description`, `email`, `state`, `postalCode`, `countryCode`, `timezone`, `active`/`isActive`, `openedOn`, `createdAt`, `updatedAt`), and the request's own coordinates or radius.
  `page` has the same meaning as on `/api/v1/stores`; `totalElements` counts the matching stores within the radius. No store within the radius is `"data": []` with status 200.
- **Errors:** `ErrorDetails`, `Content-Type: application/json`, same shape as `/api/v1/stores`.
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `latitude` or `longitude` missing | `VALIDATION_FAILED` |
  | 400 | `latitude` outside -90..90, `longitude` outside -180..180, more than 8 decimal places, or not a plain number | `VALIDATION_FAILED` |
  | 400 | `radiusKm` <= 0, > 25, more than 3 decimal places, or not a plain number | `VALIDATION_FAILED` |
  | 400 | `fulfilment` not `PICKUP`/`DELIVERY`; `page` < 0; `size` < 1 or > 100; `page`/`size` not an integer | `VALIDATION_FAILED` |
  | 401 | any method other than GET on `/api/v1/stores/nearby` | `UNAUTHENTICATED` |
  | 500 | unexpected error; fixed detail, no stack trace or SQL | `INTERNAL_ERROR` |

  `errors[].field` names the parameter. No error body echoes a rejected value or the coordinates.

## 4. Data model
No schema change. The query reads the same `stores` columns as `/api/v1/stores` (002 spec, section 4), and uses `latitude` and `longitude` (`NUMERIC(9,6)`, not null, `ck_stores_latitude`, `ck_stores_longitude`) to compute the distance.

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| stores | latitude | NUMERIC(9,6) | no | | `ck_stores_latitude`; no index serves the distance (C-3) |
| stores | longitude | NUMERIC(9,6) | no | | `ck_stores_longitude`; no index serves the distance (C-3) |
| stores | is_active | BOOLEAN | no | TRUE | filter (always `= TRUE`) |
| stores | supports_pickup / supports_delivery | BOOLEAN | no | TRUE | optional `fulfilment` filter |

- **Migrations:** none.
- **Query:** one `@Query` with `:named` parameters (`data-schema`), never concatenated:
  - distance = haversine great-circle distance with mean Earth radius **6371.0 km**: `2 * 6371.0 * asin(sqrt(sin²(Δφ/2) + cos φ1 · cos φ2 · sin²(Δλ/2)))`, angles in radians;
  - `is_active = TRUE`, optional `supports_pickup = TRUE` / `supports_delivery = TRUE`, `distance <= :radiusKm`;
  - `ORDER BY distance, name, id`, paged, plus a count query with the same predicates.
  - The plan picks native SQL or HQL and how the store and its distance come back together.
- **Seed data:** unchanged. From the intent's example point (28.4595, 77.0266), the 5 seed stores are:
  | Store | Distance (km, unrounded) | `distanceKm` | Pickup | Delivery |
  |-------|--------------------------|--------------|--------|----------|
  | Bake By – Sector 29 | 3.7057 | 3.7 | yes | yes |
  | Bake By – Sohna Road | 5.5992 | 5.6 | no | yes |
  | Bake By – Golf Course Road | 7.1547 | 7.2 | yes | yes |
  | Bake By – Cyber City | 7.2650 | 7.3 | yes | yes |
  | Bake By – Sector 56 | 8.2175 | 8.2 | yes | no |
- **Existing data impact:** none.

## 5. Behaviour and business rules
- **Only active stores.** The query always has `is_active = TRUE`; no parameter can turn it off. (R-2)
- **Inside the radius.** A store is inside when its unrounded distance is `<= radiusKm`, so the edge counts as inside (C-5). `radiusKm` defaults to 5 and is capped at 25. (R-3)
- **Distance.** Straight-line great-circle distance on a sphere of radius 6371.0 km. No road distance, no maps provider. `distanceKm` is rounded half-up to 1 decimal place for the response only; filtering and sorting use the unrounded value. (R-5, R-14)
- **Order.** Distance ascending, then `name`, then `id`, so equal distances are ordered by name and the order is stable. (R-4)
- **Fulfilment and paging** behave exactly as on `/api/v1/stores`. A page past the end returns 200 with an empty `data` and the true `totalElements`. (R-6, R-7, R-8)
- **Validation is rejection.** The query parameters bind to `NearbyStoreQuery` (six parameters, so a `*Query` record per `api-endpoint`) with bean-validation constraints: `@NotNull` and `@DecimalMin`/`@DecimalMax` (inclusive) on `latitude` and `longitude`, `@DecimalMin(value = "0", inclusive = false)` and `@DecimalMax("25")` on `radiusKm`, `@Digits` for the decimal places (C-4), `@Min`/`@Max` on `page`/`size`. Violations and type mismatches become `400 VALIDATION_FAILED` in `GlobalExceptionHandler` only. Defaults (`radiusKm` 5, `page` 0, `size` 20) are applied in the record, as `StoreQuery` does. (R-9)
- **Service capability:** `StoreService.listNearbyStores(NearbyStoreQuery query)`, `@Transactional(readOnly = true)`, Javadoc written as a tool description ("Lists the active Bake By stores within a radius of a location, nearest first, with each store's straight-line distance in kilometres, optionally only those offering pickup or delivery, a page at a time."). No throw for "no match". The controller method is also `listNearbyStores`, mapped with `@GetMapping("/nearby")` on `StoreController`. No web types in the service. (R-11)
- **Mapping:** `StoreMapper` (MapStruct, `CentralMapperConfig`) maps a store plus its distance to `NearbyStoreResponse`; no hand-built responses. (R-5)
- **Privacy:** the coordinates are used only to compute the result. They are never written to the database, never logged at any level, and never returned in an error. The debug log line names the parameters that were present (for example `[latitude, longitude, radiusKm, fulfilment]`), the page, size and result count, never their values. (R-10, C-2)
- **Security:** `PUBLIC_GET` gains `/api/v1/stores/nearby`. Still GET-only, stateless, default-deny for everything else. (R-1, C-1)

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-3 | no `radiusKm` | radius 5 km | 200, Sector 29 only from the example point |
| R-3 | `radiusKm=25` | cap, accepted | 200 |
| R-3 | `radiusKm=25.001`, `0`, `-1` | out of range | 400 `VALIDATION_FAILED`, field `radiusKm` |
| R-3 | `radiusKm=0.5` | decimal radius | 200 |
| R-3 | store just inside / just outside the radius | `<=` on unrounded distance | included / excluded (AC-4) |
| R-8 | no store within the radius (e.g. Mumbai coordinates) | empty page | 200, `data: []`, `totalElements: 0`, `totalPages: 0` |
| R-9 | `latitude` missing | `@NotNull` | 400, field `latitude` |
| R-9 | `latitude=90` / `longitude=-180` | inclusive bounds | 200 |
| R-9 | `latitude=90.000001`, `longitude=180.5` | out of range | 400, field named |
| R-9 | `latitude=abc`, `latitude=NaN`, `longitude=Infinity` | not a plain number | 400, field named |
| R-9 | `latitude=28.123456789` (9 dp) | `@Digits` | 400, field `latitude` |
| R-4 | two active stores at the same distance | tie broken by `name`, then `id` | ordered by name |
| R-2 | inactive store at the exact point | excluded | not in `data`, not counted |
| R-12 | `city=Mumbai` added | ignored | same result as without it |
| R-1 | `POST /api/v1/stores/nearby` without a token | GET-only allow-list | 401 `UNAUTHENTICATED` |
| R-10 | any request, including a 400 | values never logged or echoed | log and body free of the coordinate values |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| controller -> service -> repository; DTOs out of the service | CLAUDE.md, api-endpoint | `StoreController.listNearbyStores` -> `StoreService.listNearbyStores` -> `StoreRepository` |
| MCP-ready naming (`list` verb, a collection, empty list never 404), Javadoc, `*Query` record for more than 3 filters | api-endpoint | `listNearbyStores(NearbyStoreQuery)` |
| DTOs are records `*Query`/`*Response`; MapStruct with `CentralMapperConfig` | CLAUDE.md | `NearbyStoreQuery`, `NearbyStoreResponse`, `StoreMapper` |
| Every input validated; 400 by rejection; numbers `@Min/@Max` | CLAUDE.md, api-endpoint | section 5. No string inputs, so `@SafeText` has nothing to apply to |
| List: capped size, no client-controlled sort | api-endpoint | `size <= 100`; fixed sort |
| No sensitive or internal fields in responses | api-endpoint | 002's allow-listed fields + `distanceKm` |
| Do not log PII | api-endpoint, auth-security | coordinates never logged (section 5, C-2) |
| Public routes in one GET-only allow-list, spec decision | auth-security | `PUBLIC_GET` gains one entry (C-1) |
| Parameterised queries | data-schema | `:named` parameters only |
| Index for every filter/sort column | data-schema | deviation, decided (C-3) |
| No new dependency, MVP minimal | CLAUDE.md | plain SQL, no extension, no maps provider |
| Responses in `ApiResponse`, `ApiPaths.V1 + "/stores"` | CLAUDE.md | section 3 |
| Tests: `@WebMvcTest` happy and error paths, `@DataJpaTest` + Testcontainers | CLAUDE.md | section 8 |
| Performance | data-schema | one paged query plus a count; a scan of active stores (C-3) |

## 8. Acceptance criteria
Unless stated, the point is the intent's example (`latitude=28.4595&longitude=77.0266`) on the seeded database.

- **AC-1** (R-1, R-3, R-5) Given no token, when calling `GET /api/v1/stores/nearby` with the point and no `radiusKm`, then the response is 200 `application/json`, `data` holds exactly "Bake By – Sector 29" with `distanceKm` 3.7, and `page = {number: 0, size: 20, totalElements: 1, totalPages: 1}`.
- **AC-2** (R-4, R-5) With `radiusKm=25`, then `data[*].name` is, in order, "Bake By – Sector 29", "Bake By – Sohna Road", "Bake By – Golf Course Road", "Bake By – Cyber City", "Bake By – Sector 56", with `distanceKm` 3.7, 5.6, 7.2, 7.3, 8.2.
- **AC-3** (R-3, R-8) With `radiusKm=6`, then exactly Sector 29 and Sohna Road are returned. With `radiusKm=2.5`, or with the point `latitude=19.0760&longitude=72.8777` (Mumbai) and `radiusKm=25`, then the response is 200 with `data: []`, `totalElements: 0`, `totalPages: 0`.
- **AC-4** (R-3) With `radiusKm=3.705`, then `data` is empty; with `radiusKm=3.706`, then it is exactly Sector 29 (3.7057 km away). Review confirms the query compares the unrounded distance with `<=`.
- **AC-5** (R-4) Given two extra active test stores at the same coordinates, named "TST B" and "TST A", when searching around them, then "TST A" comes before "TST B".
- **AC-6** (R-2) Given an extra inactive store at exactly the point, when searching with `radiusKm=25`, then it is not in `data` and `totalElements` is 5.
- **AC-7** (R-5) Each item has exactly the 12 fields of the `/api/v1/stores` item plus `distanceKm`, a JSON number with at most 1 decimal place; no item contains any hidden field listed in section 3, and the body does not contain the request's coordinates.
- **AC-8** (R-7) With `radiusKm=25&fulfilment=PICKUP`, then 4 stores are returned without Sohna Road, in distance order. With `fulfilment=DELIVERY`, then 4 stores without Sector 56.
- **AC-9** (R-6) With `radiusKm=25&size=2`, then Sector 29 and Sohna Road are returned with `page = {number: 0, size: 2, totalElements: 5, totalPages: 3}`. With `page=2&size=2`, the only item is Sector 56. With `page=5`, `data` is empty and `totalElements` is 5.
- **AC-10** (R-9) Each of these returns 400 `ErrorDetails` with `code` `VALIDATION_FAILED`, an `errors[]` entry whose `field` names the parameter, and a body without the rejected value: `latitude` missing; `longitude` missing; `latitude=90.000001`; `latitude=-91`; `longitude=180.5`; `latitude=abc`; `latitude=NaN`; `longitude=Infinity`; `latitude=28.123456789`; `radiusKm=0`; `radiusKm=-1`; `radiusKm=25.001`; `radiusKm=1.2345`; `fulfilment=pickup`; `size=101`; `page=-1`.
- **AC-11** (R-9) Boundary values are accepted with 200: `latitude=90`, `latitude=-90`, `longitude=180`, `longitude=-180` (each with a valid other coordinate), `radiusKm=25`, `radiusKm=0.001`.
- **AC-12** (R-10) With debug logging on for the catalog package, a successful call and a 400 call (`radiusKm=0`) produce log output that contains neither the latitude nor the longitude value sent (for example `28.4595`, `77.0266`). No table gains rows from the call.
- **AC-13** (R-1, R-13) Given no token, `GET /api/v1/stores/nearby` (valid point) returns 200 and `GET /api/v1/stores` still returns 200. `POST /api/v1/stores/nearby` returns 401 `UNAUTHENTICATED`.
- **AC-14** (R-12) Adding `city=Mumbai&locality=Nowhere` to the AC-1 request returns the same body as AC-1.
- **AC-15** (R-11) `StoreService` has a public `listNearbyStores(NearbyStoreQuery)` with `@Transactional(readOnly = true)` and Javadoc, and the controller method is also `listNearbyStores`. Checked in a unit test or in review.
- **AC-16** (R-1) `./mvnw verify` ends with `BUILD SUCCESS`; `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`; the app is started and the AC-1, AC-2 and one AC-10 call are shown with status and body.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Anyone, without logging in, can call `GET /api/v1/stores/nearby` | Proposed outcome; Constraints ("Public, no login") | 3, 5 | AC-1, AC-13, AC-16 |
| R-2 Inactive stores are never shown | Constraints | 4, 5 | AC-6 |
| R-3 Stores within `radiusKm`; default 5, max 25; the edge counts as inside | Proposed outcome | 3, 5, 6 | AC-1, AC-3, AC-4 |
| R-4 Nearest first, ties by name | Proposed outcome | 3, 5 | AC-2, AC-5 |
| R-5 Same summary as `/stores` plus `distanceKm`, straight-line, 1 decimal | Proposed outcome | 3, 5 | AC-1, AC-2, AC-7 |
| R-6 Paged like `/stores`: 20 default, max 100 | Proposed outcome | 3, 5 | AC-9 |
| R-7 Narrow to stores that support pickup or delivery | Proposed outcome | 3, 5 | AC-8 |
| R-8 No store within the radius returns an empty list | Proposed outcome | 3, 6 | AC-3 |
| R-9 Missing or invalid `latitude`, `longitude` or `radiusKm` returns 400 | Proposed outcome | 3, 5, 6 | AC-10, AC-11 |
| R-10 Coordinates never logged or stored | Constraints | 5, 6 | AC-12 |
| R-11 Usable later as a "find nearby stores" agent tool | Problem; Proposed outcome | 5, 7 | AC-15 |
| R-12 City and locality filters are not offered | Constraints | 3, 6 | AC-14 |
| R-13 Catalog stays read-only, no admin or write API | Constraints | 3, 10 | AC-13 |
| R-14 Straight-line distance, no maps provider | Constraints | 4, 5, 10 | AC-2 |

## 10. Non-goals
- No road or travel distance, travel time, or maps or geocoding provider; no address-to-coordinates lookup.
- No delivery-area or "can this store deliver to me" check; `supportsDelivery` stays a store capability only.
- No spatial index, PostGIS or earthdistance extension, and no schema change (C-3).
- No `city`/`locality` filters on this endpoint, no client-chosen sort, no free-text search.
- No change to `GET /api/v1/stores`; it still does not sort by distance.
- No MCP server or tool adapter; only the service shape is made ready.
- No opening hours, and no `GET /api/v1/stores/{id}`.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| Does a store exactly on the radius edge count as inside? (asked while drafting the intent) | answered | Yes, inside (rtyagi412, 2026-12-03); recorded in the intent's outcome. Tested as in C-5 / AC-4. |
| (the intent lists no other open questions) | answered | Spec-time decisions: decimal `radiusKm`, plain SQL with no index (C-3), extra params ignored (R-12), all rtyagi412, 2026-12-03 |
