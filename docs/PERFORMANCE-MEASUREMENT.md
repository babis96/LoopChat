# TB-072 — Performance measurement candidate

Not a performance certificate. Staged behind the multitasking candidate; never integrate it to activate screen-off or multitasking prematurely.

- Use actual production probe blob and retained baseline blob, record exact SHA, same isolated local DOM, same emulator, WebView version, ABI, API, model and fingerprint. The existing 100/500/1000 loop constructs 200/1000/2000 articles; label the unit as user/assistant pairs.
- Three warmups per lane; nine paired measured rounds per size, alternate old/full order, light last after valid activity sample. Log raw positive finite times; record timer resolution. If resolution is too coarse, use calibrated batched measurements with a separately versioned contract, not invented precision.
- Require identical command-match count and busy state, valid light observation, no sends or external requests. External requests must be instrumented, not asserted from absence of network errors.
- Sample actual process PSS (KiB) and CPU elapsed (ms) before/during/after, with monotonic time and same PID; report separately from JS timings. Process PSS is not whole-device or renderer PSS, and CPU values do not measure battery use. Record charging/thermal/RAM state. Java-WebView round-trip needs a separate measurement.
- The verifier validates structure and computes medians, nearest-rank p90 and ratios; slower performance is valid evidence, not success. No numerical improvement target chosen without a measured baseline.
- Existing legacy Activity benchmark uses three full timings and reports only median, so it cannot satisfy this contract. Implement a fresh isolated fixture and actual measurement producer after Screen Off and Multitasking gates. No live calls, paid runner, release, or automatic workflow activation.
