# Content Pages Implementation Plan

> **For agentic workers:** the `frontend` agent implements this in order. Steps use checkbox (`- [ ]`) syntax.
> Do not commit; the coordinator does that after review.

**Goal:** replace the placeholder home page and the three 404 menu links with real content pages.

**Architecture:** two Markdown content collections (`practiceAreas`, `articles`) validated at build time. Static `.astro`
pages render them; pure selection helpers live in `src/lib/content/` and are unit tested.

**Tech Stack:** Astro 7.5 content collections (glob loader), TypeScript, Vitest.

**Spec:** `docs/superpowers/specs/2026-12-25-content-pages-design.md`

## Global Constraints
- Write only in `frontend/`. No new dependencies, no new islands or client JavaScript, no hex outside `tokens.css`.
- `<title>` ≤ 60 characters, meta description ≤ 155, unique per page. One `<h1>`, no skipped heading level.
- Comments: only one-line `WHY:` reasons.
- Formal "siz", short sentences, legal terms explained on first use; no superlatives, promises, prices or client references.
- Fictional lawyer `Av. Ayşe Örnek`. No invented university, employer, bar number, year or statistic: use a visible
  `[büro tarafından eklenecek]` placeholder where a fact would go.
- Cite a law only where the facts below give it. No amounts, rates or deadlines beyond them.

## Review Focus
- An article for an area with no other content: the area page with no related article hides that block (Task 1 test).
- Two articles with the same date: stable order by title (Task 1 test).
- A child page such as `/calisma-alanlari/kira-hukuku`: the parent menu item is highlighted (Task 1 test).
- `/calisma-alanlari` and `/makaleler` exist both as a page and as a folder: both must return 200 without a trailing
  slash in the preview (Task 4 check).
- Markdown text containing `</script>` in a title: the JSON-LD must stay valid (Task 1 test).

### Task 1: Collections and helpers
**Files:** create `src/content.config.ts`, `src/lib/content/articles.ts`, `src/lib/content/articles.test.ts`,
`src/lib/jsonLd.ts`, `src/lib/jsonLd.test.ts`, `src/lib/site.test.ts`; modify `src/lib/site.ts`,
`src/components/SiteHeader.astro`, `src/components/LegalServiceJsonLd.astro` (if it can share the serializer).

**Produces:**
- `practiceAreas` schema: `title`, `summary`, `description` (max 155), `order: number`.
- `articles` schema: `title` (max 60), `description` (max 155), `publishedAt: date`, `updatedAt?: date`,
  `practiceArea: reference('practiceAreas')`.
- `newestFirst(articles)`, `relatedTo(articles, practiceAreaId: string)`: pure, do not mutate the input.
- `serializeJsonLd(data: object): string`: escapes `<` as `\u003c`.
- `isInSection(currentPath: string, href: string): boolean`: true for the page and its children; `/` matches only `/`;
  `/makaleler-eski` is not inside `/makaleler`.
- `LAWYER_NAME = 'Av. Ayşe Örnek'` in `site.ts`.

- [ ] Write failing tests for each helper, covering the first, second, third and fifth Review Focus lines.
- [ ] Run `npm test`; the new tests fail.
- [ ] Implement. Header: `aria-current="page"` on the exact page, `aria-current="true"` with the same style on children.
- [ ] Run `npm test`; all pass.

### Task 2: Practice areas and Hakkımda
**Files:** create `src/content/practice-areas/{sigorta,kira,yabancilar,ceza}-hukuku.md`,
`src/pages/calisma-alanlari/{index,[slug]}.astro`, `src/pages/hakkimda.astro`, shared components as needed
(breadcrumb with `BreadcrumbList` JSON-LD, practice-area list, article list, sample-content notice, contact link).

- [ ] Each area body uses the same four `##` headings: Kapsam, Sık karşılaşılan konular, Süreç genel olarak nasıl ilerler?,
      Hazırlanması yararlı belgeler. Related articles and the contact link come from the page, not the Markdown.
- [ ] Each area page and article page shows the notice that it is unreviewed sample content for general information.
- [ ] Hakkımda covers background (placeholders), working principles (clear communication, realistic expectations,
      settlement before litigation where suitable, confidentiality), and a contact link.

### Task 3: Articles
**Files:** create three files in `src/content/articles/`, `src/pages/makaleler/{index,[slug]}.astro`.
`Article` JSON-LD: headline, datePublished, dateModified, author. Breadcrumbs as in Task 2. Use the title alone in `<title>`.

- [ ] `kira-artis-orani` (kira): TBK m. 344: the increase agreed for a renewed term is valid up to the change in the
      twelve-month average of the TÜFE for the previous rental year. After five years a judge can set the rent, looking at
      TÜFE, the condition of the property and comparable rents. Most rent disputes require mediation before a lawsuit.
- [ ] `trafik-kazasi-sigorta-basvurusu` (sigorta): KTK m. 97: a written application to the insurer comes before a lawsuit.
      If there is no answer within 15 days, or the answer does not meet the claim, the person can sue or apply to the
      Sigorta Tahkim Komisyonu.
- [ ] `ikamet-izni-turleri` (yabancılar): 6458 sayılı Kanun lists six types: kısa dönem, aile, öğrenci, uzun dönem, insani,
      insan ticareti mağduru. Göç İdaresi Başkanlığı decides on applications.
- [ ] Each article links to its practice area and tells the reader that rules change and to check the current text.

### Task 4: Home and checks
**Files:** modify `src/pages/index.astro` (sections as in the spec, latest three articles, `LegalServiceJsonLd`).

- [ ] `npm test` and `npm run build` pass. The build must also pass while the BFF is down.
- [ ] In `npm run preview`, every menu, area and article URL returns 200 without a trailing slash.
- [ ] Look at every new page at 375 px and 1440 px: no horizontal scroll, no console errors.
- [ ] Run `.github/hooks/pre-commit-check.md`.
