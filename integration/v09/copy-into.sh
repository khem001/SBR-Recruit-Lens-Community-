#!/bin/sh
set -eu
cd "$(dirname "$0")"
[ "$#" -eq 1 ] || { echo 'Usage: copy-into.sh /absolute/path/to/android/project'; exit 1; }
root=$1
[ -d "$root/app/src/main/java" ] && { [ -f "$root/app/build.gradle" ] || [ -f "$root/app/build.gradle.kts" ]; } || { echo 'Expected existing Android app project'; exit 1; }
base="$root/app/src/main/java/sbr/recruitlens"
dest="$base/v09"
if [ -e "$dest" ]; then
 [ -d "$dest" ] || exit 1
 for f in core/src/sbr/recruitlens/v09/*.java; do cmp -s "$f" "$dest/$(basename "$f")" || { echo 'Existing V0.9 differs; merge manually'; exit 1; }; done
fi
sh v08/copy-into.sh "$root"
if [ ! -e "$dest" ]; then mkdir -p "$dest"; cp core/src/sbr/recruitlens/v09/*.java "$dest/"; fi
echo 'V0.9 modules copied. No application ID or manifest changes.'
