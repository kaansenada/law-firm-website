# Staff inbox and a second BFF: design

Approved by the user on 2026-12-27.

## Intent
The project uses the BFF pattern but has one frontend, so the BFF is really a normal backend. A second frontend with a
different user, different data and different security makes the pattern real. The second frontend is an inbox where the
office reads the messages sent through the contact form. Today those messages are stored and emailed, but no screen shows them.

This is a learning and portfolio project. For an office this small, three backends are more than the features need.
Showing the pattern properly is the reason for the extra cost.

**Goals**
- Each frontend has its own BFF, and each BFF returns only what its frontend shows.
- The public side can submit a message and can never read one.
- Someone opening the repo understands the structure from the folder names.
- The public site and its API behave the same as before.

**Not included:** replying from the app, case management, several staff accounts or roles, password reset, search, deleting
messages by hand, live updates, going live.

**It would be a failure if** the staff BFF only forwarded calls, a BFF reached the database directly, the public site changed for
visitors, or a working password were committed.

## Approaches

| Decision | Options | Choice |
|---|---|---|
| Second frontend | staff inbox; visitor mobile app (its BFF would nearly copy the first); client portal (much bigger) | **Staff inbox** (user) |
| Folders | `apps/` + `services/`; by audience (`public/`, `staff/`; less common); all at the top level (crowded) | **`apps/` + `services/`** (user) |
| Backends | two BFFs + a contact service; two BFFs sharing one database (cheaper, but both depend on its structure); one BFF for both (a shared API, not a BFF) | **Two BFFs + a contact service** (user) |
| Staff frontend | React + Vite single-page app; a second Astro site (built for static, public pages, which an inbox is not) | **React + Vite** (my call) |
| Login | one account from configuration; accounts in a database; an identity provider such as Keycloak | **One account from configuration**, shared by the office (user; separate accounts could follow later) |

## Target structure

```
apps/
  public-web/        today's frontend/
  public-bff/        today's bff-java/, without message storage, privacy notices and email
  staff-web/         new
  staff-bff/         new
services/
  contact-service/   messages, privacy notice records, retention, email
libs/
  web-support/       Java code used by more than one backend
contracts/
  public-bff.yaml    today's openapi.yaml
  staff-bff.yaml
  contact-service.yaml
infra/  docs/  scripts/
pom.xml  mvnw        parent build for all Java modules
```

```
public-web → public-bff ─┐
                         ├→ contact-service → MongoDB, SMTP
staff-web  → staff-bff ──┘
```

| App | Local port | Reachable from the browser |
|---|---|---|
| public-web / public-bff | 4321 / 8080 (unchanged) | yes |
| staff-web / staff-bff | 4322 / 8081 | yes |
| contact-service | 8082 | no: compose does not publish the port |

## Step 1: move the folders
No behaviour changes. Moves use `git mv`, so file history is kept.

- **First:** commit the pending edits in `CLAUDE.md`, `.claude/agents/` and `.github/agents/`, because this step edits the same files.
- `frontend/` → `apps/public-web/`, `bff-java/` → `apps/public-bff/`, `contracts/openapi.yaml` → `contracts/public-bff.yaml`.
- The Java package becomes `tr.av.lawfirm.publicbff` (`public` is a reserved word in Java). The Maven artifact, application
  name and compose service become `public-bff`. Environment variable names stay the same, so the local `.env` keeps working.
- A parent `pom.xml` at the root holds the Spring Boot version, the shared dependency versions and the Checkstyle setup.
  The Maven wrapper moves to the root. The Checkstyle path must work from any module depth.
- The Docker build context becomes the repo root. A root `.dockerignore` keeps `.env` files, frontends, `docs/` and build output out of it.
- About 30 tracked files mention the old paths. Update CI, `.gitignore`, `scripts/check-habits.mjs`, `.claude/launch.json`, agent
  and skill files, READMEs, and paths inside code and tests. Dated specs, plans and BA reports stay as they were written.
  The local, git-ignored `docs/durum.md` is updated too.
