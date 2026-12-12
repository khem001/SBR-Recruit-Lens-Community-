#!/bin/sh
set -eu
[ "$#" -eq 1 ] || { echo 'Usage: sh preflight.sh /path/to/original-v05'; exit 1; }
root=$(cd "$1" && pwd -P)
missing=0
check(){ if [ -e "$1" ]; then printf 'FOUND: %s\n' "$2"; else printf 'MISSING: %s\n' "$2"; missing=1; fi; }
check "$root/app/src/main/AndroidManifest.xml" 'Android manifest'
check "$root/app/src/main/java" 'Android Java source'
check "$root/gradlew" 'Gradle wrapper script'
check "$root/gradle/wrapper/gradle-wrapper.jar" 'Gradle wrapper JAR'
check "$root/gradle/wrapper/gradle-wrapper.properties" 'Gradle wrapper properties'
if [ -f "$root/app/build.gradle" ]; then build="$root/app/build.gradle"; elif [ -f "$root/app/build.gradle.kts" ]; then build="$root/app/build.gradle.kts"; else echo 'MISSING: app Gradle config'; missing=1; build=''; fi
if [ -n "$build" ]; then echo 'Review these identity/version/SDK declarations (may be indirect):'; grep -nE 'applicationId|namespace|minSdk|targetSdk|compileSdk|versionCode|versionName' "$build" || true; fi
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [ -n "$sdk" ] && [ -d "$sdk/platforms" ]; then echo 'FOUND: SDK platforms directory'; else echo 'UNVERIFIED: SDK platforms; set ANDROID_HOME or check local.properties manually'; missing=1; fi
if command -v javac >/dev/null 2>&1; then javac -version; else echo 'MISSING: JDK'; missing=1; fi
printf '%s\n' 'Manual gates: native MNN API, OCR and traineddata, original signing/identity, Android dependencies, UI wiring, privacy and device tests.'
[ "$missing" -eq 0 ] || exit 2
printf '%s\n' 'Basic files found. This is not a build or certification.'
