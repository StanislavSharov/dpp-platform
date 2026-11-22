# DPP frontend

Run commands from `apps/web`: `npm run dev`, `npm run build`, `npm run lint`, `npm run typecheck`.
The Vite development server uses port 5173 and proxies `/api` to `http://localhost:8080`.

## Passport workflow (FE-W4)

Open Products → Passport, or Passports in the sidebar. Open a draft, edit its title and data, save, validate the saved revision, and explicitly confirm publication. Publication requires OWNER/ADMIN on the server and deletes the draft. Existing published data is never optimistically replaced.

The exact `schemaVersionId` of the draft drives the generated editor. Both editor modes share React Hook Form's JSON text; there is no separate stored form document. Incomplete numeric input blocks save, mode switches and lifecycle actions until corrected or explicitly discarded. Route changes, organization changes and tab closure retain the FE-W3 unsaved-change guard.

### JSON Schema support

The Backend validates Draft 2020-12. This frontend is a **subset renderer, not a full Draft 2020-12 validator**.

| Construct | Frontend behavior |
| --- | --- |
| Named object properties, nested objects, homogeneous arrays | Recursive controls; explicit array add/remove; unknown keys retained |
| String, number, integer, boolean, null | Typed values; no implicit type conversion of incompatible existing data |
| Enums, constants | Typed selection / explicit constant assignment; numeric enum comparison is exact |
| Required | Markers and missing-value hints; missing values are not invented |
| min/maxItems | Add/remove limits; existing invalid arrays remain intact |
| min/maxLength, numeric bounds, integer | Local hints; exact numeric-bound comparisons |
| pattern, format, multipleOf, uniqueItems, property counts | Constraints shown; final enforcement delegated to Backend |
| readOnly | Generated controls disabled; an annotation, never an authorization substitute |
| additionalProperties | Existing additional fields preserved and visible; edit through advanced JSON |
| Defaults/examples | Never automatically applied to existing data |
| `$ref`, composition, conditionals, tuple/prefixItems, unions, unknown keywords | Affected subtree is preserved and shown read-only with an explicit advanced-JSON notice |
| Nesting beyond 12 levels / unconstrained boolean schemas | Advanced-JSON fallback |

Validation results show all errors in an accessible summary. JSON Pointer and unambiguous JSONPath locations are also mapped to generated fields. Unrecognized locations remain visible in the summary. Editing makes earlier results stale; save before revalidation. A 409 requires an explicit decision to keep local edits against the current server version or replace them. No automatic overwrite or publication occurs.

### Numeric precision

`lossless-json` preserves numeric tokens from HTTP responses through editing and request serialization, including unknown data and schema bounds. Numbers remain unquoted JSON numbers. Only version counters are converted to safe JavaScript integers. Invalid JSON and duplicate keys are rejected.

If a save/create response changes a numeric value, the UI warns and retains the user's submitted text. This also surfaces rounding by a Backend JSON mapper rather than falsely reporting an exact save. Review the returned server data before deciding to accept it.

RJSF was assessed for React compatibility; a small renderer was chosen to reuse the existing controls/RHF and retain lossless numeric values without a second form engine. `lossless-json` is the only new runtime dependency.

### Public view and QR

`/p/:passportId` reads only `/api/public/passports/:id`, with `auth: false` and credentials omitted. Opening that public route does not trigger AuthSession restoration. Private navigation restores the session normally. Public values are rendered as React text, never injected HTML.

QR uses the existing authenticated PNG endpoint with the shared token/refresh mechanism. Only the Blob is cached; object URLs are revoked on replacement/unmount. The copied public link uses the current frontend origin.

Backend `app.frontend.base-url` defaults to `http://localhost:5173` and can be overridden with `FRONTEND_BASE_URL`. Set that variable to the externally reachable frontend origin for deployment; a localhost QR cannot be opened from a phone on another host. Verify the actual downloaded QR target after deployment. No frontend QR regeneration is used.

### Review status

Automated tests are deferred by project decision; existing tests are unchanged. Build, lint and typecheck were run. Real anonymous HTTP checks observed 404 from the public endpoint for a nonexistent passport and 401 from QR without JWT; the frontend on port 5173 responded 200. Authenticated save/validate/publish, actual QR decoding and browser/mobile interaction still require a permitted test account and a working browser session. These checks are not substituted with mocks.
