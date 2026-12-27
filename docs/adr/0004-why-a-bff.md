# ADR 0004: Why there is a BFF

**Status:** ACCEPTED (2026-12-26). ADR 0006 replaces the last consequence and moves storage and mail out of the BFF.

## Context
ADR 0001 chose Java and Spring Boot for the BFF (backend for frontend), but not why the site has one.
Most pages are static HTML and need no server. Three things do:

- the contact form, which stores personal data and notifies the firm by email,
- the office data, which the frontend reads at build time,
- the reviews section, which needs a secret Google key if real reviews are ever shown.

## Options
| Option | For | Against |
|---|---|---|
| Static site only, with a form service | Nothing to run | Personal data goes to a third party (KVKK); no control over retention or validation |
| Server routes inside Astro | One codebase, one language | Page code, database access and secrets share one application; no contract between them |
| **A separate BFF** | A clear boundary for secrets, personal data and validation | A second application to build, run and keep in step |

## Decision
Keep a separate BFF, and let the browser call only the endpoints in `contracts/public-bff.yaml`.

1. **Secrets stay on the server.** Database, mail and Places credentials never reach the browser. The Maps Embed key is
   public by design and is restricted by referrer.
2. **Personal data has one entry point.** Validation, rate limiting, the privacy notice version, retention and the
   no-personal-data logging rule are enforced in one place.
3. **The frontend gets only what it shows.** The BFF turns outside formats into small DTOs, so a change at a provider
   stops at the BFF.
4. **It is a learning goal.** Contract-first work between two applications, each with its own owner, is part of what
   this project practises.

## Consequences
- For a site this small, a BFF is more than the features alone need. Point 4 is what justifies the extra cost.
- The frontend build needs a running BFF for the office data, or an explicit `ALLOW_MISSING_OFFICE=true`.
- A contract change touches both applications: the contract first, then the BFF, then the generated frontend types.
- If the BFF is down, the pages still work. The form shows an error and the reviews section stays hidden.
- The BFF serves this site only. A second client would be a reason to revisit this decision.
