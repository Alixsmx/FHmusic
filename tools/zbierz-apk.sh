#!/usr/bin/env bash
# Zbiera zbudowane APK pod nazwami, których szuka aktualizator w aplikacji,
# i wycina z CHANGELOG.md opis podanej wersji.
set -euo pipefail
V=$1; SRC=app/build/outputs/apk/prod/release; OUT=wydanie
rm -rf "$OUT"; mkdir "$OUT"
cp "$SRC/app-prod-universal-release.apk" "$OUT/FHMusic-v$V.apk"
for abi in arm64-v8a armeabi-v7a x86_64; do cp "$SRC/app-prod-$abi-release.apk" "$OUT/FHMusic-v${V}_$abi.apk"; done
TV=tv/build/outputs/apk/prod/release
cp "$TV/tv-prod-universal-release.apk" "$OUT/FHMusicTV-v$V.apk"
for abi in arm64-v8a armeabi-v7a x86_64; do cp "$TV/tv-prod-$abi-release.apk" "$OUT/FHMusicTV-v${V}_$abi.apk"; done
awk -v h="### FH Music $V" '$0==h{f=1;next} /^### /{f=0} f' CHANGELOG.md > "$OUT/opis.md"
[ -s "$OUT/opis.md" ] || { echo "Brak opisu wersji $V w CHANGELOG.md" >&2; exit 1; }
