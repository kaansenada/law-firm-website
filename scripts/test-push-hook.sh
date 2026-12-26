#!/usr/bin/env bash

root="$(cd "$(dirname "$0")/.." && pwd)"
hook="$root/.claude/hooks/require-review-before-push.sh"
sandbox="$(mktemp -d)"
trap 'rm -rf "$sandbox"' EXIT
git -C "$sandbox" init -q
git -C "$sandbox" -c user.name=test -c user.email=test@example.com commit -q --allow-empty -m init
failures=0

expect() {
  local expected="$1" json="$2" actual
  printf '%s' "$json" | CLAUDE_PROJECT_DIR="$sandbox" bash "$hook" 2>/dev/null
  actual=$?
  if [ "$actual" -ne "$expected" ]; then
    echo "FAIL: expected exit $expected, got $actual: $json"
    failures=$((failures + 1))
  fi
}

while IFS= read -r json; do expect 2 "$json"; done <<'CASES'
{"tool_input":{"command":"git push"}}
{"tool_input":{"command":"git push origin main"}}
{"tool_input":{"command":"git push; echo done"}}
{"tool_input":{"command":"git push&&echo ok"}}
{"tool_input":{"command":"(git push)"}}
{"tool_input":{"command":"cd x && git push"}}
{"tool_input":{"command":"git add .\ngit push"}}
{"tool_input":{"command":"git \\\n  push"}}
{"tool_input":{"command":"git -C \"D:/x y\" push origin main"}}
{"tool_input":{"command":"git -C D:\\new\\repo push"}}
{"tool_input":{"command":"git -C 'a b' -c push.default=current push"}}
{"tool_input":{"command":"git --git-dir=\"a b/.git\" push"}}
{"tool_input":{"command":"git --git-dir .git --no-pager push"}}
{"tool_input":{"command":"git.exe push"}}
{"tool_input":{"command":"& \"C:\\Program Files\\Git\\cmd\\git.exe\" push"}}
{"tool_input":{"command":"git -C $(git rev-parse --show-toplevel) push"}}
{"tool_input":{"command":"git -C \"$(git rev-parse --show-toplevel)\" push"}}
{"tool_input":{"command":"git -c user.name=\"a b\" push"}}
{"tool_input":{"command":"git 2>/dev/null push"}}
{"tool_input":{"command":"git --attr-source HEAD push"}}
{"tool_input":{"command":"git subtree push --prefix=x origin main"}}
{"tool_input":{"command":"git send-pack origin main"}}
{"tool_input":{"description":"Publish","command":"git push"}}
CASES

while IFS= read -r json; do expect 0 "$json"; done <<'CASES'
{"tool_input":{"command":"git status"}}
{"tool_input":{"command":"git stash push -m wip"}}
{"tool_input":{"command":"git commit -m 'explain push rules'"}}
{"tool_input":{"command":"git log --grep push"}}
{"tool_input":{"command":"bash scripts/test-push-hook.sh"}}
{"tool_input":{"command":"cat .github/hooks/pre-push-review.md"}}
{"tool_input":{"command":"git status","description":"Check state before git push"}}
{"tool_input":{"command":"git --no-pager stash push -m wip"}}
CASES

mkdir -p "$sandbox/.claude/state"
git -C "$sandbox" rev-parse HEAD > "$sandbox/.claude/state/review-passed"
expect 0 '{"tool_input":{"command":"git push; echo done"}}'

[ "$failures" -eq 0 ] && echo "push hook: all cases pass"
exit "$((failures > 0))"
