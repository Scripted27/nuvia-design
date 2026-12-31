#!/usr/bin/env bash
set -Eeuo pipefail
SCRIPT="tools/run-tv-device-benchmark.sh"
bash -n "$SCRIPT"
python3 - <<'PY'
import re
from pathlib import Path
source = Path("tools/run-tv-device-benchmark.sh").read_text(encoding="utf-8")
blocks = re.findall(r"(?ms)^python3 - <<'PY'\n(.*?)^PY$", source)
if len(blocks) != 1:
    raise SystemExit(f"Expected one embedded Python measurement block, found {len(blocks)}.")
compile(blocks[0], "tools/run-tv-device-benchmark.sh::<embedded-python>", "exec")
print("Physical TV benchmark shell and embedded Python syntax: OK")
PY
