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

