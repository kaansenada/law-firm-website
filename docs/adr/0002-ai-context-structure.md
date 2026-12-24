# ADR 0002: AI context structure and agent boundaries

**Status:** ACCEPTED (2026-12-21)

## Context
Three AI agents build and review this project. Their boundaries must be clear to humans
and must actually hold, not just be politely requested.

## Decision
1. **`.github/` is the spec.** It holds agents, prompts, skills and hooks as plain Markdown that
   any AI tool or human can read.
2. **`.claude/` enforces the spec** for Claude Code:
   - `.claude/agents/*.md` give each subagent a **tool list**. Leaving out a tool is the
     strongest boundary there is.
   - `.claude/settings.json` registers a PreToolUse **hook** that blocks browser URLs which would
     expose code or raw API data.
3. **Business-analyst input is the live site (option A).** The BA opens the production
   preview in the browser. It has no file, shell, console or network tools.
   Because it cannot read files, its instructions are copied into its `.claude` adapter
   instead of pointing to `.github`.
4. **Markdown hooks are checklists, not guardrails.** Anything that must never happen is
   enforced in `.claude/`; the Markdown explains why.

## Consequences
- Two copies of the BA instructions must be kept in sync.
- Adding a tool to an agent is an architectural change and needs a new ADR.
- If another AI tool is used later, it needs its own enforcement adapter. `.github/` stays the same.
