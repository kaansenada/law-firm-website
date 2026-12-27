# Hook: Before editing a file in `contracts/` (backend-bff)

- [ ] I am the backend-bff agent. No other agent edits the contract.
- [ ] I have classified the change with the table in `skills/openapi-contract-first.md`.
- [ ] If it is **breaking**, an ADR exists and the coordinator has agreed to the change.
- [ ] New schemas have examples, and every new endpoint has an `operationId`.
- [ ] Error responses use `application/problem+json`.
- [ ] No field exposes raw Google data, internal IDs or personal data that the UI does not need.
- [ ] After editing, the file still parses (`npx @redocly/cli lint contracts/public-bff.yaml`).
