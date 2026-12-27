# Prompt: Contract change request (frontend → backend)

The frontend fills this in when it needs data that its site's contract in `contracts/` does not provide.
The coordinator passes it to the backend-bff agent. The frontend waits; it does not work
around the gap.

---
**Requested by:** frontend
**Page / component:** <where the data is shown>
**What the visitor should see:** <in plain words>
**Data needed:** <field name, type, example value>
**Endpoint to change, if known:** <for example `GET /api/v1/office`>
**Is this blocking?** yes / no
**Temporary UI until it lands:** <for example "hide the opening-hours row">
