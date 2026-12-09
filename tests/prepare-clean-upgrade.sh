#!/usr/bin/env bash
# Build disposable APKs only, from committed trees in a private temporary directory.
# Does not run adb, start a runner, publish artifacts or use permanent signing secrets.
set -euo pipefail
umask 077
export LC_ALL=C
die(){ echo "FAIL: $*" >&2; exit 1; }
[[ $# == 2 || $# == 3 || $# == 4 ]] || die 'usage: prepare-clean-upgrade.sh candidate-full-sha fresh-output-directory [baseline-full-sha] [debug|release]'
candidate=$1
[[ "$candidate" =~ ^[0-9a-f]{40}$ ]] || die 'full candidate SHA required'
baseline=${3:-761d121351ca34046c531c6f950893e728171fc3}
variant=${4:-debug}
[[ "$variant" == debug || "$variant" == release ]] || die 'invalid candidate variant'
case "$baseline" in
 761d121351ca34046c531c6f950893e728171fc3|2c67f4420d36451edab3aa82c24d66a929c4bc80) ;;
 *) die 'baseline not in audited upgrade allowlist' ;;
esac
[[ "$(git rev-parse --is-inside-work-tree)" == true ]] || die 'git worktree required'
repo=$(git rev-parse --show-toplevel)
[[ "$(git -C "$repo" rev-parse "$candidate^{commit}")" == "$candidate" ]] || die 'candidate unavailable'
[[ "$(git -C "$repo" rev-parse "$baseline^{commit}")" == "$baseline" ]] || die 'baseline unavailable'
git -C "$repo" merge-base --is-ancestor "$baseline" "$candidate" || die 'candidate not a baseline descendant'
: "${ANDROID_HOME:?Android SDK required}"
signer="$ANDROID_HOME/build-tools/34.0.0/apksigner"
[[ -x "$signer" ]] || die 'apksigner unavailable'
out=$2
[[ ! -e "$out" && ! -L "$out" ]] || die 'output directory must be new'
mkdir -m 700 -- "$out"
out=$(cd "$out" && pwd -P)
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
mkdir "$tmp/old" "$tmp/new"
git -C "$repo" archive "$baseline" | tar -xf - -C "$tmp/old"
git -C "$repo" archive "$candidate" | tar -xf - -C "$tmp/new"
[[ -f "$tmp/new/app/src/androidTest/java/gr/loopchat/app/CleanUpgradeTest.java" ]] || die 'candidate fixture missing'
python3 - "$tmp/old/app/build.gradle" "$tmp/new/app/build.gradle" <<'PY'
import pathlib, re, sys
old, new = map(pathlib.Path, sys.argv[1:])
def version(path):
    hits = re.findall(r'\bversionCode\s+(\d+)\b', path.read_text())
    if len(hits) != 1:
        raise SystemExit('ambiguous versionCode')
    return int(hits[0])
ov, nv = version(old), version(new)
target = max(ov + 1, nv)
if not 1 <= ov < target <= 2100000000:
    raise SystemExit('invalid version range')
text = new.read_text()
new.write_text(re.sub(r'(\bversionCode\s+)\d+\b', lambda m: m[1]+str(target), text))
print(f'Test-only versions {ov} -> {target}')
PY
gradle -p "$tmp/old" --no-daemon :app:assembleDebug
if [[ "$variant" == release ]]; then
 gradle -p "$tmp/new" --no-daemon :app:assembleRelease :app:assembleDebugAndroidTest
 candidate_apk="$tmp/new/app/build/outputs/apk/release/app-release-unsigned.apk"
else
 gradle -p "$tmp/new" --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
 candidate_apk="$tmp/new/app/build/outputs/apk/debug/app-debug.apk"
fi
keytool -genkeypair -noprompt -keystore "$tmp/fixture.p12" -storetype PKCS12 -storepass android -keypass android -alias upgradefixture -keyalg RSA -keysize 2048 -validity 2 -dname 'CN=LoopChat disposable upgrade QA'
sign(){
 "$signer" sign --ks "$tmp/fixture.p12" --ks-type PKCS12 --ks-key-alias upgradefixture --ks-pass pass:android --key-pass pass:android --out "$tmp/$2" "$1"
 "$signer" verify --print-certs "$tmp/$2"
}
sign "$tmp/old/app/build/outputs/apk/debug/app-debug.apk" baseline.apk
sign "$candidate_apk" candidate.apk
sign "$tmp/new/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk" candidate-test.apk
for apk in baseline.apk candidate.apk candidate-test.apk; do cp -- "$tmp/$apk" "$out/$apk"; done
printf '%s\n' "$baseline" "$candidate" > "$out/source-commits.txt"
(cd "$out" && sha256sum baseline.apk candidate.apk candidate-test.apk > SHA256SUMS)
echo 'Disposable fixtures ready; no device action performed. Remove these files after isolated QA.'
