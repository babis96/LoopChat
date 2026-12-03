# LoopChat 2.0 RC1 — device acceptance checklist

Candidate versionCode 38, versionName 2.0.0-rc1, applicationId gr.loopchat.app, minSdk 26, targetSdk 34. Preserve the existing permanent signing workflow and certificate. Do not uninstall the existing app. An installable update requires the same installed signer and a compatible Android version.

## Release gate
Confirm Android instrumentation PASS on the exact candidate (153 tests), then promote only the reviewed commit through the existing main-only release workflow. Confirm signing step success and artifact availability before distributing. No new signing key, secret, or release workflow. This is a test release, not evidence of live Termux execution.

## On-device acceptance
- Back up important local projects and pause existing sessions before updating.
- Install the signed APK as an update, confirm existing projects remain readable.
- Use Termux >= 0.109, installed from a trusted source. The external command permission has broad capability; grant it only to the reviewed LoopChat build. See https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent. In Termux, set allow-external-apps=true in the user-controlled Termux properties if you choose to enable this integration. Revoke the permission and disable the property after testing if not needed.
- Open TB Actions, approve only the shown fixed echo diagnostic. Expect SUCCESS and TB_ACTION_OK. A service start alone is not proof.
- Approve the remaining three read-only diagnostics. Check each local output and completion; a missing callback is not success.
- Verify closing and reopening preserves results; no callback may launch another command or send a chat message.
- Test permission denial: no dispatch; do not retry an uncertain execution without review.
- Record phone model, Android and Termux versions, observed output and exact candidate commit. Do not share sensitive system information or credentials.

The emulator uses synthetic callback fixtures, not a live Termux installation. No autonomous chat continuation or arbitrary imported commands are provided by this feature.
