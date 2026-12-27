# Law Firm Website

A Turkish law firm website with two frontends, each with its own Spring Boot Backend-for-Frontend (BFF): the public
Astro site and a React inbox where the office reads the contact form messages. An internal contact service with MongoDB
owns the messages.
It is also a learning project in contract-first, multi-agent development.

**Status:** complete for local use. It is a learning and portfolio project and is not published.

## Features
- **Contact form API:** validation, honeypot, per-IP rate limiting and email notification. Requests are stored
  before the mail is sent, so a mail outage loses nothing.
- **Privacy (KVKK):** requests are deleted automatically after the retention period, and logs hold no personal data.
- **Google reviews API:** a cached Google Places client that degrades gracefully when Google is unavailable.
- **Office API:** address, map embed and directions data from validated configuration.
- **Staff inbox:** login with a session, CSRF protection and a limit on attempts; message list with previews; messages marked
  as answered.
- **Contract-first:** requests and responses are tested against the OpenAPI contract.

## Architecture
```
Visitor -> public-web (Astro) -> public-bff -> contact-service -> MongoDB
                                    |              ^           -> SMTP server
                                    |              |
                                    |          staff-bff <- staff-web (React) <- Office
                                    -> Google Places API
```
The public BFF can submit a contact request but never read one; only the staff BFF can read, for a logged-in user.
Neither has database or mail access. The contact service is not reachable from the browser: compose publishes no port
for it, and every call needs the secret token of a BFF.

**Stack:** Java 21, Spring Boot 4, Spring Security, Astro 7, React 19, Vite, TypeScript, MongoDB 8, Caffeine, Bucket4j, JUnit 5, Mockito, Testcontainers, WireMock, Docker Compose

## Quick start
Docker is the only requirement for running the backend.

```bash
cp infra/compose/.env.example infra/compose/.env
# WHY: before starting, set both tokens (see "Service tokens" below) and the staff account in infra/compose/.env.
docker compose -f infra/compose/compose.yaml --profile mail up --build
```

Then open <http://localhost:8080/api/v1/office>. The office data in `.env.example` is fictional.
Contact form notifications go to the local Mailpit inbox at <http://localhost:8025>. Without
`--profile mail` Mailpit does not start, so with the `.env.example` settings every notification fails.

The staff BFF listens on <http://localhost:8081> and needs `STAFF_USERNAME` and `STAFF_PASSWORD_HASH`;
[`apps/staff-bff/README.md`](apps/staff-bff/README.md) shows how to make the hash. While either is empty it keeps
restarting with a message naming it, and the public site is not affected.

### Service tokens

Each BFF proves who it is to the contact service with its own secret: `CONTACT_SERVICE_PUBLIC_TOKEN` and
`CONTACT_SERVICE_STAFF_TOKEN`. Both need at least 32 characters and must differ: the contact service and the BFFs
refuse to start otherwise. Run one of these twice and put each result in `infra/compose/.env`:

```bash
# Git Bash, Linux, macOS
openssl rand -hex 32
```

```powershell
# PowerShell
$bytes = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes); -join ($bytes | ForEach-Object { $_.ToString('x2') })
```

A variable set in your shell wins over the same one in `.env`.

### Tests

JDK 21 on `JAVA_HOME`; the MongoDB tests also need Docker:

```bash
./mvnw verify
```

- Tests run under the `tr_TR` locale (Surefire `argLine`), so Turkish-I bugs fail the build.
- Tests tagged `mongo` (in `services/contact-service`) start MongoDB 8 with Testcontainers and run the real
  `init.js`. Without Docker they **fail**, so a skipped test cannot look like a pass. To leave them out on purpose:
  `./mvnw verify -DexcludedGroups=mongo`.

### Container image (`infra/compose/java-app.Dockerfile`)

- One Dockerfile builds every backend; the `MODULE` build argument names it, for example `apps/public-bff`.
- The build stage uses the official Maven image instead of `./mvnw`, so the build does not depend
  on curl or wget in the base image. Keep its Maven/JDK line in step with `.mvn/wrapper`.
- The build context is the repo root. The root `.dockerignore` is an allow-list, and Maven needs every module's pom:
  a new Java module must be added to both (`check-habits.mjs` checks it).
- The image build skips tests, because they need Docker for Testcontainers.
- The runtime does not force the Turkish locale: the code must be locale-safe on any host.

### Frontends

