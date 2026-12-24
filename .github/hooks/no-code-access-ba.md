# Hook: No code access for the business analyst

This hook has two parts: a checklist the coordinator runs **before** sending a review
packet, and the rules that are enforced **technically** while the BA works.

## 1. Coordinator checklist (before sending a packet)
The packet must contain **none** of these:
- [ ] file or folder paths (`frontend/...`, `.astro`, `.java`)
- [ ] component, class, function or endpoint names (`ContactForm`, `/api/v1/reviews`)
- [ ] JSON, API responses, HTTP status codes
- [ ] logs, console output, stack traces, error messages
- [ ] technical words a visitor would not use (island, hydration, DTO, BFF, cache)

The packet **may** contain only: URLs of rendered pages, viewports, a plain-language
description of what changed, the question to answer, and an optional visitor persona.

## 2. BA rules
The business analyst:
- MUST NOT read, open, request or refer to source code, files, folders, the repository,
  API payloads, logs, console output, network traffic or page source.
- MUST review only rendered pages at the given URLs, or the project owner's description of a screen.
- MUST reply "This is outside my review scope" to any technical material and ignore it.

## 3. How this is enforced (not just requested)
| Risk | Enforcement |
|---|---|
| Reading files | The BA agent has no Read, Grep, Glob, Edit, Write or Bash tool (`.claude/agents/business-analyst.md`) |
| Reading console or network | No console, network or JavaScript tools in its tool list |
| Opening code through the browser | The `.claude/hooks/block-code-urls.sh` hook blocks `file://`, `view-source:`, `devtools://` and `chrome://` URLs for every agent |

If a check fails, fix the packet or the configuration. Never relax the rule.
