#!/usr/bin/env bash
# CI wrapper, intentionally one invocation from the emulator action's shell.
set -euo pipefail
[[ $# == 1 || $# == 2 ]]
fixtures=$1
variant=${2:-debug}
[[ "$variant" == debug || "$variant" == release ]]
serial=$(adb get-serialno)
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
[[ "$(adb -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
source_evidence(){
 if [[ "$variant" == release ]]; then
  mapfile -t sources < "$fixtures/source-commits.txt" || return 1
  [[ "${#sources[@]}" == 2 && "${sources[0]}" == 2c67f4420d36451edab3aa82c24d66a929c4bc80 &&
     "${sources[1]}" =~ ^[0-9a-f]{40}$ && "${sources[1]}" == "${GITHUB_SHA:?Exact CI checkout SHA required}" &&
     "$(git rev-parse HEAD)" == "$GITHUB_SHA" ]] || return 1
  printf 'UPGRADE_SOURCE %s %s\n' "${sources[0]}" "${sources[1]}"
  for apk in baseline.apk candidate.apk candidate-test.apk; do
   digest=$(sha256sum -- "$fixtures/$apk") || return 1
   printf 'UPGRADE_APK_SHA256 %s %s\n' "$apk" "${digest%% *}"
  done
 fi
}
# Verify inputs and the disposable emulator before mutating radios or log buffers.
(cd "$fixtures" && sha256sum -c SHA256SUMS)
metadata=$(source_evidence)
[[ "$(adb -s "$serial" get-state | tr -d '\r')" == device ]]
installed=$(adb -s "$serial" shell pm list packages | tr -d '\r')
if grep -Eq '^package:gr\.loopchat\.app(\.test)? "$serial" "$fixtures/baseline.apk" "$fixtures/candidate.apk" "$fixtures/candidate-test.apk" "$variant"; } 2>&1 | tee clean-upgrade-qa.txt || status=$?
adb -s "$serial" logcat -d -v threadtime -s LoopChatQA:I > clean-upgrade-logcat.txt
cat clean-upgrade-logcat.txt
exit "$status"
 <<<"$installed"; then
 echo 'FAIL: expected fresh emulator before changing radios or log buffers' >&2
 exit 1
fi
adb -s "$serial" shell cmd connectivity airplane-mode enable
adb -s "$serial" shell svc wifi disable
adb -s "$serial" shell svc data disable
adb -s "$serial" logcat -c
status=0
{ if [[ -n "$metadata" ]]; then printf '%s\n' "$metadata"; fi; bash tests/clean-upgrade.sh "$serial" "$fixtures/baseline.apk" "$fixtures/candidate.apk" "$fixtures/candidate-test.apk" "$variant"; } 2>&1 | tee clean-upgrade-qa.txt || status=$?
adb -s "$serial" logcat -d -v threadtime -s LoopChatQA:I > clean-upgrade-logcat.txt
cat clean-upgrade-logcat.txt
exit "$status"
