# AI Assistance Log

Record genuine examples as they occur. One compile-detected API mistake and its correction are recorded below.

## Entry template

- **Task:**
- **AI suggestion:**
- **What was incorrect or unsuitable:**
- **My correction:**
- **What I learned:**

## Entry 1 — Template rendering implementation

- **Task:** Compile the Mustache-style template renderer against the project's Jackson 3 version.
- **AI suggestion:** Check JSON scalar versus container nodes with `JsonNode.isContainerNode()`.
- **What was incorrect or unsuitable:** The method is not present on the `tools.jackson.databind.JsonNode` API in the resolved Jackson version, so compilation failed.
- **My correction:** Replaced it with the available `isObject()` and `isArray()` checks, then reran the focused tests and compilation.
- **What I learned:** Verify the exact API of the resolved major library version instead of carrying method assumptions across Jackson versions.

## Entry 2 — Document details and PDF download APIs

- **Task:** Add `GET /api/documents/{id}` and `GET /api/documents/{id}/download`, including document details, ready-only PDF downloads, safe storage error responses, tests, and documentation.
- **AI suggestion:** Reuse `DocumentRepository.findWithTemplateById` and the existing `DocumentStorage` abstraction through a dedicated read service. Return a details DTO rather than a JPA entity. Serve PDFs with `application/pdf`, an attachment filename, and content length. Return 409 for documents not in `READY`, 404 for missing documents or objects, and 503 for other storage failures.
- **What was incorrect or unsuitable:** No implementation mistake was identified for this milestone.
- **My correction:** Not applicable; no AI mistake or correction occurred.
- **What I learned:** Distinguishing missing objects from general storage failures in both SeaweedFS and local storage adapters lets the API map object-not-found and storage-outage cases separately. The PDF read is performed after the database lookup, outside a service-level transaction. The route reuses the existing authentication policy.
- **Testing performed:** H2-backed controller tests covered details success and missing documents, READY PDF bytes and response headers, QUEUED and FAILED download rejection, missing PDF objects, and storage failures. SeaweedFS adapter tests checked missing-object classification. Full `.\mvnw.cmd clean verify` completed successfully.
- **Actual results:** 64 passed, 0 failed, 0 errors, 1 skipped. The skipped test is the existing opt-in live SeaweedFS integration test.
- **Remaining limitation:** A document that is already `READY` remains `READY` if its PDF object later goes missing; the download API returns 404 and does not mutate document status.

## Entry 3 — React frontend implementation

- **Task:** Implement the React/TypeScript frontend for the existing template, generation, document history, details, and PDF download APIs.
- **AI suggestion:** Create a single Vite app under `frontend/`, use Mantine for shared responsive UI, React Router for pages, TanStack Query for server state, and Axios clients aligned to the backend DTOs. Use the existing APIs for dashboard counts and recent activity, template CRUD/preview, document generation, filtering/pagination, details, and download. Keep the backend unchanged and use Vite's `/api` proxy for local development.
- **What was incorrect or unsuitable:** No implementation mistake or correction was identified. Frontend compilation could not be checked because the npm registry DNS lookup failed.
- **My correction:** Not applicable; no AI mistake or correction occurred. The build limitation is environmental: `npm install` reported `ENOTFOUND registry.npmjs.org`, and offline installation reported `ENOTCACHED` for uncached package metadata.
- **What I learned:** The current document APIs are authenticated while template routes are public. The UI includes an in-session Basic Auth credential dialog for protected calls, without changing Spring Security or persisting the credential beyond the current browser tab session. The Vite proxy removes the need for a local-development CORS change.
- **Testing performed:** Added Vitest checks for JSON object validation and the document generation submission flow. Full backend `.\mvnw.cmd clean verify` was run after the frontend source was added.
- **Actual results:** Backend: 65 tests, 0 failures, 0 errors, 1 optional SeaweedFS integration test skipped; BUILD SUCCESS. Frontend build stopped because `tsc` was unavailable and `npm test` stopped because `vitest` was unavailable; `npm install` could not resolve `registry.npmjs.org` (`ENOTFOUND`) and offline installation lacked uncached package metadata (`ENOTCACHED`). No frontend build or test success is claimed.
- **Remaining work:** Install packages in a network-enabled environment, run `npm test` and `npm run build`, resolve any compiler/test findings, and exercise the frontend against a running backend.

## Entry 4 — Frontend dependency and TypeScript build repair

