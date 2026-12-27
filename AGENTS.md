# AGENTS.md

Rules for any AI coding agent in this repository. The full spec is in `.github/`
(start with `.github/README.md` and `docs/durum.md`); Claude Code also reads `CLAUDE.md`.

## Code comments
- Do not write comments that describe what the code does; use clear names instead.
- Only comment to explain a reason that is not obvious from the code: `// WHY: ...`
  (`# WHY: ...` in YAML, compose, `.env.example`, Dockerfiles and scripts). Keep each one to one line.
- After changing Java files, run `./mvnw validate` in the repo root and fix any violations.

## Habits
Keep one source for each value, stop on build/startup/test failures, and share helpers instead of copying them.
Read `.github/skills/maintainability.md` and run `node scripts/check-habits.mjs` before you finish.

## Before a push
The `code-reviewer` agent must return `PASS` on `HEAD` (`.github/hooks/pre-push-review.md`).
