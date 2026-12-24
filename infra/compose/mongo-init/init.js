// WHY: must match the database in MONGODB_URI.
const DB_NAME = 'lawfirm';

// WHY: must match CONTACT_RETENTION_DAYS, or the BFF refuses to start.
const CONTACT_RETENTION_DAYS = 365;

const appDb = db.getSiblingDB(DB_NAME);

function ensureCollection(name) {
  if (!appDb.getCollectionNames().includes(name)) {
    appDb.createCollection(name);
  }
}

ensureCollection('contact_requests');
appDb.contact_requests.createIndex(
  { createdAt: 1 },
  { name: 'ttl_createdAt', expireAfterSeconds: CONTACT_RETENTION_DAYS * 86400 }
);
appDb.contact_requests.createIndex(
  { status: 1, createdAt: -1 },
  { name: 'status_createdAt' }
);

ensureCollection('privacy_notices');
appDb.privacy_notices.createIndex(
  { active: 1 },
  { name: 'one_active_notice', unique: true, partialFilterExpression: { active: true } }
);
appDb.privacy_notices.updateOne(
  { _id: '2026-12' },
  {
    $setOnInsert: {
      publishedAt: new Date('2026-12-01T00:00:00Z'),
      url: '/kvkk-aydinlatma-metni',
      // WHY: placeholder; replace with the SHA-256 of the approved notice text.
      contentSha256: '0000000000000000000000000000000000000000000000000000000000000000',
      active: true
    }
  },
  { upsert: true }
);

print(`init.js: ${DB_NAME} ready (contact TTL ${CONTACT_RETENTION_DAYS} days, privacy notice 2026-12 active)`);