- **Agent ownership:** `frontend` owns `apps/*-web/`. `backend-bff` owns `apps/*-bff/`, `services/`, `libs/`, `contracts/`,
  `infra/compose/` and the root Maven files. The agents keep their names.
- The compose project and volume names do not change, so stored messages survive. The old `bff` container is removed with
  `--remove-orphans`, and the local override file for sample reviews must use the new service name.
- ADR 0005 records the folder layout.

**Done when** the same number of backend and frontend tests pass as before the move, the compose stack starts, a form submit works,
CI is green, and a search for the old paths finds only dated documents.

## Step 2: move messages into the contact service
The public contract does not change, and neither does anything a visitor sees.

**Who does what**

| public-bff keeps | contact-service takes |
|---|---|
| Honeypot, rate limit, client IP handling, CORS | Storage, indexes and the retention check at startup |
| Visitor validation with Turkish messages | Privacy notice records and the current-version check |
| Office and reviews | Email notification and its retry |

The public BFF then has no database or mail dependency.

**Contact service API** (`contracts/contact-service.yaml`)

| Call | Result | Allowed caller |
|---|---|---|
| `POST /contact-requests` | 201 with the id; 400; 409 for an outdated notice version | public-bff |
| `GET /contact-requests?status=&page=` | one page of 20, newest first, with the total for that status; the status is required | staff-bff |
| `GET /contact-requests/{id}` | the message; 404 | staff-bff |
| `PUT /contact-requests/{id}/status` | 204; 404 | staff-bff |

- **Callers are identified by a secret token, one per BFF.** A missing or unknown token gets 401, and a known token on the wrong
  call gets 403. So even a compromised public BFF cannot read messages. The service refuses to start when a token is missing or
  both are equal, and compares tokens in constant time.
- **Validation happens twice on purpose:** the BFF's rules are its promise to visitors, and the service's rules protect the stored data.
  `check-habits.mjs` compares the field limits in the two contracts so they cannot drift apart.
- **Service answers seen by the visitor:** 201 → 202, 409 → 409 with today's text. Anything else, including a timeout or an
  unexpected 400, 401 or 403, → today's generic 500. The BFF logs the status or exception type only, never the body.
- **Timeouts:** 1 s to connect and 5 s to read, below the site's own 15 s limit. The BFF never retries a submit, because the
  message may already be stored.
- A status change writes only that field, so it cannot collide with the email retry.
- **Shared code goes to `libs/web-support`** when a second backend needs it: the error handler, text helpers, clock, exception type
  names and, in step 3, the rate limiter. The library must not pull mail or MongoDB into the BFFs, so the mail-specific part of
  the exception helper stays in the contact service. Business rules never go into the library.
- **Compose gives each app only its own settings.** Today the BFF receives the whole `.env`. `infra/compose/.env` stays the single
  source, but the public BFF no longer receives the MongoDB address, mail credentials or the staff token.
- The local `.env` needs the two new tokens before the stack starts. The README gives a command that generates them.
- ADR 0006 records the two BFFs and the contact service, and replaces the "serves this site only" point of ADR 0004.

**Done when** the existing public contract tests pass unchanged except for their setup, existing storage and mail tests pass in the
new service, a real submit through the site is stored and reaches Mailpit, and stopping the service gives the visitor today's error message.

## Step 3: the staff BFF and inbox

**Screens** (Turkish; computer first, and usable at 375 px)

```
┌ Mesajlar ───────────────────────────── Çıkış ┐   ┌ ← Mesajlar ──────────────────────────────┐
│ [Yeni (3)]  [Yanıtlandı]                      │   │ Örnek Kişi            27 Aralık 2026 14:05│
│ Örnek Kişi              27 Aralık 2026 14:05  │   │ [E-posta gönder]  [Ara]                   │
│   Kira sözleşmesi hakkında görüşmek…          │   │ Kira sözleşmesi hakkında görüşmek         │
│ Deneme Kişi             26 Aralık 2026 10:30  │   │ istiyorum.                                │
│   Randevu almak istiyorum…                    │   │                                           │
│                        ‹ Önceki   Sonraki ›   │   │ [Yanıtlandı olarak işaretle]              │
└───────────────────────────────────────────────┘   └───────────────────────────────────────────┘
```

