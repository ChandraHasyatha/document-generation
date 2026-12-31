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

## Entry 8 — Immutable template versions and document snapshots

- **Task:** Add immutable template versions, persist each document's selected template state, render queued work from that snapshot, and expose the captured version for historical retrieval.
- **AI-assisted implementation:** Added `DocTemplateVersion` and its repository, append-only version creation in the template service, a current version number on templates, JSON snapshots and version references on documents, worker snapshot rendering, and `GET /api/documents/{id}/template-version`. Added a MySQL backfill script under the existing Hibernate `ddl-auto=update` approach.
- **Design decisions:** Kept mutable current template fields and existing CRUD response behavior for compatibility while storing each version as a separate immutable row. Captured HTML, CSS, sample data, template type/name/version, and capture time in the document before publishing. New worker requests render only the snapshot. Documents with no snapshot retain a fallback to the existing template relation for compatibility; the migration script backfills old rows.
- **Testing performed:** Added version service coverage and expanded H2 integration/worker tests for initial version 1, version 2 after edit, unchanged version 1 content, document snapshot persistence, post-queue template edits, snapshot-based render, and historical retrieval. Ran the complete backend `clean verify` suite.
- **Actual results:** **74 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS**. The skipped test is the opt-in live SeaweedFS integration test. Maven used a temporary Java 24 override because JDK 27 was unavailable in the environment; Java remains set to 27 in the project.
- **Remaining limitations:** The MySQL migration script was not executed against a live database. It backfills existing documents from current template rows, so historical template content overwritten before migration cannot be recovered. Existing stored PDFs remain untouched. Full verification under JDK 27 is still required.

## Entry 9 — XHTML and placeholder validation

- **Task:** Validate XHTML and required Mustache data at template save, preview, document creation, and asynchronous rendering boundaries.
- **AI-assisted implementation:** Added a shared secure XML parser and Mustache-aware data validator. Wired it into template create/update, saved-template PDF preview, document creation before persistence/queueing, and worker rendering from the stored snapshot. Added readable structured validation responses and focused tests.
- **Design decisions:** Kept the existing renderer’s nested property and section rendering behavior; validation is a shared precondition. Optional values are declared in a renderer-compatible Mustache comment (`{{! optional: path }}`). The XML parser disallows DTDs and external entities. XHTML errors include parser line/column where available; response content contains no stack trace.
- **Testing performed:** Added tests for well-formed XHTML, malformed/unclosed markup, missing nested values, missing values within repeating items, missing repeat sections, and optional values. Main/test compilation succeeded under the available JDK 24 compatibility override. `TemplateValidationServiceTest`: 6 passed, 0 failed, 0 errors, 0 skipped. Structured exception handler test: 1 passed, 0 failed, 0 errors, 0 skipped. Attempted full backend verification with the normal fork and with `forkCount=0`; the test JVM terminated during Mockito self-attachment after an error opening a `javatool` pipe, so the complete suite has no verified aggregate result. `git diff --check` passed.
- **Remaining limitations:** The project supports saved-template preview, but does not currently provide a separate draft-preview endpoint. Optional declarations apply across the whole template. JDK 27 is unavailable here, and the full suite still needs a clean run in an environment where Mockito/Surefire can initialize its test JVM.

## Entry 10 — Responsive template editor and draft PDF preview

- **Task:** Improve the existing React template editor with a responsive HTML/CSS layout, JSON formatting/validation, and live PDF preview of unsaved edits.
- **AI-assisted implementation:** Added a responsive code-editor grid, immediate JSON object validation, JSON formatting, and a debounced PDF preview backed by a new authenticated draft endpoint. Preview requests contain only the current HTML, CSS, and parsed data. The backend calls shared XHTML/placeholder validation and existing renderer components without loading, saving, or versioning a template.
- **Design decisions:** Kept the existing create/edit/delete and saved-template preview flows. Used the existing Axios client so JWT bearer authentication continues to apply. Canceled superseded preview requests, revoked temporary PDF object URLs, and displayed loading/success/validation states. The endpoint returns PDF inline and does not change immutable template versioning or document snapshots.
- **Testing performed:** Added frontend tests for editor layout, JSON validation/formatting, debounce and unsaved values, PDF display, and backend validation errors. Added a backend service test for draft rendering and the no-template-persistence behavior. Frontend `npm test`: 15 passed, 0 failed; `npm run build`: passed with a non-failing chunk-size advisory. Backend main/test compilation succeeded under the available JDK 24 override. `DocumentGenerationServiceImplTest`: 2 passed, 0 failed, 0 errors, 0 skipped; Mockito printed a non-fatal self-attachment pipe warning. The full backend suite was not run.
- **Remaining limitations:** Responsive layout was asserted through the Mantine responsive grid configuration and editor structure, not a real-device browser test. Draft previews use mocked API responses in frontend tests; no live browser/API round trip was performed. Run the full backend suite with JDK 27 before release.

