# LoopChat 4.0 — Product & Engineering Roadmap

**Superseded product scope:** see [MASTER-TB.md](MASTER-TB.md) for the current Core-first 3.2–4.0 roadmap. Mission, batch, Termux and extra workbench features are no longer target scope. Historical design below is retained for migration context.
Status: proposed design decisions; implementation begins after 3.0 recovery QA.
Goal: turn a mobile browser helper into a coherent local project workbench, not an unlimited autonomous agent.

## Council decisions
Product: a project is the primary object; chat links and sessions belong to it. UI must explain what the app actually knows.
UX: replace the dense button matrix with four destinations: Work, Projects, Activity, Settings. Work opens the current chat in one WebView with a compact native status strip and one primary Start/Pause action. Projects shows current chat, last verified receipt, next task and action-required states; active-link change is one tap. Activity shows a timeline with reason and recovery action, not fake percent completion. Settings separates basic and advanced options; preserve existing preferences and Greek labels.
Engineering: reuse the existing Java/Android WebView, stable app ID and permanent signing key. No paid API, extra subscription, extra WebViews, native ChatGPT automation bypass, or remote service. Keep one serial execution lane. Model access, usage limits and Android process lifetime remain external constraints.
Reliability: journal durable intent before any click; exact/verified receipts, no automatic replay, explicit blocked work and review. Handle true length notice as a distinct state. Handoff links after receipt; archive old links. Queue reservations never silently move. Failed storage stops.
Privacy: local project data, no raw chat in diagnostics, optional explicit export, no background clipboard scraping, no credential capture, no remote sync by default.
Accessibility: 48dp touch targets, Greek text, scalable type, contrast >=4.5:1 for normal text, accessibility labels, keyboard/rotation tests, usable small display. No fabricated progress.

## Release train
- 3.0 RC2: safe length handoff, direct reviewed recovery, regression suite and real-device validation.
- 3.0 Stable: signed in-place update after real device smoke tests, docs and preserved data.
- 4.0 Alpha 1: native Work shell + compact state-driven action bar and project picker; old settings and actions remain accessible. No changes to send engine.
- 4.0 Alpha 2: project dashboard, one-tap link management, recent history and pinned next tasks; local schema migrations additive and rollback-tested. Single WebView reused.
- 4.0 Alpha 3: activity timeline, actionable blockers, explicit checkpoint preview, filters, safe project queue editor, serial execution schedule.
- 4.0 Beta: local backup/restore with user review, versioned export, integrity checks, diagnostics export with redaction, performance instrumentation. No credential exports.
- 4.0 RC: fault injection, real device endurance, migration from 3.0 without uninstall, memory/battery benchmarks, accessibility and navigation.
- 4.0 Stable: actual signed build and real-device acceptance; no percentage claims based on message count.

## Extra functionality approved for evaluation
1. Local mission board: backlog/ready/running/needs attention/verified, with user-declared milestones.
2. Continuation capsule: source chat link, approved next task, constraints, recent bounded checkpoint, explicit last receipt; user review on uncertainty.
3. Session timeline: send attempts vs confirmed receipts, pauses, failures, handoffs, recovery suggestions.
4. Serial queue of approved project tasks, time windows and explicit resource budgets. No parallel WebViews or automatic task invention.
5. Portable local project backup with schema validation, dedup and explicit import review; never export auth tokens.
6. Performance profiles with understandable RAM/CPU/battery indicators; no process-kill immunity promises.

## Acceptance and QA budget
- Preserve gr.loopchat.app, signing cert, project registry and journal; additive migration tests; old chat links never deleted by upgrade.
- Baseline 3.0 RC1: 181 Android tests verified; retain all. Run fast JS/Java tests on changes. Full emulator for runtime/state/navigation changes or RC; no redundant emulator for documentation or version-only changes.
- Measure on low-RAM actual Android phone: cold/warm start, switch time, PSS and battery over controlled 30-minute and overnight sessions. Target >=20% less PSS in idle, no worse active PSS, <=2 taps to project switch and resume; targets not measurements.
- 100% task-send safety regressions; no duplicate, wrong-chat or unapproved submission in fixtures. Actual end-to-end remote site cannot be certified by offline fixtures.
- New screens require accessible labels, 48dp targets, large font and compact landscape/portrait navigation, preserved old features. No external costs.

## Alpha 1 shell — implementation candidate
Branch road-to-4.0 deliberately isolated from RC2 QA. Native light workbench palette, 48dp touch targets, weighted project header, direct new-chat action, compact status with full detail on tap, and four navigation destinations (Work / Projects / History / Settings). Existing project picker and activity dialogs reused; not yet the full project dashboard or timeline. Existing controls, preference keys, application ID, version, runtime driver, JS engine and WebView remain unchanged relative to RC2 candidate. Advanced actions moved under Settings; no removal. Compile-only QA on this branch, no signed release. Actual layout, accessibility, landscape, large fonts and real phone performance must be verified before merge. Rebase or merge certified RC2 fixes before release.

Alpha 1 project picker refinement: current project displayed first; direct per-project chat link management, recent confirmed/attempted counts from matching local journal, next user-declared task preview, classic list fallback for all projects. Up to 30 project cards in native scroll panel; no remote reads or extra WebViews. Existing idle guards remain. UI not yet rendered or device-tested.
