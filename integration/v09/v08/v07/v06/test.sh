#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" $(find core/src -name '*.java') tests/TestCore.java
java -cp "$out" TestCore
