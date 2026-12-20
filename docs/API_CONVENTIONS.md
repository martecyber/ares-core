# Ares API and UI conventions

Status: **draft, pending review**. Applies to `ares-core`, `ares-ui` and every plugin that exposes endpoints or pages. Sections 1 to 9 cover the API, 10 to 14 the UI.

## 1. Scope and compatibility

Everything lives under `/api/v1`. Breaking changes are made in place: the only consumers are Ares components, which are updated together.

| Audience | Endpoints | In the published spec | May break |
|---|---|---|---|
| Public | Anything a user can do with their API key, including `/admin/**` (subject to permissions) and inbound webhooks | Yes | Yes |
| Internal | `/auth/login`, `/auth/refresh`, `/auth/logout`, `/setup/**`, `/cli/**`, `/users/me/cli-device-auth/**` | No | Yes, together with UI and CLI |
| Agent | `/agent/**` (runtime and distribution) | No | **No**: deployed agents depend on it |

## 2. Paths

- Plural, kebab-case nouns: `/finding-templates`.
- Allowed non-plural namespaces: `admin`, `agent`, `aql`, `audit`, `auth`, `bug-hunting`, `caido-api`, `cli`, `kb`, `license`, `maintenance`, `ping`, `setup`.
- **UI and API mirror each other**: a UI route is the API path without `/api/v1` (`/organizations/...`, plural in both).
- Path variables are named after their resource and how it is identified: `{orgSlug}`, `{projectRef}`, `{findingRef}`, `{detectionId}`. No bare `{id}`.
- Owned resources are nested under their owner, as deep as the ownership goes. Each resource has exactly one canonical item path.
- An identifier that does not exist and one the caller cannot access both answer 404: codes name customers and must not be probeable.
- Lists that span owners stay at the top level (`GET /findings?organization=acme`).
- The current user is `/users/me/**`. `/profile/me/**` moves there, and `/profile/{id}/avatar` becomes `/users/{userId}/avatar`.

### Identifiers

A resource that has a code is addressed by it, never by its numeric id. In paths only the part that the parent does not already say is used:

| Resource | Full code | Canonical path |
|---|---|---|
| Organization | `acme` | `/organizations/acme` |
| Project | `ACME-MONITOR-01` | `/organizations/acme/projects/monitor-01` |
| Finding | `ACME-MONITOR-01-7` | `.../projects/monitor-01/findings/7` |
| Finding, iterated project | `ACME-MONITOR-01-26-Q4-7` | `.../projects/monitor-01/findings/26-q4-7` |
| Affection | finding code + `-2` | `.../findings/7/affections/2` |
| Asset | org, type and number | `/organizations/acme/assets/{type}-{n}` |

- Lowercase in paths, matched case-insensitively. The full code is what responses, reports and emails show.
- A child code always starts with its parent's code. Users type only the suffix of a project code.
- The organization prefix is derived from the slug by one shared function (today projects and assets differ).
- A code segment never contains `/` or spaces and is never only digits for projects.
- Finding codes change (draft, publish, iteration move). Old codes are kept in a history table; the API answers `308` to the current path.
- Query parameters and request bodies use the same identifiers: `organization=acme`, not `organizationId=3`. Where the parent is not implied, the full code is used.
- Resources without a code (detections, reports and the rest) use numeric ids, nested under their owner.
- Database primary keys do not change. `/agent/**` keeps numeric ids.

In request bodies the field is named after the resource (`organization`, `project`, `asset`, `finding`, `to`, `assets`, `findings`, `affects`, `detectedAt`) and holds complete codes. In Java mark it `@JsonProperty` + `@ByCode`; the record keeps its `…Id` component. The old `…Id` spelling is refused, never ignored.

## 3. Methods and actions

| Method | Use |
|---|---|
| `GET` | Read. Never changes state. |
| `POST` | Create, or run an action. |
| `PUT` | Replace a whole resource or a whole sub-collection (`/dashboards/{dashboardId}/widgets`). |
| `PATCH` | Partial update. Omitted fields are left unchanged. |
| `DELETE` | Remove one resource. |

- Actions are `POST <item path>/<verb>`: `/sync`, `/test`, `/run`, `/cancel`.
- Bulk operations are `POST /<resources>/bulk-<verb>` with the list of codes or ids. No `DELETE` with a body.
- Flags are set with `PATCH` on the resource (`{"enabled": false}`). No `/toggle`, `/enabled` or `/disabled` sub-paths.
- `/status` sub-resources stay where a status change has its own note, history or permission.

## 4. Requests and responses

