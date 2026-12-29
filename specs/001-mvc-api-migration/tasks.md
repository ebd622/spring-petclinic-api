---
description: "Implementation tasks for MVC and REST API Migration"
---

# Tasks: MVC and REST API Migration

**Input**: Design documents in `specs/001-mvc-api-migration/`.

**Prerequisites**: [Plan](./plan.md), [specification](./spec.md), [research](./research.md),
[data model](./data-model.md), [contracts](./contracts/), and [quickstart](./quickstart.md).

**Tests**: The specification calls for MVC regression, REST acceptance, and paired checks.
Write or update the focused checks before changing the corresponding behavior. Existing MVC
characterization checks must pass against the baseline; new REST and coexistence checks
should fail until their corresponding behavior exists.

**Organization**: Tasks are grouped by independently verifiable user story. Paths are relative
to the repository root.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run alongside the other listed tasks in its wave once their prerequisites pass.
- **[Story]**: `US1`, `US2`, or `US3`; applies only to story phases.

## Phase 1: Setup (Shared Infrastructure)

- [X] T001 Run the existing Maven MVC and duplicate-pet regression baseline using `mvnw` and `pom.xml`; record any pre-existing failures before refactoring, using `specs/001-mvc-api-migration/contracts/mvc-compatibility.md` as the comparison baseline. Baseline: 42 passed, no failures.

## Phase 2: Foundational (Blocking Prerequisites)

- [X] T002 [P] Add an owner-row lock query in `src/main/java/org/springframework/samples/petclinic/owner/OwnerRepository.java` for the shared pet-write transaction; acquire the lock without preloading the pet collection, keep ordinary reads unchanged, and preserve the existing schema.
- [X] T003 [P] Define channel-neutral operation failures for missing owner or pet, field validation, and duplicate pet names in `src/main/java/org/springframework/samples/petclinic/owner/ClinicOperationException.java`; expose stable codes and fields without HTTP, view, or persistence exception details.

**Checkpoint**: Shared locking and failure primitives are ready without changing existing routes.

## Phase 3: User Story 1 - Continue Using the Existing Petclinic UI (Priority: P1, MVP)

**Goal**: Preserve existing UI and legacy veterinarian behavior while routing clinic operations
through shared services.

**Independent Test**: With the new API unavailable, complete owner search and forms, pet forms,
visit booking, and veterinarian listings against the MVC compatibility baseline.

### Tests for User Story 1

- [X] T004 [P] [US1] Characterize untested owner search branches, pagination, form validation, and redirects in `src/test/java/org/springframework/samples/petclinic/owner/OwnerControllerTests.java` against the MVC contract.
- [X] T005 [P] [US1] Characterize pet-type selection, duplicate and date errors, visit defaults and wrong-owner handling, and successful form redirects in `src/test/java/org/springframework/samples/petclinic/owner/PetControllerTests.java` and `src/test/java/org/springframework/samples/petclinic/owner/VisitControllerTests.java`, retaining existing coverage where present.
- [X] T006 [P] [US1] Characterize the paginated HTML listing and unpaginated `/vets` response shape and content negotiation in `src/test/java/org/springframework/samples/petclinic/vet/VetControllerTests.java`.

### Implementation for User Story 1

