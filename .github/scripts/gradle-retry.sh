#!/usr/bin/env bash
# Runs ./gradlew with the given arguments and repeats it only if Maven Central refused a download
# with 429 Too Many Requests (shared CI addresses, Sonatype FAQ "429 Too Many Requests"). Any other
# failure, such as a failing test or a compile error, ends the step at once, so it stays visible.
#
# Usage: .github/scripts/gradle-retry.sh -p backend check
set -euo pipefail

log="$(mktemp)"
trap 'rm -f "$log"' EXIT

for attempt in 1 2 3; do
  status=0
  ./gradlew "$@" 2>&1 | tee "$log" || status=$?
  if [[ $status -eq 0 ]]; then
    exit 0
  fi
  if ! grep -q "Received status code 429" "$log" || [[ $attempt -eq 3 ]]; then
    exit "$status"
  fi
  echo "::warning::Maven Central answered 429 Too Many Requests (attempt $attempt of 3)"
  sleep $((attempt * 60))
done
