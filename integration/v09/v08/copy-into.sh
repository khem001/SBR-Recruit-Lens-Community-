#!/bin/sh
set -eu
cd "$(dirname "$0")"
[ "$#" -eq 1 ] || { echo 'Usage: copy-into.sh /absolute/path/to/android/project'; exit 1; }
root=$1
[ -d "$root/app/src/main/java" ] && { [ -f "$root/app/build.gradle" ] || [ -f "$root/app/build.gradle.kts" ]; } || { echo 'Expected existing Android app project'; exit 1; }
base="$root/app/src/main/java/sbr/recruitlens"
# Preflight all directories before writing anything. Existing modules must be identical.
for v in 06 07 08; do
 case "$v" in 06) src=v07/v06;;07) src=v07;;08) src=.;; esac
 dest="$base/v$v"
 if [ -e "$dest" ]; then
  [ -d "$dest" ] || exit 1
  for f in "$src/core/src/sbr/recruitlens/v$v/"*.java "$src/android/src/sbr/recruitlens/v$v/"*.java; do
   cmp -s "$f" "$dest/$(basename "$f")" || { echo "Existing V0.$v differs; merge manually"; exit 1; }
  done
 fi
done
for v in 06 07 08; do
 case "$v" in 06) src=v07/v06;;07) src=v07;;08) src=.;; esac
 dest="$base/v$v"
 if [ ! -e "$dest" ]; then
  mkdir -p "$dest"
  cp "$src/core/src/sbr/recruitlens/v$v/"*.java "$src/android/src/sbr/recruitlens/v$v/"*.java "$dest/"
 fi
done
echo 'Sources copied. Follow README for dependencies, integration and testing.'