With the backend running, start the public site and open <http://localhost:4321>:

```bash
cd apps/public-web
npm ci
npm run dev
```

The staff inbox starts the same way in `apps/staff-web`, on <http://localhost:4322>
([`apps/staff-web/README.md`](apps/staff-web/README.md)).

Endpoints, design decisions and configuration rules are in [`apps/public-bff/README.md`](apps/public-bff/README.md),
[`apps/staff-bff/README.md`](apps/staff-bff/README.md)
and [`services/contact-service/README.md`](services/contact-service/README.md).

## AI assistance
This project is built with AI assistance (Claude Code). The agent rules are in `.github/` and `.claude/`,
and the architecture decisions are in `docs/adr/`.

## Layout
```
apps/public-web/ Astro + React islands
apps/public-bff/ Spring Boot BFF of the public site
apps/staff-web/  React + Vite staff inbox
apps/staff-bff/  Spring Boot BFF of the staff inbox
services/        Internal backends (contact-service: messages, privacy notices, retention, email)
libs/            Java code shared by backends (web-support)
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
- Node.js 22.23.4 or newer (for the frontends)
- Docker

## Environment variables
Copy `infra/compose/.env.example` to `infra/compose/.env` and fill it in. Never commit `.env`.

| Variable | Used by | Secret |
|---|---|---|
| `GOOGLE_PLACES_API_KEY` | public-bff | yes |
| `GOOGLE_PLACE_ID` (reviews, and the office map and directions) | public-bff | no |
| `OFFICE_NAME`, `OFFICE_ADDRESS` (required: the BFF won't start without them) | public-bff | no |
| `OFFICE_PHONE`, `OFFICE_MAP_QUERY` | public-bff | no |
| `OFFICE_OPENING_HOURS` (for example `Mo-Fr 09:00-18:00;Sa 10:00-13:00;Su closed`) | public-bff | no |
| `OFFICE_LATITUDE`, `OFFICE_LONGITUDE` (set both or neither) | public-bff | no |
| `GOOGLE_PLACES_LANGUAGE` (`tr`) | public-bff | no |
| `GOOGLE_PLACES_TIMEOUT_MS` (`3000`) | public-bff | no |
| `REVIEWS_ENABLED` (`false` until the firm approves) | public-bff | no |
| `REVIEWS_SAMPLE_DATA` (`false`; local demo only) | public-bff | no |
| `REVIEWS_CACHE_TTL` (`PT30M`) | public-bff | no |
| `GOOGLE_MAPS_EMBED_API_KEY` | public-bff → `embedUrl` | public, referrer-restricted |
| `MONGODB_URI` | contact-service | yes |
| `PRIVACY_NOTICE_CURRENT_VERSION` (`2026-12`) | contact-service | no |
| `CONTACT_RETENTION_DAYS` (`365`) | contact-service, Mongo TTL | no |
| `CONTACT_RATE_LIMIT` (`5/10m`) | public-bff | no |
| `TRUSTED_PROXIES` (`127.0.0.0/8,::1/128`) | public-bff, staff-bff | no |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | contact-service | password |
| `MAIL_FROM` (required when `CONTACT_NOTIFY_TO` is set) | contact-service | no |
| `CONTACT_NOTIFY_TO` | contact-service | no |
| `CONTACT_NOTIFICATION_RETRY_INTERVAL` (`PT5M`) | contact-service | no |
| `CORS_ALLOWED_ORIGINS` | public-bff | no |
| `MAIL_STARTTLS_REQUIRED` (`true`; `false` in local compose, for Mailpit) | contact-service | no |
| `CONTACT_SERVICE_PUBLIC_TOKEN` | public-bff, contact-service | yes |
| `CONTACT_SERVICE_STAFF_TOKEN` | staff-bff, contact-service | yes |
| `CONTACT_SERVICE_URL` (`http://localhost:8082`; compose sets it itself) | public-bff, staff-bff | no |
| `STAFF_USERNAME` (required by the staff BFF) | staff-bff | no |
| `STAFF_PASSWORD_HASH` (required by the staff BFF; bcrypt, in single quotes) | staff-bff | yes |
| `STAFF_LOGIN_RATE_LIMIT` (`5/10m`) | staff-bff | no |

Compose gives each app only the variables it uses (`infra/compose/compose.yaml`): a new one must be listed there.

The public site has its own variables, described in `apps/public-web/.env.example`.
