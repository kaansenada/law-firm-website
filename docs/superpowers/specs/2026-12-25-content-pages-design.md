# Content pages: design

**Why:** the home page is a placeholder and three menu links return 404. The site must look complete and credible in a
local demo and a CV portfolio. The user chose content pages before the reviews section (2026-12-25).

## Goals
- **Home `/`:** office name, one factual sentence, link to İletişim; then the four practice areas, a short Hakkımda
  extract and the latest articles.
- **Çalışma Alanları `/calisma-alanlari`** and one page each: `sigorta-hukuku`, `kira-hukuku`, `yabancilar-hukuku`,
  `ceza-hukuku`. Same shape everywhere: what the area covers, typical matters, how the process usually runs, documents to
  prepare, related articles, contact link.
- **Hakkımda `/hakkimda`:** background and working principles of the fictional Av. Ayşe Örnek.
- **Makaleler `/makaleler`** and `/makaleler/<slug>`: three short sample articles, marked as general information.

## Non-goals
Reviews section, English version, CMS, tags, search, pagination, RSS, backend or contract changes.

## Anti-goals
Promotional wording, invented credentials that look real, stock photos, new client-side JavaScript.

## Constraints
- Rules: `.github/skills/legal-content-tone.md`, `astro-seo.md`, `astro-react-islands.md`.
- Original wording; nothing copied from the firm's old site. The repo is public: fictional data only.
- Practice-area and article pages say the content is a sample that a lawyer has not checked.
- Existing palette and tokens; no hex outside `tokens.css`. No new dependencies.

## Approaches
1. **Markdown content collections (chosen):** adding an article needs no code and the build validates the fields.
2. One `.astro` file per page: simple, but it repeats layout and SEO in every file.
3. Content from the BFF: needs a contract change and storage that a site with this little content does not need.

## Left to the builder
Layout details, exact Turkish wording within the tone rules, and component boundaries beyond those in the plan.
