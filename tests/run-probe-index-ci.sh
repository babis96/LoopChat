#!/usr/bin/env bash
# One explicit smoke test on a fresh disposable emulator; no uploaded artifacts.
set -euo pipefail
[[ $# == 0 ]]
commit=$(git rev-parse --verify HEAD)
baseline=$(git rev-parse --verify HEAD:app/src/main/assets/probe.js)
current=$(git rev-parse --verify HEAD:app/src/androidTest/assets/performance-index-candidate.js)
[[ "$commit" =~ ^[0-9a-f]{40}$ && "$baseline" =~ ^[0-9a-f]{40}$ && "$current" =~ ^[0-9a-f]{40}$ && "$baseline" != "$current" ]]
[[ "$(git hash-object app/src/main/assets/probe.js)" == "$baseline" ]]
[[ "$(git hash-object app/src/androidTest/assets/performance-index-candidate.js)" == "$current" ]]
[[ "$(git hash-object app/src/androidTest/assets/performance-adaptive-batch.js)" == "$(git rev-parse HEAD:tests/performance-adaptive-batch.js)" ]]
[[ "$(git hash-object app/src/androidTest/assets/performance-index-parity.js)" == "$(git rev-parse HEAD:tests/probe-index-parity.js)" ]]
node tests/probe-index-assets.js
[[ -z "$(git status --porcelain --untracked-files=no)" ]]
if [[ -n "${GITHUB_SHA:-}" ]]; then [[ "$GITHUB_SHA" == "$commit" ]]; fi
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
adbq shell am instrument -w -e class 'gr.loopchat.app.ScreenOffTest#testFlatIndexOfflinePerformance' -e performance_mode index-offline -e performance_commit "$commit" -e performance_baseline_blob "$baseline" -e performance_current_blob "$current" gr.loopchat.app.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tr -d '\r' | tee "$work/instrumentation.txt" || status=$?
if [[ "$status" == 0 ]]; then
 for ((i=0;i<25;i++)); do
  if grep -Eq ' I LoopChatQA: PERFORMANCE_REPORT_PASS [a-f0-9-]{36} [1-9][0-9]*[[:space:]]*$' "$work/logcat.txt"; then break; fi
  if ! kill -0 "$capture_pid" 2>/dev/null; then break; fi
  sleep 0.2
 done
fi
stop_capture
cat "$work/logcat.txt"
[[ "$status" == 0 ]]
node tests/probe-index-log.js "$work/instrumentation.txt" "$work/logcat.txt" "$commit" "$baseline" "$current"
