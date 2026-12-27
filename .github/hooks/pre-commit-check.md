# Hook: Before a commit (backend-bff and frontend)

## Everyone
- [ ] I changed only files in folders my agent owns.
- [ ] No secrets in the diff: no API keys, passwords or `.env` files. Only `.env.example` is committed.
- [ ] `node scripts/check-habits.mjs` passes (`.github/skills/maintainability.md`).
- [ ] No personal data in log statements, test fixtures or examples (use `example.com` addresses).

## backend-bff
- [ ] `./mvnw verify` passes in the repo root.
- [ ] Each changed endpoint has a contract test.
- [ ] No Google key or raw Google response reaches a response body.
- [ ] `./mvnw validate` passes: the only comments are one-line `WHY:` reasons.

## frontend
- [ ] `npm run build` passes with no type errors.
- [ ] `schema.d.ts` was regenerated if the contract changed, and was not edited by hand.
- [ ] No URL is called except the BFF base URL and the map `embedUrl`.
- [ ] The page was checked at 375 px and 1440 px.
- [ ] The wording passes `skills/legal-content-tone.md`.
