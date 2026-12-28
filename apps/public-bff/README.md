# public-bff: Spring Boot BFF of the public site

Java 21, Spring Boot 4.2.1, Maven (wrapper included in the repo root).
The API is defined in [`../../contracts/public-bff.yaml`](../../contracts/public-bff.yaml). Read the contract first.
It has no database and no mail: contact requests go to
[`services/contact-service`](../../services/contact-service/README.md).
Build, test and image notes for all Java modules are in the root [`README.md`](../../README.md).

## Run

The whole stack runs it in a container (root `README.md`). To run it on the host, with JDK 21, from the repo root:

```bash
# WHY: OFFICE_NAME, OFFICE_ADDRESS and the token have no default: without them the BFF refuses to start.
export OFFICE_NAME="Av. Ayşe Örnek" OFFICE_ADDRESS="Örnek Mah. Örnek Sok. No:1 Kat:2, 35000 İzmir"
export CONTACT_SERVICE_PUBLIC_TOKEN="<token>"
./mvnw -pl apps/public-bff -am spring-boot:run          # Windows: .\mvnw.cmd ...
```

Health check: <http://localhost:8080/actuator/health>. `health` is the only actuator endpoint exposed.
The office and reviews endpoints work on their own. The contact form also needs the contact service
(`CONTACT_SERVICE_URL`, default `http://localhost:8082`) and answers the generic 500 without it.

## Configuration rules

Every variable maps to a property in `src/main/resources/application.yml` and is validated at startup. Invalid
config stops the app. The list is in the root `README.md`.

- **`.env`:** copy `infra/compose/.env.example` to `infra/compose/.env` and fill it in. Never commit
  `.env`; it is git-ignored. The example holds placeholders only. No real secret goes in
  `application.yml`.
- **Secret values:** `GOOGLE_PLACES_API_KEY` and `CONTACT_SERVICE_PUBLIC_TOKEN`.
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
- **Ports:** compose publishes MongoDB, the BFF and Mailpit on `127.0.0.1` only.

## Dependencies (`pom.xml`)

- Spring Boot 4.2.1 was the latest GA on 2026-12-21. Record version changes in `docs/adr/0001`.
- Bucket4j, WireMock and the request validator are not managed by the Spring Boot BOM, so their
  versions are pinned in the root `pom.xml`.
- `wiremock-standalone` (the shaded jar) avoids Jetty and Jackson clashes with Spring Boot 4.
- Boot 4 moved `@WebMvcTest` and `@AutoConfigureMockMvc` into `spring-boot-starter-webmvc-test`.

## Tests

- `ContactContractTest`, `OfficeContractTest`, `ReviewsContractTest` and `ReviewsSampleDataContractTest` validate every request and response against `../../contracts/public-bff.yaml`
  with swagger-request-validator (`com.atlassian.oai:openapi-request-validator-core`, its 3.x name).
- `ContactServiceClientTest` and `ContactForwardingTest` run the client against `StubContactService`, and check its
  call against `../../contracts/contact-service.yaml`.
- `PlacesClientTest` runs the Places client against a local WireMock stub. No test calls Google.

## Package map (`tr.av.lawfirm.publicbff`, package by feature)

| Package | Responsibility |
|---|---|
| `contact/` | `POST /api/v1/contact-requests`: validation, honeypot, rate limit, forwarding to the contact service |
| `reviews/` | `GET /api/v1/reviews`: Places API (New) client, mapping, Caffeine cache, fallback |
| `office/` | `GET /api/v1/office`: static office data, Maps Embed `embedUrl`, directions link |
| `common/` | `CorsConfig` (`/api/**` only) |
| `common/properties/` | Validated `@ConfigurationProperties` records for every env variable |

The error handler (RFC 9457), text helpers, exception type names, the rate limiter with its 429 and the
connection to the contact service (timeouts, no redirects, proxy or retry) come from
[`libs/web-support`](../../libs/web-support).
The server's read and keep-alive timeouts come from its `bff-server.yml`.

New endpoints follow `.github/prompts/new-endpoint.md`: contract first, then code and a contract test.

## Contact endpoint (`POST /api/v1/contact-requests`)

Order of checks, and what the visitor gets:

| Step | Result |
|---|---|
| Rate limit (Bucket4j, in memory, per client IP, before the body is read) | 429 `Problem` + `Retry-After` (seconds) |
| Bean Validation / unknown field / unreadable body | 400 `ValidationProblem` |
| Honeypot `website` not blank | 202 `{"status":"RECEIVED"}`; the contact service is not called |
| Contact service answers 201 | 202 `{"status":"RECEIVED"}` |
| Contact service answers 409 (outdated notice version) | 409 `Problem` (reload the page) |
| Any other answer, a timeout or no connection | generic 500 `Problem` |

Decisions:
- **Never repeated:** after a failure the request may already be stored, so the BFF sends each one once. It uses the
  JDK `HttpClient` (HTTP/1.1, no redirects), because `HttpURLConnection` silently repeats a failed POST.
- **Timeouts:** 1 s to connect and 5 s for the answer, below the site's own 15 s limit.
- **Only the status counts:** a 201 is a success even if its body cannot be read. The body is never read.
- **Logs:** `contact_request.forwarded`, or `contact_request.forward_failed status=<code>` / `type=<class>`. Never a
  body, a token or visitor data.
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
- **Unknown JSON fields** are rejected (`spring.jackson.deserialization.fail-on-unknown-properties`),
  because the contract's `ContactRequest` has `additionalProperties: false`.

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
