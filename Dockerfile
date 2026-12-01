# syntax=docker/dockerfile:1

# ---- Build stage -----------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Maven wrapper and pom first, so dependency downloads are cached between builds
COPY mvnw pom.xml ./
COPY .mvn .mvn
# Strip Windows line endings in case the wrapper was checked out with CRLF
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

COPY src src
# Tests run in CI (the process tests need Docker, which isn't available here)
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && cp target/*.jar app.jar

# ---- Runtime stage ---------------------------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Numeric UID so Kubernetes' runAsNonRoot check can verify it
RUN groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --no-create-home app

COPY --from=build /workspace/app.jar app.jar

USER 10001:10001
EXPOSE 8081

# Size the heap from the container memory limit rather than the host's RAM
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
