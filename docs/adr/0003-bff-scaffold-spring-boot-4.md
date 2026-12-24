# ADR 0003: BFF scaffold on Spring Boot 4.2

**Status:** ACCEPTED (2026-12-21)

## Context
ADR 0001 left the exact Spring Boot version to be pinned at scaffold time. The latest GA release
on start.spring.io was **4.2.1**. Boot 4 renames several things that most tutorials still
show with their Boot 3 names.

## Decisions
1. **Spring Boot 4.2.1** (Spring Framework 7, Jackson 3), Java 21, Maven Wrapper (Maven 3.10.2).
2. **Boot 4 names to use** (old names will not work):
   | Boot 3 | Boot 4 |
   |---|---|
   | `spring-boot-starter-web` | `spring-boot-starter-webmvc` |
   | `@WebMvcTest` in `spring-boot-test-autoconfigure` | `spring-boot-starter-webmvc-test`, package `org.springframework.boot.webmvc.test.autoconfigure` |
   | `spring.data.mongodb.uri` | `spring.mongodb.uri` |
   | Testcontainers 1.x `org.testcontainers.containers.MongoDBContainer` | Testcontainers 2.x `org.testcontainers.mongodb.MongoDBContainer` |
3. **Versions pinned outside the Boot BOM:** `bucket4j_jdk17-core` 8.23.0 and
   `wiremock-standalone` 3.13.3. The shaded standalone jar avoids Jetty and Jackson clashes.
4. **Configuration:** one `@ConfigurationProperties` record per concern in `common/properties/`, all under the `bff.*` prefix:
   GooglePlaces, MapsEmbed, Privacy, Contact, Cors. Every env variable is listed in one place, and the
   configuration is validated at startup, so a bad configuration stops the app.
5. **Error codes:** a fixed mapping from Bean Validation constraint → `{code, Turkish message}` in
   `ApiExceptionHandler`. Unknown constraints fall back to UPPER_SNAKE (`Locale.ROOT`). No problem `type` (`about:blank`).
6. **Logging of failures:** only the exception type and the frame that threw it, with no message or
   stack trace, because messages can contain personal data. This trades debuggability for KVKK safety.
   Revisit if debugging becomes painful, for example with a redacting log layout.
7. **CORS:** exact origins only, lower-cased with `Locale.ROOT`; GET and POST only; no credentials.
8. **Mail health check disabled**, so an SMTP outage does not mark the BFF as DOWN.
9. **Docker image:** built in a multi-stage image with `maven:3.9-eclipse-temurin-21`, run on
   `eclipse-temurin:21-jre` as a non-root user. Tests are skipped inside the image build.
10. **Local MongoDB:** no authentication, port bound to 127.0.0.1 only. A unique partial index
    allows at most one active privacy notice.

## Consequences
- Agents must use the Boot 4 names above. `.github/skills/java-spring-bff.md` points here.
- Production MongoDB needs authentication and TLS. That is a separate ADR when hosting is chosen.