## Entry 11 — Draft preview ID route collision

- **Task:** Investigate the UI error `Invalid value for query parameter 'id'` and make draft preview independent of saved template IDs.
- **AI-assisted implementation:** Traced the editor request through `templatesApi.previewDraft` and the shared Axios client, then compared it with the Spring template mappings. Kept the POST body to `html`, `css`, and `data`; constrained the saved-template PDF route's ID path segment to numeric values. Added tests for the frontend route/body contract and backend draft route selection.
- **Design decision:** The existing saved preview path `/{id}/pdf` allowed `preview` to be considered as the ID segment. Numeric path matching preserves valid saved-preview URLs while reserving `/preview/pdf` for unsaved drafts. Both routes continue through existing authenticated controller/service flow; the draft flow does not access template repositories or versions.
- **Testing performed:** Frontend `npm test`: 16 passed, 0 failed. Frontend `npm run build`: passed with a non-blocking chunk-size advisory. Backend main/test compilation passed under the available JDK 24 override. `GlobalExceptionHandlerTemplateValidationTest`: 2 passed, 0 failed, 0 errors, 0 skipped. The added MockMvc draft route test did not complete because Mockito self-attachment could not open the environment's `javatool` pipe.
- **Remaining limitations:** No live end-to-end browser request was run. Rerun the MockMvc route test and full backend suite with Java 27 and working Mockito/Surefire process support.

## Entry 12 — Invoice and certificate presets with calculated totals

- **Task:** Add professional invoice and certificate starting templates and ensure invoice calculations are derived from source item data across preview and generation flows.
- **AI-assisted implementation:** Added editable HTML/CSS/sample-data presets to the new-template editor. Added `InvoiceDataCalculator` and connected its derived values to the existing shared validation/preparation path used by template sample checks, document creation, saved and draft preview, synchronous generation, and asynchronous rendering from the immutable snapshot. Added tests for monetary calculations and validation and end-to-end renderer-to-PDF checks for invoice and certificate examples.
- **Design decisions:** Kept invoice calculations in a separate reusable component. Quantity must be positive, unit price non-negative, the `items` array non-empty, and tax rate between 0 and 100. Each line amount is rounded to two decimals, then subtotal and tax are derived and rounded; currency outputs are kept as fixed two-decimal strings for reliable Mustache display. Calculated values are transient render data and do not rewrite submitted JSON or historical template snapshots. Certificate data uses the original validation/rendering path unchanged.
- **Correction:** The first full-suite attempt found Jackson output normalized a calculated `10.00` to `10.0`. Changed calculated currency fields to fixed-scale strings and reran the full suite successfully.
- **Testing performed:** Backend `clean verify` under Java 27.0.1.1: **92 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS**. The opt-in live SeaweedFS test was skipped. Frontend `npm test`: **18 passed, 0 failed** across 6 files. Frontend `npm run build`: **passed** with a non-blocking chunk-size warning. `git diff --check` passed.
- **Test environment detail:** Maven used a temporary project-local dependency cache because the shared Maven lock directory could not be opened. A temporary Mockito Java-agent argument was used to avoid the environment's `javatool` pipe attach failure, then removed; the project's checked-in Surefire configuration remains unchanged.
- **Remaining limitations:** Line totals are rounded before subtotal calculation. Live storage was outside this milestone and was not re-tested.

## Entry 13 — Verify immutable snapshot retrieval

