#!/usr/bin/env bash
# One selected test on a fresh disposable emulator; no data clearing or artifact upload.
set -euo pipefail
[[ $# == 1 ]]
case "$1" in
 renderer) method=testOwnedCoreTwentyRendererReplacements; marker=OWNED_RECOVERY_RENDERER_PASS ;;
 network) method=testOwnedCoreTwentyNetworkRestorations; marker=OWNED_RECOVERY_NETWORK_PASS ;;
 renderer-resolved) method=testOwnedCoreRendererReceiptResolution; marker=OWNED_RECOVERY_RENDERER_RESOLVED_PASS ;;
 network-after-click) method=testOwnedCoreNetworkAfterClick; marker=OWNED_RECOVERY_NETWORK_AFTER_CLICK_PASS ;;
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
adbq install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adbq shell pm grant gr.loopchat.app android.permission.POST_NOTIFICATIONS
adbq shell wm dismiss-keyguard
adbq logcat -c
capture_pid=
stop_capture(){
 if [[ -n "$capture_pid" ]]; then
  kill "$capture_pid" 2>/dev/null || true
  wait "$capture_pid" 2>/dev/null || true
  capture_pid=
 fi
}
trap stop_capture EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
adb -s "$serial" logcat -v threadtime -s LoopChatQA:I > recovery-chain-logcat.txt &
capture_pid=$!
status=0
adbq shell am instrument -w -e class "gr.loopchat.app.ScreenOffTest#$method" -e recovery_chain "$1" gr.loopchat.app.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tr -d '\r' | tee recovery-chain-qa.txt || status=$?
if [[ "$status" == 0 ]]; then
 for ((i=0;i<25;i++)); do
  if grep -Eq " I LoopChatQA: ${marker}[[:space:]]*$" recovery-chain-logcat.txt; then break; fi
  if ! kill -0 "$capture_pid" 2>/dev/null; then break; fi
  sleep 0.2
 done
fi
stop_capture
cat recovery-chain-logcat.txt
[[ "$status" == 0 ]]
startup_count=$(grep -Ec '^[[:space:]]*[0-9]{2}-[0-9]{2} [0-9:.]+[[:space:]]+[0-9]+[[:space:]]+[0-9]+[[:space:]]+I[[:space:]]+LoopChatQA: RECOVERY_STARTUP_ISOLATED_PASS[[:space:]]*$' recovery-chain-logcat.txt || true)
[[ "$startup_count" == 1 ]]
python3 tests/recovery-chain-evidence.py --instrumentation recovery-chain-qa.txt --logcat recovery-chain-logcat.txt --mode "$1"
