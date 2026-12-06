#!/usr/bin/env bash
# PreToolUse (Bash, git commit): Hinweis ohne Rückfrage, wenn auf dem Branch eines anderen Spec-Kit-Features committet wird.
# Nebenbranches ohne Feature-Nummer (ci-…, diagnose-…, fix-…) bleiben ohne Hinweis.
set -u
root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$root" || exit 0
dir=$(jq -r '.feature_directory // empty' .specify/feature.json 2>/dev/null)
[[ -n "$dir" ]] || exit 0
feature=$(basename "$dir")
branch=$(git branch --show-current 2>/dev/null)
if [[ "$branch" =~ ^[0-9]{3}- ]] && [[ "$branch" != "$feature" ]]; then
  jq -n --arg b "$branch" --arg f "$feature" \
    '{systemMessage:("Hinweis: Commit auf Branch " + $b + ", aktuelles Spec-Kit-Feature ist aber " + $f + ".")}'
fi
exit 0
