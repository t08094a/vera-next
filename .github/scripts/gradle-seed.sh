#!/usr/bin/env bash
# Builds the JARs of the image once on the runner, where setup-gradle caches the dependencies, and
# hands the dependencies to the Docker build as read-only Gradle cache (Dockerfile stage
# gradle-seed). Without it every image build downloads them again from Maven Central, which
# refuses shared CI addresses with 429 Too Many Requests.
#
# Usage: .github/scripts/gradle-seed.sh [further Gradle tasks]
# Sets VERA_GRADLE_SEED for the following steps (compose.yaml) and the step output dir
# (docker/build-push-action; an output, unlike $GITHUB_ENV, is visible to workflow linters).
set -euo pipefail

# Maven Central may still refuse a download: up to three attempts, waiting 30 and then 60 seconds.
for attempt in 1 2 3; do
  if ./gradlew -p backend "$@" bootJar bootJarLocal; then
    break
  fi
  if [[ $attempt -eq 3 ]]; then
    exit 1
  fi
  echo "::warning::Gradle failed (attempt $attempt of 3)"
  sleep $((attempt * 30))
done

# A read-only cache must not contain lock files (Gradle user guide, "Sharing dependency caches").
./gradlew --stop
seed="$RUNNER_TEMP/gradle-seed"
mkdir -p "$seed/caches"
rsync -a --exclude '*.lock' --exclude 'gc.properties' "$HOME/.gradle/caches/modules-2" "$seed/caches/"
echo "VERA_GRADLE_SEED=$seed" >> "$GITHUB_ENV"
echo "dir=$seed" >> "$GITHUB_OUTPUT"
