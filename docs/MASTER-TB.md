# LOOPCHAT-MASTER-TB — Core migration ledger

Baseline: 3.1.2 versionCode 63, 2c67f4420d36451edab3aa82c24d66a929c4bc80. Baseline build 47753086834 and compile 47753086828: success.
Current milestone: 3.2 Core Extraction, stage A. Not certified and not a release.

## TB-001 staged changes
1. Activity-free LoopDriverPort: remove direct Activity field reads from LoopService.
2. DriverLease: identify exact owner and epoch; reject stale ownership and transfers.
3. DriverPulse: share a serial reentrancy guard for local and service ticks.
4. DriverStatus: centralize notification priority independent of UI.
5. JVM fake-driver tests, fast regressions and Android compile in existing CI; retain old release trigger unchanged.

## Decisions and open gates
- Adapter still belongs to MainActivity; service does not yet own the engine/WebView independently. Do not claim background independence.
- Preserve single WebView, all send/receipt guards, project links, settings, app ID, signing key and persisted data. No release request or new version.
- Next: verify current QA; extract browser/runtime state into service-owned host in small steps; demonstrate detached WebView lifecycle with offline fixtures before changing live execution. Test Activity attach/detach/recreate and old/new epoch collisions. Never use overlays/root/paid APIs or bypass Android restrictions.
- 3.3 clean UI and module removal after migration compatibility audit; 3.4 handoffs; 3.5 recovery; 3.6 screen off; 3.7 multitasking; 3.8 performance; 3.9 endurance; 4.0 stable.
- Certification not earned: 8h foreground, 8h screen-off, 8h multitasking, 24h mixed, 100/100 4.0 handoffs, 20/20 renderer and network recovery, zero duplicates/wrong chats/data loss/manual recoveries under defined tests. Distinguish synthetic, emulator and real device. No claims based on compile alone.

## QA
Run 48097896124: fast regressions PASS (6043 driver checks, 75 classic browser, 81 project links, existing JS suites including 1000 synthetic cycles and 100 handoffs). Android compile FAIL: three legacy Termux/Native consumers of the former Activity-valued LoopService.owner. Fixed via evaluating() in the port; rerun required. No intermediate signed APK requested.

Corrected stage A integration: d9243bdb419facc3625c1442eed1f5f11cdfff78, compile and fast regression run 48098356308: success. No production browser lifecycle change yet.

## Stage B capability experiment
LoopBrowserHost and LoopBrowserHostTest are an experimental, not-yet-wired ownership boundary. One application-context WebView, main-thread-only attach/detach, no new navigation policy, no synthetic visibility, no second production WebView. Offline fixture blocks all network loads and tests reads through attachment changes, actual emulator screen off, and a Settings Activity in the foreground. Timer counts/visibility are reported, not forced. No assertion of 8-hour operation or live ChatGPT compatibility. Android's documented application-context limitations and FGS/Doze restrictions remain relevant. Full integration is conditional on the emulator result and subsequent service ownership/lifecycle migration.

## TB-002 — extraction while device capability experiment is pending
Run 48098777620 passed compile and fast regressions (6043 driver, 75 browser, 81 project links, previous JS tests). Run 48098777683 had not completed at the start of TB-002. Stage C moves the mutable session object and health components to LoopCoreSession, journal writes to CoreJournalWriter, browser settings to BrowserConfiguration, and adds a unique notification stop ticket. No schema change, no live detached host migration, no signed APK. These changes still require compilation and device tests. MainActivity retains the core object and WebView until the service-owned lifecycle is implemented. No claim of 3.2 certification.

## TB-003 — integrated browser ownership
48099724738: PASS, 6050 driver checks and Android compile. 48098777683: PASS, 54 emulator tests, including DETACHED_BROWSER_HOST_PASS and the existing Activity recreation/renderer/hand-off fixtures. The detached host test demonstrates short offline JS reads while screen off and Settings in foreground, not timer cadence or live endurance.
Production WebView construction, attachment, explicit reset, recovery rebuild, renderer death, and Activity teardown now use LoopBrowserHost; one host per Activity, no new send logic. Evaluation callbacks are fenced by host identity. Tests cover indexed attach, reattachment to a replacement parent, settings, idempotent close, CoreSession separation and durable journal metadata. Existing DriverTicket fast regression passed in 48099724738. New combined compile/device QA is pending. Activity still owns the live host and driver; actual continuous service-owned Activity-independent session is NOT implemented or certified. Next: extract client callbacks, immutable session settings and the execution controller before switching the service owner. No intermediate signed APK.

