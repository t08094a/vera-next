#!/usr/bin/env bash
# Prepares the end-to-end tests. The parts do not depend on each other and run at the same time:
# local secrets and Gradle seed, browser with the npm packages, database image, and the image
# stages that need no Gradle (the build of the application image then finds them in its cache).
#
# Usage: .github/scripts/e2e-prepare.sh
# Every part writes its own log; all logs are printed, and any failure ends the step.
set -euo pipefail

logs="$(mktemp -d)"
trap 'rm -rf "$logs"' EXIT

# Writes .env (invented test data only) and sets VERA_GRADLE_SEED for the following steps.
secrets_and_seed() {
  .github/scripts/gradle-seed.sh generateLocalSecrets
}

# npm packages of the tests, Chromium, and Firefox for the test files of the preview (032), with their
# system libraries.
browser() {
  cd frontend
  npm ci --ignore-scripts
  npx --no-install playwright install --with-deps chromium firefox
}

# compose.yaml requires the passwords even for a pull; .env does not exist yet.
database_image() {
  MONGO_ROOT_PASSWORD=unused MONGO_APP_PASSWORD=unused docker compose pull --quiet mongodb
}

# The two stages of the Dockerfile around the backend build.
image_stages() {
  docker build --progress plain --target frontend .
  docker build --progress plain --target runtime .
}

parts=(secrets_and_seed browser database_image image_stages)
pids=()
for part in "${parts[@]}"; do
  (
    set -euo pipefail
    SECONDS=0
    "$part"
    echo "Finished after $SECONDS s"
  ) >"$logs/$part.log" 2>&1 &
  pids+=("$!")
done

failed=0
for index in "${!parts[@]}"; do
  part="${parts[$index]}"
  status=0
  wait "${pids[$index]}" || status=$?
  echo "::group::$part (exit $status)"
  cat "$logs/$part.log"
  echo "::endgroup::"
  if [[ $status -ne 0 ]]; then
    echo "::error::Preparation failed: $part (exit $status)"
    failed=1
  fi
done
exit "$failed"