- **Login:** username and password. A wrong username and a wrong password give the same message.
- **List:** opens on new messages. Each row has the name, time and the start of the message. An empty list says so.
- **Message:** full text shown as plain text, `mailto:` and `tel:` links (no call button without a phone number), and a button to mark
  it answered. An answered message can be set back to new, to undo a mistake.
- **Problems:** an expired session returns to login with a short explanation. A message already deleted by the retention rule
  says it no longer exists. Other failures show a message and a retry button.
- Web addresses contain only the message id, never personal data. The page asks search engines not to index it.

**Staff BFF API** (`contracts/staff-bff.yaml`, base path `/api/v1`)

| Call | Result |
|---|---|
| `POST /session` | 204 and a session cookie; 401; 429 |
| `GET /session` | 200 when logged in; 401 |
| `DELETE /session` | 204 |
| `GET /messages?status=&page=` | rows with id, name, time and a preview of at most 100 characters; the total |
| `GET /messages/{id}` | name, email, phone, message, time, status; 404 |
| `PUT /messages/{id}/status` | 204; 404 |

This is where the BFF earns its place: it holds the session, keeps the service token away from the browser, cuts messages down to
previews for the list, and leaves out internal fields such as the notice version and the email state. When the contact service fails,
it answers 502 with a generic problem.

**Security**
- The password is configured only as a bcrypt hash (`STAFF_USERNAME`, `STAFF_PASSWORD_HASH`). The BFF refuses to start when either is
  empty, and `.env.example` leaves both empty. The README explains how the user makes the hash, and that `$` in it needs single
  quotes in `.env`.
- Sessions live in memory: the cookie is `HttpOnly`, `Secure` and `SameSite=Strict`, the session id changes at login, and it ends after 30 minutes
  without use. A restart logs the user out. Everything except login needs a session.
- Requests that change something, including login, need a CSRF token.
- Five login attempts per 10 minutes per client address, using the shared rate limiter. No CORS: staff-web calls its BFF on its own address.
- All API answers are `no-store`. staff-web uses a strict content security policy and loads nothing from other sites.
- Logs record login success or failure, and message ids when a message is opened or its status changes. Never the attempted
  username, names, contact details or message text.
- Known local limit: browsers share `localhost` cookies across ports, so the staff cookie is also sent to the public site's port. The
  public BFF ignores it. Separate host names would solve this if the site were ever published.

**Personal data:** the inbox adds no new collected data and no longer retention. Demos and reviews use made-up messages sent through the
public form.

**Done when** the user can log in, read a message sent from the public form, mark it answered and see it change tabs, in the real stack.
CI builds and tests both frontends and all Java modules. The business analyst reviews the inbox as a lawyer would, using made-up messages.

## Tests that matter most
- The public token gets 403 on every read and status call.
- Every staff call except login gives 401 without a session, and a change without a CSRF token is refused.
- Contact service: list order, paging, status change while an email is pending, 404 for a deleted message.
- Both BFFs: the service being down, slow, or answering with an unexpected status.
- No log line contains a name, email address, phone number or message text.
- Each backend's real answers are checked against its contract, as today. Each BFF's calls are checked against `contact-service.yaml`.

## Working order
Each step is its own change, with a code review `PASS` and a push before the next one starts. In steps 2 and 3 the contract comes first,
then the backend, then the frontend. If step 3 is never built, the result after step 2 still works.

## Left to the builder
Class names, the staff-web router and styling (reuse the public site's colours and font), how the shared error format is referenced
from three contracts, and how tests start the contact service. New dependencies need a reason in the change description.
