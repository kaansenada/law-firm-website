# AGENTS.md

Rules for any AI coding agent in this repository. The full spec is in `.github/`
(start with `.github/README.md` and `docs/durum.md`); Claude Code also reads `CLAUDE.md`.

## Code comments
- Do not write comments that describe what the code does; use clear names instead.
- Only comment to explain a reason that is not obvious from the code: `// WHY: ...`
  (`# WHY: ...` in YAML, compose, `.env.example`, Dockerfiles and scripts). Keep each one to one line.
- When you finish, run `./mvnw validate` in `bff-java/` and fix any violations.

## Before a push
The `code-reviewer` agent must return `PASS` on `HEAD` (`.github/hooks/pre-push-review.md`).
