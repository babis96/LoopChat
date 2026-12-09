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
adb -s "$serial" shell cmd connectivity airplane-mode enable
adb -s "$serial" shell svc wifi disable
adb -s "$serial" shell svc data disable
adb -s "$serial" logcat -c
(cd "$fixtures" && sha256sum -c SHA256SUMS)
status=0
bash tests/clean-upgrade.sh "$serial" "$fixtures/baseline.apk" "$fixtures/candidate.apk" "$fixtures/candidate-test.apk" "$variant" 2>&1 | tee clean-upgrade-qa.txt || status=$?
adb -s "$serial" logcat -d -v threadtime -s LoopChatQA:I > clean-upgrade-logcat.txt
cat clean-upgrade-logcat.txt
exit "$status"
