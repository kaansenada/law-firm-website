# syntax=docker/dockerfile:1

# WHY: the Maven image instead of ./mvnw, so the build does not depend on curl or wget in the base image.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY apps/public-bff/pom.xml apps/public-bff/pom.xml
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY apps/public-bff/src apps/public-bff/src
# WHY: tests need Docker and .dockerignore leaves out checkstyle.xml, so both run with ./mvnw verify instead.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -pl apps/public-bff -am -DskipTests -Dcheckstyle.skip \
    && java -Djarmode=tools -jar apps/public-bff/target/public-bff-*.jar extract --layers --launcher --destination target/extracted

FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./
USER app
EXPOSE 8080
# WHY: the Turkish locale is not forced; the code must be locale-safe on any host.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
