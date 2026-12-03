# Native ChatGPT handoff — TB-62–68
Experimental branch, not a release. Existing main and signing configuration are unchanged.

- Native launch: explicit foreground user action targets com.openai.chatgpt only; absent app is handled without browser fallback.
- Quick Work: manually classified small content-only task; prompt is copied, user chooses whether to launch ChatGPT and pastes/sends manually. No claims of completed work or automatic report acceptance.
- Existing Mission/Work remains the managed project route. Native and WebView operations must not run concurrently.
- No AccessibilityService, screen capture, private API, credential sharing or lock-screen bypass. Automatic extraction of consumer ChatGPT outputs is restricted by terms; no native output polling or automatic sending is introduced.
- Screen-off: cannot certify native autonomous loops; app launch is foreground only. Existing offline emulator tests do not prove live service behavior.
- QA: previous main emulator 104 tests passed. Quick Work research test executed: 24 assertions and 192 combinations passed. Static checks on branch 10/10. New native/Quick Work instrumentation: six tests added, branch workflow run 47012385916, result pending at review.
- Next: inspect the branch workflow result; address failures before any merge or signed APK release. On real Android test installed/not installed, existing session, manual paste and send, pause guard, return to LoopChat. Never label manual handoff as autonomous execution.
