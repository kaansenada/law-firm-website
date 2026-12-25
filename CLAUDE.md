# Law Firm Website (Turkish) — BFF monorepo

This is a learning project: the **structure** matters as much as the features.
All AI rules live in `.github/` (the spec). `.claude/` only enforces them for Claude Code.

**Scope:** the site runs locally only (education and a CV portfolio); it will not be published. Go-live work
(domain, hosting, firm approval) is out of scope, but build and review everything to production standards.
The repo is public, so tracked files keep fictional placeholder data.

## You are the coordinator
Read `.github/agents/coordinator.md` before planning any work. Delegate building to the
subagents; do not build features in the main session.

**Small-fix exception:** the main session may make a fix itself when it touches at most 2 files and about
20 lines, and does not change the contract, dependencies, security, personal data or config. Follow the owning agent's
rules, run its checks, and still get the `code-reviewer` `PASS` before a push.

| Subagent | Spec | Writes |
|---|---|---|
| `backend-bff` | `.github/agents/backend-bff.md` | `contracts/`, `bff-java/`, `infra/compose/` |
| `frontend` | `.github/agents/frontend.md` | `frontend/` |
| `business-analyst` | `.github/agents/business-analyst.md` | nothing; reviews the rendered site only |
| `code-reviewer` | `.github/agents/code-reviewer.md` | nothing; reviews the diff before every push |

## Never
- Push before `code-reviewer` returns `PASS` on `HEAD` (`.github/hooks/pre-push-review.md`;
  a hook blocks `git push` otherwise).
- Send the business analyst code, file paths, API payloads, logs or technical terms
  (`.github/hooks/no-code-access-ba.md`).
- Let the frontend call anything except the BFF endpoints in `contracts/openapi.yaml`.
- Store Google reviews or log personal data.
- Ship the reviews section or promotional wording before the firm approves it
  (`.github/skills/legal-content-tone.md`).

## Talking to the user
- **Restate first:** whenever the user asks you to do or explain something, start your reply with
  "What I understood:" and one or two sentences restating the request, then act or answer.
  If the restatement shows the request is unclear, ask before acting.

## Code comments
- Do not write comments that describe what the code does; use clear names instead.
- Only comment to explain a reason that is not obvious from the code: `// WHY: ...`
  (`# WHY: ...` in YAML, compose, `.env.example`, Dockerfiles and scripts). Keep each one to one line.
- When you finish, run `./mvnw validate` in `bff-java/` and fix any violations (Checkstyle flags every
  Java comment line that does not start with `WHY:`).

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
- **Delegate** full test runs, log analysis and broad code searches to a subagent. It returns
  only a short summary: pass/fail, relevant errors, file paths.

## Where things are
- `docs/durum.md`: current status. Read this first in a new session.
- `.github/agents/`: roles and boundaries
- `.github/prompts/`: task templates
- `.github/skills/`: stack and domain rules
- `.github/hooks/`: checklists to run before and after tasks
- `docs/adr/`: decisions · `docs/reviews/`: BA reports
