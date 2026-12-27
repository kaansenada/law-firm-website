# public-bff: Spring Boot BFF of the public site

Java 21, Spring Boot 4.2.1, Maven (wrapper included), MongoDB 8.
The API is defined in [`../../contracts/public-bff.yaml`](../../contracts/public-bff.yaml). Read the contract first.
The parent build, the Maven wrapper and `checkstyle.xml` are in the repo root; run every command here from there.

## Run

The Maven wrapper needs JDK 21 on `JAVA_HOME`. Check with `java -version`.

```bash
# 1. MongoDB only (from the repo root). Copy the env file first, once:
cp infra/compose/.env.example infra/compose/.env
docker compose -f infra/compose/compose.yaml up -d mongo

# 2. The BFF on the host (uses the defaults in application.yml: localhost Mongo, reviews off).
#    OFFICE_NAME and OFFICE_ADDRESS have no default: set them or the BFF refuses to start.
export OFFICE_NAME="Av. Ayşe Örnek" OFFICE_ADDRESS="Örnek Mah. Örnek Sok. No:1 Kat:2, 35000 İzmir"
./mvnw -pl apps/public-bff spring-boot:run          # Windows: .\mvnw.cmd -pl apps/public-bff spring-boot:run
```

Or run the whole stack in containers:

```bash
docker compose -f infra/compose/compose.yaml up --build
```

Health check: <http://localhost:8080/actuator/health>. `health` is the only actuator endpoint exposed.

Configuration: every environment variable in the root `README.md` maps to a property in
`src/main/resources/application.yml` and is validated at startup. Invalid config stops the app.

## Configuration rules

- **`.env`:** copy `infra/compose/.env.example` to `infra/compose/.env` and fill it in. Never commit
  `.env`; it is git-ignored. The example holds placeholders only. No real secret goes in
  `application.yml`.
- **Secret values:** `GOOGLE_PLACES_API_KEY`, `MAIL_PASSWORD`, and `MONGODB_URI` in production
  (it contains credentials).
- **Public value:** `GOOGLE_MAPS_EMBED_API_KEY` ends up in the browser by design.
- **Google keys:** restrict the Places key to "Places API (New)" and the server's IP address.
  Restrict the Embed key to "Maps Embed API" and the site's HTTP referrers. The two must be
  different keys.
- **`REVIEWS_ENABLED`:** keep it `false` until the firm approves showing reviews (Avukatlık Kanunu
  m.55 / TBB rules).
- **`REVIEWS_SAMPLE_DATA`:** `true` serves made-up reviews for a local demo, with no key or place ID (default
  `false`). It cannot be combined with `REVIEWS_ENABLED=true`: the BFF refuses to start.
- **`REVIEWS_CACHE_TTL`:** an ISO-8601 duration. Check the current Google Maps Platform caching terms
  before you change it.
- **`OFFICE_PHONE`:** digits, spaces, `+`, `( )` and `-` only.
- **`OFFICE_MAP_QUERY`:** the example is a fictional address. Replace it with `GOOGLE_PLACE_ID` once
  the firm's own Google listing is known. Do not repeat `OFFICE_NAME` in it, because the keyless map already puts the
  name in front.
- **`OFFICE_OPENING_HOURS`:** entries separated by `;`, for example `Mo-Fr 09:00-18:00;Sa 10:00-13:00;Su closed`.
  Days are `Mo Tu We Th Fr Sa Su` (one day or a range), times are `HH:mm`, and each day may appear only once.
  A bad entry stops startup and is named in the message.
- **`OFFICE_LATITUDE`, `OFFICE_LONGITUDE`:** decimal degrees with a dot. Set both or neither.
- **`CONTACT_RATE_LIMIT`:** format `<requests>/<amount><s|m|h|d>`.
- **`TRUSTED_PROXIES`:** a value without `/` is read by Tomcat as a regex, so always use CIDR. Do not
  use a whole Docker network (for example `172.16.0.0/12`) while the BFF port is published, because
  the bridge gateway would then be trusted and could fake the header.
- **SMTP provider:** sending mail through a provider abroad is a KVKK cross-border transfer (art. 9).
  Record the provider choice in an ADR. Locally, `MAIL_HOST=mailpit` and port 1025 need no
  credentials.