- **Task:** Verify that a document remains tied to the template version captured at creation, including through `GET /api/documents/{id}/template-version` after the template is edited.
- **AI-assisted implementation:** Inspected the version entity/repository, snapshot DTO, document read service, controller mapping, and existing H2 integration coverage. Extended the integration flow to use the `Professional Invoice` name, create a document at version 1, update the template to version 2, and assert the authenticated historical endpoint still returns version 1's original HTML and CSS.
- **Testing performed:** Ran `DocumentCreationFlowIntegrationTest` with Java 27.0.1.1.
- **Actual results:** **1 passed, 0 failed, 0 errors, 0 skipped; BUILD SUCCESS**. The test uses H2 and does not mutate the live database.
- **Live verification limitation:** No local listener was present on ports 8080 or 3306, so live Document #3 data, the live Professional Invoice version rows, and a live GET response could not be inspected. No credentials were printed and no stored data was modified. This was not recorded as successful live verification.

## Entry 14 — Inclusive document history date filters

- **Task:** Add From Date and To Date filters to the document history page and support inclusive `createdAt` date-range filtering in `GET /api/documents`, combined with pagination, status, and template filters.
- **AI-assisted implementation:** Added optional `startDate` and `endDate` API parameters, service-level reversed-range validation, repository timestamp bounds, responsive frontend date fields, query-state integration, and backend/frontend coverage for inclusive dates and invalid ranges.
- **Design decisions:** The repository query uses `createdAt >= start-of-startDate` and `createdAt < start-of-day-after-endDate`, so all timestamps on both selected calendar dates are included without precision-dependent “end of day” calculations. Existing sort and pagination behavior are unchanged. The frontend avoids issuing a request while both dates form a reversed range and shows an inline validation message.
- **Testing performed and actual results:** Backend `clean verify`: **94 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS** under Java 27.0.1.1. The skipped test is the optional live SeaweedFS integration test. Frontend `npm test`: **20 passed, 0 failed** across 7 files. Frontend `npm run build`: **passed**, with Vite's non-failing large-chunk advisory. `git diff --check` passed.
- **Remaining limitations:** The date API uses the server/database local timestamp interpretation and does not accept a timezone or time-of-day.

## Entry 15 — JaCoCo coverage reports

- **Task:** Configure the existing Maven project to collect code coverage during tests and generate HTML/XML reports during `verify`, without setting a coverage threshold.
- **AI-assisted implementation:** Inspected the Maven parent, Java version, and Surefire configuration. Added JaCoCo Maven Plugin 0.8.16, enabled `prepare-agent`, and bound report generation to `verify` with both HTML and XML output at `target/site/jacoco`.
- **Design decisions:** Kept Java 27, Spring Boot 4.2.1, Surefire 3.6.1, and existing test JVM arguments. Used Surefire late `argLine` expansion so JaCoCo's agent is included with the existing JVM options. JaCoCo 0.8.16 documents official Java 27 support. No tests or dependencies were changed and no coverage check is enforced.
- **Testing performed and actual results:** Backend `clean verify` on Java 27.0.1.1: **94 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS**. The skipped test is the optional live SeaweedFS test. Both reports were confirmed present. Coverage measured **82.52% lines** and **56.39% branches**. `git diff --check` passed.
- **Test environment detail:** Used a temporary project-local Maven cache and temporary Mockito Java-agent addition to work around the inaccessible shared cache lock and Windows Mockito attach-pipe failure. Removed the temporary agent configuration and cache after verification.

## Entry 16 — Service-layer mutation testing

