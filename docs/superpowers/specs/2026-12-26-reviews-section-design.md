# Reviews section: design

Approved by the user on 2026-12-26.

## Intent
Show Google reviews on the home page, through the BFF, as a portfolio feature. The section is off by default
(`.github/skills/legal-content-tone.md`); a local demo shows made-up samples.

## Approaches
- **A. Sample switch in the BFF (chosen):** a small backend change; the frontend uses the same endpoint for sample and real data.
- **B. Fake Google server:** also exercises the Google call, but adds a service to maintain.
- **C. Samples in the frontend:** quickest, but breaks the rule that the frontend only gets data from the BFF.

## Backend
- `REVIEWS_SAMPLE_DATA` (default `false`) makes `GET /reviews` answer `OK` with fixed samples, without a key, a place ID or a Google call.
- The BFF refuses to start when `REVIEWS_SAMPLE_DATA` and `REVIEWS_ENABLED` are both true. It logs a warning when samples are on.
- Each sample's author name and text start with "Örnek". The wording is neutral: no praise, outcomes or case details.
- `authorUri`, `profilePhotoUrl` and `googleMapsUri` are null in samples, so nothing links to a real person or place.
- The samples include different ratings and one longer text. `averageRating` and `totalCount` match the listed samples.
- `contracts/openapi.yaml` does not change shape.

## Frontend
- A React island on the home page, between "Son makaleler" and the contact prompt. Not on the contact page.
- Heading "Google yorumları", which is also the visible attribution; "4,8 / 5 · 23 yorum"; then a plain list in the given order.
- Each review: author name (linked to `authorUri` when present), "5/5", relative time, text. No carousel, large stars or promotional wording.
- The rating summary is hidden when either value is null. "Google'da tüm yorumları gör" appears only when `googleMapsUri` is set.
- While loading, on `UNAVAILABLE`, on any error and when there are no reviews, visitors see nothing: no message, heading or gap.
- `client:visible` never fires for an empty island, so the island needs a zero-height marker that can still be observed.
- No photos: visitors' browsers must not contact Google just by opening the page. The CSP stays as it is.

## Not included
- Real reviews on a published site. Google's attribution rules on photos must be revisited before that.
- The ADR on Google's caching terms.
