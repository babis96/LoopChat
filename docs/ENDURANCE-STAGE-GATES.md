# TB-065 / TB-066 — Endurance preflight and progress evidence candidate

At d93897f019bb08d4c505434eb6484708c3dce704 (148 integrated commits), compile run 48175016333 job 147862613106 succeeded including release Java compilation; exact staged workflow fast-forwarded after all five active-run status queries returned zero and repository visibility was public. Smoke run 48175725880 job 147865101127 was in progress at preparation. Do not start a competing emulator. Roadmap estimate remains 46%.

## Evidence limits and next gates
- Current smoke uses actual service driver, isolated startup, one synthetic local route, 60s minimum active sampling, a single local confirmed receipt, same native PID, durable journal and terminal lease release. Verify raw logs independently; no live ChatGPT evidence.
- Existing screen-off, background and Doze tests primarily assert MainActivity legacy state. Do not simply re-enable the historical screen-off workflow (it excludes road-to-4.0 and requires obsolete tests). Build explicit new driver-specific fixtures, preserving existing Android power restrictions and user stop.
- 3.6: verify PowerManager.isInteractive=false throughout the active screen-off sample interval and through the actual local receipt; separately check Doze exit and no replay. Do not force exemptions.
- 3.7: verify screen interactive, another ordinary app foreground, retained service lease and browser identity, active reads and local receipt; restore UI and validate journal. No second WebView or external account actions.
- 3.8: measure matched local fixture 100/500/1000-turn full/light read timings; record device/API, warmup and repeated measurements, PSS and resource conditions. No comparison across different hosts or claim of real-device battery savings from emulator data.
- 3.9: 8h foreground, 8h screen-off, 8h multitasking, 24h mixed; do not stitch short runs into a continuous certificate. Standard GitHub-hosted job duration limits may prevent these runs; retain real-device acceptance as separate authorized local work. No paid runners.
- 4.0 requires real-device acceptance, signing continuity and migration checks. No intermediate release.

## Candidate progress gate
The existing duration verifier intentionally checks observation and at least one confirmed local receipt, but synthetic tests show all four long modes accept a single terminal-only receipt. This is not sufficient evidence for repeated work. Add separate tests/endurance-progress.js to verify periodic *active* confirmations per phase, excluding terminal and phase-transition intervals. Conservative time uncertainty bound uses prior sample lower bound and current sample upper bound. Caller must specify an explicit positive maximum gap; 60 min is a synthetic test example only, not a final product threshold or live-service requirement. Smoke contract unchanged. Candidate stays staged until smoke QA passes and the active branch is rechecked. No automatic dispatch or production modifications.
