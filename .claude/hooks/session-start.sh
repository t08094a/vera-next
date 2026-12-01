#!/usr/bin/env bash
# SessionStart: aktuelles Spec-Kit-Feature und offene Tasks in den Kontext laden.
set -u
root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$root" || exit 0
dir=$(jq -r '.feature_directory // empty' .specify/feature.json 2>/dev/null)
[[ -n "$dir" ]] || exit 0
tasks="$dir/tasks.md"
branch=$(git branch --show-current 2>/dev/null)
msg="Spec-Kit-Feature: $dir (Branch: ${branch:-unbekannt})."
if [[ -f "$tasks" ]]; then
  open=$(grep -c '^- \[ \]' "$tasks")
  done=$(grep -c '^- \[[xX]\]' "$tasks")
  next=$(grep -m3 '^- \[ \]' "$tasks" | cut -c1-140)
  msg="$msg Tasks: $done erledigt, $open offen. Nächste offene Tasks:
$next"
fi
jq -n --arg c "$msg" '{hookSpecificOutput:{hookEventName:"SessionStart",additionalContext:$c}}'