- [X] T007 [P] [US1] Extract owner search, lookup, create, and update into `src/main/java/org/springframework/samples/petclinic/owner/OwnerService.java`; validate the canonical owner fields and update only editable details. `data-model.md` fields: `Owner.id`, `Owner.firstName`, `Owner.lastName`, `Owner.address`, `Owner.city`, `Owner.telephone`, `Owner.pets`.
- [X] T008 [P] [US1] Extract owner-scoped pet reads, pet-type catalog lookup, and transactional pet writes into `src/main/java/org/springframework/samples/petclinic/owner/PetService.java`; reuse `src/main/java/org/springframework/samples/petclinic/owner/PetValidator.java`, check names while holding the owner lock from T002, and surface only recognized duplicate-name conflicts via T003. `data-model.md` fields: `Pet.id`, `Pet.owner`, `Pet.name`, `Pet.birthDate`, `Pet.petType`, `Pet.visits`, `Pet Type.id`, `Pet Type.name`.
- [X] T009 [P] [US1] Extract paginated and legacy unpaginated veterinarian reads into `src/main/java/org/springframework/samples/petclinic/vet/VetService.java` without altering legacy ordering or representation. `data-model.md` fields: `Veterinarian.id`, `Veterinarian.firstName`, `Veterinarian.lastName`, `Veterinarian.specialties`.
- [X] T010 [US1] Implement owner-scoped visit booking and history lookup in `src/main/java/org/springframework/samples/petclinic/owner/VisitService.java`, using T008 for pet ownership lookup and T003 for validation failures; preserve the shared application calendar. `data-model.md` fields: `Visit.id`, `Visit.pet`, `Visit.date`, `Visit.description`.
- [X] T011 [P] [US1] Delegate owner MVC operations to T007 in `src/main/java/org/springframework/samples/petclinic/owner/OwnerController.java`; preserve binding allowlists, page redirects, messages, templates, and detail behavior, and adapt controller test wiring in `src/test/java/org/springframework/samples/petclinic/owner/OwnerControllerTests.java`.
- [X] T012 [P] [US1] Delegate pet and visit operations to T008 and T010 in `src/main/java/org/springframework/samples/petclinic/owner/PetController.java` and `src/main/java/org/springframework/samples/petclinic/owner/VisitController.java`; preserve localized field errors, form context, redirects, and flash feedback; update the service wiring in `src/test/java/org/springframework/samples/petclinic/owner/PetControllerTests.java` and `src/test/java/org/springframework/samples/petclinic/owner/VisitControllerTests.java`.
- [X] T013 [P] [US1] Delegate both veterinarian routes to T009 in `src/main/java/org/springframework/samples/petclinic/vet/VetController.java`, retaining the old HTML and response-body behavior; adapt wiring in `src/test/java/org/springframework/samples/petclinic/vet/VetControllerTests.java`.

**Checkpoint**: Run MVC regression checks and compare with T001 without enabling any new API.

## Phase 4: User Story 2 - Use Petclinic Capabilities Through a Client Interface (Priority: P2)

**Goal**: Ship a documented, versioned REST interface behind trusted-only enablement.

**Independent Test**: Use only the REST interface and its published contract to complete the
clinic operations and evaluate errors, then confirm saved changes in the MVC UI.

### Tests for User Story 2

- [X] T014 [P] [US2] Write REST contract checks in `src/test/java/org/springframework/samples/petclinic/owner/OwnerApiTests.java` for all owner, pet, pet-type, and visit operations in `specs/001-mvc-api-migration/contracts/openapi.yaml`, including required fields, wrong-owner resources, duplicate names, stable paging, and nonpersisted rejected writes.
- [X] T015 [P] [US2] Write veterinarian API contract checks for ID ordering, page metadata, empty results, and invalid pages in `src/test/java/org/springframework/samples/petclinic/vet/VetApiTests.java`.
- [X] T016 [P] [US2] Write default-off, invalid or missing origin configuration, same-origin and trusted non-browser access, cross-origin rejection, contract publication, and API-vs-MVC error scope checks in `src/test/java/org/springframework/samples/petclinic/system/ApiBoundaryTests.java`.

### Implementation for User Story 2

- [X] T017 [US2] Implement default-off API and documentation registration with validated external browser-origin settings in `src/main/java/org/springframework/samples/petclinic/system/ApiConfiguration.java` and `src/main/resources/application.properties`; deny cross-origin reads by not granting CORS access and reject mismatched origins on JSON mutations without requiring `Origin` from trusted non-browser clients.
- [X] T018 [P] [US2] Implement API-scoped RFC 9457 error mappings in `src/main/java/org/springframework/samples/petclinic/system/ApiProblemHandler.java`; include framework and pre-dispatch failures within the enabled namespace, translate T003 failures, omit submitted values and internal details, and leave legacy errors unchanged.
- [X] T019 [P] [US2] Create the owner, pet, pet-type, and visit `/api/v1` adapters in `src/main/java/org/springframework/samples/petclinic/owner/OwnerApiController.java`, `src/main/java/org/springframework/samples/petclinic/owner/PetApiController.java`, and `src/main/java/org/springframework/samples/petclinic/owner/VisitApiController.java`; delegate to T007, T008, and T010, bind only contracted fields, and return explicit API representations with stable owner search pages and contracted `Location` headers.
- [X] T020 [P] [US2] Implement the versioned veterinarian endpoint and explicit stable paging in `src/main/java/org/springframework/samples/petclinic/vet/VetApiController.java` and `src/main/java/org/springframework/samples/petclinic/vet/VetService.java`, leaving the legacy ordering and routes intact.
- [X] T021 [P] [US2] Package the authoritative `specs/001-mvc-api-migration/contracts/openapi.yaml` with `pom.xml` and serve it through `src/main/java/org/springframework/samples/petclinic/system/ApiDocumentationController.java` under T017; do not expose another static copy.
- [X] T022 [US2] In `README.md`, document the required private route, public path denial, and absence of direct external workload access; keep the versioned API off on the existing NodePort deployment in `k8s/petclinic.yml` until the trusted boundary is enforced and verified.