- **`MAIL_STARTTLS_REQUIRED`:** default `true`: the BFF refuses to send over a connection that the server does not
  upgrade with STARTTLS (use the provider's STARTTLS port, usually 587; implicit TLS on 465 is not supported).
  Mailpit has no TLS, so `compose.yaml` sets it to `false` unless `infra/compose/.env` says otherwise, whatever
  `MAIL_HOST` is: a real SMTP server used through compose needs `MAIL_STARTTLS_REQUIRED=true` there.
  For a BFF started with `./mvnw` against Mailpit, set it for that one command (Git Bash): `MAIL_STARTTLS_REQUIRED=false ./mvnw -pl apps/public-bff spring-boot:run`.
- **Health:** the mail health indicator is off, so an SMTP outage does not mark the BFF `DOWN`
  (the contact request is stored first).
- **Mailpit:** local only. Never enable the `mail` profile on a server, because the inbox has no
  authentication. For a BFF started with `./mvnw`, SMTP is on `localhost:1025`
  and needs `MAIL_STARTTLS_REQUIRED=false`.
- **Ports:** compose publishes MongoDB, the BFF and Mailpit on `127.0.0.1` only.

## MongoDB init script (`infra/compose/mongo-init/init.js`)

- It runs by itself only on the first start of an empty `mongo-data` volume. Running it again by hand is safe:
  it keeps existing records and makes the configured notice the only active one.
- It has no values of its own: `compose.yaml` passes `PRIVACY_NOTICE_CURRENT_VERSION` and `CONTACT_RETENTION_DAYS`
  from `.env` to the `mongo` service, and the script fails if one is missing.
- Its `DB_NAME` must match the database in `MONGODB_URI`.
- `one_active_notice` allows at most one active privacy notice. At startup `ActiveNoticeCheck` stops the BFF if the
  configured notice is not the active one. The BFF never creates a notice record itself.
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
6. Restart the BFF with the new value (`docker compose -f infra/compose/compose.yaml up -d public-bff`, or restart
   `./mvnw -pl apps/public-bff spring-boot:run` with the variable exported) and rebuild and deploy the frontend at the same time.
   Until both run the same version, the form answers 409 and asks the visitor to reload.

### New retention period

`init.js` and the BFF both refuse to change an existing TTL index, because a shorter period deletes stored requests.
Set `CONTACT_RETENTION_DAYS` in `.env`, then change the index yourself (here 180 days) and restart the BFF:
`docker compose -f infra/compose/compose.yaml exec mongo mongosh --quiet lawfirm --eval "db.runCommand({ collMod: 'contact_requests', index: { name: 'ttl_createdAt', expireAfterSeconds: 180 * 86400 } })"`

## Docker image (`Dockerfile`)

- The build stage uses the official Maven image instead of `./mvnw`, so the build does not depend
  on curl or wget in the base image. Keep its Maven/JDK line in step with `.mvn/wrapper`.
- The build context is the repo root, because the module needs the parent `pom.xml`. The root `.dockerignore` is an
  allow-list: a new Java module must be added there and to the Dockerfile.
- The image build skips tests. Tests run with `./mvnw verify` locally or in CI, because they need
  Docker for Testcontainers.
- The runtime does not force the Turkish locale: the code must be locale-safe on any host.

## Dependencies (`pom.xml`)

- Spring Boot 4.2.1 was the latest GA on 2026-12-21. Record version changes in `docs/adr/0001`.
- Bucket4j, WireMock and the request validator are not managed by the Spring Boot BOM, so their
  versions are pinned in the root `pom.xml`.
- `wiremock-standalone` (the shaded jar) avoids Jetty and Jackson clashes with Spring Boot 4.
- Boot 4 moved `@WebMvcTest` and `@AutoConfigureMockMvc` into `spring-boot-starter-webmvc-test`.

## Test

```bash
./mvnw verify
```

- Tests run under the `tr_TR` locale (Surefire `argLine`), so Turkish-I bugs fail the build.
- `BffApplicationSmokeTest`, `MongoSetupTest` and `ContactPersistenceTest` (`@Tag("mongo")`) start MongoDB 8 with
  Testcontainers and run the real `init.js`. Without Docker they **fail**, so a skipped test cannot look like a pass.
  To leave them out on purpose: `./mvnw verify -DexcludedGroups=mongo`. Every other test runs without Docker.
- `ContactContractTest`, `OfficeContractTest`, `ReviewsContractTest` and `ReviewsSampleDataContractTest` validate every request and response against `../../contracts/public-bff.yaml`
  with swagger-request-validator (`com.atlassian.oai:openapi-request-validator-core`, its 3.x name).
- `PlacesClientTest` runs the Places client against a local WireMock stub. No test calls Google.

## Package map (`tr.av.lawfirm.publicbff`, package by feature)

| Package | Responsibility |
|---|---|
| `contact/` | `POST /api/v1/contact-requests`: validation, honeypot, rate limit, notice-version check, storage, mail |
| `reviews/` | `GET /api/v1/reviews`: Places API (New) client, mapping, Caffeine cache, fallback |
| `office/` | `GET /api/v1/office`: static office data, Maps Embed `embedUrl`, directions link |
| `privacy/` | Current KVKK privacy notice version, and the startup check that it is active in `privacy_notices` |
| `common/` | `ApiExceptionHandler` (RFC 9457), `CorsConfig` (`/api/**` only), `ClockConfig`, `MongoConfig` (no `_class`), `Texts`, `ExceptionTypes` |
| `common/properties/` | Validated `@ConfigurationProperties` records for every env variable |

New endpoints follow `.github/prompts/new-endpoint.md`: contract first, then code and a contract test.

## Contact endpoint (`POST /api/v1/contact-requests`)

Order of checks, and what the visitor gets:

| Step | Result |
|---|---|
| Rate limit (Bucket4j, in memory, per client IP, before the body is read) | 429 `Problem` + `Retry-After` (seconds) |
| Bean Validation / unknown field / unreadable body | 400 `ValidationProblem` |
| Honeypot `website` not blank | 202 `{"status":"RECEIVED"}`; nothing stored, nothing mailed |
| `privacyNoticeVersion` is not `PRIVACY_NOTICE_CURRENT_VERSION` | 409 `Problem` (reload the page) |
| Store in `contact_requests` | failure: generic 500 `Problem` (nothing accepted) |
| Mail to `CONTACT_NOTIFY_TO`, in the background | 202 is already sent (see below) |

Decisions:
- **Rate limit:** `CONTACT_RATE_LIMIT=5/10m` means a burst of 5 POSTs per IP, then one more every
  2 minutes (greedy refill), so `Retry-After` is at most 120 s. Invalid and honeypot POSTs count too.
  Counters are per BFF instance and keyed by the client IP, which is never stored or logged.
  CORS exposes `Retry-After` so the browser can read it on the 429.
- **Client IP (`TRUSTED_PROXIES`):** `server.request.header.forwarded.strategy: web-server` (Tomcat `RemoteIpValve`,
  `server.tomcat.remoteip.internal-proxies`). `X-Forwarded-For` is honoured only when the TCP peer is
  in `TRUSTED_PROXIES` (comma-separated CIDR, always with `/`, e.g. `172.18.0.5/32`; empty = none),
  and the client IP is then the **rightmost** entry that is not a trusted proxy, i.e. the address the
  proxy appended. A visitor's own `X-Forwarded-For` (the leftmost entries, which nginx's
  `$proxy_add_x_forwarded_for` keeps) cannot pick a new bucket. From any other peer the header is ignored.
  The default is loopback only (`127.0.0.0/8,::1/128`), **not** Tomcat's "all private ranges": inside
  Docker that would trust the bridge gateway, which every client of a published port appears as.
  Production: set it to the reverse proxy's own address. If it is missing behind a proxy, all visitors
  share the proxy's bucket (5 POSTs per 10 min in total), so set it before go-live.
  The previous `framework` strategy took the **leftmost** entry and let a client bypass the limit;
  `ContactClientIpTrustedProxyTest` and `ContactClientIpUntrustedPeerTest` (real Tomcat) guard this.