- **Task:** Fix frontend build errors involving missing Mantine/Tabler types/imports and implicit callback types, update the lockfile, and run build, test, and audit commands.
- **AI suggestion:** Align Mantine core/hooks/notifications to the same locked `8.3.18` version and Tabler icons to locked `3.64.0`; import the missing Mantine components and give event, Select, and Pagination callbacks explicit types while preserving strict TypeScript settings.
- **What was incorrect or unsuitable:** The installed `node_modules` package contents were incomplete: Mantine and Tabler metadata existed but their declared type files were absent. No code mistake or prior AI mistake is claimed.
- **My correction:** Updated the manifest and lockfile root dependency ranges to match compatible versions already recorded in the lock; added the missing `Paper` and `Anchor` imports; explicitly typed callback parameters. Did not add fake module declarations, weaken strict settings, or remove tests.
- **What I learned:** A lockfile and package metadata do not prove the package contents are fully installed. Build and audit results require a successful `npm ci` against a reachable registry.
- **Testing performed:** Attempted `npm ci`, `npm run build`, `npm test`, and `npm audit` without using `npm audit fix`.
- **Actual results:** `npm ci` and the audit request were blocked by `ENOTFOUND registry.npmjs.org`. Build and test commands could not find `tsc` and `vitest`, respectively. The dependency/type repair cannot be claimed as build-verified in this environment.
- **Remaining work:** With npm registry access restored, run `npm ci`, `npm run build`, `npm test`, and `npm audit`; fix any remaining diagnostics and document the actual audit findings.

## Entry 5 — jsdom browser API support for generation page tests

- **Task:** Fix the two failing `GenerateDocumentPage` tests whose environment lacked `window.matchMedia`, then rerun all frontend tests and the production build.
- **AI-assisted implementation:** Added a shared typed `matchMedia` mock with media query state, legacy and modern event listener APIs, and dispatch support. Added jsdom stubs for `ResizeObserver` and `scrollIntoView`, which Mantine invokes during the tested selection flow. Adjusted the test harness to provide React Router context, select the template with keyboard events, and clean up between tests.
- **Design decisions:** Kept browser-only APIs in the shared test setup instead of changing production components. Kept strict TypeScript checks and existing test assertions. The tests still verify successful submission with the selected template and parsed JSON, and rejection of invalid JSON.
- **Testing performed:** Ran `npm test` and `npm run build` from `frontend/`.
- **Actual results:** `npm test`: 5 passed, 0 failed, 0 errors, 0 skipped across 2 files. `npm run build`: passed (`tsc -b` and Vite production build). Vite printed a non-failing large-chunk advisory.
- **Remaining limitation:** This verifies jsdom unit behavior and compilation/production bundling; it does not verify the UI against a running backend in a browser.

## Entry 6 — Frontend branding and JWT feasibility review

- **Task:** Update frontend branding and replace its existing Basic Auth handling with JWT only if the backend exposes a real login/token contract.
- **AI-assisted implementation:** Changed the visible subtitle to `Document Generation Platform` while retaining the `Document Studio` title and existing layout. Inspected the backend `SecurityConfig`, dependencies, and source for login/token controllers and JWT support.
- **Design decision:** No JWT endpoint, JWT decoder, or resource-server setup exists in the backend. Did not invent an endpoint or claim a bearer-token flow; retained the current working authentication integration until the backend contract is available. Updated project docs to state the actual limitation.
- **Testing performed:** Ran `npm test` and `npm run build` after the branding change.
- **Actual results:** `npm test`: 5 passed, 0 failed, 0 errors, 0 skipped. `npm run build`: passed. These results do not verify JWT authentication.
- **Remaining limitation:** Implement a backend JWT login/token endpoint and JWT validation first, or provide its exact contract. Frontend JWT storage, bearer requests, invalid/expired-token handling, and protected-call verification remain pending.

## Entry 7 — JWT authentication implementation

- **Task:** Replace the existing Basic Auth integration with configurable JWT login and validation across the backend and frontend.
- **AI-assisted implementation:** Added the Spring OAuth2 resource-server dependency, a credential login endpoint, JWT signing/validation configuration, JSON security error handlers, and frontend login/token handling. Updated `.env.example` with blank variable names and documented safe local secret generation.
- **Design decisions:** Used a single configurable in-memory application account because the project has no user entity or identity provider. Passwords are BCrypt-encoded for authentication. Access tokens are HS256 signed using a Base64 environment secret with a 32-byte minimum and a configurable expiry. The SPA keeps the bearer token in memory only and returns to sign-in on expiry or `401`; it does not persist credentials or token in browser storage. `POST /api/auth/login` is public so credentials can be exchanged for a token; exact `/actuator/health` is the only other public route. All other routes, including templates, require a JWT.
- **Testing performed:** Added backend integration checks for login success, invalid credentials, valid-token access, expired-token rejection, unauthorized route behavior, and public health access, plus a unit test for JSON `403`. Added frontend tests for login, bearer headers, client-side expiry, and `401` token clearing/sign-in notification. Ran the full backend suite and frontend tests/build.
- **Actual results:** Targeted JWT/security tests: 6 passed, 0 failed, 0 errors, 0 skipped. Full backend `clean verify`: 71 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS. Frontend: 9 passed, 0 failed, 0 errors, 0 skipped; `npm run build` passed with a non-failing large-chunk advisory. Maven ran with a temporary Java 24 override because JDK 27 is unavailable in this environment; the project Java version remains 27.
- **Remaining limitations:** The app has one configured account and no user registration, refresh-token flow, persistent user store, or role-based endpoint policies. Re-run the backend suite under Java 27 before release. The skipped test is the opt-in live SeaweedFS integration test.

