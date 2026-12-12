#!/usr/bin/env bash
set -euo pipefail
apk="${1:?APK path required}"
report="${2:-build-verification}"
mkdir -p "$report"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK required}}"
android_tools="$sdk/build-tools/35.0.0"
checker="$sdk/cmdline-tools/latest/bin/apkanalyzer"
if [[ ! -x "$checker" ]]; then checker="$(command -v apkanalyzer)"; fi
"$android_tools/apksigner" verify --verbose --print-certs "$apk" | tee "$report/signature.txt"
"$android_tools/zipalign" -c -P 16 -v 4 "$apk" > "$report/zipalign.txt"
"$checker" manifest application-id "$apk" | tee "$report/package-id.txt"
[[ "$(cat "$report/package-id.txt")" == 'sbr.recruitlens.devicetest' ]]
"$checker" manifest permissions "$apk" > "$report/permissions.txt"
if grep -E 'android\.permission\.(MANAGE_EXTERNAL_STORAGE|READ_CONTACTS|WRITE_CONTACTS|RECORD_AUDIO|CAMERA|ACCESS_FINE_LOCATION|ACCESS_COARSE_LOCATION)' "$report/permissions.txt"; then echo 'Forbidden permission'; exit 1; fi
if [[ "${3:-offline}" == "allow-model-download" ]]; then
  grep -q "android.permission.INTERNET" "$report/permissions.txt"
else
  if grep -q "android.permission.INTERNET" "$report/permissions.txt"; then echo "Unexpected network permission"; exit 1; fi
fi
"$checker" manifest print "$apk" > "$report/manifest.xml"
python3 - "$report/manifest.xml" <<'PY'
import sys,xml.etree.ElementTree as E
root=E.parse(sys.argv[1]).getroot(); app=root.find('application'); ns='{http://schemas.android.com/apk/res/android}'
assert app is not None and app.get(ns+'allowBackup')=='false' and app.get(ns+'usesCleartextTraffic')=='false', 'Unsafe app configuration'
PY
python3 - "$apk" <<'PY'
import sys,zipfile,hashlib
with zipfile.ZipFile(sys.argv[1]) as z:
    hashes = dict((name, digest) for digest, name in (line.split() for line in z.read('assets/ocr/SHA256SUMS.txt').decode().splitlines()))
    for name in ('tha.traineddata','eng.traineddata'):
        data=z.read('assets/ocr/'+name)
        assert len(data)>1024 and hashlib.sha256(data).hexdigest()==hashes[name], 'Missing/corrupt OCR asset: '+name
    assert z.read('assets/ocr/LICENSE') and z.read('assets/ocr/REVISION.txt')
PY
python3 scripts/verify_apk.py "$apk" | tee "$report/native-elf.json"
sha256sum "$apk" > "$report/SHA256SUMS.txt"
