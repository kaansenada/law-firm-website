# Skill: Google Places API (New) and Maps Embed

## Two keys, two purposes
| Key | Used for | Where it lives | Restriction |
|---|---|---|---|
| `GOOGLE_PLACES_API_KEY` | Place Details (reviews, rating, hours) | BFF only, never sent to the browser | Places API (New) only, plus the server's IP |
| `GOOGLE_MAPS_EMBED_API_KEY` | The map `<iframe>` | Inside `embedUrl`, so it is public by design | Maps Embed API only, plus the site's HTTP referrers |

## Place Details request
```
GET https://places.googleapis.com/v1/places/{GOOGLE_PLACE_ID}?languageCode=tr
X-Goog-Api-Key: {GOOGLE_PLACES_API_KEY}
X-Goog-FieldMask: displayName,formattedAddress,nationalPhoneNumber,rating,userRatingCount,googleMapsUri,regularOpeningHours.weekdayDescriptions,reviews
```
- **Always send an explicit field mask.** Never use `*`. The fields you ask for decide the
  price tier, and `reviews` is in the most expensive one. That is why the cache matters.
- Google returns at most **5** reviews. There is no paging.

## Mapping to the contract's `Review`
| Google field | DTO field |
|---|---|
| `authorAttribution.displayName` | `authorName` |
| `authorAttribution.uri` | `authorUri` |
| `authorAttribution.photoUri` | `profilePhotoUrl` |
| `rating` | `rating` |
| `relativePublishTimeDescription` | `relativeTime` |
| `publishTime` | `publishTime` |
| `text.text` (fall back to `originalText.text`) | `text` |

Drop reviews with empty text. Keep Google's order.

## Embed and directions URLs (built in the BFF)
- Embed: `https://www.google.com/maps/embed/v1/place?key={EMBED_KEY}&q=place_id:{PLACE_ID}&language=tr`
- Embed without a key (local only): `https://www.google.com/maps?q={url-encoded name + ", " + map query, or the address when no map query is set}&output=embed&hl=tr`.
  Keyless cannot use place_id; the name makes Google pin the firm's listing, not a nearby building.
  It is an unofficial keyless format, so production sets the key.
- Directions: `https://www.google.com/maps/dir/?api=1&destination={url-encoded address}&destination_place_id={PLACE_ID}`

## Feature flag
If `REVIEWS_ENABLED=false`, return `{ "status": "UNAVAILABLE", "reviews": [] }` **without calling
Google**. It stays `false` until the firm approves showing reviews (`legal-content-tone.md`).
Exception: `REVIEWS_SAMPLE_DATA=true` (local demo only) returns `OK` with made-up samples, also without calling
Google. The BFF refuses to start when both flags are true.

## Failure handling
- Read timeout `GOOGLE_PLACES_TIMEOUT_MS` (default 3000 ms).
- On a timeout, a 4xx/5xx or a mapping error, log `places.fetch_failed status=...` and return
  `{ "status": "UNAVAILABLE", "reviews": [] }`. If an older cached value exists, serve it instead.
- Never pass Google's error body to the browser.

## Caching and storage (terms of service)
- Cache in memory only (Caffeine), for `REVIEWS_CACHE_TTL`. **Never** write reviews to MongoDB.
- Before launch, check the current Google Maps Platform terms for Places content caching,
  and record the TTL chosen in an ADR.
- Storing the **place ID** itself is allowed.

## Attribution (required on screen)
- Each author name links to `authorUri`, and the photo is shown as provided.
  The local demo leaves photos out by decision (`docs/superpowers/specs/2026-12-26-reviews-section-design.md`);
  revisit this before showing real reviews on a published site.
- A "Google" attribution next to the reviews section.
- A link to all reviews on Google Maps (`googleMapsUri`).
