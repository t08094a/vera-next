#!/usr/bin/env bash
# PreToolUse (Bash, git commit): Rückfrage, wenn der Branch nicht zum aktuellen Spec-Kit-Feature passt.
set -u
root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$root" || exit 0
dir=$(jq -r '.feature_directory // empty' .specify/feature.json 2>/dev/null)
[[ -n "$dir" ]] || exit 0
feature=$(basename "$dir")
branch=$(git branch --show-current 2>/dev/null)
if [[ -n "$branch" ]] && [[ "$branch" != "$feature" ]]; then
  jq -n --arg b "$branch" --arg f "$feature" '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"ask",
    permissionDecisionReason:("Commit auf Branch " + $b + ", aktuelles Spec-Kit-Feature ist aber " + $f + ".")}}'
fi
exit 0
