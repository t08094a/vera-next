# syntax=docker/dockerfile:1
#
# Image of VERA next (research R14): Node builds the frontend, Gradle builds the backend JAR
# with the frontend as static resources, a slim Java 25 runtime runs it as non-root user.
#
#   docker build --target production -t vera-next .   # default target
#   docker build --target local -t vera-next:local .  # with localDev (test accounts), never
#                                                      # for production (FR-059)
#
# Base images are pinned by digest; update them deliberately.

FROM node:26.15.1-trixie-slim@sha256:a74d637856659a6f5bb7e8e815a0c9c0be1901711ae0d0279c1e8a53e8d0c27e AS frontend
WORKDIR /src/frontend
COPY frontend/package.json frontend/package-lock.json frontend/.npmrc ./
RUN --mount=type=cache,target=/root/.npm npm ci --ignore-scripts
COPY frontend/ ./
COPY specs/001-mandatsverwaltung/contracts/openapi.yaml /src/specs/001-mandatsverwaltung/contracts/openapi.yaml
RUN npm run check:api && npm run build

# Gradle dependencies handed in by the CI as read-only cache (GRADLE_RO_DEP_CACHE), so the image
# build does not download them again from Maven Central, which refuses shared CI addresses with
# 429 Too Many Requests. Empty unless replaced with --build-context gradle-seed=DIR, where DIR
# contains caches/modules-2; the checksums of backend/gradle/verification-metadata.xml apply.
# DIR may also contain caches/build-cache-1 with compiled classes, which Gradle uses only for
# identical sources, dependencies and compiler settings.
FROM scratch AS gradle-seed

FROM eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:c7eef3dfeb81468533ea48c67bddaa8c7ca916454259e4d0d734d12bcff8e125 AS backend
WORKDIR /src
COPY gradlew ./
COPY gradle/ gradle/
COPY backend/ backend/
COPY --from=frontend /src/frontend/dist/ backend/src/main/resources/static/
RUN --mount=type=cache,target=/root/.gradle \
    --mount=type=bind,from=gradle-seed,target=/gradle-seed \
    if [ -d /gradle-seed/caches/build-cache-1 ]; then \
      mkdir -p /root/.gradle/caches && cp -R /gradle-seed/caches/build-cache-1 /root/.gradle/caches/; \
    fi \
    && GRADLE_RO_DEP_CACHE=/gradle-seed/caches \
      ./gradlew -p backend --no-daemon --build-cache bootJar bootJarLocal

FROM eclipse-temurin:25.0.5.1_2-jre-alpine-3.24@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89 AS runtime
# Security fixes of Alpine packages that are newer than the pinned base image (OSV-Scanner in CI).
RUN apk upgrade --no-cache \
    && addgroup -S -g 10001 vera && adduser -S -u 10001 -G vera -H -s /sbin/nologin vera
WORKDIR /app
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/vera-next.jar"]

FROM runtime AS local
COPY --from=backend --chown=0:0 /src/backend/build/libs/vera-next-local.jar /app/vera-next.jar

FROM runtime AS production
COPY --from=backend --chown=0:0 /src/backend/build/libs/vera-next.jar /app/vera-next.jar
