#!/usr/bin/env bash
# Fresh dedicated emulator; one explicitly selected offline WebView fixture.
set -euo pipefail
[[ $# == 1 ]]
case "$1" in
 pilot) method=testOwnedCoreHandoffPilot; count=5 ;;
 hundred) method=testOwnedCoreHundredHandoffs; count=100 ;;
 *) exit 2 ;;
esac
serial=$(adb get-serialno)
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
adbq(){ adb -s "$serial" "$@"; }
[[ "$(adbq shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
installed=$(adbq shell pm list packages | tr -d '\r')
if grep -Eq '^package:gr\.loopchat\.app(\.test)?$' <<<"$installed"; then
 echo 'FAIL: expected fresh emulator without target or test package' >&2
 exit 1
fi
adbq install app/build/outputs/apk/debug/app-debug.apk
adbq install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adbq shell pm grant gr.loopchat.app android.permission.POST_NOTIFICATIONS
adbq shell wm dismiss-keyguard
adbq logcat -c
status=0
adbq shell am instrument -w -e class "gr.loopchat.app.ScreenOffTest#$method" -e handoff_chain "$1" gr.loopchat.app.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee handoff-chain-qa.txt || status=$?
adbq logcat -d -v threadtime -s LoopChatQA:I > handoff-chain-logcat.txt
cat handoff-chain-logcat.txt
[[ "$status" == 0 ]]
python3 tests/handoff-chain-evidence.py --instrumentation handoff-chain-qa.txt --logcat handoff-chain-logcat.txt --count "$count"
