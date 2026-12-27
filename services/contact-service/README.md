# contact-service: contact requests, privacy notice records, retention and email

The internal backend that owns everything stored about a contact request. Only the BFFs call it; a browser never
does, and compose publishes no port for it. The API is defined in
[`../../contracts/contact-service.yaml`](../../contracts/contact-service.yaml). Read the contract first.
Build, test and image notes for all Java modules are in the root [`README.md`](../../README.md).

## Run

The whole stack runs it in a container (root `README.md`). To run it on the host, with JDK 21, from the repo root:

```bash
docker compose -f infra/compose/compose.yaml up -d mongo
# WHY: both tokens are required; the root README shows how to make them.
export CONTACT_SERVICE_PUBLIC_TOKEN="<token>" CONTACT_SERVICE_STAFF_TOKEN="<another token>"
./mvnw -pl services/contact-service -am spring-boot:run   # Windows: .\mvnw.cmd ...
```

It listens on port 8082. Health check: <http://localhost:8082/actuator/health>, the only call that needs no token.

## Callers

| Call | Allowed caller |
|---|---|
| `POST /contact-requests` | public-bff |
| `GET /contact-requests`, `GET /contact-requests/{id}`, `PUT /contact-requests/{id}/status` | staff-bff |

- A caller sends `Authorization: Bearer <token>`. `CONTACT_SERVICE_PUBLIC_TOKEN` identifies the public BFF and
  `CONTACT_SERVICE_STAFF_TOKEN` the staff BFF (not built yet). The service refuses to start when one is missing,
  shorter than 32 characters, or both are equal.
- A missing or unknown token gets 401 on every path except health, unknown paths included
  (`CallerAuthenticationFilter`). A known token on the wrong call gets 403.
- **A new endpoint must name its caller** with `@AllowedCaller`, or everyone gets 403 (`CallerAuthorization`).
- Tokens are compared in constant time and never logged.

## Configuration

Every variable maps to a property in `src/main/resources/application.yml` and is validated at startup. The list is
in the root `README.md`.

- **`MONGODB_URI`:** secret in production, because it contains credentials.
- **SMTP provider:** sending mail through a provider abroad is a KVKK cross-border transfer (art. 9).
  Record the provider choice in an ADR. Locally, `MAIL_HOST=mailpit` and port 1025 need no
  credentials.
