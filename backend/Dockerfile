# syntax=docker/dockerfile:1
# ---------------------------------------------------------------------------
# ShopKart backend image: multi-stage build, small JRE runtime, non-root user.
#   docker build -t shopkart-backend .
#   docker run --env-file .env -p 8080:8080 shopkart-backend
# ---------------------------------------------------------------------------

# ---- build stage -----------------------------------------------------------
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /workspace

# Dependencies first, so this layer is cached until pom.xml changes.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -DskipTests package

# ---- runtime stage ---------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar

USER app
# Size the heap from the container's memory limit; crash (and restart) on OutOfMemoryError instead of limping on.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=45s --retries=3 \
  CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
