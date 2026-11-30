---
name: api-endpoint
description: The API standard for Bakeby. Use whenever creating or changing an endpoint, controller, service, repository, DTO, mapper or error handling, when writing a spec or plan that adds an endpoint, and when reviewing API code. Covers the controller -> service -> repository flow, ErrorDetails errors handled globally, input sanitization by rejection, no sensitive data in responses, MapStruct mapping and Lombok.
---

# API endpoint standard

Policy owner: the repo owner (rtyagi412). Change this file when the policy changes. The rules marked
**(enforced)** are checked by `scripts/check-api-rules.sh`, which runs after every Java edit
(`.claude/hooks/api-rules.sh`) and in CI. The rest is checked in review (`REVIEW.md`).

## The flow

```
HTTP -> Controller -> Service -> Repository -> DB
        (DTO in/out)  (entities, transactions)
```

- **Controller** (`controller`): `@RestController`, `@RequiredArgsConstructor`, paths from
  `ApiPaths.V1 + "/plural-kebab"`. Takes request DTOs, calls **one service**, returns response DTOs or
  `ApiResponse`. No repositories, no entities, no `try/catch`, no error bodies. **(enforced)**
- **Service** (`service`): owns the transaction (`@Transactional(readOnly = true)` for reads), talks to
  repositories, uses mappers, throws typed exceptions. Returns response DTOs (so entities never leave the
  service layer). Never depends on controllers. **(enforced)**
- **Repository** (`repository`): extends `BaseRepository`. Parameterized queries only (derived methods or
  `@Query` with `:named` params), never string-concatenated SQL/JPQL. Use `getRequired(id, "Product")`.
- Module boundaries: `customer` uses `catalog` only via `catalog.service` and `catalog.dto`; `catalog` never
  imports `customer`; `common` imports neither. **(enforced)**

## Errors: one shape, handled globally

- Throw `ResourceNotFoundException` (404), `BusinessRuleException` (422) or `ConflictException` (409).
  Add a constant to `ErrorCode` for a new kind of error. Never return `ResponseEntity` with an error.
- `GlobalExceptionHandler` is the only place that builds `ErrorDetails` (the common error body, in
  `common.exception`; `status/title/detail/code`, plus `errors[]` for validation). **(enforced: `ErrorDetails`
  built outside `common.exception`, `catch` in a controller)**
- Error text for clients is generic and safe: no stack traces, SQL, class names, entity ids of other users.
  Unexpected exceptions already return a fixed message; do not add handlers that echo `ex.getMessage()`
  from third-party exceptions.

## Input: sanitize by rejection (400)

Every value a client controls is validated, and bad input is **rejected** with
`400 VALIDATION_FAILED`, never silently cleaned.

- Request bodies: `@Valid @RequestBody` **(enforced)** on a `*Request` record.
- Every `String` component: `@NotBlank` if required, `@Size(max = N)`, and `@SafeText` (rejects `<`, `>` and
  control characters). Use `@Pattern` for codes/slugs/phones and `@Email` for emails instead of `@SafeText`.
  **(enforced: a `*Request` record with a `String` and none of `@SafeText/@Pattern/@Email`)**
- Numbers: `@Positive`, `@Min/@Max`. Money `@Digits(integer = 8, fraction = 2)`. Lists: `@Size(max = N)`.
- `@PathVariable` / `@RequestParam` / `@RequestHeader`: constraints on the parameter. A `String` needs
  `@SafeText` or `@Pattern` **(enforced)**; ids are `@Positive Long`.
- Lists: cap `size` (for example `@Max(100)`), and sort only by an **allow-list** of fields, rejecting
  anything else with 400. Never pass a client string into `Sort.by(...)` or a query.
- Never trust client ids for ownership. Resolve the current customer from the JWT, not from the body.

```java
public record CreateReviewRequest(
    @NotBlank @Size(max = 80) @SafeText String title,
    @NotBlank @Size(max = 2000) @SafeText String body,
    @Min(1) @Max(5) int rating) {}
```

## Output: never leak sensitive data

- Every success response is wrapped in the common `ApiResponse` (`common.dto`); its payload is a `*Response`
  record, or a list of them for list endpoints. A response never contains an entity, and never a
  password, hash, salt, secret or key **(enforced by name)**. Tokens only in the login response.
- Do not expose internal-only fields (audit columns, soft-delete flags, other users' data, internal ids
  that the client has no use for). Add a field to a response on purpose, not because the entity has it.
- Do not log secrets, tokens or PII (emails, phones, addresses). Log ids and codes.
- Error bodies follow the same rule (see Errors).

## Mapping: MapStruct both ways, no hand-written mapping

```java
@Mapper(config = CentralMapperConfig.class)   // enforced
public interface ProductMapper {
  ProductResponse toResponse(Product product);                     // entity -> response DTO
  @Mapping(target = "id", ignore = true)
  Product toEntity(CreateProductRequest request);                  // request DTO -> entity
  void update(UpdateProductRequest request, @MappingTarget Product product);
}
```

- `unmappedTargetPolicy = ERROR` means a new field must be mapped or ignored on purpose. Ignore ids and
  audit fields on `toEntity`. Never `new SomethingResponse(...)` in a controller or service **(enforced)**.

## Lombok: remove boilerplate, not meaning

- Controllers, services and mappers' collaborators: `@RequiredArgsConstructor` (constructor injection),
  `@Slf4j` for logging.
- Entities: `@Getter`, `@Setter` only on fields that really change, `@NoArgsConstructor(access = PROTECTED)`.
  No `@Data`, `@EqualsAndHashCode`, `@ToString` **(enforced)**, no `@Builder` (MapStruct builds entities).
- DTOs are records: no Lombok.

## Tests and proof

Every endpoint has a `@WebMvcTest` happy path and error paths: bad input (a `<script>` string, an
over-long string, a missing field), unknown id (404), and a check that the body is
`application/json` `ErrorDetails` with `code`. Assert that the response JSON has no sensitive field. Then run the
app, call the endpoint, and show the status and body.

Before reporting done, run and paste: `bash scripts/check-api-rules.sh` (must end with `OK`).
