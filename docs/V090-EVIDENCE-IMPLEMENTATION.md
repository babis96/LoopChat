# V0.9.0 — Evidence Intelligence and portable archives
Baseline: V0.8.0 build 46999739391, QA 46999739360, 47/47 Android tests.
## Implemented
- Task-bound evidence references, provenance labels and SHA-256 identity of actual pasted UTF-8 text. Text hashes do not validate content or files. Model and user references are unverified references. Acceptance remains an explicit user action.
- Revocation of an accepted task and all dependent acceptance, preservation of independent work, prior attempt counters, previous reports and evidence in history. Revocation is blocked during an unresolved execution or review. No external actions are undone.
- Revision-bound plan amendments: preview/approve the complete new DAG, preserve definitions and history of attempted tasks, change/add/remove unattempted tasks. Total attempt budget cannot decrease or exceed 100. No reset of spent attempts. Criterion acceptance is reopened where relevant.
- Import an exported mission snapshot as an inert archive and new review-gated draft with fresh ID; no previous approvals or uncertain operations restored to active execution. This is safe archival recovery, not transparent resume. Original raw snapshot remains in a separate local archive. Review note accompanies future general work prompts.
- Strict streaming JSON preflight for checkpoint, plan, and archive imports: depth, size, duplicate keys and token count. Native dialogs for evidence, invalidation, amendment, archive import and review.
- Nine new Android instrumentation tests authored; CI expects 56. Offline reference evidence model rerun: 20 unit cases and 64 DAGs, all passed. Native compilation and emulator outcomes not yet established when this document was written.
## Limits
Manual chat bridge. No new automatic extraction, submission, external tool calls, paid API, server or credentials. Local user acceptance is not independently verified. Backup exports cover the selected mission state, not the entire application or previous imported archive. Limits on local state size and attempts apply. Live phone endurance and actual work quality remain unverified.
## Next
V1.0 workspace consolidation: goal-first single screen, action routing based on mission state, bounded prompt/context payloads, portable export and clear acceptance report. Benchmark accepted deliverables per intervention on actual tasks versus a plain chat prompt. Full unattended operation remains gated on a supported execution mechanism.
