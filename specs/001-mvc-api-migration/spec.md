# Feature Specification: MVC and REST API Migration

**Feature Branch**: `Not assigned (no branch hook registered)`

**Created**: 2026-12-29

**Status**: Draft

**Input**: User description: "Refactor the Spring Boot application to support both the existing MVC UI and new REST APIs. Keep all current functionality and user workflows unchanged. Introduce a shared service layer used by both MVC and API controllers, exposing the same business capabilities through REST endpoints. This will enable a gradual migration to a React, Angular, or other JavaScript frontend. The long-term goal is to replace the MVC UI entirely and move to an API-driven architecture without a big-bang rewrite"

## Clarifications

### Session 2026-12-29

- Q: Who should be allowed to read or change clinic records through the new REST API? → A: Only clients within a trusted deployment environment; no public access or new application-level sign-in in this phase.
- Q: Must the new API support browser apps served from a different web address at launch? → A: No. Support same-origin browser clients only; non-browser clients within the trusted environment remain supported.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Continue Using the Existing Petclinic UI (Priority: P1)

Pet owners and clinic staff continue using the existing web pages and workflows to find and
manage owners, pets, visits, and veterinarian listings. Introducing a second way to use these
capabilities does not disrupt current users.

**Why this priority**: Preserving existing functionality and workflows is an explicit constraint
and keeps the application usable throughout the transition.

**Independent Test**: Complete the existing owner, pet, visit, and veterinarian workflows through
the web interface and compare their steps, validation, and outcomes with the current behavior.

**Acceptance Scenarios**:

1. **Given** an existing owner record, **When** a user searches for that owner, **Then** the UI
   returns the same matching owners and owner details as before.
2. **Given** a user entering valid owner or pet details, **When** they create or update the
   record through the UI, **Then** the existing form flow, confirmation, and saved information
   remain unchanged.
3. **Given** a pet associated with an owner, **When** a user books a valid future visit through
   the UI, **Then** the visit is saved and shown in the owner's existing details workflow.
4. **Given** clinic staff viewing veterinarians, **When** they open the veterinarian listing,
   **Then** the existing listing and pagination remain available.

---

### User Story 2 - Use Petclinic Capabilities Through a Client Interface (Priority: P2)

An application or integration client uses a documented REST interface to search and manage
owners and pets, view veterinarians, and schedule visits without relying on the web pages.

**Why this priority**: This exposes the existing business capabilities to replacement or
additional clients while the MVC UI remains in service.

**Independent Test**: Use a client that does not render the MVC pages to perform each supported
business operation, then verify its results in the existing UI.

**Acceptance Scenarios**:

1. **Given** an owner record, **When** a client searches by last name or requests owner details,
   **Then** it receives the matching owner information.
2. **Given** valid owner or pet details, **When** a client creates or updates the record,
   **Then** the change is saved and visible in the MVC UI.
3. **Given** a pet and valid future visit details, **When** a client schedules the visit,
   **Then** the visit is saved and visible in the owner's MVC details.
4. **Given** veterinarian records, **When** a client requests the veterinarian listing,
   **Then** it receives the available veterinarian information.
5. **Given** a client submits invalid or incomplete data, **When** the request is processed,
   **Then** it receives a clear, consistent validation error and no invalid change is saved.
6. **Given** a client integrating with the application, **When** it consults the published API
   contract, **Then** it can identify the supported API version, operations, data formats, and
   error behavior.
7. **Given** the application is deployed for this phase, **When** a client outside the trusted
   environment attempts to read or change clinic records through the new REST API, **Then** it
   cannot reach those operations and no clinic data is returned or changed.
8. **Given** clients inside the trusted environment, **When** a same-origin browser client or
   a non-browser client requests clinic data through the new REST API, **Then** it can read
   the result; browser code from a different origin is not granted access to the response.

---

### User Story 3 - Migrate Client Workflows Gradually (Priority: P3)

A product team replaces one client workflow at a time with a JavaScript-based or other client,
while users can continue using unreplaced workflows in the MVC UI.

**Why this priority**: The long-term goal is an API-driven application, but a gradual transition
avoids a disruptive all-at-once replacement.

**Independent Test**: Use one workflow through a separate client and another through the MVC UI;
verify both can read and update the same records and neither requires a coordinated cutover.

