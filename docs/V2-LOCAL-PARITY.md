# Local parity acceptance gate

Goal: preserve all supported local capabilities of the existing installation without deleting data. Never claim complete replacement while supported features are missing or device acceptance is outstanding.

| Capability | Candidate evidence | Status |
|---|---|---|
| Project queue | Reuse existing local queue UI and data | CI pending |
| Older project checkpoints | Read-only allowlisted fields, explicit copy | CI pending |
| Session history | Bounded local summaries, no route/digest/event text export | CI pending |
| Mission graph/evidence/backup | Existing native screens | Regression QA pending |
| Local Termux diagnostics | RC1 synthetic callback QA | Physical device acceptance pending |
| Supported chat submission | User-directed handoff | No unattended adapter; parity blocked |
| Offline continuity | Existing local records retained | Device upgrade/restore acceptance pending |

No WebView automation changes, no automatic submissions or imported command execution. New branch retains the signed RC1 baseline; no release requested. Four additional instrumentation tests, expected total 157. Local archive access does not migrate, overwrite or execute prior sessions. The queue retains its existing explicit user operations. No claim of complete parity.

## Follow-up
Native file identity checking reuses EvidenceStore and its existing records. User explicitly selects a content URI and expected SHA-256. No upload, shell, or automatic remote action. Legacy checkpoint history is now visible (latest ten). Four new tests; 161 expected. The file picker and recreation behavior need physical device acceptance. No claim of full parity.

## Unified reporting and resources
A native read-only progress report aggregates existing mission criteria and tasks, due/completed queue items, selected legacy project milestones and latest hash evidence, and diagnostic statuses. Counts remain distinct and are not an overall completion percentage. Missions are read on a worker, capped at 50; unreadable entries are reported. Resource panel takes a one-shot advisory RAM/battery/thermal/storage snapshot and links Android settings; no background process or external control. Seven tests added, 168 expected. Physical device and upgrade acceptance remain open. No autonomous chat adapter.

A user-selected 32/64/128 MiB cap now applies to the next native file hash, with 128 MiB default for compatibility and 32 MiB on malformed settings. The cap is captured before reading the file; it is a byte-read limit, not a RAM allocation claim. 169 instrumentation tests expected. Classic resource policy unchanged.

## Legacy project content editor
Existing legacy notes can be edited and selected from Native. The original JSON is cloned and only allowlisted content fields, milestone counts and bounded checkpoint history change. Permissions and unknown fields are preserved. Exact raw-state comparison rejects stale updates and selections. No new legacy execution configuration or session replay. Four tests added; expected 173. Native mission creation remains the supported new-project workflow.

Progress reporting now distinguishes unreadable queue and file-evidence arrays from empty records, using bounded strict parsing. No data rewrite or automatic repair. One regression test added; 174 expected.

## Substantive continuity gap: Classic project to Native mission
Creating a mission from the selected legacy project now captures a bounded immutable archival projection of original goal, mode, constraints, checkpoint, next task, milestones and up to ten existing historical checkpoints. Explicit creation and source freshness check required. The source stays unchanged; no permissions, active state or approvals transfer. The mission starts at revision zero, with new criteria unaccepted. Archive is visible in the mission and included in its existing snapshot export. Oversize or malformed legacy records are rejected, not truncated in storage. Five regression tests added; expected 179. This solves archival continuity, not unattended chat execution.
