# Research: MVC and REST API Migration

## Shared services and MVC compatibility

**Decision**: Keep one Spring Boot MVC application and extract feature-local owner/pet/visit
and veterinarian services. Both controller styles delegate clinic operations to these services.
Keep binding, page navigation, translations, redirects, and flash messages in MVC; keep API
representations and error rendering at the API boundary.

**Rationale**: The repository already has `owner` and `vet` feature packages, repository
interfaces, validation tests, and an MVC concurrency regression test. Reusing these boundaries
preserves the single source of data and allows independent characterization of existing behavior.
Share rules using the current validators or domain logic and map API write fields explicitly.
Keep owner-scoped lookups and persistence inside shared operation boundaries. Preserve the
database constraints. Serialize pet name checks and writes for the same owner in the shared
transaction (lock the owner before loading the pet data for mutation). This keeps the existing
case-insensitive comparison consistent even when a database constraint compares names
differently. Map recognized duplicate-name conflicts without converting other integrity failures
into validation errors.

**Alternatives considered**: A separate API app or per-interface repository calls would create
another deployment or duplicate business behavior. Serializing JPA entities would expose an
unstable contract and allow persistence structure to dictate API fields.

## Versioning, documentation, and errors

**Decision**: Use `/api/v1` and a checked-in OpenAPI 3.0 contract. Package the authoritative
contract without duplicating it, and serve it only when the API is enabled. Use Spring
`ProblemDetail` for RFC 9457 responses, with a stable `errors` extension for field validation.
Scope both handler and framework-level error mappings to the API namespace.

**Rationale**: URL versioning leaves `/vets` and the existing MVC URLs unchanged. A static
contract with conformance checks avoids an extra runtime documentation dependency and gives
clients a reviewable baseline. Keep problem mappings consistent for validation, missing
resources, duplicates, and unsupported media types while omitting internal diagnostics and
submitted values. Test API failures that occur before controller dispatch as well.

**Alternatives considered**: Header-based versioning is less visible during coexistence.
Runtime OpenAPI generation adds a dependency; globally enabling problem details risks changing
legacy MVC error behavior.

References: [OpenAPI 3.0.3](https://spec.openapis.org/oas/v3.0.3),
[Spring MVC error responses](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html).

## Search and pagination

**Decision**: Keep current trimmed last-name prefix matching and MVC page flows. Use one-based,
five-item API pages with explicit metadata and ascending ID ordering for stable API pagination.
Return empty items for no matches or a positive page beyond the end; invalid page numbers are
validation failures, not redirects.

**Rationale**: This preserves equivalent retrieval without requiring clients to emulate MVC
navigation. Explicit response objects avoid tying the contract to Spring Data serialization;
apply API sorting without changing the existing MVC or legacy `/vets` ordering.

**Alternatives considered**: Raw Spring `Page` couples clients to persistence-library shape.
Cursor metadata and configurable page sizes are unnecessary for the existing listings.

## Deployment boundary and browser access

**Decision**: Disable the new API and document by default. When enabled with external
configuration, require a valid trusted browser origin for same-origin requests. Route the
versioned API and its documentation exclusively through trusted ingress, deny those paths on
any public MVC ingress, and prohibit direct external access to the workload listener. Keep
CORS disabled for the new API, require JSON writes, and reject mismatched `Origin` headers on
mutations. Trusted non-browser clients may omit `Origin`.

**Rationale**: Origin rules are browser restrictions, not a substitute for private routing.
Do not enable the API on the existing Kubernetes NodePort exposure unless that direct route is
removed or made unreachable from outside the trusted boundary. The trusted route may expose the
unchanged MVC pages from the same origin; any existing public MVC route must remain compatible.
Keep Actuator but narrow the current wildcard exposure to health, retain Kubernetes health
probes, and keep operational endpoints off public ingress. Continue using the Maven buildpack
image; no new container build system is needed.

**Alternatives considered**: Public API access with application-level sign-in conflicts with
the clarification. Making the whole app private is viable only where it preserves existing MVC
access. An enablement flag, CORS, or an app-side origin check alone cannot enforce the boundary.
