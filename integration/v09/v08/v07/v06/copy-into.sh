#!/bin/sh
set -eu
cd "$(dirname "$0")"
[ "$#" -eq 1 ] || { echo 'Usage: copy-into.sh /absolute/path/to/v05'; exit 1; }
root=$1
[ -d "$root/app/src/main/java" ] && { [ -f "$root/app/build.gradle" ] || [ -f "$root/app/build.gradle.kts" ]; } || { echo 'Expected existing Android app project'; exit 1; }
dest="$root/app/src/main/java/sbr/recruitlens/v06"
[ ! -e "$dest" ] || { echo 'Refusing to overwrite existing module'; exit 1; }
mkdir -p "$dest"
cp core/src/sbr/recruitlens/v06/*.java android/src/sbr/recruitlens/v06/*.java "$dest/"
echo 'Sources copied only; follow README to wire native engine and Gradle.'
