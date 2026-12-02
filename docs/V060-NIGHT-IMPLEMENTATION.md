# V0.6.0 Night Reliability — implementation checkpoint
Implemented on main:
- NightRecovery bounded policy: one stale reload per confirmed attempt, max three per hour, two renderer recreations per hour, five-minute cooldown; 15-minute no-progress threshold.
- Explicit opt-in; same route only, no visible draft, no handoff, previous receipt must be confirmed. Reload may interrupt viewing of live generation.
- Durable recoveryGuard; old document stamp, old response key, old response revision and missing/ambiguous evidence cannot authorize a new send.
- Foreground service owns scheduling during an active authorized background session; one local scheduler otherwise. WebView, state/UI and driver remain Activity-hosted in this increment. Full Activity-independent controller is not yet implemented.
- Read-only observation retry in authorized background; old callback epoch, serial and WebView host invalidation.
- Time-bounded background session waits for network return without 15-minute offline stop; indefinite sessions retain original timeout.
- Native pulse, official renderer responsiveness callback and battery exemption diagnostics; link to user-controlled system battery settings.
- Memory-pressure advisory behavior retained from 0.5.3.
- JS logic regression: 209 engine checks, 141 detection checks, 20 send-selection checks and 7305 synthetic reliability checks executed in JS sandbox with test adapters. Standard Node CI still pending.
- Three new Android regression tests for safe recovery, bounded budget and long network wait. Total instrumentation tests expected: 25. No Android execution yet.
- Remaining: full Activity-independent BrowserHost/SessionController, safe read-only recovery of uncertain receipt, unresponsive renderer with no callback, lightweight DOM observation, crash/reload Android fixture, actual 8h locked phone acceptance. No guarantees about Android process death or Doze network restrictions.
- Explicit release request only; public standard runners; signed release and emulator QA separate jobs. No paid runners.