**Checkpoint**: The enabled API conforms to the contract in a trusted environment. Default and
public exposure remain prohibited; environment-side enforcement is a release prerequisite.

## Phase 5: User Story 3 - Migrate Client Workflows Gradually (Priority: P3)

**Goal**: Demonstrate that individual workflows can be moved to another client without an
all-at-once cutover, frontend replacement, or data synchronization.

**Independent Test**: Perform a write through each channel and read it through the other;
compare equivalent rejected writes and confirm both channels continue to serve existing data.

### Tests for User Story 3

- [X] T023 [P] [US3] Add a shared-data integration scenario in `src/test/java/org/springframework/samples/petclinic/ClinicCoexistenceTests.java` covering writes and reads in both directions, visit history, paired rejections, and switching the API off without requiring any data migration or changing MVC access.
- [X] T024 [P] [US3] Extend `src/test/java/org/springframework/samples/petclinic/PetClinicConcurrencyTests.java` with a mixed MVC/API case-variant duplicate attempt; verify the shared lock allows only one stored pet while retaining the existing MVC race check.

### Delivery for User Story 3

- [X] T025 [US3] Document the one-workflow pilot and how to disable API exposure while retaining committed records and the existing MVC experience in `README.md` and `specs/001-mvc-api-migration/quickstart.md`; do not add a frontend or sign-in.

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T026 Limit Actuator exposure to required health endpoints in `src/main/resources/application.properties`; retain the health probes in `k8s/petclinic.yml` and document keeping operational endpoints off public ingress in `README.md`.
- [ ] T027 Run Maven verification via `mvnw`, supported database profile and Docker image checks via `pom.xml`, and trusted/external acceptance in `specs/001-mvc-api-migration/quickstart.md`; record any unavailable environment validation and keep deployment enablement gated on real boundary evidence.

  Local verification: Maven `verify` passed all 98 tests, including the MySQL and PostgreSQL
  smoke tests. Both duplicate-name races also passed on each database profile. The packaged
  JVM and buildpack image passed loopback checks. The image build used cached builder images
  and checksum-verified local buildpack dependencies because the builder could not reach the
  dependency hosts with its default trust configuration. Gradle resource packaging could not
  be verified because the existing Spring Boot Gradle plugin version could not be resolved.
  Trusted/external network acceptance and participant-based MVC review still need a deployment
  and reviewers. Keep the API disabled on the supplied deployment until that evidence exists.

## Dependencies & Execution Order

```text
T001 -> (T002, T003) -> US1 (MVC-compatible services)
US1  -> US2 (REST adapters, contract, and deployment prerequisites)
US2  -> US3 (cross-channel migration evidence)
US3  -> T026 -> T027 (operational release checks)
```

- **US1**: T004–T006 establish the MVC baseline before the parallel T007–T009 service wave.
  T010 needs T008. After T007–T010, T011–T013 can wire the controllers in parallel.
- **US2**: T014–T016 can be authored against the contract once US1 is complete. T017 defines
  the boundary; T018–T021 can run together once T017 is complete, provided adapters emit
  shared failures instead of depending on handler implementation. T022 follows that wave.
- **US3**: T023 and T024 both need US2 and touch different suites. Complete their coexistence
  checks before documenting the pilot and rollback in T025. Final verification needs T026.

## Parallel Examples

| Story | Independent tasks that can run together |
|---|---|
| US1 | T004 owner checks, T005 pet/visit checks, and T006 veterinarian checks. |
| US2 | T018 API errors, T019 owner/pet/visit adapters, T020 veterinarian adapter, and T021 contract publication after T017. |
| US3 | T023 bidirectional parity and T024 mixed-channel duplicate handling after US2. |

## Implementation Strategy

**MVP first**: Complete setup, foundation, and US1, then verify the existing UI and legacy
`/vets` without exposing a new interface. This is a safe refactor increment, not the complete
REST release.

**Incremental delivery**: Add US2 without requiring any UI changes, then use US3 to demonstrate
one workflow moving independently. Enable the API only after the trusted deployment boundary
is verified; otherwise keep it disabled.

## Notes

- Field citations resolve to the named rows and fields in [data-model.md](./data-model.md).
- Reviewer-owned checklists, including [coexistence.md](./checklists/coexistence.md), remain
  independent requirements-quality gates and are not changed by task execution.
