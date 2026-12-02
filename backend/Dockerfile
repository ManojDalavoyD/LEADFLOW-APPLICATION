# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Cache Maven wrapper and .m2 repository across builds using BuildKit cache mount
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY src src
RUN --mount=type=cache,target=/root/.m2 \
  sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S leadflow && adduser -S leadflow -G leadflow
COPY --from=build /app/target/*.jar app.jar
RUN mkdir -p /app/storage && chown -R leadflow:leadflow /app/app.jar /app/storage

# Container-aware JVM memory sizing and fail-fast OOM handling for Docker/ECS
ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=50.0 -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/urandom"
ENV JAVA_OPTS=""

USER leadflow
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
