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

## Προαιρετικό: Αυτόματο πάτημα κουμπιών (1.9.0)

Ξεχωριστή, opt-in λειτουργία (Native → «Αυτόματο πάτημα κουμπιών»). Υπηρεσία Προσβασιμότητας περιορισμένη στο `com.openai.chatgpt`: όταν τελειώσει μια απάντηση και εμφανιστεί **ένα** νέο κουμπί ενέργειας, το πατάει. Διαβάζει μόνο ετικέτες κουμπιών, δεν στέλνει κείμενο.

- Πατάει μόνο αφού δει ολοκλήρωση απάντησης και σταθερή οθόνη για 2 ελέγχους· δεν πατάει κουμπιά που υπήρχαν ήδη.
- Σταματά (χωρίς μαντεψιές) αν εμφανιστούν πολλά νέα κουμπιά, αν το πάτημα δεν επιβεβαιωθεί, ή αν φτάσει το όριο πατημάτων.
- Λίστα απαγορευμένων ετικετών (Send, Delete, Upgrade, Pay, κ.ά.): `AutoTapPolicy.java`.
- Λογική χωρίς Android: `AutoTapEngine.java`, με τεστ στο `tests/AutoTapEngineTest.java`.
- Απαιτεί οθόνη αναμμένη με το ChatGPT μπροστά. Χρήση μόνο όπως επιτρέπουν οι όροι του ChatGPT.
