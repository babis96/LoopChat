# V1.2 — Adaptive strategy and stagnation signals
Baseline V1.1: build 47002769516; Android QA 47002769658, 70/70 PASS.
## Implementation
- MissionStrategy: local advisory policy for nine failure classes; selects only available and not previously attempted strategy categories. Service limits/access denial, uncertain effects, required approval and exhausted attempts never recommend a retry. User confirms diagnosis and available methods. Existing unknown-result reconciliation remains separate.
- MissionPlan: stores diagnosis, records selected mode when a local attempt starts, rejects replanning with an unresolved recorded boundary. Older undiagnosed plans retain compatibility. The policy does not enforce external service access, tool permissions or actual method use.
- MissionStagnation: conservative lexical similarity (Jaccard >= .85 with at least eight distinct tokens in each report), repeated evidence reference sets, failure streaks. Advisory only; no automatic rejection or assertion of semantic equivalence.
- MissionContext: includes active strategy category and advisory signals.
- MissionResult: backwards-compatible optional unverified failureSuggestion. It cannot grant permissions or create an approved diagnosis; UNKNOWN_EFFECT requires UNKNOWN status.
- MissionScreen: diagnosis form, advice and signal display, prefilled proposed failure from manually imported report.
## QA
Reference strategy tests rerun: 16 targeted and 73728 combinations, no failures. Eight Android test methods added; total expected 78. Native compilation and execution pending at time of writing.
## Limitations
No new automatic transport, paid API, credentials, subscription or external service. Explicit user-mediated chat transfer and review remain. Mode tracking records selected local attempts rather than proof of actual model method. Similarity and source reuse are not proof of stalled progress. No physical-phone or live work-quality benchmark.
## Next
Hierarchical task decomposition and bounded subplans, preserving historical work, approvals, attempt budgets and uncertainty gates. Evaluate real accepted deliverables per human intervention before claiming Work equivalence.
