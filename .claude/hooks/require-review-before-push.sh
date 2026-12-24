#!/usr/bin/env bash

input="$(cat)"

printf '%s' "$input" | sed -E 's/stash[[:space:]]+push/stash/g' | grep -qE 'git[^|;&"]*[[:space:]]push([[:space:]]|"|$)' || exit 0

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
