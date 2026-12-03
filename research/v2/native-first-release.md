# Native-first 1.8.0 candidate
TB-75: run 47013542148 was queued at inspection; 110-test predecessor passed. No assertion that 115 or 116 have passed.
TB-76: official Cloud Work can continue after closing a conversation; scheduled tasks have limits. No consumer Android automation API confirmed. See https://help.openai.com/en/articles/20001280-using-cloud-browser-in-chatgpt and https://help.openai.com/en/articles/10291617-scheduled-tasks-in-chatgpt. Native mode uses no automated extraction or submission.
TB-77: separate launcher entry LoopChat Native, cold start does not instantiate WebView. Classic launcher remains. Shared application ID, named preferences and existing signing workflow preserved.
TB-78: gate native actions when Classic is active/evaluating or service is running; 8 truth-table cases in instrumentation test. The guard does not claim that a previously loaded Classic WebView has been destroyed.
TB-79: export manually imported unverified Quick Work report; no automatic replay.
TB-80: release candidate code 36 / version 1.8.0, gate 116 Android tests. Main remains unchanged until exact candidate QA succeeds; no signed APK issued yet.
Real phone acceptance: update without uninstall using existing signing key; find both launcher entries; cold launch Native without WebView; open installed ChatGPT manually; preserve Mission data; test return, missing app, and Classic-active guard. Cloud availability and limits depend on account. No extra billing is initiated by the app.

## TB81–86: user scope correction
Cloud Work is removed from the current product design, superseding previous exploratory notes. Ordinary ChatGPT conversations only: no API, Work, scheduling, extra billing or external execution service. Local Mission and Quick Work remain optional. Native TB prepares user-reviewed start and continuation prompts; exact user-selected TB_CONTINUE only, never automatic reading or submission. Pending prior Android checks do not certify new changes. Pure Java prompt policy was tested independently (26 assertions); four Android tests added; candidate gate now 120. Native unattended continuation remains unimplemented. Main and release signing remain unchanged.
