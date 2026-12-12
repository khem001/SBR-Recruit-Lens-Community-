#!/bin/sh
set -eu
[ "$#" -eq 1 ] || { echo 'Usage: sh copy-into.sh /path/to/original-v05'; exit 1; }
root=$(cd "$1" && pwd -P)
cd "$(dirname "$0")"
[ -d "$root/app/src/main/java" ] && { [ -f "$root/app/build.gradle" ] || [ -f "$root/app/build.gradle.kts" ]; } || { echo 'Expected existing Android app project'; exit 1; }
base="$root/app/src/main/java/sbr/recruitlens"
# Preflight every release, including v10, before copying any files.
for v in 06 07 08 09 10; do
 case "$v" in 06) src=v09/v08/v07/v06;;07) src=v09/v08/v07;;08) src=v09/v08;;09) src=v09;;10) src=.;;esac
 dest="$base/v$v"
 if [ -e "$dest" ] || [ -L "$dest" ]; then
  [ -d "$dest" ] && [ ! -L "$dest" ] || exit 1
  for f in "$src/core/src/sbr/recruitlens/v$v/"*.java "$src/android/src/sbr/recruitlens/v$v/"*.java; do
   [ -f "$f" ] || continue
   target="$dest/$(basename "$f")"
   [ ! -L "$target" ] && cmp -s "$f" "$target" || { echo "Existing module v$v differs; manual merge required"; exit 1; }
  done
 fi
done
for v in 06 07 08 09 10; do
 case "$v" in 06) src=v09/v08/v07/v06;;07) src=v09/v08/v07;;08) src=v09/v08;;09) src=v09;;10) src=.;;esac
 dest="$base/v$v"
 if [ ! -e "$dest" ]; then
  mkdir -p "$dest"
  for f in "$src/core/src/sbr/recruitlens/v$v/"*.java "$src/android/src/sbr/recruitlens/v$v/"*.java; do [ -f "$f" ] || continue; cp "$f" "$dest/"; done
 fi
done
echo 'Source modules copied; no Gradle, manifest, identity, signing or existing UI edits.'
