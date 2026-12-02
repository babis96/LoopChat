# LoopChat 2.0 — chat-native project architecture
Status: research/reference prototypes, not an Android release. Baseline 0.6.2. No additional payments, API keys, paid API, new subscription, or external server. Do not equate ordinary chat with Work's cloud runtime.
## Product decision
The existing ChatGPT conversation is the reasoning/execution interface, subject to the actual model/tool access and plan limits. Local LoopChat manages goals, dependency graphs, criteria, evidence, checkpoint continuity, decisions and approval. Use user-mediated copy/paste or a genuinely supported service integration; no automated extraction of service output, unofficial endpoint, session credential export, or quota circumvention. Native scheduled tasks can be evaluated as an optional cloud scheduling channel when supported by the user's existing plan, with normal usage limits; do not assume project-file access, continuous execution, or a programmatic scheduling interface. No scheduled task created by this research.
## Functional layers
1. Goal contract: user goal, bounded acceptance criteria, scope, permitted actions, deadline, zero incremental budget; revision-controlled and user-authorized changes.
2. Task graph: dependencies, priorities, bounded attempts, alternate strategies, independent ready work, blocked reasons. Avoid redundant committees; use specialist roles only when they materially improve a decision.
3. Chat pack: generate a task-specific working prompt with current objective, constraints, real tool availability, evidence, next step. Within a reply, plan, execute, test, adapt and continue as resources allow. Never claim background execution. Prompt roles are simulated functional perspectives, not independently running agents.
4. Evidence ledger: distinguish proposed, reported, user-reviewed, tool-observed, and independently verified; a hash or a model claim is not sufficient. Imported checkpoint remains untrusted; must bind to mission, revision and known criteria. User review of exact artifacts and actual test logs before marking verified; no arbitrary commands from an imported report.
5. Recovery and continuity: keep local snapshots, revision IDs, bounded history, rollback to last consistent state. Distinguish no result from unknown outcome; never replay an uncertain side effect. Context pack in a new chat must not change service limits.
6. Human control: only user changes goals or approves consequential actions; scope per project, no payments, no secrets in prompts, no public repo storing private projects. Remote-model tool permissions cannot be enforced by a local prompt alone.
7. Mobile UX: New mission -> goal -> criteria -> generate work prompt -> open ordinary chat -> user sends prompt -> user copies structured checkpoint -> inspect claims -> choose next task. One active mission view with ready/blocked/verified and actual artifact evidence. Explicit manual steps at the chat boundary. No automatic extraction or submission added.
8. Optional background: investigate native ChatGPT Scheduled feature for bounded recurring independent tasks (not tight loops). Existing plan availability and usage caps apply. Do not promise continuous Work equivalent. Local notifications only inform the user; no hidden browser automation.
## Milestones
0.7: integrate offline goal/checkpoint schema, migration and unit tests into Android.
0.8: deterministic ready-task selection, task dependencies and bounded replan, status UI.
0.9: evidence ledger with real source provenance and manual review, export and restore.
1.0: reliable project workspace with manual chat bridge, physical Android tests, no paid dependencies.
1.1–1.5: dynamic context packs, multi-project planning, optional supported scheduling, security and resource tests.
1.6–2.0: benchmark against ordinary chat and Work on same tasks; enforce provenance and approvals, verify offline recovery, validate capability/availability per provider. Any fully unattended chat adapter is gated on express service support; otherwise retain manual bridge and label limitations.
## Research acceptance
Compare baseline generic "continue", structured single-turn chat packs, and Work where available on identical tasks (software regression, research with sources, planning). Record actual accepted deliverables per human intervention, tests pass/fail, factual source checks, unresolved tasks, time, duplicate actions, usage limits and incremental spend. Require zero unauthorized actions and zero additional spend; no synthetic QA may be counted as device or semantic certification.
## Implemented offline reference
research/v2/mission-core.js and mission-core.test.js: 25 unit cases, 729 simulated traces, 2548 transitions (prior run). Actor labels in prototype are not authenticated identities.
research/v2/chat-pack.js and chat-pack.test.js: 21 cases passed in JS sandbox; bounded, revision-bound user-pasted checkpoints, all claims unverified. No network, Android UI, actual AI execution or connector authentication. The core and pack are not integrated yet. Prompt instructions do not guarantee compliance; no semantic verification implemented.
## Sources
https://openai.com/en-GB/policies/eu-terms-of-use/
https://help.openai.com/en/articles/10291617-scheduled-tasks-in-chatgpt
https://openai.com/business/guides-and-resources/a-practical-guide-to-building-ai-agents/
## Next prompt
Implement a local Android mission screen and durable versioned storage with user-mediated chat pack import/export; first prove compatibility with existing journal, migrate without losing sessions, and test malformed checkpoint, unauthorized fields, stale revisions, unverified claims and restart. Keep production build separate; one consolidated CI after tests. Do not add browser output extraction or paid integrations.
