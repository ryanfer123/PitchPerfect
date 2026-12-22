#!/usr/bin/env bash
set -euo pipefail

sdk_tools="${1:?Android build-tools directory required}"
out="${2:?output directory required}"
mkdir -p "$out"
unsigned="android/app/build/outputs/apk/preview/app-preview-unsigned.apk"
name="pitchperfect-android-1.1.0-preview.apk"
test -f "$unsigned"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
export PREVIEW_SIGNING_PASSWORD
PREVIEW_SIGNING_PASSWORD="$(openssl rand -hex 24)"
keytool -genkeypair -keystore "$work/preview.p12" -storetype PKCS12 \
  -storepass:env PREVIEW_SIGNING_PASSWORD -alias preview \
  -keyalg RSA -keysize 3072 -validity 3650 -dname 'CN=PitchPerfect Android Preview'
"$sdk_tools/zipalign" -P 16 -f 4 "$unsigned" "$work/aligned.apk"
"$sdk_tools/apksigner" sign --ks "$work/preview.p12" --ks-key-alias preview \
  --ks-pass env:PREVIEW_SIGNING_PASSWORD --out "$work/$name" "$work/aligned.apk"
"$sdk_tools/apksigner" verify --verbose --print-certs "$work/$name"
"$sdk_tools/zipalign" -c -P 16 4 "$work/$name"
badging="$("$sdk_tools/aapt" dump badging "$work/$name")"
grep -F "package: name='com.honeypotato.pitchperfect.preview110' versionCode='24' versionName='1.1.0-preview'" <<<"$badging"
grep -F "sdkVersion:'26'" <<<"$badging"
grep -E "^native-code: .*'arm64-v8a'.*'x86_64'" <<<"$badging"
if grep -q '^application-debuggable' <<<"$badging"; then
  echo "Refusing to publish a debuggable APK." >&2
  exit 1
fi
if unzip -Z1 "$work/$name" | grep -Fx 'assets/client.json' >/dev/null; then
  echo "Refusing to publish an APK with hosted account configuration." >&2
  exit 1
fi
cp "$work/$name" "$out/$name"
(cd "$out" && shasum -a 256 "$name" > "$name.sha256")