- **`MAIL_STARTTLS_REQUIRED`:** default `true`: the service refuses to send over a connection that the server does not
  upgrade with STARTTLS (use the provider's STARTTLS port, usually 587; implicit TLS on 465 is not supported).
  Mailpit has no TLS, so `compose.yaml` sets it to `false` unless `infra/compose/.env` says otherwise, whatever
  `MAIL_HOST` is: a real SMTP server used through compose needs `MAIL_STARTTLS_REQUIRED=true` there.
  For a service started with `./mvnw` against Mailpit, set it for that one command (Git Bash):
  `MAIL_STARTTLS_REQUIRED=false ./mvnw -pl services/contact-service -am spring-boot:run`.
- **Health:** the mail health indicator is off, so an SMTP outage does not mark the service `DOWN`
  (the contact request is stored first).
- **Mailpit:** local only. Never enable the `mail` profile on a server, because the inbox has no
  authentication. For a service started with `./mvnw`, SMTP is on `localhost:1025`
  and needs `MAIL_STARTTLS_REQUIRED=false`.

## Storing a request

| Step | Result |
|---|---|
| Token | 401 or 403 |
| Bean Validation / unknown field / unreadable body | 400 `ValidationProblem` |
| `privacyNoticeVersion` is not `PRIVACY_NOTICE_CURRENT_VERSION` | 409 `Problem` |
| Store in `contact_requests` | failure: generic 500 `Problem` (nothing accepted) |
| Mail to `CONTACT_NOTIFY_TO`, in the background | 201 is already sent (see below) |

The BFFs validate too. The rules here protect the stored data, and `node scripts/check-habits.mjs` compares the
two contracts and the two Java records so they cannot drift apart.

## Reading and status

- The list needs a `status`, has 20 rows per page from page 1, and is newest first with the id as tie-breaker.
- A status change writes only the `status` field, so it cannot collide with the email retry. Setting the status a
  request already has is a success (204).
- Answers hold personal data and carry `Cache-Control: no-store`.

## Email

- **In the background:** the caller gets the 201 as soon as the request is stored. One thread
  (`contact-mail-`, queue of 20) sends the mail. If the task is rejected (queue full or shutting down,
  `reason=REJECTED`) or the mail waited more than 30 s, the service logs
  `contact_request.notification_deferred` and leaves it to the scheduled retry.
- **Failure:** the service logs `contact_request.notification_failed id=<id> type=<class><-<cause class>…`
  (no address, no message text) and the scheduled retry sends the mail later. The causes tell problems apart:
  `ConnectException` is a refused connection, `AuthenticationFailedException` a wrong user or password.
  SMTP connect/read/write timeouts are 5 s each.
- **Retry:** a request is stored with `notificationDueAt` (creation time + 2 min) while its mail is
  pending; the field is removed once the mail is sent. Every `CONTACT_NOTIFICATION_RETRY_INTERVAL` (ISO-8601,
  default `PT5M`) the service mails due requests, earliest due first, at most 20 per run. A request that fails is
  postponed to the next run, behind the others. Only a server failure (no connection, login refused, timeout or
  dropped connection during the send) ends the run.
  A document that cannot be read (for example a hand-edited `status`) is logged as
  `contact_request.notification_unreadable` and postponed too.
  Only this field is updated; `createdAt`, the TTL and `status` are untouched.
  Requests without the field (stored before this feature, or while notifications were off) are never mailed.
  Delivery is at least once: a crash between sending and clearing the field, a shutdown
  during a send that takes longer than the 5 s wait, or more than one instance, can
  send a duplicate. Attempts are not capped: they go on until the mail is sent or the request expires.
  `contact_request.notification_retry_failed` and `notification_clear_failed` in the log mean MongoDB failed.
- **No notification configured:** with `CONTACT_NOTIFY_TO` empty (the dev default) no mail is sent
  and requests are only stored. `MAIL_FROM` is required whenever `CONTACT_NOTIFY_TO` is set.
- **Content:** the body contains the visitor's data (the firm must answer); the subject has no
  personal data; `Reply-To` is the visitor's address, or missing (`contact_request.reply_to_omitted`) when mail
  headers cannot carry it. The firm's mailbox is a KVKK storage location.

Local mail: `docker compose -f infra/compose/compose.yaml --profile mail up --build`, then open the
Mailpit inbox at <http://localhost:8025>. Set `MAIL_FROM` and `CONTACT_NOTIFY_TO` in `.env`.

## MongoDB

- **Indexes:** `ContactIndexInitializer` ensures `ttl_createdAt` (`CONTACT_RETENTION_DAYS` × 86400 s)
  and `status_createdAt` at startup, with the same names as `mongo-init/init.js`. A TTL index with a
  different retention stops the service at startup.

### Init script (`infra/compose/mongo-init/init.js`)

- It runs by itself only on the first start of an empty `mongo-data` volume. Running it again by hand is safe:
  it keeps existing records and makes the configured notice the only active one.
- It has no values of its own: `compose.yaml` passes `PRIVACY_NOTICE_CURRENT_VERSION` and `CONTACT_RETENTION_DAYS`
  from `.env` to the `mongo` service, and the script fails if one is missing.
- Its `DB_NAME` must match the database in `MONGODB_URI`.
- `one_active_notice` allows at most one active privacy notice. At startup `ActiveNoticeCheck` stops the service if
  the configured notice is not the active one. The service never creates a notice record itself.
- **Placeholder:** `contentSha256` of notice `2026-12` is all zeros. Once the firm approves the notice
  text, replace it with the SHA-256 of that exact text.

### New privacy notice version

Example: from `2026-12` to `2027-01`. Run the commands from the repo root.

1. In the frontend, change the notice text and `PRIVACY_NOTICE_VERSION` in `apps/public-web/src/lib/kvkk/notice.ts`.
   Change the default version in the other files too; `node scripts/check-habits.mjs` names the ones that differ.
2. In `infra/compose/.env`, set `PRIVACY_NOTICE_CURRENT_VERSION=2027-01`.
3. Recreate the MongoDB container so it gets the new value (the data volume stays):
   `docker compose -f infra/compose/compose.yaml up -d --wait mongo`
4. Activate the notice. It must print `privacy notice 2027-01 active`:
   `docker compose -f infra/compose/compose.yaml exec mongo mongosh --quiet docker-entrypoint-initdb.d/init.js`
5. Store the SHA-256 of the approved text (replace `<sha256>`):
   `docker compose -f infra/compose/compose.yaml exec mongo mongosh --quiet lawfirm --eval "db.privacy_notices.updateOne({ _id: '2027-01' }, { \$set: { contentSha256: '<sha256>' } })"`
   (Git Bash; in PowerShell write `` `$set `` instead of `\$set`.)
6. Restart the service with the new value (`docker compose -f infra/compose/compose.yaml up -d contact-service`, or
   restart it on the host with the variable exported) and rebuild and deploy the frontend at the same time.
   Until both run the same version, the form answers 409 and asks the visitor to reload.

### New retention period

`init.js` and the service both refuse to change an existing TTL index, because a shorter period deletes stored
requests. Set `CONTACT_RETENTION_DAYS` in `.env`, then change the index yourself (here 180 days) and restart the
service:
`docker compose -f infra/compose/compose.yaml exec mongo mongosh --quiet lawfirm --eval "db.runCommand({ collMod: 'contact_requests', index: { name: 'ttl_createdAt', expireAfterSeconds: 180 * 86400 } })"`

## Package map (`tr.av.lawfirm.contactservice`, package by feature)

| Package | Responsibility |
|---|---|
| `contact/` | The API: validation, storage, list, status, email and its retry, indexes |
| `privacy/` | Current KVKK privacy notice version, and the startup check that it is active in `privacy_notices` |
| `security/` | Which caller a token belongs to, and which calls it may make |
| `common/` | `MongoConfig` (no `_class`), `MailFailures`, validated `properties/` |

The error handler, text helpers, clock and exception type names come from [`libs/web-support`](../../libs/web-support).
