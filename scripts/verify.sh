#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
python3 "$ROOT/scripts/weft.py" verify
python3 -m unittest discover -s "$ROOT/scripts" -p "test_*.py"
