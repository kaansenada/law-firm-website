# Skill: Contract-first with OpenAPI

## The rule
Each backend has one file in `contracts/`, written **before** code. The backend implements it. A frontend generates
types from its own BFF's file only, and never uses `contact-service.yaml`. Only the backend-bff agent edits contracts.

## Conventions
- OpenAPI 3.1. BFF paths start with `/api/v1`; internal services have no prefix.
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
`npm run gen:api` in the site's folder; each site generates from the contract of its own BFF.
The generated file is never edited by hand.
