# ADR 0001: Tech stack

**Status:** ACCEPTED (2026-12-21)

## Context
The site is content-heavy: practice areas, articles and lawyer profiles. It has a little
interactivity: the contact form and the reviews. SEO and trust matter most. It is also a
learning project, so each choice should teach a clear concept.

## Decision

| Area | Choice | Why |
|---|---|---|
| BFF | Java 21 + Spring Boot, built with **Maven** | LTS Java; records for DTOs; built-in ProblemDetail. Maven because most Spring learning material uses it. Pinned to Boot 4.2.1 at scaffold time; see ADR 0003. |
| Frontend | **Astro + React islands** + TypeScript | Static HTML for SEO and speed; React only for the contact form and reviews |
| Articles | Astro content collections (Markdown in git) | No CMS needed at first |
| Database | **MongoDB** | The owner's choice. A TTL index enforces KVKK retention automatically. |
| Reviews cache | Caffeine (in memory) | Google content must not be stored permanently |
| Rate limiting | Bucket4j (in memory) | Simple token-bucket model, no IP addresses stored |
| Email | Spring Mail over SMTP | Notifies the firm about each request |
| Contract | OpenAPI 3.1 + `openapi-typescript` | Contract-first workflow |
| Local dev | Docker Compose in `infra/compose/` | One command runs MongoDB and the BFF |

## Local tools (installed and checked 2026-12-21)
- JDK: Eclipse Temurin **21.0.13** (LTS), set as `JAVA_HOME` and first on PATH.
- Node.js **26.15.1** (LTS), npm 11.21.3.
- Maven 3.9.9, which runs on JDK 21. Docker is also installed.
- The machine locale is `tr_TR`, so mind the Turkish-I rule in `.github/skills/java-spring-bff.md`.

## Still open
1. Will the firm allow a reviews section? Until it does, the section stays behind a flag and is off.
2. Hosting location (KVKK cross-border transfer).
3. Who edits the articles: Markdown in git, or the lawyers through a CMS?