- **Task:** Configure PIT mutation testing for the Java 27 Spring Boot project, limit it to service-layer code and tests, produce an HTML report, and measure the actual mutation score without enforcement.
- **AI-assisted implementation:** Inspected the current Surefire and JaCoCo configuration plus service-layer test package. Added PIT Maven Plugin 1.31.1 and its JUnit 5 adapter 1.2.3, selected the service package for both target classes and tests, and configured HTML output under `target/pit-reports`.
- **Design decisions:** Restricting `targetClasses` to the service package keeps configuration, DTO, entity, and other packages out of the mutation set. JaCoCo settings and the existing Surefire version/arguments remain intact. No mutation threshold was configured.
- **Testing performed and actual results:** Ran PIT on Java 27.0.1.1. The HTML report confirms **317 generated mutations, 174 killed, 55% mutation coverage**, and **80% test strength (174/218)** across 13 service classes and 11 service test classes. PIT completed with `BUILD SUCCESS`. The existing JaCoCo report still indicates **82.52% line coverage**.
- **Test environment detail:** PIT 1.31.1 uses a local Unix-domain socket. The sandbox required a short temp path and a network-enabled command to fetch PIT artifacts, and the socket bind required elevated execution. These are environment execution details; no application credentials were used.

## Entry 17 — Improve service mutation coverage

- **Task:** Inspect PIT's service-layer HTML report, identify meaningful surviving and uncovered mutants, and add focused tests to reach at least 60% mutation coverage without changing production code or weakening existing tests.
- **AI-assisted implementation:** Inspected per-service PIT results and added tests around document read and download behavior, JWT token claims/expiration, template version lookup and recovery paths, and template service CRUD success paths. Existing assertions and integration tests were retained.
- **Design decisions:** The additional coverage is test-only. No production implementation, test configuration, JaCoCo settings, or PIT target scope was changed. Tests verify observable outcomes and boundary/error behavior to kill mutants with meaningful assertions.
- **Testing performed and actual results:** Java 27.0.1.1 `clean verify`: **111 tests, 110 passed, 0 failed, 0 errors, 1 skipped; BUILD SUCCESS**. PIT 1.31.1: **317 mutations generated, 202 killed, 64% mutation coverage**, and **80% test strength (202/251)** across 13 service classes. JaCoCo line coverage is **83.94% (941/1,121 lines)**. `git diff --check` passed.
- **Remaining limitation:** One optional live SeaweedFS integration test remains skipped in the normal suite; unit and H2 integration tests ran as part of `clean verify`.
- **Test environment detail:** PIT's local socket required a short temporary directory; Maven used a temporary project-local dependency cache because the shared cache lock was inaccessible. No application credentials were used.

## Entry 18 — Raise backend coverage from the existing JaCoCo report

- **Task:** Inspect every JaCoCo uncovered class/method, add meaningful tests while preserving production code and existing assertions, run Java 27 `clean verify`, regenerate HTML/XML reports, and rerun PIT.
- **AI-assisted implementation:** Reviewed report data across controllers, exception handling, validation, services, security, entities, storage, and PDF adapters. Added unit tests for success/failure responses, boundary inputs, JSON validation, entity lifecycle, filesystem/S3 behavior, invoice calculations, Mustache sections, worker transitions, and service edge cases. Existing integration tests remained in the suite.
- **Design decisions:** Changes were test-only. Java 27, Spring Boot 4.2.1, Surefire 3.6.1, JaCoCo 0.8.16, and PIT 1.31.1 configurations were retained. No test was removed and no existing assertion was weakened. The 100% line target was not reached and is not claimed.
- **Testing performed and actual results:** `clean verify` under Java 27.0.1.1: **165 tests, 164 passed, 0 failed, 0 errors, 1 skipped; BUILD SUCCESS**. JaCoCo: **98.75% line coverage (1,107/1,121)** and **88.55% branch coverage (402/454)**. PIT: **257/317 killed, 81% mutation coverage, 82% test strength (257/314); BUILD SUCCESS**. `git diff --check` passed.
- **Remaining uncovered source lines from the final XML report:** `LocalFileDocumentStorage.java` 38, 47–48, 56; `InvoiceDataCalculator.java` 97–98; `TemplateValidationService.java` 79, 99, 107–108, 149–150, 161, 228. They correspond to filesystem-provider-specific atomic/cleanup failures, an exceptional serialization failure for a generated JSON tree, and SAX/parser or low-level validation callback/error paths that normal supported inputs do not emit.
- **Test environment detail:** Maven used a temporary project-local cache and Mockito Java agent to work around the inaccessible shared Maven lock and JVM attach behavior. PIT used a short temporary directory for its local socket. No credentials or secrets were accessed.

## Entry 19 — Focused coverage for remaining defensive paths

