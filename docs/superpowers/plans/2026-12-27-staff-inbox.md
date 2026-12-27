# Staff inbox plan (step 3 of 3)

**Goal:** the office logs in at `localhost:4322`, reads the messages from the contact form and marks them answered.
The public site, its API and the contact service's API do not change.

**Spec:** `docs/superpowers/specs/2026-12-27-staff-inbox-and-two-bffs-design.md`, section "Step 3". It is binding; this plan only
settles what it leaves open.

**Owners:** `backend-bff` does tasks 1–6, `frontend` 7–9, the coordinator 10–11.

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

## Tasks
Small tasks, done one at a time. Each has one owner and one commit, builds and passes on its own, and is reported before the next one starts.

| # | Owner | Task | Done when |
|---|---|---|---|
| 1 | backend-bff | Open issues: the token strength rule moves to `libs/web-support`; `check-habits.mjs` compares every notice version in each contract | A changed version makes the check fail |
| 2 | backend-bff | `contracts/staff-bff.yaml` with examples | Lint has 0 errors |
| 3 | backend-bff | The rate limiter, its setting and the shared part of the contact-service client move to `libs/web-support`, with their tests | The public BFF behaves as before and gains no dependency |
| 4a | backend-bff | `apps/staff-bff` starts: module, settings with startup checks, everything closed by default, `GET /session` with the CSRF cookie | It refuses to start with bad settings; every other path gives 401 |
| 4b | backend-bff | Login, logout and the login limit | Login works in tests in the real order: `GET /session`, then login |
| 5 | backend-bff | List, message and status calls | Real answers match both contracts; service failures give 502 |
| 6 | backend-bff | Compose, `.env.example`, page size as a linked value, READMEs with a hash command that keeps the password out of the shell history | The container starts with only its own settings |
| 7 | frontend | `apps/staff-web` starts: Vite, types from the contract, login and logout, CI job, `launch.json`, `check-habits.mjs`. Also corrects the comment in `apps/public-web/src/lib/kvkk/notice.ts:1` | Login works in the browser |
| 8 | frontend | Message list: tabs, paging, empty and error states | Checked at 375 px and 1440 px |
| 9 | frontend | Message page: links, status change, deleted message, expired session | Checked at 375 px and 1440 px |
| 10 | coordinator | ADR 0006, `.github/` rules, root README | Rules name both sites and both contracts |
| 11 | coordinator | Real-stack test, business analyst review, code review | "Done when" below holds |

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
