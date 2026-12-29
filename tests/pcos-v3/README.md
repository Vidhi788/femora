# Local acceptance tests — Femora PCOS V3
Apply over the previous V3 integration ZIP on feature/pcos-v3. No database migration or new dependencies. The new controller uses the JWT subject, not a client-supplied user ID. Existing history stores a compact answer snapshot in the existing 500-character field; the current report PDF contains full findings, v4 historical PDFs retain findings and actions while older v3 reports retain answers only. Existing history endpoint returns latest 10 across categories. No raw ML score is displayed; model threshold is research-only. No clinical validation is claimed.

Run `python tests/pcos-v3/test_ml.py` from repo root with ML dependencies installed. Then compile backend (`.\mvnw.cmd test` from backend/backend) and build frontend (`npm.cmd run build` from frontend). Start all three services as usual. Verify `/pcos/health` reports pcos-lr-v4-candidate.

Manual end-to-end acceptance matrix (not executed in authoring environment):

| Case | Expected |
|---|---|
| No safety selection | Continue disabled |
| Any urgent flag | Immediate emergency text; submit yields URGENT without ML |
| None then select urgent | None deselected |
| Profile missing or unconfirmed | No ML; guidance available |
| Possible pregnancy | PREGNANCY_CONTEXT, no ML |
| Previously diagnosed | EXISTING_DIAGNOSIS, no ML |
| Age 19 or 49 | OUT_OF_RANGE, no ML |
| Unknown symptom | INSUFFICIENT, no ML |
| Hair growth yes | Rapid-change follow-up appears |
| Rapid hair changes | PROMPT_REVIEW, no ML |
| Regular cycles with >90 day gap | Gap finding without a conflict, research runs if otherwise eligible |
| Eligible complete answers | STRONG_MATCH, SOME_MATCH or FEW_MATCH, research completed |
| Stop ML, repeat eligible case | Guidance remains, research unavailable |
| Reload and open recent history | Saved answer snapshot present |
| Download current PDF | Findings, next steps, answers, disclaimer |
| Download historical PDF | New reports retain guidance, legacy summaries clearly labeled |
| Doctor finder | Existing doctor finder opens |
| No token POST /api/symptom-check/pcos/v3 | 401 or security rejection |
| Another user's history query | 403 via existing guard |
| General checker | Existing prediction works |

Clinical review is required before public deployment. The rule set is conservative prototype guidance, not a complete guideline implementation. Cycle history is displayed for confirmation, not automatically converted to model features. The original model used a binary irregular-cycle field; richer answers may introduce feature-definition shift. No independent clinical validation. No full automated browser or database integration suite was run.
