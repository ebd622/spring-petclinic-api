# Implementation Plan: MVC and REST API Migration

**Feature ID (setup branch key)**: `001-mvc-api-migration` | **Current Git branch**: `speckit/initialise` | **Date**: 2026-12-29 | **Spec**: [spec.md](./spec.md)

## Summary

Extract shared clinic services behind the existing MVC controllers and new `/api/v1` REST
controllers. Preserve current MVC workflows and the legacy `/vets` response. Publish a
versioned OpenAPI contract for owner, pet, visit, and veterinarian capabilities and enable it
only in trusted deployments. Both channels operate on the same records, permitting incremental
client migration without shipping or replacing a frontend.

## Technical Context

**Language/Version**: Java 17 minimum; Spring Boot 4.2.1 baseline.

**Primary Dependencies**: Spring Web MVC, Thymeleaf, Spring Data JPA, Bean Validation, and
Actuator, using existing dependencies and the Maven wrapper. OpenAPI 3.0 and RFC 9457 define
the public contract; no runtime OpenAPI generator is needed.

**Storage**: Existing H2 default and MySQL/PostgreSQL profiles; no planned schema changes.

**Testing**: JUnit, MockMvc, existing JPA/integration tests, and existing Docker-backed database
checks. Add shared-rule, API contract, coexistence, and trusted deployment acceptance checks.

**Target Platform**: Existing JVM deployment and Maven buildpack Docker image; trusted ingress
and no public direct workload route when the API is enabled.

**Project Type**: Single Spring Boot web application with server-rendered pages and REST.

**Performance Goals**: No new latency or scale target. Preserve paginated reads with five items
per page and avoid loading detail graphs for owner searches solely to assemble API summaries.

**Constraints**: Preserve MVC routes, localized messages, redirects, validation and legacy
`/vets`; same-origin browser clients and trusted non-browser clients only. No sign-in, frontend,
data migration, or public API exposure in this phase.

**Scale/Scope**: Owner search/read/create/update; pet type lookup and pet read/create/update;
visit booking and history; veterinarian listing. No deletes or lifecycle expansion.

## Constitution Check

| Gate | Pre-research | Post-design |
|---|---|---|
| Maven is authoritative | Pass: use the existing wrapper. | Pass: verification and Docker build use Maven. |
| Versioned REST, OpenAPI 3, consistent errors | Pass: required by FR-008 and FR-009. | Pass: `/api/v1`, the OpenAPI contract, and API-scoped problem details. |
| Feature packages and maintainable architecture | Pass: retain owner and veterinarian packages. | Pass: one app, shared services and no duplicated controller business rules or new platform dependencies. |
| Secure coding, externalized configuration, no hard-coded secrets | Pass: trusted-only and fail-safe design required. | Pass: default off, explicit external configuration, ingress/reachability checks, and scoped write/error handling. |
| Actuator and Docker | Pass: preserve both; address broad Actuator exposure. | Pass: retain health/probes with restricted management exposure and the existing buildpack workflow. |
| Review and verification | Pass: retain MVC behavior and verify new operations. | Pass: regression, parity, contract, and deployment checks in the quickstart; review required before merge. |

No constitutional exception is required. Deployment enforcement and application behavior are
release gates, not guarantees provided by these design artifacts.

## Project Structure

### Documentation (this feature)

```text
specs/001-mvc-api-migration/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml
│   └── mvc-compatibility.md
└── tasks.md                      # Created by /speckit-tasks, not this phase
```

### Source Code (repository root)

```text
pom.xml
k8s/                              # Existing deployment; document safe API enablement
src/
├── main/
│   ├── java/org/springframework/samples/petclinic/
│   │   ├── owner/                 # Shared operations, MVC controllers, owner/pet/visit REST adapters
│   │   ├── vet/                   # Shared listing, MVC and legacy routes, veterinarian REST adapter
│   │   └── system/                # API configuration and cross-feature HTTP error handling
│   └── resources/
│       ├── application.properties
│       └── templates/            # Preserve current templates and form behavior
└── test/java/org/springframework/samples/petclinic/
    ├── owner/
    ├── vet/
    └── system/
```

**Structure Decision**: Keep feature-local services and REST representations close to the
existing controllers and repositories. Share transaction and domain validation boundaries, not
MVC binding or API serialization.

**Implementation sequencing**: Characterize the [MVC baseline](./contracts/mvc-compatibility.md)
and preserve it while extracting services. Then add the [REST contract](./contracts/openapi.yaml)
and verify transactions, both client channels, and [deployment readiness](./quickstart.md).
Detailed decisions and domain constraints are in [research.md](./research.md) and
[data-model.md](./data-model.md).

## Complexity Tracking

No deviations.
