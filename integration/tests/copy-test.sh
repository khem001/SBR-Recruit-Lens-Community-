#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
root=$(mktemp -d); trap 'rm -rf "$root"' EXIT
mkdir -p "$root/app/src/main/java"
printf 'applicationId "original.unchanged"\n' > "$root/app/build.gradle"
printf 'original source\n' > "$root/app/src/main/java/Existing.java"
sh copy-into.sh "$root"
sh copy-into.sh "$root"
[ "$(find "$root/app/src/main/java/sbr/recruitlens" -name '*.java' | wc -l)" -eq "$(find . -path '*/src/sbr/recruitlens/*' -name '*.java' | wc -l)" ]
[ "$(cat "$root/app/build.gradle")" = 'applicationId "original.unchanged"' ]
[ "$(cat "$root/app/src/main/java/Existing.java")" = 'original source' ]
printf 'changed by host\n' > "$root/app/src/main/java/sbr/recruitlens/v10/LocalWorkflow.java"
rm -rf "$root/app/src/main/java/sbr/recruitlens/v06"
if sh copy-into.sh "$root"; then echo 'Expected conflict rejection'; exit 1; fi
[ ! -e "$root/app/src/main/java/sbr/recruitlens/v06" ]
[ "$(cat "$root/app/src/main/java/sbr/recruitlens/v10/LocalWorkflow.java")" = 'changed by host' ]
echo 'COPY CHECK: fresh install, idempotent copy, original files preserved, conflict preflight passed.'