- **Mail in the background:** the visitor gets the 202 as soon as the request is stored. One thread
  (`contact-mail-`, queue of 20) sends the mail. If the task is rejected (queue full or BFF shutting down, `reason=REJECTED`) or the mail
  waited more than 30 s, the BFF logs `contact_request.notification_deferred` and leaves it to the scheduled retry.
- **Mail failure:** the BFF logs `contact_request.notification_failed id=<id> type=<class><-<cause class>…`
  (no address, no message text) and the scheduled retry sends the mail later. The causes tell problems apart:
  `ConnectException` is a refused connection, `AuthenticationFailedException` a wrong user or password.
  SMTP connect/read/write timeouts are 5 s each.
- **Mail retry:** a request is stored with `notificationDueAt` (creation time + 2 min) while its mail is
  pending; the field is removed once the mail is sent. Every `CONTACT_NOTIFICATION_RETRY_INTERVAL` (ISO-8601,
  default `PT5M`) the BFF mails due requests, earliest due first, at most 20 per run. A request that fails is
  postponed to the next run, behind the others. Only a server failure (no connection, login refused, timeout or dropped connection during the send) ends the run.
  A document that cannot be read (for example a hand-edited `status`) is logged as
  `contact_request.notification_unreadable` and postponed too.
  Only this field is updated; `createdAt`, the TTL and `status` are untouched.
  Requests without the field (stored before this feature, or while notifications were off) are never mailed.
  Delivery is at least once: a crash between sending and clearing the field, a shutdown
  during a send that takes longer than the 5 s wait, or more than one BFF instance, can
  send a duplicate. Attempts are not capped: they go on until the mail is sent or the request expires.
  `contact_request.notification_retry_failed` and `notification_clear_failed` in the log mean MongoDB failed.
