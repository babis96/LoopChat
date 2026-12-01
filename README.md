# LoopChat
Android WebView companion for ΤΒ. No external server or API credentials. Login manually. Embedded login may not be supported by all providers; no bypass. Use the site only as permitted by its terms.

## Installation
GitHub Actions → Build LoopChat APK → latest successful run → LoopChat-APK artifact → unzip → install app-debug.apk on Android. Android 8+.

## Test on phone
1. Open ChatGPT and log in. Open an existing conversation.
2. Tap Diagnostics. Copy the structural flags if recognition fails; no reply text is copied.
3. Set one send, and tap Δοκιμή 1 only after a response is visibly finished. Verify the actual user message and new response. A click is not proof of delivery.
4. For repeat mode, have ΤΒ put exactly TB_CONTINUE, TB_COMPLETE or TB_BLOCKED on the last line. Tap Έναρξη. Strict marker mode defaults on; turn off only if you deliberately want to continue a legacy conversation. Start defaults to one send and has a 20-send cap. Pauses on ambiguity, user draft, navigation, errors, backgrounding and after two hours. No resend on unconfirmed click. Does not bypass usage limits.

## QA
node tests/engine.test.js checks pure decision logic; Android build and real WebView login, DOM and sending must be verified separately. Debug APK is a prototype. No independent live account test yet.
