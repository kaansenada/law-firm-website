# Skill: Contract-first with OpenAPI

## The rule
`contracts/public-bff.yaml` is written **before** code. The backend implements it and the
frontend generates types from it. Only the backend-bff agent edits it.

## Conventions
- OpenAPI 3.1. All paths start with `/api/v1`.
- Property names are camelCase; schema names are PascalCase nouns (`ContactRequest`, `Review`).
- Nullable fields use `type: [string, 'null']`. Never leave a field out instead of sending `null`.
- Errors use `application/problem+json` (RFC 9457).
- Every endpoint has an `operationId`, a `summary`, and an example for its main response.

## Breaking vs. non-breaking
| Change | Breaking? |
|---|---|
| Add an optional response field | No |
| Add a new endpoint | No |
| Add a required request field | **Yes** |
| Rename or remove a field | **Yes** |
| Change a type or narrow an enum | **Yes** |

A breaking change needs an ADR and a coordinated release of backend and frontend.
After `/api/v1` is public, it needs a new version path instead.

## Frontend types
`npx openapi-typescript ../../contracts/public-bff.yaml -o src/lib/api/schema.d.ts`
The generated file is never edited by hand.
