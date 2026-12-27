# Prompt: New endpoint (backend-bff)

Copy this, fill in the blanks, and give it to the backend-bff agent.

---
**Backend and endpoint:** `<public-bff or contact-service>`, `<METHOD> <path>`
**Why the frontend needs it:** <one sentence in visitor terms>
**Request:** <fields, or "none">
**Response:** <fields>
**Failure behaviour:** <what the visitor should see when something goes wrong>

Steps:
1. Run `.github/hooks/contract-change-check.md`.
2. Add the endpoint and its schemas to that backend's file in `contracts/`.
3. Create the Java `record` DTOs in the feature package. Field names must match the contract.
4. Implement controller → service → client/repository. Keep the controller thin.
5. Map errors to `ProblemDetail` responses as the contract says.
6. Write tests:
   - a unit test for the service, covering the happy path and each failure case,
   - a contract test checking that responses match the OpenAPI schema.
7. Run `.github/hooks/pre-commit-check.md`.
8. Write a handoff note (`.github/hooks/post-task-handoff.md`).