TB-003 additional capability experiment: actual LoopService lease owns a debug-only FixtureDriver with its own LoopCoreSession and LoopBrowserHost (no Activity reference). CoreFixtureActivity is debug-only and attaches/detaches the same view. Instrumentation recreates and then destroys the UI while the actual service reads the local, network-blocked page; checks one simulated local dispatch, one core, one browser, one service and unchanged synthetic route. This tests lifecycle feasibility, not the production TB driver or live ChatGPT. Compile run 48100744132 passed. New emulator run required; no release or production manifest change.

## TB-004 — production preparation
48101265864: compile PASS, 6050 driver checks, 75 browser, 81 project links. The emulator runs 48100743940 and 48101265941 remained in progress at the initial verification. Production execution now captures CoreSettings at Start, builds decision config from that snapshot, and uses CoreMonitor for polling/progress. Both read lanes are fenced by the browser host; browser client installation is centralized. Active service ticks/renewal/notification stop use the actual DriverLease rather than mutable weak registration; unrelated start intents cannot replace a live lease. Added instrumentation regressions for settings isolation and observation. Existing policy and user Stop remain authoritative. Activity still owns the production callbacks and sends; this is not complete transfer of ownership. No signed APK or version bump. New QA required.

TB-004 additional ownership guard: active service lease is authoritative for legacy safety checks; competing UI starts/manual sends and automatic journal resume/disarm are blocked while a different lease has work. This does not yet attach a production Activity to an existing independent driver. Existing task removal policy and user Stop remain unchanged. New compile QA required.

## TB-005 — production submission and decision controller
48101265941 PASS: 57 instrumentation tests and required SERVICE_OWNED_OFFLINE_CORE_PASS (debug fixture only). 48102587130 PASS: compile, 6050 driver checks, 75 browser, 81 project links. 48102234010 still in progress at start. Production fill/click/manual receipt sequencing moved into CoreSendController, with explicit port, same journal-before-click guards and browser/epoch checks. Engine state acceptance and action dispatch moved to CoreDecision, with tests for journal failure and scheduled deadline. Active project-attachment option captured in CoreSettings. This is actual production code, but its port still delegates to MainActivity, which owns lifecycle and recovery/handoff. No claim of independent production operation or 3.2 certification. Next move browser callbacks and handoff/recovery to the service-owned controller, then switch the production port. No signed APK.

TB-005 additional experiment: immutable attachProject snapshot; debug service driver now optionally invokes the actual CoreSendController against a network-blocked local page. The new instrumentation destroys its Activity before arming the controller and asserts one browser, one simulated click, exact intent/click event order and subsequent reads. In-memory fixture journal records call order, not durable production persistence. This is a service-owned test of production submission sequencing, not migration of MainActivity's production driver; device QA pending.

TB-005 static safety follow-up: recheck monotonic deadline after journal commit (not before it); fill/click callbacks explicitly reject changed browser identity even when a future non-Activity port is used. Previous settings/monitoring emulator run 48102234010 PASS: 58 tests. Final combined compile/device QA pending.

## TB-006 — production handoff controller
48104078289 PASS: Android compile, 6050 driver checks, 75 browser, 81 project links. 48103549150 and 48103795134 were in progress at initial verification. The existing production handoff sequence is now in CoreHandoffController, including source checkpoint, fresh-home fill, click intent, target receipt verification, project-link commit and optional cleanup scheduling. Handoff data and read generation are in the core session; two matching nonempty receipt observations are required. CoreRecovery preserves original receipt anchors through repeated renderer loss. Tests cover evidence isolation and repeat recovery. No new send method or second live WebView. Production ports still delegate to MainActivity; service-owned end-to-end migration remains unfinished. No 3.2 certification or signed APK. Combined compile and device QA required.

TB-006 follow-up: delayed handoff clicks and fill/click callbacks are fenced by host identity, read generation and epoch. Added direct tests of the real controller against a scripted local port: source-route wait, two receipt observations before link commit, exact one click, stale host/generation and failed journal. This is not a live browser or independent production service test. Final QA must cover this commit.
