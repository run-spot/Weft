#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
python3 "$ROOT/scripts/check_swiftpm_release_metadata.py"
python3 "$ROOT/scripts/check_demo_pins.py"
python3 "$ROOT/scripts/check_wasm_js_expressions.py"
python3 "$ROOT/scripts/check_wasm_resource_reader.py"
python3 "$ROOT/scripts/check_ios_simulator_resources.py"
python3 "$ROOT/scripts/test_weft.py"
python3 "$ROOT/scripts/weft.py" verify
