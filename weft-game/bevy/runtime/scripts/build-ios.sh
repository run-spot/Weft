#!/bin/bash
# Builds weft_bevy_runtime.xcframework from the static libraries for the device and the simulator.
#
#   runtime/scripts/build-ios.sh [--release] [output-dir]
#
# Defaults: a debug build, and <module>/build/rust/ios as the output directory, which is where
# `:weft-game:bevy:buildBevyRustIos` and an app's Xcode project look for it.
#
# The script exits 0 with a `SKIP` line when it does not run on macOS, when the Rust toolchain or an
# `aarch64-apple-ios`/`aarch64-apple-ios-sim` target is missing, or when `xcodebuild` is absent. A
# Gradle build that wires this task therefore keeps working on a machine that only builds (and
# publishes) the Kotlin artifact; an app that links no runtime reports the missing symbols when it
# builds its own target.
#
# iOS has no dynamic libraries an app may ship, so the crate is built as a `staticlib` and both
# slices are packaged into one xcframework. The `.a` files are what an app links.
set -eu

MODE="debug"
OUT=""
for argument in "$@"; do
    case "$argument" in
        --release) MODE="release" ;;
        -h|--help)
            sed -n '2,16p' "$0"
            exit 0
            ;;
        *) OUT="$argument" ;;
    esac
done

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="$(cd "$ROOT/.." && pwd)"
OUT="${OUT:-$MODULE/build/rust/ios}"
INCLUDE="$ROOT/include"

export PATH="${CARGO_HOME:-$HOME/.cargo}/bin:$PATH"
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-3}"
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$HOME/.cache/weft-bevy-target}"

if [ "$(uname -s)" != "Darwin" ]; then
    echo "SKIP weft-bevy ios runtime: iOS slices are built on macOS only (host is $(uname -s))."
    exit 0
fi

missing=""
if ! command -v cargo >/dev/null 2>&1; then missing="cargo"; fi
for target in aarch64-apple-ios aarch64-apple-ios-sim; do
    if command -v rustup >/dev/null 2>&1 && ! rustup target list --installed | grep -qx "$target"; then
        missing="${missing:+$missing, }$target (rustup target add $target)"
    fi
done
if ! command -v xcodebuild >/dev/null 2>&1; then missing="${missing:+$missing, }Xcode command line tools"; fi

if [ -n "$missing" ]; then
    echo "SKIP weft-bevy ios runtime: missing $missing."
    echo "     Install them and rerun to build $OUT/weft_bevy_runtime.xcframework."
    exit 0
fi

cd "$ROOT"
START=$(date +%s)
if [ "$MODE" = "release" ]; then
    cargo build --release --target aarch64-apple-ios
    cargo build --release --target aarch64-apple-ios-sim
else
    cargo build --target aarch64-apple-ios
    cargo build --target aarch64-apple-ios-sim
fi
END=$(date +%s)
echo "weft-bevy ios build ($MODE): $((END - START))s, jobs=$CARGO_BUILD_JOBS"

PROFILE="$MODE"
RUST_TARGET="$CARGO_TARGET_DIR"
DEVICE_LIBRARY="$RUST_TARGET/aarch64-apple-ios/$PROFILE/libweft_bevy_runtime.a"
SIMULATOR_LIBRARY="$RUST_TARGET/aarch64-apple-ios-sim/$PROFILE/libweft_bevy_runtime.a"
FRAMEWORK="$OUT/weft_bevy_runtime.xcframework"

rm -rf "$FRAMEWORK"
mkdir -p "$OUT"
# A device slice and an Apple Silicon simulator slice share `arm64` but not a platform, so they
# cannot be `lipo`-ed together; the xcframework is what carries both.
xcodebuild -create-xcframework \
    -library "$DEVICE_LIBRARY" -headers "$INCLUDE" \
    -library "$SIMULATOR_LIBRARY" -headers "$INCLUDE" \
    -output "$FRAMEWORK"

ls -la "$FRAMEWORK"
