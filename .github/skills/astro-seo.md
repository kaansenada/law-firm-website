# Skill: Astro SEO for a Turkish law firm

## Every page
- `<html lang="tr">`.
- A unique `<title>` (≤ 60 characters) and meta description (≤ 155 characters).
- A canonical URL.
- Open Graph tags: `og:title`, `og:description`, `og:url`, `og:type`, `og:image`, `og:locale=tr_TR`.
- Exactly one `<h1>`; headings never skip a level.

## Structured data
- Home and contact pages: `LegalService` JSON-LD with name, address, telephone, geo
  coordinates, opening hours and URL.
- Articles: `Article` JSON-LD with headline, datePublished, dateModified and author (the lawyer).
- Breadcrumbs: `BreadcrumbList` on practice-area and article pages.
- Do **not** add `aggregateRating` from Google reviews. Google does not allow self-serving
  review markup for local businesses, and it is advertising-sensitive.

## URLs
- Turkish words in slugs, without special characters: `/hizmetler/is-hukuku`, `/makaleler/kira-artis-orani`.
- No trailing-slash mix-ups: choose one style in `astro.config.mjs`.

## Site files
- `@astrojs/sitemap` for `sitemap.xml`; `robots.txt` in `public/`.
- A 404 page in Turkish, with links back to the main pages.

## Performance
- Pages are static by default, and only islands load JavaScript.
- Images use Astro's `<Image>` with explicit width and height.
- The map `<iframe>` uses `loading="lazy"`.
