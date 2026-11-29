#!/usr/bin/env bash
# PreToolUse (Edit|Write): Änderungen an Constitution und Spec-Kit-Templates nur nach Rückfrage.
set -u
f=$(jq -r '.tool_input.file_path // empty')
case "$f" in
  */.specify/memory/constitution.md|*/.specify/templates/*)
    jq -n --arg f "$f" '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"ask",
      permissionDecisionReason:("Geschützte Spec-Kit-Datei: " + $f + ". Die Constitution ändert nur /speckit-constitution, Templates nur bewusst.")}}'
    ;;
esac
exit 0
