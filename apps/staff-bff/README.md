# staff-bff: Spring Boot BFF of the staff inbox

Java 21, Spring Boot 4.2.1, Spring Security, Maven (wrapper included in the repo root).
The API, with the login and CSRF rules a page must follow, is defined in
[`../../contracts/staff-bff.yaml`](../../contracts/staff-bff.yaml). Read the contract first.
It has no database and no mail: messages come from
[`services/contact-service`](../../services/contact-service/README.md), with the staff token the browser never sees.
Build, test and image notes for all Java modules are in the root [`README.md`](../../README.md).

## The staff account

There is one account, set by `STAFF_USERNAME` and `STAFF_PASSWORD_HASH`. Only the bcrypt hash of the password is
configured. Make it with this command, which asks for the password twice without showing it, so the password
reaches neither the shell history nor the process list. It works in PowerShell and in a terminal in Git Bash:

```bash
docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 staff
```

- In the separate Git Bash window (mintty), put `winpty` in front if Docker says the input is not a TTY.
- The output is `staff:$2y$12$...`. `STAFF_PASSWORD_HASH` is everything after `staff:`, and the `staff` there is not
  the username.
- In `infra/compose/.env`, put the hash in single quotes (`STAFF_PASSWORD_HASH='$2y$12$...'`). Without them compose
  can read parts of it as variables; the BFF then refuses the damaged hash.
- Keep the password to 72 bytes or fewer (a Turkish letter such as `ş` is 2): bcrypt reads no more, and a longer
  one is refused at login.

## Run

The whole stack runs it in a container (root `README.md`). To run it on the host, with JDK 21, from the repo root,
with a contact service that the host can reach (compose publishes no port for it):

```bash
# WHY: the account and the token have no default: without them the BFF refuses to start. Single quotes keep the $ signs.
export STAFF_USERNAME="<name>" STAFF_PASSWORD_HASH='<hash>' CONTACT_SERVICE_STAFF_TOKEN="<token>"
./mvnw -pl apps/staff-bff -am spring-boot:run          # Windows: .\mvnw.cmd ...
```

Health check: <http://localhost:8081/actuator/health>. `health` is the only actuator endpoint exposed.

## Configuration rules

Every variable maps to a property in `src/main/resources/application.yml`. The list is in the root `README.md`.
A bad or empty value stops the start with a message that names the variable and never prints the value.

- **`STAFF_USERNAME`:** at most 100 characters, compared exactly.
- **`STAFF_PASSWORD_HASH`:** `$2a$`, `$2b$` or `$2y$` with cost 10 or more.
- **`STAFF_LOGIN_RATE_LIMIT`:** format `<requests>/<amount><s|m|h|d>`, counted per client address.
- **`CONTACT_SERVICE_STAFF_TOKEN`, `CONTACT_SERVICE_URL`:** as for the public BFF, with the staff token.
- **`TRUSTED_PROXIES`:** the same rules as in [`apps/public-bff/README.md`](../public-bff/README.md).

## Security

| What | How |
|---|---|
| Access | Everything needs a session except `GET` and `POST /api/v1/session` and `/actuator/health`, unknown paths included |
| Session | Cookie `STAFF_SESSION`, kept in memory: it ends after 30 minutes without use and at a restart. A login always starts a new one |
| CSRF | The `XSRF-TOKEN` cookie must be repeated in the `X-XSRF-TOKEN` header. The server keeps no copy of the token |
| Login | Both a wrong name and a wrong password run the bcrypt check and get the same answer. Every attempt counts toward the limit |
| Answers | `Cache-Control: no-store`; no CORS, because the inbox calls its BFF on its own address |
| Logs | Login, logout, refusal by the limit, the id of a message opened or changed, and failures by status or exception type |

Browsers share `localhost` cookies across ports, so the staff cookie is also sent to the public BFF, which ignores it.

## Calls to the contact service

- Timeouts are 1 s to connect and 5 s for the whole answer, body included. An answer over 1 MiB is refused.
- A service 404 becomes 404. Any other unexpected status, a timeout, no connection or an answer that cannot be read
  becomes 502, so a wrong token never looks like an ended session.
- A status change is never repeated: after a 502 it may or may not have been saved.
- The notice version and the email state are never read, so they cannot reach the browser.

## Tests

- `SessionTest`, `LoginLimitTest`, `ClosedByDefaultTest` and `MessagesTest` run over real HTTP and validate the answers
  against `../../contracts/staff-bff.yaml`.
- `MessagesTest` also checks the calls to `StubContactService` against `../../contracts/contact-service.yaml`.

## Package map (`tr.av.lawfirm.staffbff`, package by feature)

| Package | Responsibility |
|---|---|
| `session/` | `GET`, `POST` and `DELETE /api/v1/session`: the account check, the session and the login limit |
| `message/` | `/api/v1/messages`: the list with previews, one message, the status, and the contact service client |
| `security/` | The Spring Security chain and its problem answers |
| `common/` | The Turkish problem texts and the 404 for unknown paths |
| `common/properties/` | Validated `@ConfigurationProperties` records for every env variable |

The error handler, the rate limiter and the connection to the contact service come from
[`libs/web-support`](../../libs/web-support).
The server's read and keep-alive timeouts come from its `bff-server.yml`.