- **Task:** Investigate the remaining JaCoCo lines in local filesystem storage, invoice serialization, and XHTML/placeholder validation; add meaningful deterministic tests; rerun Java 27 verification and PIT without changing production code.
- **AI-assisted implementation:** Added a mocked Jackson serialization-failure test to verify invoice preparation reports `InvalidTemplateDataException` with the original cause. Added test SAX providers to deterministically invoke the nonfatal SAX error callback and fail secure parser feature setup, verifying structured, readable validation errors. Existing tests for malformed XHTML, missing and nested placeholders, optional values, and local storage behavior were retained.
- **Design decisions:** Tests use the parser factory SPI only within a `try/finally` property override and restore the previous global setting. No production source, dependency, or durable build configuration changed. Filesystem-provider fault cases were not forced through brittle static mocking.
- **Testing performed and actual results:** Java 27.0.1.1 `clean verify`: **168 tests, 167 passed, 0 failed, 0 errors, 1 skipped; BUILD SUCCESS**. JaCoCo: **99.11% line coverage (1,111/1,121)** and **88.55% branch coverage (402/454)**, with HTML/XML reports regenerated. PIT: **259/317 killed, 82% mutation coverage, 82% test strength (259/315); BUILD SUCCESS**. `git diff --check` passed.
- **Remaining limitation:** The report still has 10 uncovered lines. Four in `LocalFileDocumentStorage` require an impossible generated-key traversal, unsupported atomic move, or nondeterministic cleanup error. Six in `TemplateValidationService` are throw/transfer lines that execute behavior but have no JaCoCo probe before control exits, plus a `Collectors.toMap` merge lambda made unreachable by the preceding `distinct()`. The 100% line target was not met and is not claimed.
- **Test environment detail:** C: had no free space; Maven and JVM temp files were routed to E:. Mockito’s Java agent was set for the process only. No secrets were accessed and nothing was committed or pushed.

## Entry 20 — Final JaCoCo investigation of storage and validation misses

- **Task:** Re-evaluate the remaining source lines against JaCoCo XML and public API behavior, assess deterministic filesystem fault injection, and rerun the full backend suite and PIT without weakening tests or changing production behavior.
- **AI-assisted implementation:** Strengthened public validation assertions for null/blank XHTML and structured missing-placeholder errors. Reviewed the generated-key containment check, atomic move and cleanup flow, and the validator's SAX/provider and placeholder paths. The earlier serializer and SAX callback tests remain in place.
- **Design decisions:** Did not use reflection, static mocking of JDK `Files` methods, or production changes solely for coverage. A fault-injectable filesystem abstraction does not exist here, while the storage adapter fixes its root through the default filesystem. Current public tests already exercise the missing HTML, parser failure, missing placeholder, optional comment, and missing nested property behavior.
- **Testing performed and actual results:** Java 27.0.1.1 `clean verify`: **168 tests, 167 passed, 0 failed, 0 errors, 1 skipped; BUILD SUCCESS**. JaCoCo: **99.11% line coverage (1,111/1,121)** and **88.55% branch coverage (402/454)**. PIT: **262/317 killed, 83% mutation coverage, 83% test strength (262/315); BUILD SUCCESS**. `git diff --check` passed.
- **Remaining limitation:** Ten JaCoCo lines remain: `LocalFileDocumentStorage.java` 38, 47–48, 56, and `TemplateValidationService.java` 79, 108, 149–150, 161, 228. The local guard is unreachable for its generated key; the file-move and cleanup exceptions need nondeterministic provider failures. Validation misses are throw or control-transfer lines that execute behavior without a JaCoCo probe before exit, plus a merge lambda made unreachable by `distinct()`. 100% coverage is not claimed.
- **Test environment detail:** C: was full, so this run used E: for JVM temp files and a process-only Mockito agent. Surefire, JaCoCo, and PIT configuration were restored after PIT invocation. No production code changed; no commit or push occurred.

## Entry 21 — Seed and benchmark 100,000 document metadata rows