- **No notification configured:** with `CONTACT_NOTIFY_TO` empty (the dev default) no mail is sent
  and requests are only stored. `MAIL_FROM` is required whenever `CONTACT_NOTIFY_TO` is set.
- **Mail content:** the body contains the visitor's data (the firm must answer); the subject has no
  personal data; `Reply-To` is the visitor's address, or missing (`contact_request.reply_to_omitted`) when mail headers cannot carry it. The firm's mailbox is a KVKK storage location.
- **Indexes:** `ContactIndexInitializer` ensures `ttl_createdAt` (`CONTACT_RETENTION_DAYS` × 86400 s)
  and `status_createdAt` at startup, with the same names as `mongo-init/init.js`. A TTL index with a
  different retention stops the BFF at startup.
- **Unknown JSON fields** are rejected (`spring.jackson.deserialization.fail-on-unknown-properties`),
  because the contract's `ContactRequest` has `additionalProperties: false`.

Local mail: `docker compose -f infra/compose/compose.yaml --profile mail up --build`, then open the
Mailpit inbox at <http://localhost:8025>. Set `MAIL_FROM` and `CONTACT_NOTIFY_TO` in `.env`.
Compose turns STARTTLS off for it (`MAIL_STARTTLS_REQUIRED`).

## Office endpoint (`GET /api/v1/office`)

- **Source:** static configuration (`bff.office.*`, validated at startup), not Google Places.
  `OFFICE_NAME` and `OFFICE_ADDRESS` are required; `OFFICE_PHONE`, `GOOGLE_PLACE_ID`,
  `OFFICE_MAP_QUERY`, `OFFICE_OPENING_HOURS`, `OFFICE_LATITUDE` and `OFFICE_LONGITUDE` are optional.
  A blank phone is sent as `"phone": null`, and so are missing coordinates. The response is built once at startup.
- **Hours:** the Turkish `openingHours` lines and the machine-readable `openingPeriods` (open days only) both come
  from `OFFICE_OPENING_HOURS`. Without it both are empty.
- **`embedUrl`:** `https://www.google.com/maps/embed/v1/place?key=…&q=…&language=tr`, with only the
  Maps Embed key (`GOOGLE_MAPS_EMBED_API_KEY`), never the Places key. `q` is `place_id:<GOOGLE_PLACE_ID>`
  when set, otherwise `OFFICE_MAP_QUERY`, otherwise the address.
