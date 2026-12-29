# Quickstart: Verify MVC and REST Coexistence

Use this guide after implementing the plan. Run commands from the repository root with Java 17
or later, the Maven wrapper, `curl`, `jq`, and a browser. Use disposable H2 data for write checks
and Docker for database-profile and image checks.

## 1. Verify MVC compatibility and the default-off behavior

```sh
./mvnw verify
SERVER_ADDRESS=127.0.0.1 ./mvnw spring-boot:run
```

In another terminal, confirm `/` and `/vets` still work. Both `/api/v1/vets` and
`/api/v1/openapi.yaml` must return 404. Run the workflows in the
[MVC compatibility contract](./contracts/mvc-compatibility.md), including localized validation,
search and pagination branches, form redirects, and legacy rendering. Compare against the
pre-refactor baseline; include a task-based review of each listed workflow with existing users.

## 2. Enable the API on loopback and exercise shared data

Stop the first process and restart:

```sh
SERVER_ADDRESS=127.0.0.1 \
PETCLINIC_API_ENABLED=true \
PETCLINIC_API_BROWSER_ORIGIN=http://localhost:8080 \
./mvnw spring-boot:run
```

In a second terminal:

```sh
base=http://localhost:8080
api="$base/api/v1"
curl -fsS "$api/openapi.yaml"
curl -fsS "$api/vets?page=1" | jq .

owner_id=$(curl -fsS -H 'Content-Type: application/json' \
  -d '{"firstName":"Casey","lastName":"MigrationCheck","address":"1 Test Lane","city":"Test City","telephone":"0123456789"}' \
  "$api/owners" | jq -er .id)
type_id=$(curl -fsS "$api/pet-types" | jq -er '.[0].id')
pet_body=$(jq -nc --argjson typeId "$type_id" \
  '{name:"Scout",birthDate:"2020-01-01",typeId:$typeId}')
pet_id=$(curl -fsS -H 'Content-Type: application/json' -d "$pet_body" \
  "$api/owners/$owner_id/pets" | jq -er .id)
curl -fsS -H 'Content-Type: application/json' -d '{"description":"Routine check"}' \
  "$api/owners/$owner_id/pets/$pet_id/visits" | jq .
curl -fsS "$api/owners?lastName=MigrationCheck" | jq .
curl -fsS "$api/owners/$owner_id" | jq .
printf 'Open this owner in the MVC UI: %s/owners/%s\n' "$base" "$owner_id"
```

Expect 201 for creates and booking, and 200 for reads. The visit should default to tomorrow on
the application calendar. Confirm the new records in MVC. Edit the owner through MVC and
confirm the API returns the edit. Edit owner contact details and pet fields via the documented
PUT operations and confirm MVC reflects them without losing visits. Check all operations and
status/body shapes against [OpenAPI](./contracts/openapi.yaml).

For a one-workflow pilot, book visits from a trusted API client while keeping all other tasks
on MVC. Verify booked visits in the owner's MVC details. To roll back, withdraw the private API
route and restart with `PETCLINIC_API_ENABLED=false` against the same persistent database.
Verify both the API and contract are unavailable and the booked visits still appear in MVC.
The in-memory H2 database used for local examples does not survive a JVM restart.

## 3. Check invalid requests and browser behavior

```sh
curl -sS -i -H 'Content-Type: application/json' -d "$pet_body" \
  "$api/owners/$owner_id/pets"
curl -sS -i -H 'Content-Type: application/json' \
  -d '{"date":"2000-01-01","description":"Invalid past visit"}' \
  "$api/owners/$owner_id/pets/$pet_id/visits"
curl -sS -i "$api/owners?page=0"
```

Expect 409 for the duplicate and 400 for the invalid date and page, all with
`application/problem+json`. Verify field errors for writes, no rejected changes in either
interface, and equivalent rejection in MVC. Verify no matches and positive out-of-range API
pages return empty items, missing or wrong-parent resources return 404, and a non-JSON write
returns 415. Replay the existing duplicate-pet race test and run parity checks on the supported
database profiles; include a mixed MVC/API attempt to use case variants of the same pet name for
one owner and verify only one record is saved.

From the browser console on `http://localhost:8080/`, run
`fetch('/api/v1/vets').then(response => response.json())` and expect the listing. From a separate
test origin, the browser must not be able to read the response or perform a write. Confirm a
normal non-browser request inside the boundary still works without an `Origin` header.

## 4. Verify the Docker image and real deployment boundary

```sh
./mvnw spring-boot:build-image -Dspring-boot.build-image.imageName=petclinic:api-local
docker run --rm -p 127.0.0.1:8080:8080 petclinic:api-local
```

Stop the JVM run before binding this port. In the container, MVC and health must work and the
API must remain disabled by default.

Before enabling the API in a deployment, verify the following from trusted and external network
locations. The trusted route must serve MVC and the API from the configured browser origin;
trusted API reads, writes, and documentation must work. Public routes must not expose the new
API, documentation, or management endpoints, and external clients must not be able to access
the workload directly or modify data through the new API. Do not enable it behind a publicly
reachable NodePort. Existing MVC access must be unchanged. Verify Actuator health and required
probes on trusted operational routes and confirm invalid or missing origin configuration fails
startup if API enablement is requested.
