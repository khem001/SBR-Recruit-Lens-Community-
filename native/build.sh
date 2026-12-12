#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Android SDK required}"
NDK="$ANDROID_HOME/ndk/28.2.13676358"
work=$(mktemp -d "${RUNNER_TEMP:-/tmp}/recruit-native-XXXXXX")
mkdir -p "$work"
trap 'rm -rf "$work"' EXIT
# Pin upstream version, never take a floating master branch.
git clone --depth 1 --branch 3.6.2 --recurse-submodules --shallow-submodules https://github.com/alibaba/MNN.git "$work/MNN"
git -C "$work/MNN" rev-parse HEAD
cmake -S native -B "$work/build" -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DMNN_SOURCE="$work/MNN"
cmake --build "$work/build" --target recruit_mnn -j 2
mkdir -p app/src/main/jniLibs/arm64-v8a app/src/main/assets
cp "$work/build/librecruit_mnn.so" app/src/main/jniLibs/arm64-v8a/
cp "$work/MNN/LICENSE.txt" app/src/main/assets/MNN-LICENSE.txt
