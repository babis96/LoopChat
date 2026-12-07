# LoopChat
Android companion for ΤΒ in ordinary ChatGPT conversations. Native mode opens the official app; Classic is WebView. No external server or API credentials. Login manually. Embedded login may not be supported by all providers; no bypass. Use the site only as permitted by its terms.

## Installation
GitHub Actions → Build LoopChat APK → latest successful run → LoopChat-APK artifact → unzip → install LoopChat.apk on Android. Android 8+.

## Test on phone
1. Open ChatGPT and log in. Open an existing conversation.
2. Tap Diagnostics. Copy the structural flags if recognition fails; no reply text is copied.
3. Set one send, and tap Δοκιμή 1 only after a response is visibly finished. Verify the actual user message and new response. A click is not proof of delivery.
4. For repeat mode, have ΤΒ put exactly TB_CONTINUE, TB_COMPLETE or TB_BLOCKED on the last line. Tap Έναρξη. Strict marker mode defaults on; turn off only if you deliberately want to continue a legacy conversation. Start defaults to unlimited sends, with optional finite caps. The two-hour session cap is removed; terminal markers, ambiguity, drafts, navigation, errors and unconfirmed sends still stop. Experimental screen-off mode uses a user-started foreground service, ongoing Stop notification and partial wake lock while active. It does not fake document visibility, and still requires positively identified DOM controls. Requires notification permission on Android 13+. Task removal, activity destruction, renderer loss or OS process termination stops the loop; no automatic restart. Screen-off behavior depends on WebView and Android power management and must be tested on a device. Full device power-off cannot work. No resend on unconfirmed click. Does not bypass usage limits.

## QA
node tests/engine.test.js checks pure decision logic; Android build and real WebView login, DOM and sending must be verified separately. Debug APK is a prototype. No independent live account test yet.

## Native mode (1.8.0 candidate)
Open the separate LoopChat Native launcher. It does not initialize a WebView. Use ΤΒ — κανονική συνομιλία to prepare a new goal or continuation. You select the conversation, paste and send yourself. Only an explicitly confirmed TB_CONTINUE allows preparing a continuation. TB_COMPLETE, TB_BLOCKED and unknown state do not. This does not automate the official app or guarantee unlimited use. No Cloud Work, API key, scheduling or extra billing initiated by LoopChat. The local project screens are optional.


## Classic browser 2.0.1
Dedicated local browser navigation: back, explicit reopen of the last foreground conversation, and a visible page-loading indicator. Only a strictly validated ChatGPT conversation path is remembered in private preferences, without query or fragment; no new content capture or network connection. Settings panel height adapts to the available display and Back dismisses it before navigating. No changes to the existing JavaScript loop, send/marker rules, background execution, or native workspace. Existing app ID and permanent signing workflow retained. Twenty pure Java tests cover navigation and compact dimensions; actual live WebView behavior must be tested separately.

## Classic browser 2.0.2
One compact navigation row, with the most recent chat and refresh always accessible. Less UI invalidation from repeated progress values, explicit end of loading indicator on navigation errors, canonical same-conversation comparison and idle foreground route refresh. The browser menu offers a user-confirmed manual WebView reset only while idle and visible; it destroys the old view, opens the same validated conversation or home and does not send anything or restart a loop. The reset retains WebView cookies/storage; unsent text, scroll and local navigation history can be lost. Explicitly forgetting the recent shortcut removes only that preference. Destruction detaches the old WebView before destroy; no hidden diagnostic text view retained. No changes to loop scripts, send rules, background execution, renderer automation, native workspace, package or release signing. 37 pure Java policy checks. Memory/latency improvement is not quantified until measured on a device.

## Classic projects 2.1.0
The browser toolbar includes a local project picker and Add project (existing chat or new chat). Existing project notes are preserved. Each project has a distinct private route history; link ownership conflicts are rejected. The browser reads the current URL only; explicit confirmation saves and copies it. For new chats the user sends the first message; the home page alone is not a conversation. A project opens its active chat; old links remain accessible. A new URL is not assumed to be a rollover or linked to an unrelated project without confirmation. No changes to loop or automatic message submission. Existing certificate workflow remains. Device acceptance required.
The existing committed handoff journal event can also mirror the new route to local project history, only when the old route is the active link of that same project and the destination is unowned or already owned by it. This bookkeeping cannot initiate navigation or execution. Pending manual association blocks starting a new loop until resolved. A default legacy project is preserved when selecting or adding a project.

## Continuous TB / idle recovery candidate
Classic dynamic mode on a linked project now requests alternative authorized work instead of a third terminal signal. A legacy blocked or missing continuation on a completed, unchanged, acknowledged response triggers a fresh chat after 120 seconds of stable idle when project rollover is enabled. Active generation, drafts, uncertain delivery, errors, account limits and policy restrictions remain protected. The new chat receives the original project command, bounded checkpoint and current protocol. The old chat is retained; remote deletion requires separate validated UI handling. Native mode remains user-operated.


## Retired chat cleanup candidate
Enable the deletion checkbox before starting a linked dynamic project; after the first completed response in the new chat, cleanup attempts the visible sidebar's uniquely route-bound menu and matching confirmation dialog. No undocumented API, no replay after destructive click, no local history pruning without a positive service receipt. If UI or receipt is not recognized, keep local history and continue. Native mode remains manual. This adapter requires live device acceptance; mock guards do not certify the current ChatGPT DOM. Existing signing certificate unchanged.

## Project pointer recovery (RC6)
The project button, launch and Last chat use the project-specific active pointer or a journaled candidate requiring review. An exact two-sample handoff receipt is journaled before updating the project registry; repeating the transition is idempotent and cannot override a newer active route. A candidate observed after a click is a navigation hint only. Interrupted handoffs retain the old chat; no automatic replay or cross-project relinking. Older installs without a recorded candidate may require manually opening the correct recent conversation and accepting the Start binding prompt once.

## RC7 endurance audit
Read-only handoff probes have a 45s watchdog and serial fencing. Explicitly rejected, unmutated non-queue fills roll back the reserved attempt and re-inspect. A click with unknown outcome is never replayed; receipt monitoring continues. Network loss before a click waits within the bounded phase deadline, and reconnect resets observation timers. The project pointer and authorization checks remain strict; external usage limits, auth errors, foreign drafts and device safety limits still stop. Android process termination is not guaranteed recoverable without reopening the app. No live service or device acceptance is implied by unit tests.

## 3.1 Core
Daily controls are limited to project selection, latest chat, Start/Pause, new chat, history and settings. Experimental Mission, Quick Work, evidence and batch controls are not exposed in the daily screen; old storage and modules remain for compatibility. The main-thread supervisor reopens only a previously active, explicitly authorized, unlimited, linked dynamic project within 24 hours, with matching command/policy/settings. It never restores a manual Stop or a queue. Restart inspection requires two stable observations; a pending handoff requires a journaled verified receipt or durable response anchor. An uncertain ordinary send enters read-only reconciliation, not replay. Android process termination while the app is closed is not a headless execution guarantee. The independent handler can re-kick a stalled read-only driver while the process is alive. Device safety and service limits remain enforced.

## 3.1.1
Actual renderer death is independent of the voluntary reload budget in a linked dynamic session. Read-only reconstruction may repeat during a recovery guard, using a bounded exponential delay. The original observation/receipt context remains intact. A previously observed live assistant identity may be reconciled after reload only if the stable identity survives and no recognized conflicting user is present. No automatic replay. Renderer crash versus kill and priority are stored locally; they are not proof of an underlying cause.
