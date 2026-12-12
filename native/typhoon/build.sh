#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:?Android SDK required}"
work=$(mktemp -d "${RUNNER_TEMP:-/tmp}/typhoon-native-XXXXXX")
trap 'rm -rf "$work"' EXIT
sha=a691b2345844ce1b430201fc5fd404ce062e05f2
git init "$work/llama"
git -C "$work/llama" remote add origin https://github.com/ggml-org/llama.cpp.git
git -C "$work/llama" fetch --depth 1 origin "$sha"
git -C "$work/llama" checkout --detach FETCH_HEAD
test "$(git -C "$work/llama" rev-parse HEAD)" = "$sha"
cmake -S native/typhoon -B "$work/build" -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$ANDROID_HOME/ndk/28.2.13676358/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DLLAMA_SOURCE="$work/llama"
cmake --build "$work/build" --target recruit_typhoon -j 2
mkdir -p app/src/main/jniLibs/arm64-v8a app/src/main/assets
cp "$work/build/librecruit_typhoon.so" app/src/main/jniLibs/arm64-v8a/
cp "$work/llama/LICENSE" app/src/main/assets/LLAMA-CPP-LICENSE.txt