- **Task:** Add a separate, repeatable performance dataset and verify document-history pagination, combined filters, and latency at 100,000 metadata records without generating PDFs or touching existing database data.
- **AI-assisted implementation:** Added a dedicated-database MySQL 8 seed script with four performance templates/versions and a unique seed key/sequence for additive reruns. Added history indexes in JPA metadata plus an idempotent manual migration. Added an opt-in H2 integration benchmark that inserts rows in JDBC batches and exercises the actual history controller with pagination and combined status/template/date filters.
- **Design decisions:** The seed script creates/uses `document_generation_perf`, uses `INSERT IGNORE` with a unique key, and performs no update/delete. Synthetic READY metadata includes object keys and sizes/pages but no PDF bytes or storage calls. The benchmark uses a disposable in-memory H2 database; its latency is explicitly not presented as MySQL or production latency. The MySQL script was not executed in this run.
- **Testing performed and actual results:** Opt-in performance/index test: **4 tests, 0 failures, 0 errors, 0 skipped**, with **100,000** rows seeded. MockMvc H2 timings: unfiltered page size 100 **60.839 ms average, 107.348 ms p95**; combined READY/template/date filter **38.853 ms average, 80.739 ms p95**. Full backend Java 27 `clean verify`: **170 total, 168 passed, 0 failed, 0 errors, 2 skipped**. Frontend: **20 tests passed**; production build passed with a non-blocking chunk advisory. JaCoCo/PIT configurations were preserved; current JaCoCo is **99.11% line and 88.55% branch**. `git diff --check` passed.
- **Remaining limitation:** Actual MySQL insert count and MySQL API timings still need a run against the dedicated database. H2 timings are in-process test measurements and should not be used as production SLOs.
- **Test environment detail:** JVM temporary files were directed to E: because C: had no free space. No credentials were printed, existing user records were not touched, and no commit or push occurred.


## Entry 22 — Read-only MySQL document-history benchmark

- **Task:** Add an opt-in MySQL-backed benchmark for the existing 100,000-row performance dataset, preserving the isolated H2 benchmark and ensuring the performance database is never modified.
- **AI-assisted implementation:** Inspected the document history API, repository query, entity indexes, H2 performance test, MySQL seed schema, and application configuration. Added `DocumentHistoryMySqlPerformanceTest` with a fixed `document_generation_perf` JDBC URL, an explicit active database assertion, `ddl-auto=none`, disabled schema generation, external process environment credentials, and disabled Rabbit listeners/admin startup. The test validates the existing dataset count and template/version relationships, checks expected indexes and EXPLAIN plans, then measures both requested history scenarios with five warm-ups and 30 samples each.
- **Design decisions:** Kept the H2 benchmark unchanged. The MySQL test is enabled only by `-Ddocument.performance.mysql=true`; its datasource cannot select the main `document_generation` database. It uses read-only SQL (`SELECT`, `SHOW INDEX`, and `EXPLAIN`) and GET requests only, and checks the dataset count remains unchanged after timing. Credentials were loaded from the existing `.env` into the benchmark process without printing or modifying the file. README, DAILY_LOG, and this entry record measured values and the MockMvc/network limitation.
- **Testing performed and actual results:** The opt-in MySQL test passed against MySQL **8.0.46** and confirmed `document_generation_perf`, exactly **100,000** seeded rows, valid template/version relationships, and EXPLAIN use of `idx_documents_created_at` and `idx_documents_status_template_created_at`. Unfiltered page size 100 measured **159.649 ms average / 221.484 ms p95**. READY + template + date filtered page size 100 measured **119.746 ms average / 318.543 ms p95**. Both scenarios used 5 warm-ups and 30 measured requests. Java 27 `clean verify`: **171 tests, 168 passed, 0 failures, 0 errors, 3 skipped; BUILD SUCCESS**. The skipped cases are the MySQL opt-in benchmark, existing H2 performance test, and live SeaweedFS integration test. Frontend tests: **20 passed**; production build passed with a non-blocking large-chunk advisory.
- **Remaining limitation:** The benchmark measures the first result page through MockMvc in-process; it does not include external HTTP network latency, concurrency, or deep-page behavior. No production latency claim is made. No commit or push was performed.

## Entry 23 — Java 27 runtime image correction

