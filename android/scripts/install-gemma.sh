#!/bin/sh
# Install the separately distributed model into an existing Android debug build.
set -eu
base=$(cd "$(dirname "$0")/.." && pwd)
pkg=com.honeypotato.pitchperfect
sha=d3cfec6ae2e027a994e51366d44dbf522ec7531a4a35fbbfcd3e9cc9b927afc1
uri=https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/0cf3bf1bda4b23e529296ca85ea8ba97807e027c/gemma-4-E2B-it-gpu.litertlm
dst=files/gemma-e2b.litertlm
adb shell run-as "$pkg" mkdir -p files
if adb shell run-as "$pkg" sha256sum "$dst" 2>/dev/null | grep -q "^$sha "; then
  echo "Already installed and verified."
  exit 0
fi
if [ "$#" -gt 0 ]; then
  src=$1
else
  mkdir -p "$base/build/model"
  src="$base/build/model/gemma-e2b.litertlm"
  if [ ! -f "$src" ]; then
    curl --fail --location --proto '=https' --retry 3 --continue-at - -o "$src.part" "$uri"
    printf '%s  %s\n' "$sha" "$src.part" | shasum -a 256 -c -
    mv "$src.part" "$src"
  fi
fi
printf '%s  %s\n' "$sha" "$src" | shasum -a 256 -c -
adb shell -T "run-as $pkg sh -c 'umask 077; cat > $dst.part'" < "$src"
adb shell run-as "$pkg" sha256sum "$dst.part" | grep -q "^$sha "
adb shell run-as "$pkg" mv "$dst.part" "$dst"
echo "Gemma 4 E2B installed and verified."
