# Prompt: New page (frontend)

---
**Route:** `/<turkish-slug>`
**Purpose for the visitor:** <one sentence>
**Main call to action:** call / directions / contact form / read article
**Content source:** Markdown collection / static text / BFF endpoint `<name>`
**SEO:**
- Title (≤ 60 characters):
- Meta description (≤ 155 characters):
- JSON-LD type, if any:

Steps:
1. Load `astro-seo.md` and `legal-content-tone.md`.
2. Build the page as static Astro. Add a React island only if it needs interactivity
   (see `astro-react-islands.md`).
3. Check it at 375 px and 1440 px in the browser.
4. Run `.github/hooks/pre-commit-check.md`.
5. Tell the coordinator the page is ready for a BA review, giving the URL.
