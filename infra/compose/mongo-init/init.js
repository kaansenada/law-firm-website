// WHY: must match the database in MONGODB_URI.
const DB_NAME = 'lawfirm';

function requiredEnv(name, pattern) {
  const value = process.env[name];
  if (!value || !pattern.test(value)) {
    throw new Error(`init.js: ${name} is missing or invalid; compose.yaml passes it to the mongo service from .env`);
  }
  return value;
}

const NOTICE_VERSION = requiredEnv('PRIVACY_NOTICE_CURRENT_VERSION', /^\d{4}-\d{2}$/);
const RETENTION_DAYS = Number(requiredEnv('CONTACT_RETENTION_DAYS', /^[1-9]\d{0,3}$/));

// WHY: this notice was published before its record is created on a fresh volume; every later one is published when it is activated.
const KNOWN_PUBLICATION_DATES = { '2026-12': new Date('2026-12-01T00:00:00Z') };

const appDb = db.getSiblingDB(DB_NAME);

function ensureCollection(name) {
  if (!appDb.getCollectionNames().includes(name)) {
    appDb.createCollection(name);
  }
}

ensureCollection('contact_requests');
appDb.contact_requests.createIndex(
  { createdAt: 1 },
  { name: 'ttl_createdAt', expireAfterSeconds: RETENTION_DAYS * 86400 }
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
// WHY: deactivate first, because one_active_notice rejects a second active notice.
appDb.privacy_notices.updateMany(
  { _id: { $ne: NOTICE_VERSION }, active: true },
  { $set: { active: false } }
);
appDb.privacy_notices.updateOne(
  { _id: NOTICE_VERSION },
  {
    $set: { active: true },
    $setOnInsert: {
      publishedAt: KNOWN_PUBLICATION_DATES[NOTICE_VERSION] ?? new Date(),
      url: '/kvkk-aydinlatma-metni',
      // WHY: placeholder; replace with the SHA-256 of the approved notice text.
      contentSha256: '0000000000000000000000000000000000000000000000000000000000000000'
    }
  },
  { upsert: true }
);

print(`init.js: ${DB_NAME} ready (contact TTL ${RETENTION_DAYS} days, privacy notice ${NOTICE_VERSION} active)`);
