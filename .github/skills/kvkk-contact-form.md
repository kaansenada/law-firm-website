# Skill: KVKK and the contact form

> This file holds engineering rules, not legal advice. The firm approves the final
> privacy notice text.

## Aydınlatma vs. açık rıza
- **Aydınlatma (the duty to inform, KVKK art. 10):** the visitor must be shown the privacy notice.
  The checkbox records that the visitor read it: `privacyNoticeRead: true`.
- **Açık rıza (explicit consent, KVKK art. 5/1):** a separate legal basis. It is **not** needed
  to answer a contact request, because the request is processed to reply to the visitor.
- Never combine the two in one checkbox, and never label the acknowledgement as consent.

Checkbox text: *"[Aydınlatma Metni](/kvkk-aydinlatma-metni)'ni okudum."*

## Data minimization
- Collect only: full name, email, optional phone, message.
- Phone is optional. Do not add subject, address, ID number or case details fields.
- Show a caution above the message field, tied to it with `aria-describedby`: *"Lütfen olayın ayrıntılarını
  yazmayınız; “görüşme talebi” gibi genel bir konu yeterlidir. Sağlık bilgisi veya ceza mahkûmiyeti gibi hassas
  kişisel bilgileri paylaşmayınız."*

## Notice versions
- The contact service keeps the current version (`PRIVACY_NOTICE_CURRENT_VERSION`).
- If the client sends an older version → 409. The frontend asks the visitor to reload the page.
- Store the version and `acknowledgedAt` with each request.

## Retention and logs
- Delete requests after `CONTACT_RETENTION_DAYS` (MongoDB TTL index).
- Never log name, email, phone or message text.
- The public BFF can submit a message but never read one. Only a logged-in staff session reads messages, through the staff BFF.
- Email notifications to the firm contain the message. Treat the mailbox as a place where data is stored.

## Hosting
Hosting or sending email outside Turkey counts as a cross-border transfer (KVKK art. 9).
Record the hosting and email-provider choice in an ADR.
