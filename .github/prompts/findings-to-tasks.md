# Prompt: Turn BA findings into tasks (coordinator)

For each finding in the BA report:

1. **Decide the owner.**
   - Layout, text, styling, a missing section → frontend.
   - Missing or wrong data (address, hours, reviews) → backend-bff, through a contract change.
   - Content the firm must provide or approve (lawyer bios, legal wording) → **project owner**.
2. **Translate it.** The BA wrote in visitor terms; the task may use technical terms.
   Never send the task or its code back to the BA.
3. **Prioritize.** Blocker → before launch; Major → this iteration; Minor → backlog.
4. **Write each task:**
   - Owner:
   - Finding (quoted from the BA):
   - Change to make:
   - How to verify it on screen:
5. Save the BA report to `docs/reviews/YYYY-MM-DD-<topic>.md`, with the task list below it.
6. When the tasks are done, send a new review packet for the same pages so the BA can confirm.