- **Task:** Fix the backend container startup failure in the root Dockerfile.
- **What went wrong:** The AI-authored runtime stage used `eclipse-temurin:27-jre`. The user inspected the image and found its `/opt/java/openjdk/lib/server/libjvm.so` was 0 bytes, while the matching JDK image contained a valid 28 MB library.
- **How it was identified:** The user compared the runtime library in the JRE and JDK images and reported the corrupted JRE file.
- **Correction made:** Changed only the runtime stage base image from `eclipse-temurin:27-jre` to `eclipse-temurin:27-jdk`; other Dockerfile instructions were preserved.
- **Verification:** The user verified the JDK image's valid library. The project was later reported running in Docker with document generation and PDF download working. A fresh Docker rebuild was not run in this shell because Docker API access was denied.
- **What I learned:** Validate the actual JVM contents of a newly released runtime image when the VM fails during startup; matching JDK and JRE tags do not guarantee the packaged runtime is sound.

## Entry 24 — Maven selected the wrong Java version

- **Task:** Run the backend tests for the Java 27 project.
- **What went wrong:** The AI invoked Maven without selecting the installed Java 27 JDK, so Maven used Java 24. Test compilation failed with `release version 27 not supported`.
- **How it was identified:** `mvnw -v` reported Java 24.0.2, and the compiler emitted the unsupported release error. The installed JDK 27 was found under `C:\Program Files\Java\jdk-27.0.1.1`.
- **Correction made:** Set `JAVA_HOME` and the process `PATH` to that JDK for the Maven invocation. No project Java version or compiler configuration was changed.
- **Verification:** Reran `DocumentGenerationWorkerTest` and `DocumentRepositoryTest` with Java 27.0.1.1: **22 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- **What I learned:** Verify `mvnw -v` before interpreting a Java release compilation error; the shell's default JDK may differ from the project target and from other installed JDKs.

## Entry 25 — Frontend host port mismatch

- **Task:** Align the Docker Compose frontend port with the running local setup.
- **What went wrong:** The AI-maintained Compose file hardcoded host port 3003 while `.env.example` and README instructions still specified 3001. The environment variable therefore could not configure the mapping, and the documented URL disagreed with the user-verified running URL.
- **How it was identified:** The user reported the frontend was running at `localhost:3003` and asked to reconcile Compose, `.env.example`, and README.
- **Correction made:** Changed the Compose mapping to use `${FRONTEND_HOST_PORT:-3003}:80`, set the example value to `FRONTEND_HOST_PORT=3003`, and updated both README references to the 3003 default.
- **Verification:** `docker compose --env-file .env.example config --quiet` passed, and the user-confirmed working default remains port 3003. No containers were started or stopped during the correction.
- **What I learned:** Keep the Compose mapping, example environment value, and documented access URL synchronized; configurable ports should be referenced by the service mapping itself.

## Entry 26 — RabbitMQ worker claim failure handling

- **Task:** Investigate and correct a failure path that could leave a document in `QUEUED` when worker processing failed around the database claim.
- **What went wrong:** The AI-authored worker called `claimForRendering()` and checked an unclaimed row before entering its processing `try/catch`. An exception on that path propagated to RabbitMQ without attempting to record `FAILED`, `lastError`, or `finishedAt`.
- **How it was identified:** Source tracing of `DocumentGenerationWorker.process()` against the queued document evidence showed the claim path was outside the failure handler. The available queue/log evidence did not prove this was the specific runtime cause for Document #1.
- **Correction made:** Moved claim and unclaimed-state handling under failure handling. Added `DocumentRepository.markClaimFailed`, conditional on `QUEUED` or `FAILED`; it cannot overwrite a row already in `RENDERING`. Preserved existing retry propagation and duplicate-delivery no-op behavior for `READY` and `RENDERING`.
- **Verification:** H2 repository tests verify the queued-to-failed transition and that a `RENDERING` row is unchanged. Worker tests verify claim exceptions, propagation, and preservation of status-update failures as suppressed exceptions. Targeted Java 27.0.1.1 run: **22 tests passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- **What I learned:** Failure handling must cover claim/state-check operations as well as rendering and storage, while conditional state transitions must avoid marking another worker's active claim as failed.
