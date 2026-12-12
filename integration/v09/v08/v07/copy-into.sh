#!/bin/sh
set -eu
cd "$(dirname "$0")"
[ "$#" -eq 1 ] || { echo 'Usage: copy-into.sh /absolute/path/to/android/project'; exit 1; }
root=$1
[ -d "$root/app/src/main/java" ] && { [ -f "$root/app/build.gradle" ] || [ -f "$root/app/build.gradle.kts" ]; } || { echo 'Expected existing Android app project'; exit 1; }
base="$root/app/src/main/java/sbr/recruitlens"
[ ! -e "$base/v07" ] || { echo 'Refusing to overwrite v07'; exit 1; }
if [ -e "$base/v06" ]; then
 for f in v06/core/src/sbr/recruitlens/v06/*.java v06/android/src/sbr/recruitlens/v06/*.java; do
  cmp -s "$f" "$base/v06/$(basename "$f")" || { echo 'Existing V0.6 differs; merge manually'; exit 1; }
 done
else
 mkdir -p "$base/v06"
 cp v06/core/src/sbr/recruitlens/v06/*.java v06/android/src/sbr/recruitlens/v06/*.java "$base/v06/"
fi
mkdir -p "$base/v07"
cp core/src/sbr/recruitlens/v07/*.java android/src/sbr/recruitlens/v07/*.java "$base/v07/"
echo 'Copied sources. No Gradle, UI, manifest, DB or native engine changes; follow README.'
