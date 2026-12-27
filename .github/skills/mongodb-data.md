# Skill: MongoDB data rules

Only `services/contact-service` connects to MongoDB. No BFF does (ADR 0006).

## Collections

### `contact_requests`
| Field | Type | Notes |
|---|---|---|
| `_id` | ObjectId | |
| `fullName` | string | |
| `email` | string | |
| `phone` | string or null | |
| `message` | string | |
| `privacyNoticeVersion` | string | for example `2026-12`; must exist in `privacy_notices` |
| `acknowledgedAt` | date | set by the server, never by the client |
| `createdAt` | date | set by the server; drives the TTL index |
| `status` | string | `NEW` or `ANSWERED` |
| `notificationDueAt` | date, optional | set while the email to the firm is pending; removed once it is sent |

Indexes:
- `{ createdAt: 1 }` with `expireAfterSeconds = CONTACT_RETENTION_DAYS × 86400` (TTL).
  MongoDB deletes expired requests automatically, which enforces the KVKK retention period.
- `{ status: 1, createdAt: -1 }` for the firm's inbox view.

The `website` honeypot field and the visitor's IP address are **never** stored.

### `privacy_notices`
| Field | Type | Notes |
|---|---|---|
| `_id` | string | the version, for example `2026-12` |
| `publishedAt` | date | |
| `url` | string | `/kvkk-aydinlatma-metni` |
| `contentSha256` | string | hash of the exact text shown, which proves what visitors read |
| `active` | boolean | exactly one document is active |

## Never stored in MongoDB
- Google reviews (Google's terms; they live in an in-memory cache).
- Articles (Markdown files in `apps/public-web/src/content`).
- Rate-limit counters (in memory).

## Setup
Indexes are created by `infra/compose/mongo-init/init.js` and also checked when the contact service starts,
so a fresh database and an existing one end up the same.
