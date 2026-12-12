#!/bin/sh
set -eu
cd "$(dirname "$0")"
sh v07/test.sh
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac --release 8 -encoding UTF-8 -d "$out" $(find v07/core/src core/src -name '*.java') tests/TestV08.java
java -cp "$out" TestV08
