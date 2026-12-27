# Folder Move Implementation Plan (step 1 of 3)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the project to the `apps/` + `services/` layout with no change in behaviour, so that the contact service and the staff inbox have a clear place.

**Architecture:** `frontend/` becomes `apps/public-web/` and `bff-java/` becomes `apps/public-bff/`. A parent Maven build at the repo root holds the shared versions and Checkstyle setup. Each task leaves the repo building and passing its tests.

**Tech Stack:** Java 21, Spring Boot 4.2.1, Maven 3 (wrapper), Astro 7, Node 22+, Docker Compose, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-27-staff-inbox-and-two-bffs-design.md`, section "Step 1: move the folders".

Steps 2 (contact service) and 3 (staff inbox) get their own plans after this one is pushed, written against the new paths.

## Global Constraints

- No behaviour changes: no new features, no dependency or version changes, no changes to API shapes, texts or defaults.
- Move files with `git mv`. Do not reformat moved files.
- These stay the same: environment variable names, the `bff.*` configuration prefix, ports 8080 and 4321, the compose project name `lawfirm`, the volume `mongo-data`, Java class names, CI job ids, and the agent names `frontend` and `backend-bff`.
- Never read, print, move or commit `infra/compose/.env`.
- Never edit dated documents: `docs/superpowers/` and `docs/reviews/`. ADRs 0001–0003 also stay as they are.
- Comments follow `CLAUDE.md`: only one-line `WHY:` reasons.
- `services/` and `libs/` are created in step 2, when they have content.
- Work on the branch `refactor/apps-services-layout`. Commit after each task. Push only in Task 6.
- End commit messages with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

## Review Focus

Things that could go wrong without any existing test noticing:

1. Checkstyle or the tests stop running after the move, and the build still looks green → Task 3 steps 6 and 7.
2. The repo root becomes the Docker build context, so `.env` or other private files are sent to the build → Task 4 step 3.
3. The old `bff` container keeps port 8080, so the "new" site is really tested against the old app → Task 6 step 2.
4. Stored messages disappear because compose creates a new volume → Task 6 steps 1 and 2.
5. The documented start command fails on Windows from the new root wrapper → Task 3 step 8.

---

### Task 1: Starting point (coordinator)

**Files:** the six files with pending edits, the approved design, and this plan.

- [ ] **Step 1:** Show the user `git diff` for `CLAUDE.md`, `.claude/agents/*.md` and `.github/agents/code-reviewer.md`, and get a yes to commit them as they are.
- [ ] **Step 2:** Create the branch: `git switch -c refactor/apps-services-layout`.
- [ ] **Step 3:** Commit the six files: `chore: set a model per agent and add a security review checklist`.
- [ ] **Step 4:** Commit the design and this plan: `docs: design for the staff inbox and plan for the folder move`.
- [ ] **Step 5:** Record the baseline numbers that later tasks compare with. Run and note the test counts:
  - in `bff-java/`: `./mvnw -B verify` (measured 2026-12-27: 148 tests, 0 failures, 0 skipped; CI agrees)
  - in `frontend/`: `npm test` (measured 2026-12-27: 102 tests)

  Expected: both pass. If not, stop and report; do not start the move on a failing baseline.

### Task 2: Move the public site (`frontend` agent)

**Files:**
- Move: `frontend/` → `apps/public-web/`
- Modify: `apps/public-web/package.json`, `apps/public-web/package-lock.json`, `.gitignore`, `.claude/launch.json`, `.github/workflows/ci.yml`, `scripts/check-habits.mjs`

The last four are outside the agent's folder; the coordinator allows them for this task only.

**Interfaces:**
- Produces: the folder `apps/public-web/`; the npm package name `law-firm-public-web`; the launch configuration `public-web`.

- [ ] **Step 1:** Stop any dev or preview server that this work started, because Windows will not move a folder in use. If another program holds it, ask the user to close it.
- [ ] **Step 2:** `mkdir -p apps && git mv frontend apps/public-web`
- [ ] **Step 3:** Run `node scripts/check-habits.mjs`. Expected: it FAILS with a missing `frontend/...` file. This proves the check notices wrong paths.
- [ ] **Step 4:** Update the paths:
  - `package.json`: name `law-firm-public-web`; `lint` → `node ../../scripts/check-habits.mjs`; `gen:api` input → `../../contracts/openapi.yaml`. Refresh the lock file's name with `npm install --package-lock-only`; no dependency version may change.
  - `scripts/check-habits.mjs`: `frontend/src...` → `apps/public-web/src...` (three places).
  - `.gitignore`: the three `frontend/` entries become `node_modules/`, `dist/` and `.astro/`, so later apps are covered too.
  - `.claude/launch.json`: name `public-web`, prefix `apps/public-web`.
  - `ci.yml`, job `frontend`: `working-directory: apps/public-web` and `cache-dependency-path: apps/public-web/package-lock.json`.
- [ ] **Step 5:** In `apps/public-web/` run `npm ci`, `npm test`, `npm run lint`, and `ALLOW_MISSING_OFFICE=true npm run build` (Git Bash). Expected: all pass, with the Task 1 test count.
- [ ] **Step 6:** Run `npm run gen:api`, then `git diff --stat -- src/lib/api/schema.d.ts`. Expected: no difference.
- [ ] **Step 7:** `git status --short` shows no `node_modules`, `dist` or `.astro` files. Commit: `refactor: move the public site to apps/public-web`.

### Task 3: Move the BFF under a parent Maven build (`backend-bff` agent)

**Files:**
- Move: `bff-java/` → `apps/public-bff/`; then `mvnw`, `mvnw.cmd` and `.mvn/` from there to the repo root
- Move: `contracts/openapi.yaml` → `contracts/public-bff.yaml`
- Move: package folders `tr/av/lawfirm/bff` → `tr/av/lawfirm/publicbff` in `src/main/java` and `src/test/java`
- Create: `pom.xml` (root)
- Delete: `apps/public-bff/.gitattributes` (the root file already covers both wrapper scripts)
- Modify: `apps/public-bff/pom.xml`, `application.yml`, `OpenApiContract.java`, `MongoTestSupport.java`, `.gitignore`, `.github/workflows/ci.yml`, `scripts/check-habits.mjs`, and the `gen:api` line in `apps/public-web/package.json`

**Interfaces:**
- Produces: root coordinates `tr.av.lawfirm:lawfirm-parent:0.0.1-SNAPSHOT` (packaging `pom`); module artifact `public-bff`; Java base package `tr.av.lawfirm.publicbff`; contract file `contracts/public-bff.yaml`; all Maven commands run from the repo root.

- [ ] **Step 1:** Do the moves with `git mv`. Replace `tr.av.lawfirm.bff` with `tr.av.lawfirm.publicbff` in every Java file.
- [ ] **Step 2:** Create the root `pom.xml`. Its parent is `spring-boot-starter-parent` 4.2.1 and its only module is `apps/public-bff`. Move these from the module into it, unchanged: `java.version`, source encoding, the version properties, `argLine`, the compiler plugin block and the Checkstyle plugin block. Set the Checkstyle location to `${maven.multiModuleProjectDirectory}/checkstyle.xml`, so it works at any module depth.
- [ ] **Step 3:** In the module `pom.xml`: parent `lawfirm-parent` with `<relativePath>../../pom.xml</relativePath>`, artifact and name `public-bff`, and the existing dependencies and `spring-boot-maven-plugin`. In `application.yml`: `spring.application.name: public-bff`.
- [ ] **Step 4:** Update the paths:
  - `OpenApiContract.java`: `Path.of("..", "..", "contracts", "public-bff.yaml")`
  - `MongoTestSupport.java`: `Path.of("..", "..", "infra", "compose", "mongo-init", "init.js")`
  - `scripts/check-habits.mjs`: `bff-java/` → `apps/public-bff/` (four places) and `contracts/openapi.yaml` → `contracts/public-bff.yaml`
  - `apps/public-web/package.json`, `gen:api`: `../../contracts/public-bff.yaml`
  - `.gitignore`: `bff-java/target/` → `target/`
  - `ci.yml`, job `backend`: remove the `defaults` block, so `bash ./mvnw -B verify` runs from the root
- [ ] **Step 5:** From the root: `./mvnw -B clean verify`. Expected: BUILD SUCCESS for the parent and `public-bff`.
- [ ] **Step 6:** Compare the test count with Task 1. Expected: the same number, 0 failures, 0 skipped.
- [ ] **Step 7:** Prove Checkstyle still runs: add the line `// temporary` to `BffApplication.java` and run `./mvnw -B validate`. Expected: it FAILS with "Comment must explain a non-obvious reason". Remove the line and run it again. Expected: it passes.
- [ ] **Step 8:** Prove the Windows start command works. In PowerShell from the root run `.\mvnw.cmd -pl apps/public-bff spring-boot:run` with `OFFICE_NAME` and `OFFICE_ADDRESS` set to the fictional values from `.env.example`, and `SERVER_PORT=8090`, because 8080 is in use. MongoDB must be running. Expected: `http://localhost:8090/actuator/health` returns `UP`. Stop the app.
- [ ] **Step 9:** Run `node scripts/check-habits.mjs`, `npx @redocly/cli lint contracts/public-bff.yaml` (expected: 0 errors and the same 3 warnings as today), and `npm run gen:api` in `apps/public-web/` (expected: no difference in `schema.d.ts`).
- [ ] **Step 10:** Commit: `refactor: move the BFF to apps/public-bff under a parent Maven build`.

### Task 4: Docker image and compose (`backend-bff` agent)

**Files:**
- Create: `.dockerignore` (root)
- Delete: `apps/public-bff/.dockerignore`
- Modify: `apps/public-bff/Dockerfile`, `infra/compose/compose.yaml`, `infra/compose/.env.example`

**Interfaces:**
- Consumes: the root `pom.xml` and the artifact `public-bff` from Task 3.
- Produces: the compose service `public-bff`, built with context `../..` and `dockerfile: apps/public-bff/Dockerfile`.

- [ ] **Step 1:** Write the root `.dockerignore` as an allow-list, so new private files are left out by default:

```
*
!pom.xml
!apps/public-bff/pom.xml
!apps/public-bff/src
```

- [ ] **Step 2:** Change the build stage of the Dockerfile to copy `pom.xml` and `apps/public-bff/pom.xml`, download dependencies, copy `apps/public-bff/src`, and package with `-pl apps/public-bff -am`. The jar is `apps/public-bff/target/public-bff-*.jar`. Correct the `WHY` line about `checkstyle.xml`: it is now left out by `.dockerignore`. The runtime stage does not change.
- [ ] **Step 3:** Prove that nothing private reaches the build. From the root:

```bash
printf 'FROM busybox\nCOPY . /context\nRUN find /context -type f | grep -v "/apps/public-bff/src/"\n' \
  | docker build --no-cache --progress=plain -f - .
```

  Expected: only `/context/pom.xml` and `/context/apps/public-bff/pom.xml` are listed.
- [ ] **Step 4:** In `compose.yaml`, rename the service `bff` to `public-bff` and set the new build context and Dockerfile path. In `.env.example`, change `bff-java/README.md` to `apps/public-bff/README.md` (two places).
- [ ] **Step 5:** `docker compose -f infra/compose/compose.yaml build public-bff`. Expected: the image builds. Do not start the stack yet; Task 6 does.
- [ ] **Step 6:** Commit: `refactor: build the public BFF image from the repo root`.

### Task 5: Rules, agents and documentation (coordinator)

**Files:**
- Create: `docs/adr/0005-folder-layout.md`
- Modify: `CLAUDE.md`, `AGENTS.md`, `README.md`, `apps/public-bff/README.md`, `apps/public-web/src/lib/kvkk/notice.ts` (comment only), `docs/adr/0004-why-a-bff.md` (contract path only), `.claude/agents/{backend-bff,frontend,code-reviewer}.md`, `.github/README.md`, and the files in `.github/{agents,hooks,prompts,skills}/` found by step 4
- Modify, not tracked by git: `docs/durum.md`

- [ ] **Step 1:** Write the new ownership in `CLAUDE.md`, the coordinator's routing table, and both agents' files in `.github/agents/` and `.claude/agents/`:
  - `frontend` writes `apps/*-web/`
  - `backend-bff` writes `apps/*-bff/`, `services/`, `libs/`, `contracts/`, `infra/compose/`, and the root `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, `checkstyle.xml` and `.dockerignore`
  - "May read" and "Never edit" lines follow the same split.
- [ ] **Step 2:** Update commands: Maven runs from the root (`./mvnw validate`, `./mvnw verify`, `./mvnw -pl apps/public-bff spring-boot:run`). Site commands run in `apps/public-web/`. In `.github/skills/java-spring-bff.md`, change the base package to `tr.av.lawfirm.publicbff` and mention the parent build. In the BFF README, update the title, relative links, package map and Docker section. In the root README, update the folder overview.
- [ ] **Step 3:** Write ADR 0005 in the format of ADR 0004. Context: a second frontend and more backends are coming. Options: the three from the design's "Folders" row. Decision: `apps/` for what a user's browser reaches, `services/` for internal backends, `libs/` for shared Java code, and matching names for each frontend and its BFF. Consequences: one parent Maven build, the Docker context is the repo root, and agent ownership follows folder name patterns.
- [ ] **Step 4:** Search for old paths:

```bash
git grep -nE 'bff-java|openapi\.yaml|(^|[^-/a-z])frontend/|lawfirm\.bff' -- . \
  ':!docs/superpowers' ':!docs/reviews' ':!docs/adr/0005-folder-layout.md' ':!docs/adr/000[1-3]*'
```

  Expected: no output. Fix whatever it finds.
- [ ] **Step 5:** Run `node scripts/check-habits.mjs`, `bash scripts/test-push-hook.sh` and `./mvnw -B validate`. Expected: all pass. Check that every relative link in the three READMEs points to an existing file.
- [ ] **Step 6:** Commit: `docs: describe the apps and services layout`. Update the paths in `docs/durum.md` without committing it.

### Task 6: Check the running site, review and push (coordinator)

- [ ] **Step 1:** Count the stored messages before restarting. This prints a number only, no personal data:

```bash
docker compose -f infra/compose/compose.yaml exec mongo mongosh --quiet lawfirm --eval "db.contact_requests.countDocuments()"
```

- [ ] **Step 2:** The running stack shows sample reviews through a temporary override file that names the old service. Write a new override in the scratchpad that sets `REVIEWS_SAMPLE_DATA: "true"` on `public-bff`, then start with both files and `--profile mail up -d --build --remove-orphans`. Expected: `docker compose ls` and `docker ps` show `lawfirm-public-bff-1` on port 8080 and no `lawfirm-bff-1`. Repeat step 1. Expected: the same number.
- [ ] **Step 3:** In `apps/public-web/` run `npm run build` (without `ALLOW_MISSING_OFFICE`, so it uses the real office endpoint) and `npm run preview`. In the browser at `http://localhost:4321`: the home page shows the sample reviews, `/iletisim` shows the office block, and one submit with made-up data shows the success message. The count from step 1 goes up by one, and Mailpit (`http://localhost:8025`) receives the email.
- [ ] **Step 4:** Run `code-reviewer` on `HEAD`, following `.github/hooks/pre-push-review.md`. Send any Blocker or Major finding to the folder's owner and review again.
- [ ] **Step 5:** After `PASS`: `git switch main && git merge --ff-only refactor/apps-services-layout`. The reviewed commit is then still `HEAD`. Ask the user for a go-ahead, then push `main`.
- [ ] **Step 6:** Check that CI is green on GitHub. Update `docs/durum.md`: step 1 done, next is the plan for the contact service. Remind the user to run `/clear`.
