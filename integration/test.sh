#!/bin/sh
set -eu
cd "$(dirname "$0")"
sh v09/test.sh
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
find . -path '*/core/src/*.java' -type f > "$out/sources"
javac --release 8 -encoding UTF-8 -d "$out" @"$out/sources" tests/TestV10.java tests/TestRC4.java tests/TestRC5.java tests/TestRC8.java tests/TestRC83.java tests/TestRC84.java tests/TestRC9.java tests/TestOffice.java tests/TestIntegratedEvidence.java tests/TestDocumentReport.java tests/TestDriveAttachmentLinks.java tests/TestJdDraft.java tests/TestSheetSweep.java tests/TestDownloadRange.java tests/TestJdTitleMatch.java tests/TestModelRouter.java tests/TestReportHistory.java tests/TestLibraryArchive.java
java -cp "$out" TestV10
java -cp "$out" TestRC4

java -cp "$out" TestRC5

java -cp "$out" TestRC8

java -cp "$out" TestRC83

java -cp "$out" TestRC84

java -cp "$out" TestRC9

java -cp "$out" TestOffice

java -cp "$out" TestIntegratedEvidence

java -cp "$out" TestDocumentReport

java -cp "$out" TestDriveAttachmentLinks

java -cp "$out" TestJdDraft

java -cp "$out" TestSheetSweep

java -cp "$out" TestDownloadRange

java -cp "$out" TestJdTitleMatch

java -cp "$out" TestModelRouter

java -cp "$out" TestReportHistory

java -cp "$out" TestLibraryArchive
