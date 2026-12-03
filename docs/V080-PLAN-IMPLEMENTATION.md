# V0.8.0 — Offline task graph and replanning
Baseline: V0.7.0 build 46998765457, Android QA 46998765748 passed 39 tests. No new API, subscription, external automation or paid service.

## Implemented
- MissionPlan: validates a manually imported proposal against the exact mission/revision, all criteria, bounded task counts and attempt caps, and a directed acyclic dependency graph. A user previews and approves the exact proposal. Plans cannot overwrite already approved plans.
- Local scheduler: choose dependency-ready task in topological order; maintain one active task; require a user-recorded result and explicit acceptance before dependent work; unknown outcomes require reconciliation. A local start is not permission to perform an external action. Plan task acceptance and mission criterion acceptance remain separate.
- Replan: failure may prompt an alternative method; require new strategy ID and nonidentical normalized description, bounded attempts; preserve history. The detector flags repeated exact normalized reports or at least two recorded failures, not semantic equivalence or actual project stagnation.
- MissionStore: revision-checked atomic updates to the existing private mission document; plan and events survive reload; no migration of old records required. Existing projects and session journals untouched.
- MissionScreen: planning prompt, exact plan preview and acceptance, next task and graph status, work prompt, recorded result, acceptance/rejection, uncertainty resolution and alternative strategy entry. Manual copy/paste and user decisions remain necessary. No new automatic chat submissions or output extraction.
- Eight new instrumentation tests authored; CI requires 47 total. Native UI is dialog-based, not a fully certified Work equivalent.

## Known limitations
Task graph is fixed after approval; replacement/addition and dependency invalidation after accepted task correction require a later version. Strategy comparison is textual only. User acceptance is not independent verification. Local scheduler does not execute remote tools or enforce their permissions; 0 EUR is the local budget constraint, not a guarantee of external provider pricing. The ordinary chat boundary remains user-mediated. No unattended cloud runtime.

## Next
V0.9: actual evidence provenance, artifact hashes bound to specific claims (identity only), source references, explicit review and invalidation cascade when evidence changes; validated portable backups that never accept imported claims as verified. Add benchmark of real task results per intervention. No additional fees.
