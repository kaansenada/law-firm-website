# Skill: Java + Spring Boot conventions (BFFs and services)

## Project
- Java 21, Maven Wrapper (`./mvnw`), **Spring Boot 4.2**. Boot 4 renamed starters, test packages
  and Mongo properties, and most tutorials still show the Boot 3 names. Use the table in
  `docs/adr/0003-bff-scaffold-spring-boot-4.md`.
- The root `pom.xml` is the parent of every Java module: it holds the shared versions and the Checkstyle setup.
  Run Maven from the repo root; `-pl apps/public-bff` picks one module.
- Base packages: `tr.av.lawfirm.publicbff`, `.contactservice` and `.websupport` (placeholders; rename when the firm's domain is known).
- `libs/web-support` holds code that more than one backend uses. No business rules, MongoDB or mail there.
- A BFF has no database or mail dependency; messages belong to `services/contact-service` (ADR 0006).
- **Package by feature**, not by layer:
  for example `contact/`, `reviews/` and `office/`, plus `common/`. Each module's README has its package map.

## Code rules
- DTOs are `record`s whose field names match the module's file in `contracts/`.
- Validate with Jakarta Bean Validation on the record (`@NotBlank`, `@Size`, `@Email`, `@AssertTrue`).
  Put `@Valid` on the controller parameter.
- Configuration goes in `@ConfigurationProperties` records, never scattered `@Value` fields.
- Use constructor injection only, with no field `@Autowired`.
- Keep controllers thin: they map HTTP to a service call and nothing more.
- Call other systems through the JDK `HttpClient` (directly or under `RestClient`), with explicit connect and read timeouts.
  Never `HttpURLConnection`: it can silently repeat a failed POST.

## Turkish locale trap
The development machine runs with the `tr_TR` locale, where `"i".toUpperCase()` is `"İ"` and
`"I".toLowerCase()` is `"ı"`. This silently breaks enum lookups, header names and comparisons.
- Always pass `Locale.ROOT` to `toUpperCase()`, `toLowerCase()` and `String.format()`
  for anything that is not text shown to a visitor.
- Use `Locale.forLanguageTag("tr-TR")` explicitly when a visitor sees the text.
- Run the tests with `-Duser.language=tr -Duser.country=TR` in CI too, so the bug cannot hide.

## Errors
- One `@RestControllerAdvice` (`ApiExceptionHandler`) turns exceptions into RFC 9457 `ProblemDetail`.
- Validation errors → 400 with an `errors` array of `{field, code, message}`. Messages are in Turkish.
- Never return stack traces, exception class names or Google error text to the browser.

## Logging
- Log events, never personal data: `contact_request.accepted id=...` is fine;
  an email address or message text is not.

## Testing
- `@WebMvcTest` for controllers, plain JUnit for services and mappers.
- WireMock for the Google Places API and the contact service, Testcontainers for MongoDB.
- Contract tests validate each backend's real responses, and each BFF's calls to a service, against the files in `contracts/`.
- `./mvnw verify` must pass before a handoff.
