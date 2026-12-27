# Contact service plan (step 2 of 3)

**Goal:** messages, privacy notice records, retention and email move from the public BFF to `services/contact-service`.
Visitors and `contracts/public-bff.yaml` notice nothing.

**Spec:** `docs/superpowers/specs/2026-12-27-staff-inbox-and-two-bffs-design.md`, section "Step 2". It is binding; this plan only
settles what it leaves open.

**Owners:** `backend-bff` does parts 1–5, one commit each, every commit building and passing. The coordinator does part 6.

## Decisions
| Topic | Decision |
|---|---|
| Token transport | `Authorization: Bearer <token>`; `CONTACT_SERVICE_PUBLIC_TOKEN` and `CONTACT_SERVICE_STAFF_TOKEN`, at least 32 characters each, empty in `.env.example` |
| Service address in the BFF | `CONTACT_SERVICE_URL`, default `http://localhost:8082`; compose sets `http://contact-service:8082` |
| Paths | No `/api/v1` prefix: exactly as in the design's table |
| `POST` body | The public fields without the honeypot `website` |
| Paging | `page` starts at 1; 20 rows; newest first, with the id as tie-breaker; rows carry the full message, because previews are the staff BFF's job |
| Read answers | Also carry the notice version and whether the email is pending; `Cache-Control: no-store` |
| Packages | `tr.av.lawfirm.contactservice`, `tr.av.lawfirm.websupport` |
| Image | One shared `infra/compose/java-app.Dockerfile` with a module build argument, instead of two near-identical files |

## Parts
1. **Small fixes from the last review:** `**/.env` and `**/*.env` as the last lines of `.dockerignore`.
2. **Contract:** `contracts/contact-service.yaml`, with examples, linted.
3. **Library and service:** move code with `git mv` where the file survives. Storage, notice, index, retry and mail tests move along and stay
   as strict. Add the read, status and token behaviour with tests.
4. **Public BFF:** replace storage with a client for the service; remove MongoDB and mail dependencies and settings. Its contract
   tests change only in setup.
5. **Compose, `check-habits.mjs`, READMEs:** each app gets only its own settings; the field limits in the two contracts are compared; all
   Java modules are checked. Split the BFF README, with each topic in one place only.
6. **Coordinator:** ADR 0006, the point in ADR 0004 it replaces, `.github/` rules, real-stack test, code review.

## Review focus: what could go wrong unnoticed
1. `HttpURLConnection` silently repeats a failed POST, which stores a message twice. Use the JDK `HttpClient` (HTTP/1.1, no redirects).
   Test: a connection dropped after the request leads to exactly one request.
2. A stored message is reported as failed. A 201 counts as success even if its body cannot be read.
3. A new endpoint is open by accident. Every path except health needs a known token, unknown paths included, and a handler that names no
   allowed caller refuses everyone.
4. Setting a status it already has must give 204, not 404: check the matched count, not the modified count.
5. A status change while an email is pending leaves `notificationDueAt` alone, and the email retry leaves the status alone.
6. `web-support` brings MongoDB or mail into the BFF. Check `dependency:tree` of `public-bff`.
7. The public BFF still receives secrets. Check `docker compose config` with `--env-file .env.example`; never print the real `.env`.
8. A `${VAR:?}` check in compose would also stop the documented "MongoDB only" start. The service checks its own tokens instead.
9. `check-habits.mjs` passes because it no longer finds what it compares. Break one value on purpose and see it fail.
10. Tokens or personal data in a log line, exception message or `toString()`, on either side of the call.

## Done when
The design's "Done when" for step 2 holds, `./mvnw verify` and `check-habits.mjs` pass, and no test was dropped without a named replacement.
