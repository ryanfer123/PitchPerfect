#!/usr/bin/env bash
set -euo pipefail

sdk_tools="${1:?Android build-tools directory required}"
out="${2:?output directory required}"
mkdir -p "$out"
unsigned="android/app/build/outputs/apk/release/app-release-unsigned.apk"
name="pitchperfect-android-1.2.0.apk"
test -f "$unsigned"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
: "${PITCHPERFECT_KEYSTORE:?Use the persistent release keystore}"
: "${PITCHPERFECT_STORE_PASSWORD:?Provide the password via your signing environment}"
"$sdk_tools/zipalign" -P 16 -f 4 "$unsigned" "$work/aligned.apk"
"$sdk_tools/apksigner" sign --ks "$PITCHPERFECT_KEYSTORE" --ks-key-alias pitchperfect \
  --ks-pass env:PITCHPERFECT_STORE_PASSWORD --out "$work/$name" "$work/aligned.apk"
unset PITCHPERFECT_STORE_PASSWORD
"$sdk_tools/apksigner" verify --verbose --print-certs "$work/$name" | tee "$work/verification"
# Android requires continuity with the signer used for 1.2.0.
grep -Fxq 'Signer #1 certificate SHA-256 digest: 55fa70905bb22cf3c4e1cdefe03d955e71b8905acae15687cdd22251964c2a57' "$work/verification" || {
  echo "Unexpected signing identity. Use the original PitchPerfect release keystore." >&2
  exit 1
}
"$sdk_tools/zipalign" -c -P 16 4 "$work/$name"
badging="$("$sdk_tools/aapt" dump badging "$work/$name")"
grep -F "package: name='app.pitchperfect.coach' versionCode='25' versionName='1.2.0'" <<<"$badging"
grep -F "sdkVersion:'26'" <<<"$badging"
grep -E "^native-code: .*'arm64-v8a'.*'x86_64'" <<<"$badging"
if grep -q '^application-debuggable' <<<"$badging"; then
  echo "Refusing to publish a debuggable APK." >&2
  exit 1
fi
if unzip -Z1 "$work/$name" | grep -Fx 'assets/client.json' >/dev/null; then
  echo "Refusing to publish an APK containing a raw client configuration file." >&2
  exit 1
fi
# Verify the compiled client without logging or shipping its source JSON.
python3 - "$work/$name" "${PITCHPERFECT_CLIENT_FILE:-android/client.local.json}" <<'PYTHON'
import json, sys, zipfile
with open(sys.argv[2]) as f:
    config = json.load(f)
expected = [config["url"].rstrip("/").encode(), config["publishable"].encode()]
if not expected[1].startswith(b"sb_publishable_"):
    sys.exit("Expected a Supabase publishable key")
with zipfile.ZipFile(sys.argv[1]) as apk:
    found = set()
    for name in apk.namelist():
        if name.startswith("classes") and name.endswith(".dex"):
            dex = apk.read(name)
            found.update(value for value in expected if value in dex)
            if b"sb_secret_" in dex:
                sys.exit("Unexpected server key in APK")
    if found != set(expected):
        sys.exit("Missing compiled account configuration")
print("Verified compiled Supabase URL and publishable client.")
PYTHON
cp "$work/$name" "$out/$name"
(cd "$out" && shasum -a 256 "$name" > "$name.sha256")
