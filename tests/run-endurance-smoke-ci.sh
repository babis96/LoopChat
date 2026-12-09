#!/usr/bin/env bash
# One explicit smoke test on a fresh disposable emulator; no uploaded artifacts.
set -euo pipefail
[[ $# -le 1 ]]
mode=${1:-foreground-smoke}
[[ "$mode" == foreground-smoke || "$mode" == screen-off-smoke || "$mode" == multitasking-smoke || "$mode" == owned-ui-lifecycle ]]
serial=$(adb get-serialno)
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
adbq(){ adb -s "$serial" "$@"; }
[[ "$(adbq get-state | tr -d '\r')" == device ]]
[[ "$(adbq shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
installed=$(adbq shell pm list packages | tr -d '\r')
if grep -Eq '^package:gr\.loopchat\.app(\.test)?$' <<<"$installed"; then
 echo 'FAIL: expected fresh emulator without target or test package' >&2
 exit 1
fi
work=$(mktemp -d)
capture_pid=
stop_capture(){
 if [[ -n "$capture_pid" ]]; then
  kill "$capture_pid" 2>/dev/null || true
  wait "$capture_pid" 2>/dev/null || true
  capture_pid=
 fi
}
cleanup(){ stop_capture; rm -rf -- "$work"; }
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
adbq install app/build/outputs/apk/debug/app-debug.apk
adbq install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adbq shell pm grant gr.loopchat.app android.permission.POST_NOTIFICATIONS
adbq shell wm dismiss-keyguard
adbq logcat -c
adb -s "$serial" logcat -v threadtime -s LoopChatQA:I > "$work/logcat.txt" &
capture_pid=$!
status=0
method=testOwnedCoreEnduranceSmoke
marker=OWNED_ENDURANCE_SMOKE_PASS
if [[ "$mode" == owned-ui-lifecycle ]]; then
 method=testProductionServiceCoreKeepsBrowserAcrossMainActivityRecreation
 marker=OWNED_UI_LIFECYCLE_AND_STOP_PASS
fi
adbq shell am instrument -w -e class "gr.loopchat.app.ScreenOffTest#$method" -e endurance_mode "$mode" gr.loopchat.app.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tr -d '\r' | tee "$work/instrumentation.txt" || status=$?
if [[ "$status" == 0 ]]; then
 for ((i=0;i<25;i++)); do
  if grep -Eq " I LoopChatQA: $marker[[:space:]]*\$" "$work/logcat.txt"; then break; fi
  if ! kill -0 "$capture_pid" 2>/dev/null; then break; fi
  sleep 0.2
 done
fi
stop_capture
cat "$work/logcat.txt"
[[ "$status" == 0 ]]
if [[ "$mode" == owned-ui-lifecycle ]]; then
 [[ $(grep -Ec '^OK \(1 tests?\)$' "$work/instrumentation.txt") == 1 ]]
 if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|Process crashed' "$work/instrumentation.txt"; then exit 1; fi
 for required in OWNED_PROJECT_POLICY_CORRUPTION_PASS RECOVERY_STARTUP_ISOLATED_PASS PRODUCTION_SERVICE_CORE_RECREATION_PASS PRODUCTION_SERVICE_CORE_SCREEN_NETWORK_BACKGROUND_PASS OWNED_UI_LIFECYCLE_AND_STOP_PASS; do
  [[ $(grep -Ec "^ *[0-9-]+ [0-9:.]+ +[0-9]+ +[0-9]+ I LoopChatQA: $required[[:space:]]*$" "$work/logcat.txt") == 1 ]]
 done
 echo 'PASS: isolated owned UI lifecycle and stop'
else
 node tests/endurance-smoke-log.js "$work/instrumentation.txt" "$work/logcat.txt" "$mode"
fi
