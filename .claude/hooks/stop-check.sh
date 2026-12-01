#!/usr/bin/env bash
# Stop: schnelle Prüfung der Bereiche, die diese Session bearbeitet hat (aus post-edit.sh).
# Frontend: Typecheck. Backend: Spotless und Kompilieren von Code und Tests (ohne Testlauf).
# Die vollen Prüfungen (npm run check, ./gradlew -p backend check) bleiben bei CI und /speckit-implement.
set -u
input=$(cat)
[[ "$(echo "$input" | jq -r '.stop_hook_active // false')" = "true" ]] && exit 0
sid=$(echo "$input" | jq -r '.session_id // "unknown"')
list="${TMPDIR:-/tmp}/claude-hooks-vera/$sid.files"
[[ -f "$list" ]] || exit 0
root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$root" || exit 0
fail=""
if grep -qE "^$root/frontend/.*\.(ts|tsx)$" "$list"; then
  out=$(cd frontend && ./node_modules/.bin/tsc --noEmit 2>&1) || fail="$fail
Frontend-Typecheck fehlgeschlagen:
$(echo "$out" | tail -30)"
fi
if grep -qE "^$root/backend/.*\.(java|kts)$" "$list"; then
  out=$(./gradlew -q -p backend spotlessCheck compileJava compileTestJava 2>&1) || fail="$fail
Backend (Spotless/Kompilieren) fehlgeschlagen:
$(echo "$out" | tail -40)"
fi
if [[ -n "$fail" ]]; then
  echo "$fail" >&2
  exit 2
fi
rm -f "$list"
exit 0
