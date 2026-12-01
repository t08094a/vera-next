#!/usr/bin/env bash
# PostToolUse (Edit|Write): bearbeitete Datei für den Stop-Hook dieser Session merken und
# Frontend-Dateien mit ESLint und Prettier prüfen. Befunde gehen als Rückmeldung an Claude
# (exit 2); der Edit selbst bleibt bestehen.
set -u
input=$(cat)
f=$(echo "$input" | jq -r '.tool_response.filePath // .tool_input.file_path // empty')
sid=$(echo "$input" | jq -r '.session_id // "unknown"')
[[ -n "$f" ]] || exit 0
state="${TMPDIR:-/tmp}/claude-hooks-vera"
mkdir -p "$state" && echo "$f" >> "$state/$sid.files"
root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
fe="$root/frontend"
case "$f" in
  "$fe"/node_modules/*|"$fe"/coverage/*|"$fe"/dist/*) exit 0 ;;
  "$fe"/*.ts|"$fe"/*.tsx|"$fe"/*.js|"$fe"/*.mjs) ;;
  *) exit 0 ;;
esac
[[ -f "$f" ]] || exit 0
cd "$fe" || exit 0
out=$( { ./node_modules/.bin/eslint --max-warnings 0 "$f" && ./node_modules/.bin/prettier --check "$f"; } 2>&1 )
if [[ $? -ne 0 ]]; then
  echo "Lint/Format-Befund in $f:" >&2
  echo "$out" | tail -40 >&2
  exit 2
fi
exit 0
