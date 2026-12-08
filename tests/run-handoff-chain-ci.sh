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
# The long run can outlive the logcat ring buffer; capture before instrumentation.
capture_pid=
stop_capture(){
 if [[ -n "$capture_pid" ]]; then
  kill "$capture_pid" 2>/dev/null || true
  wait "$capture_pid" 2>/dev/null || true
  capture_pid=
 fi
}
if [[ "$1" == hundred ]]; then
 adb -s "$serial" logcat -v threadtime -s LoopChatQA:I > handoff-chain-logcat.txt &
 capture_pid=$!
 trap stop_capture EXIT
 trap 'exit 130' INT
 trap 'exit 143' TERM
fi
status=0
adbq shell am instrument -w -e class "gr.loopchat.app.ScreenOffTest#$method" -e handoff_chain "$1" gr.loopchat.app.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee handoff-chain-qa.txt || status=$?
if [[ "$1" == hundred ]]; then
 # Allow the asynchronous capture to drain the final receipt. The independent
 # verifier, not this polling hint, determines whether the evidence is valid.
 if [[ "$status" == 0 ]]; then
  for ((i=0;i<25;i++)); do
   if grep -Eq ' I LoopChatQA: OWNED_HANDOFF_HUNDRED_PASS[[:space:]]*cat handoff-chain-logcat.txt
[[ "$status" == 0 ]]
python3 tests/handoff-chain-evidence.py --instrumentation handoff-chain-qa.txt --logcat handoff-chain-logcat.txt --count "$count"
 handoff-chain-logcat.txt; then break; fi
   if ! kill -0 "$capture_pid" 2>/dev/null; then break; fi
   sleep 0.2
  done
 fi
 stop_capture
 trap - EXIT INT TERM
else
 adbq logcat -d -v threadtime -s LoopChatQA:I > handoff-chain-logcat.txt
fi
cat handoff-chain-logcat.txt
[[ "$status" == 0 ]]
python3 tests/handoff-chain-evidence.py --instrumentation handoff-chain-qa.txt --logcat handoff-chain-logcat.txt --count "$count"