- JSON, camelCase. Timestamps are ISO-8601 with offset; dates are `YYYY-MM-DD`.
- Every request and response body is a typed record. No `Map<String, ?>` or entity classes. Free-form JSON (raw tool data, widget config) is a field inside a record.
- Request records are validated with `@Valid`.

| Case | Status | Body |
|---|---|---|
| Read, update, synchronous action with a result | 200 | Resource or result |
| Create | 201 + `Location` | Created resource |
| Work queued as a job or agent task | 202 | `{"jobId": ...}` or `{"taskId": ...}` |
| Delete, or action with no result | 204 | None |

A 201 carries a `Location` only when a `GET` answers there (`CreatedLocationAdvice` decides it; controllers need not build it). Removing something from a resource may answer 200 with the updated resource.

## 5. Lists, filtering and sorting

- Unbounded collections are paginated. Query: `page` (0-based, default 0), `size` (default 50, max 200).
- One envelope, `PagedResponse`: `items`, `page`, `size`, `total`, `totalPages`, `hasMore`. Spring's `Page` is never returned.
- Small, bounded catalogs (roles, permissions, statuses, types) return a plain array.
- Sorting: `sortBy=<field>&sortDir=asc|desc`. An unknown field is a 400.
- Free text: `q`. Query language: `aql`. Scoping: `organization`, `project`.

## 6. Errors

RFC 7807, `application/problem+json`, for **every** error, including 401 and 403 raised by security filters.

Fields: `type`, `title`, `status`, `detail`, `instance`, and `code`, a stable machine-readable string (`validation_failed`, `duplicate_name`, `plugin_required`). Clients branch on `code`, never on text. Validation errors add `errors[]` with `field`, `code`, `message`.

400 malformed request, 401 not authenticated, 403 not allowed, 404 not found, 409 conflict, 422 valid syntax but invalid content.

The `code` of a general error is its title in snake_case (`Not found` → `not_found`), so a title is part of the contract.

## 7. Documentation

- Every controller has `@Tag`; tags follow product areas, not class names.
- Every public operation has `@Operation` with a `summary` and a unique `operationId` (`listFindings`, `createFinding`). Postman uses these as request names.
- Fields whose meaning is not obvious have `@Schema(description = ...)`.

## 8. Publishing the spec

- `/v3/api-docs` requires authentication.
- Swagger UI is embedded in the platform, with a button to download the OpenAPI file (Postman imports it directly).
- The spec reflects the plugins currently loaded.

## 9. Enforcement

A test walks the registered request mappings and fails on: bare `{id}`, numeric ids for resources that have a code, `Map` or entity bodies, `Page` return types, a missing `@Tag` or `@Operation`, or a duplicate `operationId`.

## 10. UI routes

- A resource page has the path of its API resource without `/api/v1`, with the same parameter names (`:orgSlug`, `:projectRef`, `:findingRef`).
- No `admin/` prefix on resource pages (`/users`, `/agents`, not `/admin/users`). Access is decided by route `meta`, not by the path. `/admin/**` is only for what the API also has under `/admin`.
- Creation pages are `<collection>/new`. `new` is therefore a reserved code.
- Pages with no API resource behind them (login, hubs, presentation player) are the only exceptions.
- Query parameters use the API names (`q`, `aql`, `page`, `size`, `sortBy`, `sortDir`), plus `tab`. List state lives in the URL.
- Route names follow the hierarchy: `organization-project-finding-detail`, ending in `-list`, `-detail`, `-new` or `-settings`.

Editors and timelines are `-detail`. Login, hubs, the presentation player, the home dashboard and not-found are the pages with no resource behind them.

## 11. Vocabulary

One word per concept, in routes, files, variables and visible text, and the same as in the API:

| Use | Not |
|---|---|
| organization | client |
| project | engagement, `eng` |
| priority (P0 to P4) | severity (in visible text) |

## 12. Files

- Views: `views/<area>/<Resource><Kind>View.vue`, where Kind is `List`, `Detail`, `Form`, `Settings`, `Dashboard`, `Editor` or `Timeline`.
- Components: grouped in folders by area; shared ones in `components/common/`.
- API modules: one per resource, `api/<resource-plural>.ts` in kebab-case. They are the only layer that makes HTTP calls.
- Request and response types are generated from the OpenAPI spec, not written by hand.

## 13. Page patterns

- Lists: same header, filter bar, sortable columns and `AppPagination`.
- Details: the 2/3 + 1/3 `detail-grid`.
- Confirmations: `confirmDialog()`, never `window.confirm()` or `alert()`.
- Errors: handled from the `code` field of section 6, in one place.
- Loading and empty states: one shared component each.

## 14. UI enforcement

A test walks the router table and fails on: bare `:id`, a resource path with no API equivalent, route names or view files that break the patterns above, and HTTP calls outside `api/`.
