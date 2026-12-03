# V1.6 — Bounded batch workspace
Baseline V1.5: build 47006981978, Android QA 47006982027, 87/87 PASS.
## Implementation
- MissionBatch: explicitly selected 2–5 independent pending tasks, no tasks requiring external approval, accepted dependencies, bounded remaining attempt budget. No batch if unresolved work or recorded blocking diagnosis exists. Content-only prompt, no external changes. Manual transfer only.
- Persist batch identity, task attempts and scope atomically. Validate pasted result against mission, revision, batch and every selected task/attempt. References remain unverified. Reported BLOCKED must be rejected rather than accepted. Unknown outcomes globally precede review and further work. Interrupted batches retain spent attempts and require reconciliation.
- Shared dependency and ancestor context dictionaries avoid repeated data. Compact-candidate recommendation uses character length and actual prompt preflight, without storing attempts. Greedy advisory heuristic, not a token counter or optimal packing algorithm.
- Android UI: selection, prompt copy, pending batch, unified paste, recovery. Individual review remains necessary; no automatic sending or extracting.
## QA
Reference batch suite rerun: 24/24 PASS. Synthetic 12-task wide and three-wave graphs reduce handoffs from 12 to 3; chain remains 12. Assumes all content tasks complete and are accepted; not a live productivity result. Nine new Android test methods, expected total 96; native build/test pending at writing.
## Limits
Local workspace and same-turn content generation, not independent unattended Work. No new paid API, credentials, subscription or network transport. Actual model compliance, physical device, real deliverable quality and total user interventions remain unverified.
## Next
Advanced recovery: distinguish prompt prepared, result pending, imported, and reviewed; protect pending task identity across restart; offer read-only recovery summary before any new attempt. Preserve prior side-effect uncertainty and budgets. Benchmark real content workflows separately.
