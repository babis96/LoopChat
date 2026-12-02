# Night run architecture — design only
Baseline: 0.5.3 (f4bce8d5); no APK or production change in this design phase.

## Goal and boundaries
User-initiated, time-bounded overnight monitoring with the actual display off and keyguard intact. Continue a permitted session without requiring window focus. Never bypass service quotas, authentication, Android security, explicit stop, or duplicate-submission safeguards. Android may suspend network/CPU or kill a process: absolute uninterrupted availability cannot be promised. No paid services.

## Evidence from baseline
MainActivity owns ticker, runtime, WebView and most recovery. LoopService holds a weak Activity reference; it is not an independent executor. onDestroy stops execution. ViewHealth.retryReadOnly requires foreground; onRenderProcessGone pauses and recreates the view but asks for manual start. Busy staleness only changes notice; network timeout after 15 minutes stops. probe.js repeatedly traverses the composed document and creates diagnostic data. 0.5.3 treats RAM pressure as advisory.

## Architecture
- SessionController: one authoritative state machine, operation epoch and serialized scheduler; foreground service owns the session lifecycle when explicitly authorized. Activity is UI only. Use main looper for WebView calls. Never create competing WebViews/dispatchers.
- BrowserHost adapter: evaluate capabilities for a service-owned single WebView vs retained Activity-bound host. Prototype and test actual screen-off behavior before selecting; moving a WebView to a service does not guarantee its page remains live. If unsupported, retain Activity host and report limitation; no fake focus, visibility or lockscreen manipulation.
- Durable journal: session route, project/command digest, attempt ID, last observed user/assistant identity, response revision, click intent/result, ack, generation, recovery budget and deadline. Atomic local state updates; no cookies, credentials or conversation text in diagnostics.
- Foreground service starts while Activity visible. Ongoing stop notification, bounded user-selected night duration, wake lease only for necessary work, release on all exit paths. Read actual device idle, interactive, battery allowlist, low power standby (where supported), validated connectivity, charging and thermal state. Explain user-controlled battery exemption through system settings; no silent power overrides.
- Read-only heartbeat and light observation independent of expensive full scan. Optional scoped MutationObserver invalidates cache; native polling remains fallback. Do not retain response DOM nodes across document revisions. Full scan only if structure unknown, route changed or before a consequential action. Record probe latency, activity/renderer generation and freshness without content.

## Recovery ladder
1. Observe distinct clocks: native heartbeat, JS callback age, DOM revision, server receipt evidence. A long unchanged answer alone does not establish a freeze.
2. On overdue read-only callback (initial target 45s), invalidate inspection serial, retry read-only once/twice with backoff, even while locked if service remains authorized. Reject callbacks from older epoch/host generation or observation >15s old. Do not retry fill/click operations with uncertain outcomes.
3. On actual offline/OS restriction, enter WAIT_NETWORK/WAIT_OS rather than stop after 15m; exponential capped backoff, respect user duration, fresh route/receipt reconciliation after recovery. Auth, access denial, rate limits and explicit terminal signals stop normally.
4. For a responsive but stale page, wait for real completion evidence. Offer opt-in same-route bounded read-only refresh (suggested 15min unchanged + corroborating stale/disconnect evidence, or explicit user-selected timeout accepting possible interruption). No foreign draft or in-flight write, durable checkpoint, verified previous user receipt. Reload may interrupt streaming and is not proof of completion. Budget 1 per response, max 3 per hour, cooldown 5min; no quota retry. Allow exact expected route in onPageStarted for this operation only; require new document identity + stable fresh samples before any send. If evidence still ambiguous, pause/wait rather than guess.
5. On confirmed renderer loss, invalidate pending callbacks, preserve click intent/receipt, destroy dead WebView and recreate once with exact route, then reconcile (including previously unacknowledged click). Limit 2 recreations per hour; do not auto-send an unacknowledged operation. An actually killed app or force stop may require user reopening; never automatically unlock or start UI against platform restrictions.

## Decision invariants
No action if explicit stop, expired deadline, auth failure, service limit, thermal stop, wrong route or foreign draft. No send if offline/OS-restricted, renderer dead, observation stale, busy, ambiguous previous click or missing identity. TB_CONTINUE only as terminal marker on the latest completed response, stable across independent samples and distinct from last submitted response. TB_COMPLETE and TB_BLOCKED stop. Exactly one write authorization per response identity; persist intent before click; reconcile afterward, never blindly replay. Mark read-only recovery as distinct from submission.

## Acceptance matrix
- Offline fixtures: delayed JS callbacks, missing DOM update, stale stop button, genuinely long generation, duplicate/late callbacks, same-route reload, renderer crash, lost acknowledgement, network loss/recovery, actual screen off and deviceidle, low RAM and sustained RAM pressure, cancellation/limits/terminal markers.
- Physical phone: screen off/locked for 8h, charger and battery variants, Wi-Fi drop/reconnect, activity recreation, real response completion. Record exact attempts/receipts, confirmed progress, missed completions, recovery times, battery/thermal, timestamps and reasons. Target zero duplicate sends and zero false sends; continuation within 60s of observable completion under permitted network/CPU conditions. Compare 0.5.3 baseline vs new build. No claim of certification until device tests pass.
- A darkened active screen is a separately labeled fallback, not proof of locked-screen operation.
- Keep CI explicit, standard public runners only; one consolidated build and one emulator QA after local checks, no paid services or build per commit.

## References
https://developer.android.com/training/monitoring-device-state/doze-standby
https://developer.android.com/reference/android/os/PowerManager
https://developer.android.com/reference/android/webkit/WebViewRenderProcessClient
https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
https://developer.android.com/reference/android/webkit/WebView

Design-model dry run: 131072 boolean risk combinations (16 send-authorizing combinations), 0 safety violations; 18/18 targeted cases. This tests an abstract specification only, not Android, web transport or APK implementation.
