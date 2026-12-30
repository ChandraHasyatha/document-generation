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

