# Skill: Java + Spring Boot BFF conventions

## Project
- Java 21, Maven Wrapper (`./mvnw`), **Spring Boot 4.2**. Boot 4 renamed starters, test packages
  and Mongo properties, and most tutorials still show the Boot 3 names. Use the table in
  `docs/adr/0003-bff-scaffold-spring-boot-4.md`.
- The root `pom.xml` is the parent of every Java module: it holds the shared versions and the Checkstyle setup.
  Run Maven from the repo root; `-pl apps/public-bff` picks one module.
- Base package of the public BFF: `tr.av.lawfirm.publicbff` (placeholder; rename when the firm's domain is known).
- **Package by feature**, not by layer:
  ```
  contact/   ContactController, ContactRequest (record), ContactService, ContactRequestDocument, ContactRequestRepository
  reviews/   ReviewsController, ReviewsService, PlacesClient, PlacesMapper, dto/
  office/    OfficeController, OfficeService
  privacy/   PrivacyNoticeService
  common/    ApiExceptionHandler, CorsConfig, properties/
  ```

## Code rules
- DTOs are `record`s whose field names match `contracts/public-bff.yaml`.
- Validate with Jakarta Bean Validation on the record (`@NotBlank`, `@Size`, `@Email`, `@AssertTrue`).
  Put `@Valid` on the controller parameter.
- Configuration goes in `@ConfigurationProperties` records, never scattered `@Value` fields.
- Use constructor injection only, with no field `@Autowired`.
- Keep controllers thin: they map HTTP to a service call and nothing more.
- Call external APIs through `RestClient` with explicit connect and read timeouts.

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
- WireMock for the Google Places API, Testcontainers for MongoDB.
- A contract test validates real responses against `contracts/public-bff.yaml`
  (for example with `swagger-request-validator`).
- `mvn verify` must pass before a handoff.
