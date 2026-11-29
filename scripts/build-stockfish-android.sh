#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to an Android NDK r27c-or-newer folder}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
git clone --depth 1 --branch sf_19 https://github.com/official-stockfish/Stockfish.git "$WORK/Stockfish"
cd "$WORK/Stockfish/src"
make -j2 build ARCH=armv8 COMP=ndk
make strip ARCH=armv8 COMP=ndk
mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
install -m 755 stockfish "$ROOT/app/src/main/jniLibs/arm64-v8a/libstockfish.so"
echo "Stockfish 19 ARM64 copied into ROOKX jniLibs."
