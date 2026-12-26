# Skill: Maintainability (habits to avoid)

Three habits caused most problems in the review of 2026-12-25. Each has a rule and a check.

| Habit | Rule | Checked by |
|---|---|---|
| Copying a value and writing "must match" | Keep one source and read it from there. If a second copy cannot be avoided (another language or a file format), add it to `LINKED_VALUES` | `scripts/check-habits.mjs` |
| Carrying on after a failure with only a log line | Visitor requests may degrade quietly. Startup, builds and tests must **stop** with a message that says how to fix it. A broad catch needs a one-line `WHY:` next to it | Checkstyle `IllegalCatch`, `EmptyCatchBlock`; `check-habits.mjs` for the frontend |
| Copying a small helper or markup block | The second use moves it to a shared place | `check-habits.mjs` (helper written twice, frontend file over 300 lines); Checkstyle `MethodLength` |

## Also
- A skipped test is not a passed test. Tests that need Docker are tagged `mongo` and fail without it;
  opt out openly with `-DexcludedGroups=mongo`.
- An opt-out (`ALLOW_MISSING_OFFICE=true`) must be explicit and named after what it allows.
- Never silence a check to get a green result. Fix the cause, or change the rule here and say why.

## Tests
- Test behaviour a visitor, the firm or an operator would notice, at the lowest level that shows it.
- Do not repeat a framework's own guarantees, or the same case at two levels, without a reason.
- A test helper that needs its own explanation is too complex: split it, or test something simpler.
