#!/bin/sh
set -eu
cd "$(dirname "$0")"
sh v06/test.sh
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac --release 8 -encoding UTF-8 -d "$out" $(find core/src -name '*.java') tests/TestV07.java
java -cp "$out" TestV07
