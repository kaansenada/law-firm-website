# syntax=docker/dockerfile:1

# WHY: the Maven image instead of ./mvnw, so the build does not depend on curl or wget in the base image.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
ARG MODULE
# WHY: Maven reads every module's pom to build any one of them, so all of them are listed.
COPY pom.xml .
COPY libs/web-support/pom.xml libs/web-support/pom.xml
COPY apps/public-bff/pom.xml apps/public-bff/pom.xml
COPY apps/staff-bff/pom.xml apps/staff-bff/pom.xml
COPY services/contact-service/pom.xml services/contact-service/pom.xml
# WHY: the sibling libraries are built from source below, so they cannot be downloaded here; the cache is locked because compose builds the images at once.
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q dependency:go-offline -pl "$MODULE" -am -DexcludeGroupIds=tr.av.lawfirm
COPY libs/web-support/src libs/web-support/src
COPY ${MODULE}/src ${MODULE}/src
# WHY: tests need Docker and .dockerignore leaves out checkstyle.xml, so both run with ./mvnw verify instead.
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q package -pl "$MODULE" -am -DskipTests -Dcheckstyle.skip \
    && java -Djarmode=tools -jar "$MODULE"/target/"${MODULE##*/}"-*.jar extract --layers --launcher --destination target/extracted

FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./
USER app
# WHY: the Turkish locale is not forced; the code must be locale-safe on any host.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
