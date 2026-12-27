// WHY: a new version or text also needs the server-side steps in services/contact-service/README.md, or the BFF rejects every submit.
export const PRIVACY_NOTICE_VERSION = '2026-12';

export const PRIVACY_NOTICE_PATH = '/kvkk-aydinlatma-metni';

// WHY: must match the BFF's CONTACT_RETENTION_DAYS, which deletes the requests; scripts/check-habits.mjs compares them.
export const CONTACT_RETENTION_DAYS = 365;
