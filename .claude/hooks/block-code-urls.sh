#!/usr/bin/env bash

input="$(cat)"

url="$(printf '%s' "$input" \
  | grep -oE '"url"[[:space:]]*:[[:space:]]*"[^"]*"' \
  | head -n 1 \
  | sed -E 's/^"url"[[:space:]]*:[[:space:]]*"//; s/"$//' \
  | tr '[:upper:]' '[:lower:]')"

[ -z "$url" ] && exit 0

block() {
  echo "Blocked by .claude/hooks/block-code-urls.sh: $1 ($url)." >&2
  echo "Browsers in this project may open rendered pages only. See .github/hooks/no-code-access-ba.md." >&2
  exit 2
}

case "$url" in
  file:*|view-source:*|devtools:*|chrome:*|edge:*|about:*) block "local file or browser-internal URL" ;;
esac

case "$url" in
  */src/*|*/@fs/*|*/@vite/*|*/@id/*|*/node_modules/*) block "source code served by the dev server" ;;
  */api/*|*/api|*/actuator*) block "raw API or server internals" ;;
esac

exit 0
