# ADR 0005: Folder layout for several frontends and backends

**Status:** ACCEPTED (2026-12-27)

## Context
The repo had one frontend (`frontend/`) and one backend (`bff-java/`). A staff inbox is planned, with its own BFF and a
contact service behind both BFFs. The old names suggest that there is only ever one of each.

## Options
| Option | For | Against |
|---|---|---|
| **`apps/` and `services/`, with paired names** | Common in monorepos; a frontend and its BFF sit side by side; folder name patterns match the agents' ownership | Everything moves once |
| By audience (`public/`, `staff/`) | Shows which BFF belongs to which frontend most clearly | Less common; each agent owns parts of several folders |
| Everything at the top level | Least work | Five applications mixed with docs and scripts |

## Decision
1. **`apps/`** holds what a user's browser reaches: each frontend (`<name>-web`) and its BFF (`<name>-bff`).
2. **`services/`** holds internal backends that browsers never call.
3. **`libs/`** holds Java code that more than one backend uses. Business rules do not go there.
4. **`contracts/`** holds one API file per backend, named after it.
5. `services/` and `libs/` are created when they have content.

## Consequences
- One parent `pom.xml` in the repo root holds the shared versions and the Checkstyle setup. Maven runs from the root.
- The Docker build context is the repo root. The root `.dockerignore` is an allow-list, so a new module must be added to it.
- The `frontend` agent owns `apps/*-web/`. The `backend-bff` agent owns `apps/*-bff/`, `services/`, `libs/`, `contracts/`,
  `infra/compose/` and the root Java build files.
- Older specs, plans and reviews keep the old paths, because they describe the project as it was.
