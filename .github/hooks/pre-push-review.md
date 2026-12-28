# Hook: Before a push (coordinator)

No `git push` happens until the code reviewer has passed the exact commit being pushed.

- [ ] Every change is committed (`git status` is clean), and `pre-commit-check.md` was run.
- [ ] The `code-reviewer` agent got a scope, small or full (`code-reviewer.md`, "Review scope"), reviewed `HEAD` and returned `PASS`.
- [ ] Each Blocker or Major finding was sent to its owner, fixed, committed, and **reviewed again**.
      A new commit always needs a new review.
- [ ] Minor findings are fixed or listed under "Open issues" in `docs/durum.md`.
- [ ] The coordinator wrote the passed SHA to `.claude/state/review-passed`
      (`git rev-parse HEAD > .claude/state/review-passed`).
- [ ] The user approved the push (repository, branch, public/private for a new repository).

## Enforcement
`.claude/hooks/require-review-before-push.sh` blocks any `git push` when
`.claude/state/review-passed` is missing or does not match `HEAD`.
`.claude/state/` is git-ignored.
