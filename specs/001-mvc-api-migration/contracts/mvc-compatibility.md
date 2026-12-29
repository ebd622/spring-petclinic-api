# MVC Compatibility Contract

The versioned API is additive. Characterize these interfaces before extracting services, then
run the same cases afterward using equivalent fixtures. Existing user-facing behavior takes
precedence over making MVC responses resemble API responses.

| Interface | Preserve |
|---|---|
| `/`, navigation, existing error views | Existing URLs, rendered pages, and navigation; no REST errors rendered for MVC requests. |
| `/owners/find`, `/owners` | Trimmed last-name prefix; blank search lists all; no matches redisplay the search with feedback; one match redirects to owner details; multiple matches paginate five per page; invalid page redirects to page one. |
| `/owners/new`, `/owners/{ownerId}/edit`, `/owners/{ownerId}` | Current forms, editable fields, localized validation feedback, successful redirects and confirmation messages; details show pets and visit history. |
| `/owners/{ownerId}/pets/new`, `/owners/{ownerId}/pets/{petId}/edit` | Existing pet type selection, duplicate-name and future-birth-date feedback, redirects, and confirmation messages. |
| `/owners/{ownerId}/pets/{petId}/visits/new` | Current form, tomorrow default and future-date validation, save confirmation, redirect to owner details, and rejection when the pet is not owned by that owner. |
| `/vets.html`, `/vets` | Existing paginated HTML and page-one redirect behavior; retain the unversioned `/vets` response shape, content negotiation, and unpaginated listing. |

No new frontend or sign-in is introduced. Existing MVC access does not depend on opting in to
the new API.
