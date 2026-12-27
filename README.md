# Law Firm Website

A Turkish law firm website: an Astro site and its Spring Boot Backend-for-Frontend (BFF) with MongoDB.
It is also a learning project in contract-first, multi-agent development.

**Status:** the public site and its BFF are complete. A staff inbox with its own BFF is planned.

## Features
- **Contact form API:** validation, honeypot, per-IP rate limiting and email notification. Requests are stored
  before the mail is sent, so a mail outage loses nothing.
- **Privacy (KVKK):** requests are deleted automatically after the retention period, and logs hold no personal data.
- **Google reviews API:** a cached Google Places client that degrades gracefully when Google is unavailable.
- **Office API:** address, map embed and directions data from validated configuration.
- **Contract-first:** requests and responses are tested against the OpenAPI contract.

## Architecture
```
Browser -> public-web (Astro) -> public-bff (Spring Boot) -> MongoDB
                                                          -> Google Places API
                                                          -> SMTP server
```

**Stack:** Java 21, Spring Boot 4, Astro 7, React 19, TypeScript, MongoDB 8, Caffeine, Bucket4j, JUnit 5, Mockito, Testcontainers, WireMock, Docker Compose

## Quick start
Docker is the only requirement for running the backend.

```bash
cp infra/compose/.env.example infra/compose/.env
docker compose -f infra/compose/compose.yaml --profile mail up --build
```

Then open <http://localhost:8080/api/v1/office>. The office data in `.env.example` is fictional.
Contact form notifications go to the local Mailpit inbox at <http://localhost:8025>. Without
`--profile mail` Mailpit does not start, so with the `.env.example` settings every notification fails.

Run the tests (JDK 21; the MongoDB tests also need Docker):

```bash
./mvnw verify
```

With the backend running, start the site and open <http://localhost:4321>:

```bash
cd apps/public-web
npm ci
npm run dev
```

Endpoints, design decisions and configuration rules are in [`apps/public-bff/README.md`](apps/public-bff/README.md).

## AI assistance
This project is built with AI assistance (Claude Code). The agent rules are in `.github/` and `.claude/`,
and the architecture decisions are in `docs/adr/`.

## Layout
```
apps/public-web/ Astro + React islands
apps/public-bff/ Spring Boot BFF of the public site
contracts/       OpenAPI contracts, the single source of truth for each API
pom.xml, mvnw    Parent Maven build for all Java modules
infra/compose/   Docker Compose for local development
docs/adr/        Architecture decisions
docs/reviews/    Business-analyst screen reviews
.github/         AI agents, prompts, skills, hooks (start with .github/README.md)
scripts/         Repo-wide checks (`check-habits.mjs`, push hook test)
.claude/         Enforcement of those rules for Claude Code
```

## Development prerequisites
- JDK 21, Maven 3.9+
- Node.js 22.23.4 or newer (for the frontend)
- Docker

## Environment variables
Copy `infra/compose/.env.example` to `infra/compose/.env` and fill it in. Never commit `.env`.

| Variable | Used by | Secret |
|---|---|---|
| `GOOGLE_PLACES_API_KEY` | BFF | yes |
| `GOOGLE_PLACE_ID` (reviews, and the office map and directions) | BFF | no |
| `OFFICE_NAME`, `OFFICE_ADDRESS` (required: the BFF won't start without them) | BFF | no |
| `OFFICE_PHONE`, `OFFICE_MAP_QUERY` | BFF | no |
| `OFFICE_OPENING_HOURS` (for example `Mo-Fr 09:00-18:00;Sa 10:00-13:00;Su closed`) | BFF | no |
| `OFFICE_LATITUDE`, `OFFICE_LONGITUDE` (set both or neither) | BFF | no |
| `GOOGLE_PLACES_LANGUAGE` (`tr`) | BFF | no |
| `GOOGLE_PLACES_TIMEOUT_MS` (`3000`) | BFF | no |
| `REVIEWS_ENABLED` (`false` until the firm approves) | BFF | no |
| `REVIEWS_SAMPLE_DATA` (`false`; local demo only) | BFF | no |
| `REVIEWS_CACHE_TTL` (`PT30M`) | BFF | no |
| `GOOGLE_MAPS_EMBED_API_KEY` | BFF → `embedUrl` | public, referrer-restricted |
| `MONGODB_URI` | BFF | yes |
| `PRIVACY_NOTICE_CURRENT_VERSION` (`2026-12`) | BFF | no |
| `CONTACT_RETENTION_DAYS` (`365`) | BFF, Mongo TTL | no |
| `CONTACT_RATE_LIMIT` (`5/10m`) | BFF | no |
| `TRUSTED_PROXIES` (`127.0.0.0/8,::1/128`) | BFF | no |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | BFF | password |
| `MAIL_FROM` (required when `CONTACT_NOTIFY_TO` is set) | BFF | no |
| `CONTACT_NOTIFY_TO` | BFF | no |
| `CONTACT_NOTIFICATION_RETRY_INTERVAL` (`PT5M`) | BFF | no |
| `CORS_ALLOWED_ORIGINS` | BFF | no |
| `MAIL_STARTTLS_REQUIRED` (`true`; `false` in local compose, for Mailpit) | BFF | no |

The frontend has its own variables, described in `apps/public-web/.env.example`.
