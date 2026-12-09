#!/usr/bin/env bash
# Fresh disposable emulator only. Full-duration mode requires a separately authorized local host.
set -euo pipefail
full=false
if [[ "${1:-}" == --local-long ]]; then
 [[ $# == 4 && "${GITHUB_ACTIONS:-}" != true && -z "${CI:-}" ]]
 full=true
 mode=$2
 serial=$3
 output=$4
 [[ "$mode" =~ ^(foreground|screen-off|multitasking|mixed)$ ]]
 repo=$(git rev-parse --show-toplevel)
 [[ "$(pwd -P)" == "$repo" && -z "$(git status --porcelain)" ]]
 commit=$(git rev-parse HEAD)
 work=$(realpath -m -- "$output")
 [[ "$work" != "$repo" && "$work" != "$repo/"* && ! -e "$output" && ! -L "$output" && ! -e "$work" ]]
else
 [[ $# -le 1 ]]
 mode=${1:-foreground-repeat-pilot}
 [[ "$mode" =~ ^(foreground|screen-off|multitasking)-repeat-(pilot|15m|60m)$ ]]
 serial=$(adb get-serialno)
fi
node tests/endurance-repeat-assets.js
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
adbq(){ adb -s "$serial" "$@"; }
[[ "$(adbq get-state | tr -d '\r')" == device ]]
[[ "$(adbq shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
installed=$(adbq shell pm list packages | tr -d '\r')
if grep -Eq '^package:gr\.loopchat\.app(\.test)?$' <<<"$installed"; then
 echo 'FAIL: expected fresh emulator without target or test package' >&2
 exit 1
fi
if $full; then
 umask 077
 mkdir -m 700 -- "$work"
 printf 'source=%s\nmode=%s\nserial=%s\n' "$commit" "$mode" "$serial" > "$work/source.txt"
 adbq shell getprop ro.build.fingerprint | tr -d '\r' >> "$work/source.txt"
 adbq shell getprop ro.build.version.sdk | tr -d '\r' >> "$work/source.txt"
 gradle --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest 2>&1 | tee "$work/build.txt"
 [[ "$(git rev-parse HEAD)" == "$commit" && -z "$(git status --porcelain)" ]]
 sha256sum app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk > "$work/SHA256SUMS"
else
 work=$(mktemp -d)
fi
capture_pid=
stop_capture(){
 if [[ -n "$capture_pid" ]]; then
  kill "$capture_pid" 2>/dev/null || true
  wait "$capture_pid" 2>/dev/null || true
  capture_pid=
 fi
}
cleanup(){ stop_capture; if ! $full; then rm -rf -- "$work"; fi; }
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
args=()
if $full; then args=(-e endurance_local_long true); fi
adbq shell am instrument -w -e class 'gr.loopchat.app.ScreenOffTest#testOwnedCoreEnduranceRepeat' -e endurance_mode "$mode" "${args[@]}" gr.loopchat.app.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tr -d '\r' | tee "$work/instrumentation.txt" || status=$?
if [[ "$status" == 0 ]]; then
 for ((i=0;i<25;i++)); do
  if grep -Eq ' I LoopChatQA: OWNED_ENDURANCE_REPEAT_PASS[[:space:]]*$' "$work/logcat.txt"; then break; fi
  if ! kill -0 "$capture_pid" 2>/dev/null; then break; fi
  sleep 0.2
 done
fi
stop_capture
if ! $full; then cat "$work/logcat.txt"; fi
[[ "$status" == 0 ]]
if $full; then
 node tests/endurance-repeat-log.js "$work/instrumentation.txt" "$work/logcat.txt" "$mode" | tee "$work/verified.json"
else
 node tests/endurance-repeat-log.js "$work/instrumentation.txt" "$work/logcat.txt" "$mode"
fi
