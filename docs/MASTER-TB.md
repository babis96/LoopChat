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
