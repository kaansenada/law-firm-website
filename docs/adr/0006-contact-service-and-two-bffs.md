# ADR 0006: Two BFFs and a contact service

**Status:** ACCEPTED (2026-12-27). Replaces the last consequence of ADR 0004 ("The BFF serves this site only").

## Context
ADR 0004 kept one BFF for one site and named a second client as the reason to look again. That client is now planned: an inbox
where the office reads the messages sent through the contact form. Its user, data and security differ from the public site's.
Until now the public BFF stored the messages itself, so the program that faces every visitor could also read them all.

## Options
| Option | For | Against |
|---|---|---|
| One BFF for both sites | Least work | A shared API, not a BFF; public and staff security in one program |
| Two BFFs sharing the database | No extra service | Both depend on its structure; the public BFF keeps read access to personal data |
| **Two BFFs and a contact service** | One owner of the messages; the public side can write but never read | A third backend to run; a network call that can fail |

## Decision
1. **Each frontend has its own BFF.** A BFF holds what is specific to its user: for visitors the honeypot, rate limit and
   Turkish validation messages; for staff the session and the message previews.
2. **`services/contact-service` alone owns** messages, privacy notice records, retention and email. No BFF has a database or mail
   connection.
3. **Each BFF has its own secret token**, and each call names the BFF that may use it. The public BFF's token cannot read messages.
4. **Visitor input is checked twice on purpose.** The BFF's rules are its promise to visitors; the service's rules protect the data.
   `scripts/check-habits.mjs` compares the field limits of the two contracts and of the two Java records.
5. **The BFF never repeats a submit**, because the first try may already be stored.
6. **Shared Java code goes to `libs/web-support`**, without business rules, database or mail dependencies.

## Consequences
- For an office this small, three backends are more than the features need. Practising the pattern is the reason, as in ADR 0004.
- If the contact service is down, the public site and its office data still work; the form shows its usual error message.
- A timeout can show an error although the message was stored. A visitor who sends it again then creates a duplicate, which is accepted.
- A field limit changes in both contracts and both backends.
- Tokens are fixed values in the configuration. Replacing one means restarting the service and that BFF together.
- The staff inbox has one shared account from the configuration, so the logs cannot say which person opened a message.
- Staff sessions live in the memory of one staff BFF: a restart logs the office out, and a second copy would need a shared store.
- The two sites share styles and a few helpers by importing them from `apps/public-web`. A change there reaches both; a shared
  package is worth it once more than that is shared.
- Browsers share `localhost` cookies across ports, so the staff cookie also reaches the public BFF, which ignores it. Separate
  host names would end that if the site were ever published.
