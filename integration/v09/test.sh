#!/bin/sh
set -eu
cd "$(dirname "$0")"
sh v08/test.sh
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac --release 8 -encoding UTF-8 -d "$out" $(find core/src -name '*.java') tests/TestV09.java
java -cp "$out" TestV09
