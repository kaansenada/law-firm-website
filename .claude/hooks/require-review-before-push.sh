#!/usr/bin/env bash

input="$(cat)"
# WHY: only the command counts, or a description that mentions a push would block it; an unknown shape is scanned whole.
command_json="$(printf '%s' "$input" | grep -oE '"command"[[:space:]]*:[[:space:]]*"([^"\\]|\\.)*"')"

# WHY: the input is JSON, so escapes are undone first; line continuations become spaces and newlines become separators.
command_text="$(printf '%s' "${command_json:-$input}" | sed -E 's/(\\\\|`)(\\r)?\\n/ /g; s/\\\\/\//g; s/(\\r)?\\n/ ; /g; s/\\t/ /g; s/\\"/"/g')"

# WHY: known limits: aliases and quotes nested inside $(...) are missed, and text that only mentions a push is blocked; this catches mistakes, not evasion.
value="(\"[^\"]*\"|'[^']*'|\\$\([^)]*\)|[^[:space:];|&\"'])+"
redirect="[0-9]*[<>]+&?[[:space:]]*$value"
option="($redirect|-[Cc][[:space:]]+$value|--(git-dir|work-tree|namespace|exec-path|config-env|attr-source)[[:space:]]+$value|-[^[:space:];|&\"']*$value?)"
git_push="(^|[^[:alnum:]_.-])git(\\.exe)?[\"']?([[:space:]]+$option)*[[:space:]]+[\"']?((subtree[[:space:]]+)?push|send-pack)([^[:alnum:]_-]|\$)"

printf '%s' "$command_text" | grep -qE -- "$git_push" || exit 0

root="${CLAUDE_PROJECT_DIR:-.}"
head="$(git -C "$root" rev-parse HEAD 2>/dev/null)"
[ -z "$head" ] && exit 0

marker="$root/.claude/state/review-passed"
passed="$(tr -d '[:space:]' < "$marker" 2>/dev/null)"

if [ "$passed" != "$head" ]; then
  echo "Blocked by .claude/hooks/require-review-before-push.sh: HEAD $head has not passed code review." >&2
  echo "Run the code-reviewer agent, fix Blocker/Major findings, then write the passed SHA to .claude/state/review-passed. See .github/hooks/pre-push-review.md." >&2
  exit 2
fi

exit 0
