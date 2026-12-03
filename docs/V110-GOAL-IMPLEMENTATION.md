# V1.1 — Goal Intelligence
Baseline 1.0: build 47002057076, emulator QA 47002057120, 64/64 PASS.
## Implemented
- MissionIntake: one goal, optional constraints and profile; jointly validates criteria and task graph in one proposal, binds it to the draft identity and revision, checks budget covers one attempt per task. No model-provided changes to goal or scope. Preview before explicit user acceptance.
- MissionStore: one persisted pending intake; approval atomically creates new mission and removes draft; cancellation does not create project.
- MissionRoles: deterministic keyword-based profiles for software, research, writing, analysis and general tasks; explicit profile override; auto prioritizes task-specific classification. Roles are perspectives of one model, not independent processes.
- Native library entry and intake dialog, proposal preview and approval. User-mediated copy/paste remains required.
- Six new Android tests authored; CI expects 70. Reference goal-intake suite rerun: 19/19 PASS. Native results pending.
## Limitations
No paid API, new subscription, external service, or new browser automation. Local planning and model prompts cannot independently validate external work or provide continuous remote execution. Draft is persisted, but the pasted proposal is not persisted until approval. Physical phone and actual chat evaluation remain pending.
## Next
Adaptive strategy: distinguish missing capability, failed QA, uncertain side effects and insufficient evidence; choose a different safe method or stop/reconcile rather than repeat a failed action. Benchmark actual work quality and user interactions.
