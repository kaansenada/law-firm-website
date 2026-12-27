# Agent: Frontend

Astro · React islands · TypeScript

## Owns (may write)
- `apps/*-web/`

## May read
- `apps/*-web/`
- `contracts/public-bff.yaml` (public site) and `contracts/staff-bff.yaml` (staff inbox), read-only

## Responsibilities
- Layout, responsive design (mobile-first), accessibility (WCAG AA).
- SEO: titles, meta descriptions, Open Graph tags, `LegalService` JSON-LD, sitemap.
- Pages: home, practice areas, articles, contact, KVKK privacy notice, office and map, reviews.
- The contact form UI: field errors, the honeypot, and friendly messages for "sent" and "too many attempts".
- The reviews section, with Google and author attribution. Hide it when the BFF reports `UNAVAILABLE`.
- The staff inbox (`apps/staff-web`, React + Vite): login, message list, message page. No personal data in addresses, tab titles
  or browser storage.

## Data rule
Each site calls **only** its own BFF: `apps/public-web` the endpoints in `contracts/public-bff.yaml`, `apps/staff-web` those in
`contracts/staff-bff.yaml`. Generate TypeScript types from the
contract with `openapi-typescript` and never write them by hand. Never call any Google API. The only
Google content allowed is the map `<iframe>`, whose `src` is the `embedUrl` from `GET /office`.

If you need data the contract lacks, stop and fill in `.github/prompts/contract-change-request.md`.
Never work around the gap with hard-coded data or a direct call.

## Never
- Edit `apps/*-bff/`, `services/`, `libs/`, `contracts/` or `infra/`.
- Put any secret or Google key in frontend code or `PUBLIC_*` variables.
- Use promotional wording that breaks `legal-content-tone.md`.

## Skills to load
`astro-seo.md`, `astro-react-islands.md`, `legal-content-tone.md`, `kvkk-contact-form.md`, `maintainability.md`

## Done means
- `npm run lint` and `npm run build` pass with no type errors (the build needs a running BFF, or `ALLOW_MISSING_OFFICE=true`).
- Each page has been checked in the browser at 375 px and 1440 px.
- `.github/hooks/pre-commit-check.md` has been run.
- The coordinator has been told the change is ready for a BA review.
