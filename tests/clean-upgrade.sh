#!/usr/bin/env bash
# Dedicated offline emulator only; three already-built disposable signed APKs.
set -euo pipefail
export LC_ALL=C
die(){ printf '%s\n' "FAIL: $*" >&2; exit 1; }
[[ $# == 4 || $# == 5 ]] || die 'usage: clean-upgrade.sh emulator-SERIAL baseline.apk candidate.apk candidate-test.apk [debug|release]'
serial=$1
old=$2
new=$3
testapk=$4
variant=${5:-debug}
[[ "$variant" == debug || "$variant" == release ]] || die 'invalid candidate variant'
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || die 'emulator serial required'
: "${ANDROID_HOME:?Android SDK required}"
aapt="${ANDROID_HOME}/build-tools/34.0.0/aapt"
signer="${ANDROID_HOME}/build-tools/34.0.0/apksigner"
adbq(){ adb -s "$serial" "$@"; }
package=gr.loopchat.app
testpackage=gr.loopchat.app.test
runner="$testpackage/androidx.test.runner.AndroidJUnitRunner"
[[ "$(adbq get-state)" == device ]] || die 'emulator unavailable'
[[ "$(adbq shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || die 'not a QEMU emulator'
# Fail closed on pre-existing installs. No uninstall, downgrade or data clearing.
installed=$(adbq shell pm list packages | tr -d '\r')
if grep -Fxq "package:$package" <<<"$installed" || grep -Fxq "package:$testpackage" <<<"$installed"; then
 die 'fixture requires fresh emulator without either package'
fi
[[ "$(adbq shell settings get global airplane_mode_on | tr -d '\r')" == 1 ]] || die 'prepare offline emulator (airplane mode) first'
badging(){ "$aapt" dump badging "$1"; }
pkg(){ sed -n "s/^package: name='\([^']*\)'.*/\1/p" <<<"$1"; }
code(){ sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p" <<<"$1"; }
cert(){
 local report digest
 report=$("$signer" verify --print-certs "$1") || return 1
 digest=$(sed -n 's/^Signer #1 certificate SHA-256 digest: //p' <<<"$report")
 [[ "$digest" =~ ^[0-9a-f]{64}$ ]] || return 1
 [[ $(grep -cE '^Signer #[0-9]+ certificate SHA-256 digest:' <<<"$report") == 1 ]] || return 1
 printf '%s\n' "$digest"
}
ob=$(badging "$old"); nb=$(badging "$new"); tb=$(badging "$testapk")
[[ "$(pkg "$ob")" == "$package" && "$(pkg "$nb")" == "$package" && "$(pkg "$tb")" == "$testpackage" ]] || die 'package mismatch'
if [[ "$variant" == release ]]; then
 if grep -Eq '^application-debuggable([[:space:]]|$)' <<<"$nb"; then die 'release candidate debuggable'; fi
fi
ov=$(code "$ob"); nv=$(code "$nb")
[[ "$ov" =~ ^[0-9]+$ && "$nv" =~ ^[0-9]+$ ]] || die 'missing version code'
(( 10#$nv > 10#$ov )) || die 'candidate version must be higher'
oc=$(cert "$old"); nc=$(cert "$new"); tc=$(cert "$testapk")
[[ "$oc" == "$nc" && "$oc" == "$tc" ]] || die 'signature mismatch'
if [[ "$variant" == release ]]; then
 [[ "$oc" != a2f8ac077cbfb48e0e30326e5df6f3b571126bc1199fcb2ed171f0844e99b296 ]] || die 'permanent signer forbidden in disposable fixture'
 printf 'UPGRADE_SIGNERS %s %s %s\n' "$oc" "$nc" "$tc"
 printf 'UPGRADE_VERSIONS %s %s\n' "$ov" "$nv"
fi
token=$(python3 -c 'import uuid; print(uuid.uuid4().hex)')
install_checked(){
 local report
 report=$(adbq install "$@") || die 'installation failed'
 printf '%s\n' "$report"
 grep -Fxq 'Success' <<<"$report" || die 'missing installation receipt'
}
instrument(){
 local stage=$1 method=$2 marker=$3 report log
 report=$(adbq shell am instrument -w -e class "gr.loopchat.app.CleanUpgradeTest#$method" -e upgrade_stage "$stage" -e upgrade_token "$token" -e upgrade_variant "$variant" "$runner" | tr -d '\r')
 printf '%s\n' "$report"
 [[ $(grep -Ec '^OK \(1 tests?\)$' <<<"$report") == 1 ]] || die 'missing one-test success summary'
 if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_ABORTED' <<<"$report"; then die 'instrumentation failure'; fi
 log=$(adbq logcat -d -v threadtime -s LoopChatQA:I)
 grep -Eq "^[0-9-]+ [0-9:.]+ +[0-9]+ +[0-9]+ I LoopChatQA: $marker $token[[:space:]]*$" <<<"$log" || die 'missing token-bound actual logcat receipt'
}
install_checked "$old"
install_checked "$testapk"
instrument seed seedOldInstall CLEAN_UPGRADE_SEED_PASS
install_checked -r "$new"
instrument verify verifyNewInstall CLEAN_UPGRADE_DATA_PRESERVED_PASS
printf '%s\n' "PASS: installed upgrade $ov -> $nv; both token-bound Android fixture receipts"
