# Staff inbox plan (step 3 of 3)

**Goal:** the office logs in at `localhost:4322`, reads the messages from the contact form and marks them answered.
The public site, its API and the contact service's API do not change.

**Spec:** `docs/superpowers/specs/2026-12-27-staff-inbox-and-two-bffs-design.md`, section "Step 3". It is binding; this plan only
settles what it leaves open.

**Owners:** `backend-bff` does parts 1–4, `frontend` part 5, the coordinator part 6. One commit per part, every commit building and passing.

## Decisions
| Topic | Decision |
|---|---|
| Login and session | `spring-boot-starter-security` (session, CSRF and bcrypt are not things to write by hand); JSON login, no form login or basic auth |
| Session cookie | `STAFF_SESSION`, path `/`, 30 minutes without use, kept in memory only |
| CSRF | Cookie `XSRF-TOKEN` (readable by the page, `Secure`, `SameSite=Strict`) and header `X-XSRF-TOKEN`. `GET /session` always sets the cookie, also with its 401, so the login page can get a token |
| Password hash | Accepts `$2a$`, `$2b$` and `$2y$`, cost 10 or more; anything else stops the start without printing the value |
| Login limit | `STAFF_LOGIN_RATE_LIMIT`, default `5/10m`; every attempt counts, also a successful one; 429 with `Retry-After` |
| List answer | `items`, `total` and `pageCount`. The selected tab shows its own total; the other tab shows no number, which saves a second call |
| Message id | Checked as 24 hex characters before it goes into the service's address; anything else is 404 |
| Service failures | Timeout, no connection, unreadable body or any unexpected status (400, 401, 403, 5xx) → 502 with a generic problem |
| Package, port | `tr.av.lawfirm.staffbff`, 8081; compose publishes it on 127.0.0.1 only |
| Site addresses | `/giris`, `/` (with `?durum=` and `?sayfa=`), `/mesajlar/{id}`; `react-router` handles them |
| Site look | Imports the public site's `tokens.css` and uses the same font package, so colours have one source |
| Content security policy | One value in the Vite config, sent as a header by `vite preview`; the dev server needs inline scripts and goes without it |

## Parts
1. **Open issues first:** the token strength rule moves to `libs/web-support`; `check-habits.mjs` compares every notice version in each contract.
2. **Contract:** `contracts/staff-bff.yaml`, with examples, linted.
3. **Shared code and staff BFF:** the rate limiter and its setting move to `libs/web-support` with their tests, as does what the two
   contact-service clients share. Then `apps/staff-bff` with its tests.
4. **Compose, checks, READMEs:** the staff BFF gets only its own settings; `.env.example` leaves the username and hash empty; the README shows
   how to make the hash without the password reaching the shell history; the page size is a linked value.
5. **`apps/staff-web`:** React and Vite, types generated from the contract, tests; CI job, `launch.json` and `check-habits.mjs` cover it.
   Also corrects the comment in `apps/public-web/src/lib/kvkk/notice.ts:1`.
6. **Coordinator:** ADR 0006, `.github/` rules, root README, real-stack test, business analyst review, code review.

## Review focus: what could go wrong unnoticed
1. Spring Security creates the CSRF token lazily, so the first login has no token and fails. Test the real order: `GET /session`, then login.
2. The CSRF token changes at login and logout. The site reads the cookie before every call and never keeps the value.
3. An unknown username answers faster than a wrong password. Run the bcrypt check in both cases.
4. A password longer than 72 bytes gives 401, not 500.
5. A new or unknown path is open by accident. Everything except `GET`/`POST /session` and the health check needs a session.
6. 401 and 403 come from filters, not controllers, and must still be problem JSON that matches the contract.
7. The service answers 401 (wrong token) and the staff BFF passes it on, which would log the user out. It must be 502.
8. The preview cuts an emoji in half. Cut at whole characters, at most 100.
9. Marking the last message on the last page leaves an empty page: the site goes to the last page that exists.
10. The phone number goes into `tel:` and the email into `mailto:`: encode them, so a message cannot add a subject, copy or other header.
11. Names, contact details, message text, the attempted username, the hash or the token in a log line, exception message, `toString()` or page title.
12. Two tabs or a slow answer: an old list answer must not replace a newer one.
13. The public BFF receives the staff settings, or the staff BFF the mail and MongoDB ones. Check `docker compose config` with
    `--env-file .env.example`; never print the real `.env`.

## Done when
The design's "Done when" for step 3 holds, `./mvnw verify`, both sites' tests and builds and `check-habits.mjs` pass, and no test was dropped
without a named replacement.
