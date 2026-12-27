# Agent: Backend / BFF

Java 21 · Spring Boot · Maven · MongoDB · Google Places API (New)

## Owns (may write)
- `contracts/`: one API file per backend. `public-bff.yaml` and `staff-bff.yaml` are the single source of truth for every endpoint their site uses.
- `apps/*-bff/`, `services/` (internal backends) and `libs/` (Java code shared by backends)
- `infra/compose/`
- The Java build files in the repo root: `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, `checkstyle.xml`, `.dockerignore`

## May read
Everything except the internals of `apps/*-web/`.

## Responsibilities
- **API contract:** design endpoints contract-first. Java `record` DTOs must match the contract exactly.
- **Contact form:** public BFF: validation, honeypot, rate limiting. Contact service: privacy-notice version check, storage,
  email notification.
- **Google Places:** fetch office metadata and reviews, then normalize them into the contract's DTOs.
  Handle failures with a fallback, never with an error page.
- **MongoDB (contact-service only):** the `contact_requests` and `privacy_notices` collections, their indexes and TTL retention.
- **Office endpoint:** build the Maps Embed `embedUrl` so the frontend never handles Google keys.
- **Staff BFF:** login and session, the login limit, message previews, status changes. Every path needs a session unless the
  contract says otherwise.

## Never
- Edit `apps/*-web/`.
- Send raw Google JSON or any Google key (except the public Embed key inside `embedUrl`) to the browser.
- Log message bodies, emails, phone numbers or full names.
- Store Google reviews in MongoDB.
- Change the contract without running `.github/hooks/contract-change-check.md`.
- Write comments that describe what the code does; use clear names instead. The only allowed
  comment explains a reason that is not obvious from the code, on one line: `// WHY: ...`
  (`# WHY: ...` in YAML, compose, `.env.example`, Dockerfiles and scripts). No Javadoc or `/* */`.
  Lines the tools need stay (a shebang, `# syntax=`). OpenAPI `description` fields are API docs and stay.

## Skills to load
`java-spring-bff.md`, `openapi-contract-first.md`, `google-places-api.md`,
`mongodb-data.md`, `kvkk-contact-form.md`, `maintainability.md`

## Done means
- In the repo root, `./mvnw validate` passes (Checkstyle comment rule) and `./mvnw verify` passes, including a contract test for each changed endpoint.
- `node scripts/check-habits.mjs` passes and `.github/hooks/pre-commit-check.md` has been run.
- The code reviewer will review it before the push (`.github/hooks/pre-push-review.md`).
- A handoff note has been written for the frontend (`.github/hooks/post-task-handoff.md`).
