# syntax=docker/dockerfile:1

# ==============================================================================
# Stage 1: Build Spring Boot (Kotlin 2.0.21 + Java 17) fat JAR with Maven 3.9
# ==============================================================================
FROM maven:3.9.12-eclipse-temurin-17 AS builder

WORKDIR /build

# Copy only the POM first so Maven dependencies stay cached across source edits.
# (Uses container Maven rather than mvnw to avoid downloading Maven repeatedly
#  and to avoid CRLF script issues on Windows checkouts.)
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

# Copy application source & Flyway migrations and build the executable JAR.
COPY src ./src
RUN mvn -B -ntp package -DskipTests \
    && find target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' ! -name '*-plain.jar' -exec cp {} /build/app.jar \; \
    && test -f /build/app.jar

# ==============================================================================
# Stage 2: Minimal non-root Java 17 JRE runtime
# (Uses Ubuntu Noble glibc JRE for reliable Java2D ImageIO resizing in ImageProcessingService.)
# ==============================================================================
FROM eclipse-temurin:17-jre-noble AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl ca-certificates tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 1001 tab5a \
    && useradd --system --uid 1001 --gid tab5a --home-dir /app --shell /sbin/nologin tab5a

WORKDIR /app

COPY --from=builder --chown=tab5a:tab5a /build/app.jar /app/app.jar

RUN mkdir -p /app/secrets && chown tab5a:tab5a /app/secrets

USER tab5a:tab5a

ENV SERVER_PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.awt.headless=true -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -sf "http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health" | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS} -jar /app/app.jar"]
