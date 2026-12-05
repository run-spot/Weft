#!/bin/bash
# Builds libweft_bevy_runtime.so for arm64-v8a into a jniLibs directory.
#
#   runtime/scripts/build-android.sh [--release] [output-dir]
#
# Defaults: a debug build, and <module>/build/rust/jniLibs as the output directory, which is where
# `:weft-game:bevy:buildBevyRust` and the demo app look for it.
#
# The script exits 0 with a `SKIP` line when the Rust toolchain, `cargo-ndk`, or an Android NDK is
# missing. A Gradle build that wires this task therefore keeps working on a machine that only
# builds (and publishes) the Kotlin artifact; the runtime then reports the missing `.so` at load
# time instead of the build failing.
set -eu

MODE="debug"
OUT=""
for argument in "$@"; do
    case "$argument" in
        --release) MODE="release" ;;
        -h|--help)
            sed -n '2,12p' "$0"
            exit 0
            ;;
        *) OUT="$argument" ;;
    esac
done

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="$(cd "$ROOT/.." && pwd)"
OUT="${OUT:-$MODULE/build/rust/jniLibs}"

export PATH="${CARGO_HOME:-$HOME/.cargo}/bin:$PATH"
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-3}"
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$HOME/.cache/weft-bevy-target}"

if [ -z "${ANDROID_NDK_ROOT:-}" ]; then
    if [ -d "$ANDROID_HOME/ndk" ]; then
        ANDROID_NDK_ROOT="$ANDROID_HOME/ndk/$(ls -1 "$ANDROID_HOME/ndk" | sort -V | tail -1)"
    fi
fi

missing=""
if ! command -v cargo >/dev/null 2>&1; then missing="cargo"; fi
if ! cargo ndk --version >/dev/null 2>&1; then missing="${missing:+$missing, }cargo-ndk"; fi
if [ -z "${ANDROID_NDK_ROOT:-}" ] || [ ! -d "$ANDROID_NDK_ROOT" ]; then
    missing="${missing:+$missing, }Android NDK"
fi

if [ -n "$missing" ]; then
    echo "SKIP weft-bevy rust runtime: missing $missing."
    echo "     Install them (rustup target add aarch64-linux-android; cargo install cargo-ndk) and set"
    echo "     ANDROID_NDK_ROOT to build $OUT/arm64-v8a/libweft_bevy_runtime.so."
    exit 0
fi

cd "$ROOT"
START=$(date +%s)
if [ "$MODE" = "release" ]; then
    cargo ndk -t arm64-v8a -P 26 -o "$OUT" build --release
else
    cargo ndk -t arm64-v8a -P 26 -o "$OUT" build
fi
END=$(date +%s)
echo "weft-bevy rust build ($MODE): $((END - START))s, jobs=$CARGO_BUILD_JOBS"

# A debug cdylib carries the whole wgpu/Bevy graph plus DWARF; unstripped it is over 1 GB and would
# dominate the APK. `--strip-unneeded` keeps the dynamic symbol table, which is where the JNI entry
# points live, and drops the rest (~75 MB for a debug build).
LIBRARY="$OUT/arm64-v8a/libweft_bevy_runtime.so"
STRIP="$(ls -1 "$ANDROID_NDK_ROOT"/toolchains/llvm/prebuilt/*/bin/llvm-strip 2>/dev/null | head -1)"
if [ -x "$STRIP" ] && [ -f "$LIBRARY" ]; then
    "$STRIP" --strip-unneeded "$LIBRARY"
fi

# Bevy's own Android example also copies libc++_shared.so. This crate does not: `llvm-readelf -d`
# lists only libdl, liblog, libandroid, libm and libc, so the 9 MB C++ runtime would be dead weight.
ls -la "$OUT/arm64-v8a/"
