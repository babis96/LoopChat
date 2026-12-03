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
