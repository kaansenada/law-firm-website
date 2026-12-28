# Law Firm Website (Turkish) — BFF monorepo

This is a learning project: the **structure** matters as much as the features.
Agent roles and stack rules live in `.github/` (the spec), and `.claude/` enforces them for Claude Code.
This file holds the rules for the main session.

**Scope:** the site runs locally only (education and a CV portfolio); it will not be published. Go-live work
(domain, hosting, firm approval) is out of scope, but build and review everything to production standards.
The repo is public, so tracked files keep fictional placeholder data.

## You are the coordinator
Read `.github/agents/coordinator.md` before planning any work. Features and larger changes go to the
subagent that owns the folder, because practising this split is part of the project. Answer questions,
investigate and plan in the main session. Send follow-up work to the subagent that already has the context.

**Small-fix exception:** the main session may make a fix itself when it touches at most 2 files and about
20 lines, and does not change the contract, dependencies, security, personal data or config. Follow the owning agent's
rules, run its checks, and still get the `code-reviewer` `PASS` before a push.

| Subagent | Spec | Writes |
|---|---|---|
| `backend-bff` | `.github/agents/backend-bff.md` | `apps/*-bff/`, `services/`, `libs/`, `contracts/`, `infra/compose/`, root Java build files |
| `frontend` | `.github/agents/frontend.md` | `apps/*-web/` |
| `business-analyst` | `.github/agents/business-analyst.md` | nothing; reviews the rendered site only |
| `code-reviewer` | `.github/agents/code-reviewer.md` | nothing; reviews before every push: the diff for small fixes, the whole project for the rest |

## Never
- Push before `code-reviewer` returns `PASS` on `HEAD` (`.github/hooks/pre-push-review.md`;
  a hook blocks `git push` otherwise).
- Send the business analyst code, file paths, API payloads, logs or technical terms
  (`.github/hooks/no-code-access-ba.md`).
- Let a frontend call anything except its own BFF: `contracts/public-bff.yaml` for the public site, `contracts/staff-bff.yaml` for the staff inbox.
- Store Google reviews or log personal data.
- Turn the reviews section on by default, or use promotional wording. A local demo may show the section with
  made-up sample reviews (`.github/skills/legal-content-tone.md`).

## Code comments
- Do not write comments that describe what the code does; use clear names instead.
- Only comment to explain a reason that is not obvious from the code: `// WHY: ...`
  (`# WHY: ...` in YAML, compose, `.env.example`, Dockerfiles and scripts). Keep each one to one line.
- After changing Java files, run `./mvnw validate` in the repo root and fix any violations (Checkstyle flags
  every Java comment line that does not start with `WHY:`).

## Habits (checked)
- One source for each value; stop on build, startup and test failures; share helpers instead of copying them.
  Rules: `.github/skills/maintainability.md`. Check: `node scripts/check-habits.mjs`.

## Context management
- **Task finished:** update `docs/durum.md` (what was done, what is next, open issues), then
  remind the user to run `/clear`. Keep it short: move finished work to `docs/reference/durum-arsiv.md`,
  and read that archive only when a task needs the history.
- **Long task still going:** suggest that the user run `/compact`, and say what to preserve.
- **When compacting, always preserve:** API decisions (contract and ADRs), the list of modified files,
  and unresolved errors.
- **Vague request** (for example "fix the backend"): ask which file or behaviour is meant
  *before* scanning the codebase.
- **Read only the files the current task needs.** Start from `docs/durum.md` and the relevant
  `.github` spec, not from a broad search.
- **Large output:** run checks in the main session and print only the result and the errors. Use a subagent
  when a broad search or a long log would fill the context; it returns only a short summary:
  pass/fail, relevant errors, file paths.

## Where things are
- `apps/`: each frontend (`*-web`) and its BFF (`*-bff`) · `contracts/`: one API file per backend
- `docs/durum.md`: current status. Read this first in a new session.
- `.github/agents/`: roles and boundaries
- `.github/prompts/`: task templates
- `.github/skills/`: stack and domain rules
- `.github/hooks/`: checklists to run before and after tasks
- `docs/adr/`: decisions · `docs/reviews/`: BA reports