**Acceptance Scenarios**:

1. **Given** both clients are in use, **When** an owner or pet is changed through either client,
   **Then** the other client sees the saved change without a separate synchronization step.
2. **Given** some workflows have moved to a separate client and others remain in the MVC UI,
   **When** users complete supported tasks through either client, **Then** both remain usable
   against the same current application data.

### Edge Cases

- A search has no matches, a result page is out of range, or a requested owner or pet does not
  exist.
- An owner or pet submission is invalid, or a pet name duplicates another pet for the same
  owner.
- A pet birth date is in the future, or a visit date is today or earlier.
- A visit references a pet that does not belong to the specified owner.
- A request omits a required value or contains a value that fails existing validation; the
  requesting client receives a clear error and no invalid change is saved.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The existing MVC UI MUST continue to support owner search, owner creation,
  owner updates, and viewing owner details with the current user workflow and outcomes.
- **FR-002**: The existing MVC UI MUST continue to support adding and updating pets, selecting
  pet types, and scheduling visits with the current user workflow and outcomes.
- **FR-003**: The existing MVC UI MUST continue to provide veterinarian listings, including
  the existing pagination behavior.
- **FR-004**: A REST interface MUST expose the same supported business capabilities for owner
  search and management, pet management, veterinarian listings, and visit scheduling.
- **FR-005**: Existing MVC controllers and REST controllers MUST use a shared business service
  layer; business rules MUST NOT be duplicated in interface-specific controllers.
- **FR-006**: MVC and REST interactions MUST apply the same business rules and validation, and
  changes made through either interaction MUST be reflected in the other without manual
  synchronization.
- **FR-007**: The MVC UI MUST preserve existing owner search behavior and pagination for owner
  search results and veterinarian listings. The REST interface MUST provide equivalent search
  and paginated retrieval.
- **FR-008**: Invalid or incomplete requests MUST return a clear, consistent error response;
  rejected changes MUST NOT be persisted. Errors MUST identify field-level validation issues
  when applicable.
- **FR-009**: REST operations MUST be explicitly versioned, and their request, response, and
  error contracts MUST be documented in OpenAPI 3.
- **FR-010**: The MVC UI and REST interface MUST remain usable concurrently so that individual
  client workflows can be migrated independently.
- **FR-011**: This feature MUST NOT require a React, Angular, or other JavaScript frontend, nor
  remove or replace the existing MVC UI.
- **FR-012**: The new REST API MUST be reachable only from within a trusted deployment
  environment and MUST NOT be publicly accessible. This phase MUST NOT introduce
  application-level sign-in for the API or change existing MVC access.
- **FR-013**: Within that boundary, the new REST API MUST support non-browser clients and
  same-origin browser clients (same scheme, host, and port). It MUST NOT grant browser
  clients from other origins access to API responses in this phase.

### Key Entities *(include if data involved)*

- **Owner**: A person whose contact details and pets are managed by the clinic.
- **Pet**: An animal associated with an owner, with a name, birth date, and type.
- **Pet Type**: A category used to describe a pet.
- **Visit**: A scheduled clinic appointment associated with a pet.
- **Veterinarian**: A clinic professional included in the veterinarian listing.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Users can complete 100% of the existing owner, pet, visit, and veterinarian
  workflows through the MVC UI after the change, with no removed steps or changed outcomes.
- **SC-002**: A client that does not use the MVC pages can complete 100% of the supported
  business capabilities listed in FR-004.
- **SC-003**: In paired checks of valid and invalid operations, the MVC UI and REST interface
  produce the same business outcomes, validation decisions, and persisted data in 100% of
  cases.
- **SC-004**: In task-based user review, 100% of participants complete each listed MVC workflow
  using the existing interaction and without a workaround.

## Assumptions

- The existing application data remains authoritative and is used by both interaction
  channels; this feature does not introduce data migration or a separate client-owned copy.
- Existing supported workflows in owner, pet, visit, and veterinarian areas define the
  capabilities to expose; features not currently supported by those workflows are out of scope.
- The deployment environment provides the private access boundary required by FR-012. A new
  identity or authorization model is out of scope.
- Replacing the MVC UI with a separate frontend is a later migration step, not part of this
  feature.
