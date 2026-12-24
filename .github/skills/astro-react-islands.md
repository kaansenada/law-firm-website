# Skill: Astro with React islands

## When to use a React island
Use React only when a part of the page must **react to the visitor after it loads**:
- `ContactForm`: validation, submit state, error messages → `client:visible`
- `Reviews`: fetched from the BFF in the browser so the page stays static → `client:visible`

Everything else (header, footer, practice areas, articles, map iframe) is plain `.astro`
and ships no JavaScript.

## Hydration directives
| Directive | Use it when |
|---|---|
| `client:visible` | The component is below the fold (default choice here) |
| `client:load` | It must work immediately (rare on this site) |
| `client:idle` | Low priority, above the fold |

## Calling the BFF
- One small client in `src/lib/api/client.ts`, typed by the generated `schema.d.ts`.
- The base URL comes from `import.meta.env.PUBLIC_BFF_BASE_URL`.
- Handle every response the contract lists: 202, 400 (field errors), 409 (reload), 429 (wait).
- Never call any URL that is not in the contract.

## Folder layout
```
src/components/          .astro components
src/components/islands/  React .tsx components (hydrated)
src/lib/api/             schema.d.ts (generated) and client.ts
src/content/articles/    Markdown
```
