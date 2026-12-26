# .github: AI context (spec-driven)

This folder tells every AI agent **who it is, what it may touch, and how to do the work**.
It is plain Markdown so humans and any AI tool can read it.

| Folder | Answers | Read when |
|---|---|---|
| `agents/` | Who am I? What do I own? What must I never do? | At the start of every task |
| `prompts/` | How is this kind of task written down? | When starting a task of that kind |
| `skills/` | What are the rules of this stack or domain? | When the agent file lists them |
| `hooks/` | What must I check before and after? | Before a task, before a commit, after a task |

## Spec vs. enforcement
A Markdown rule only *asks* an agent to behave. The rules that must hold are also
**enforced** in `.claude/`:

- `.claude/agents/`: each subagent's tool list (the BA has no file, shell, console or network tools)
- `.claude/hooks/block-code-urls.sh`: blocks browser URLs that would show code or raw API data
- `.claude/hooks/require-review-before-push.sh`: blocks `git push` until the code reviewer passed `HEAD`
- `.claude/settings.json`: registers those hooks
- `scripts/check-habits.mjs` and `checkstyle.xml`: the habits in `skills/maintainability.md`
- `.github/workflows/ci.yml`: runs every check and test on pull requests and on pushes to `main`

The BA's instructions are copied into `.claude/agents/business-analyst.md`, because the BA
cannot read files. Keep the copy in sync with `agents/business-analyst.md`.
See `docs/adr/0002-ai-context-structure.md`.

## Flow of one feature
```
coordinator ──task──▶ backend-bff ──contract + handoff──▶ frontend ──"ready"──▶ coordinator
     ▲                                                                              │
     └──── findings-to-tasks ◀── report ◀── business-analyst ◀── review packet ─────┘

coordinator ──commit──▶ code-reviewer ──PASS──▶ push   (BLOCK → owner fixes → review again)
```
