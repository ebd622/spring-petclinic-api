# Data Model: MVC and REST API Migration

The existing clinic database remains authoritative. No new entities, schema migration, or parallel
data store are required. Generated positive integer IDs identify persisted records. The API exposes
explicit representations rather than serializing persistence entities.

| Entity | Fields and relationships | Rules and transitions |
|---|---|---|
| Owner | ID, first name, last name, address, city, telephone; owns zero or more pets | Names are nonblank (max 30 each), address is nonblank (max 255), city is nonblank (max 80), and telephone is exactly ten digits stored as text. Owners can be created, found by last-name prefix, read, and edited. |
| Pet | ID, owner, name, birth date, pet type; has zero or more visits | Name is nonblank (max 30) and case-insensitively unique per owner; birth date is required and not after today; the type must exist. Pets can be added or edited under their current owner but not transferred or deleted. |
| Pet Type | ID and name | Read-only catalog. Clients retrieve IDs and display names from the catalog before submitting pet data. |
| Visit | ID, pet, date, description | The pet must belong to the requested owner. New visits default to tomorrow when no date is supplied and must be strictly after today. Description is nonblank (max 255). Existing visits, including past visits, remain readable; editing and cancellation are out of scope. |
| Veterinarian | ID, first name, last name, specialties | Read-only. Multiple veterinarians can share a specialty; the API exposes specialty names as part of the listing. |

Dates are local calendar dates in `YYYY-MM-DD`; business-day checks use the same application
calendar for both channels. The API rejects explicit null where a write field requires a value.
Owner details include pets and their visit histories; owner search returns summary records.

Validation and writes share the same service path. A rejected write leaves stored state unchanged.
Preserve the existing database uniqueness constraints and duplicate-pet handling under concurrent
creation or edits; an edit retaining the current pet's name is not a duplicate. Missing owners and
pets outside the specified owner's scope are treated as not found by the REST interface. MVC retains
its existing rendering, validation messages, and navigation behavior.