- **No embed key (dev):** a blank or missing key gives the keyless fallback
  `https://www.google.com/maps?q=<name>, <map query or address>&output=embed&hl=tr` (same host, so the
  frame-src stays valid). `q` is `OFFICE_NAME`, a comma, then `OFFICE_MAP_QUERY` (or `OFFICE_ADDRESS` when it is
  not set); the name makes Google pin the firm's listing, not a nearby building. It never uses `place_id:`, which
  the keyless format cannot resolve. This format is unofficial and kept
  only for local use; the BFF logs `office.embed_key_missing` once at startup. Production must set the key.
- **`directionsUrl`:** `https://www.google.com/maps/dir/?api=1&destination=<address>` plus
  `destination_place_id` when a place ID is set. No key.
- Every value is percent-encoded (UTF-8, spaces as `%20`).
- **Caching:** `Cache-Control: max-age=3600, public` on the 200. Errors are the generic 500 `Problem`, not cached.

## Reviews endpoint (`GET /api/v1/reviews`)

Always **200** with a `ReviewsResponse`. Every field is always present.

| Situation | Response | Google called? |
|---|---|---|
| `REVIEWS_SAMPLE_DATA=true` (local demo only) | `status: OK` with 5 fixed sample reviews; every link, photo and `publishTime` is `null` | no |
| `REVIEWS_ENABLED=false` (**the default; stays false until the firm approves**) | `{status: UNAVAILABLE, reviews: []}`, other fields `null` | no |
| `GOOGLE_PLACES_API_KEY` or `GOOGLE_PLACE_ID` blank | the same `UNAVAILABLE` | no |
| Google answers | `status: OK`, rating, count, Maps link, up to 5 reviews | once per cache TTL |
| Timeout, HTTP error, unreadable body, mapping error | the same `UNAVAILABLE` | yes (then cached 1 min) |

- **Startup check:** `REVIEWS_ENABLED=true` with a blank key or place ID stops the BFF at startup
  (the service also guards it), and so does `REVIEWS_ENABLED=true` together with `REVIEWS_SAMPLE_DATA=true`. `GOOGLE_PLACE_ID` must match `[A-Za-z0-9_-]{10,300}`, because it goes
  into the URL path. The firm's real Place ID is not known yet, so it is blank in `.env.example`.
- **Request:** `GET https://places.googleapis.com/v1/places/{GOOGLE_PLACE_ID}?languageCode={GOOGLE_PLACES_LANGUAGE}`.
  The key goes in the `X-Goog-Api-Key` header (never in the URL), with
  `X-Goog-FieldMask: rating,userRatingCount,googleMapsUri,reviews` (never `*`). The mask decides the
  price tier, so check Google's pricing before you add a field. Connect and request
  timeouts are both `GOOGLE_PLACES_TIMEOUT_MS`. Redirects are not followed.
- **Mapping (`PlacesMapper`):** Google's order, at most 5. `text` is `text.text`, then `originalText.text`.
  `relativeTime` is Google's `relativePublishTimeDescription` (Turkish with `languageCode=tr`).
  A review is dropped if its text, author name or relative time is blank, or its rating is not 1–5.
  URLs that are not absolute http(s) become `null`. `publishTime` is normalized to UTC ISO-8601.
  `authorUri` is kept, because Google's attribution rules require it.
- **Cache:** Caffeine, in memory, one entry. A successful answer is kept for `REVIEWS_CACHE_TTL`
  (`PT30M`); a failure is kept for 1 minute (or the TTL, if shorter), so an outage does not send every
  visit to Google. Concurrent requests share one Google call. Reviews are **never** written to MongoDB.
  There is no "serve the last good value after the TTL" fallback, so nothing is kept longer than the TTL.
- **Logs:** `reviews.sample_data` / `reviews.disabled` / `reviews.not_configured` once at startup, `places.fetch_ok reviews=<count>`,
  and `places.fetch_failed reason=<TIMEOUT|HTTP_ERROR|IO_ERROR|INVALID_RESPONSE|UNEXPECTED> status=<code|->`.
  Never review text, author names, Google's error body or the key.
