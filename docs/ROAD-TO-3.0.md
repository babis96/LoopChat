# Road to LoopChat 3.0 — phase 1
Baseline: certified 2.2.4, commit 9640f3b2902af0b37a548e9bf160b3609b9eee44. Development branch only; no signed APK or version increment.
- RuntimeState remains execution authority. RuntimeHealth is observational only; counters live in SessionJournal state, carried across handoff; old records default to zero. Existing journal writes flush counters; sudden process death before a write can lose recent metrics.
- ProjectQueue remains the existing local queue. A user can prepare the earliest due task, explicitly opening an already-owned linked conversation and copying the task. This never writes the recurring command, creates a chat, submits a message or marks completion. Corrupt queue fails closed rather than replacing it.
- Android CI on development branch: 166 expected instrumentation tests, including all 162 baseline checks and 4 additions. No signed release trigger on branch.
- Next gate: real emulator PASS, device endurance evidence, durable queue-to-session authorization and reconciliation before automatic switching. No process-death restart or concurrent WebViews promised.
- Preserve application ID, permanent certificate, preferences keys, and existing session semantics. No extra service or subscription.

Review hardening: merge max counters from native state into asynchronous engine result, include health signature in journal deduplication, reject structurally invalid and duplicate-ID queue data without overwrite. Existing valid queue schema unchanged.

## Performance phase
Full probe memoizes queries and per-scan visibility/roles, eliminates quadratic nested-turn deduplication. During confirmed busy view, observer-based read-only sampling may replace full scans for at most 20 seconds; no receipt or send authority. Mutation and height growth reset busy age; external scroll tracked independently; own scroll excluded. Full probe remains mandatory on busy loss, alert, draft, route/document change, recovery, visibility gap. WebView latency and device gains not yet measured.

Performance QA: baseline probe pinned in androidTest assets only (6e5a4a3). Real WebView benchmark uses 100/500/1000 assistant responses and equal user turns, reports median of three full reads per version and median of 20 lightweight reads, compares turn/command counts, checks no sends. New expected Android total 169. Actual timings pending emulator execution. Observer is disposed on stop; scrolling is reported independently from content growth.

Device diagnostics now include full/light successful read counts and last callback round-trip times (ms), reset per session; no disk write for each lightweight read. Stop tolerates observer disposal failure on a dead renderer. Development branch synthetic DOM experiment (one full read per version, 20 light reads; not browser timings): 100 responses 59/6/0.3 ms, 500 1246/23/1.4 ms, 1000 5029/48/2.8 ms (old/full/light). At 1000 responses visited nodes 5087118/60099/5007 per read. Turn and command counts match; observer isolation assertions 9 PASS in mock DOM. Real WebView benchmark is a separate acceptance gate; log timings emitted into CI.
