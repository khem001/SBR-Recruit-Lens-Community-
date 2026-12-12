#!/usr/bin/env bash
set -euo pipefail
dest="${1:?asset output directory required}/ocr"
rev=65727574dfcd264acbb0c3e07860e4e9e9b22185
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$dest"
git -C "$tmp" init -q
git -C "$tmp" remote add origin https://github.com/tesseract-ocr/tessdata_fast.git
git -C "$tmp" fetch -q --depth=1 --filter=blob:none origin "$rev"
test "$(git -C "$tmp" rev-parse FETCH_HEAD)" = "$rev"
for f in tha.traineddata eng.traineddata LICENSE; do
  git -C "$tmp" show "FETCH_HEAD:$f" > "$dest/$f.part"
  test -s "$dest/$f.part"
  mv "$dest/$f.part" "$dest/$f"
done
(cd "$dest"; sha256sum tha.traineddata eng.traineddata > SHA256SUMS.txt)
printf '%s\n' "$rev" > "$dest/REVISION.txt"
