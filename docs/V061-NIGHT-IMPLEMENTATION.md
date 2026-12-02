# V0.6.1 Night reliability checkpoint
Baseline V0.6.0 signed build 46912102392 and Android run 46912102462 passed. Logs explicitly contain 25 instrumentation tests and matching permanent signing certificate.
Implemented:
- Read-only recovery of a previously clicked, unacknowledged attempt, only with same route, explicit opt-in, post-attempt no-draft observation, no handoff, known document/revision, and exactly one missing receipt.
- After reload, receipt reconciliation requires a new non-mounted user identity, an exact latest-user command match and an increased exact command count. Changed assistant DOM alone is not receipt evidence. A proven new complete response remains subject to stability, marker, error, route, draft and budget gates. No blind resend.
- Hung inspection recovery only in authorized background, after two read-only retries, at least 180s since last good inspection and 45s in current inspection; shares existing bounded reload budget.
- Renderer priority explicitly important, without automatic visibility downgrade. This is a hint, not an Android process guarantee. Read-only inspection cancelled at session deadline.
- Routine DOM inspection omits diagnostic-only counts, marker paths and structure details. Full diagnostic and write checks retain original detailed observation. No claimed measured RAM savings yet.
- JavaScript regression checks executed with test adapters: 221 engine, 141 detection, 20 send selection, 7305 synthetic reliability. Fixed duplicate test variable found during QA. Standard Node verification pending.
- Added two Android policy tests and one same-route reload fixture on locked emulator. The reload fixture explicitly initiates read-only recovery after the real initial receipt, rather than waiting 15 minutes; timing policy is tested separately. Expected suite: 28 tests.
- Remaining: full Activity-independent BrowserHost, real device 8h acceptance, recovery for no prior app attempt, renderer crash during an uncertain write, OS restrictions, full performance profiling. No guaranteed operation when Android suspends or kills the process.
No paid service. Release only on explicit request.
