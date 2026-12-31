#!/usr/bin/env bash
set -Eeuo pipefail
for script in tools/run-render-benchmark.sh tools/run-tv-device-benchmark.sh tools/run-tv-demo-smoke.sh; do
  bash -n "$script"
  python3 - "$script" <<'PY'
import re, sys
from pathlib import Path
source = Path(sys.argv[1]).read_text(encoding="utf-8")
blocks = re.findall(r"(?ms)^python3 - <<'PY'\n(.*?)^PY$", source)
if len(blocks) != 1:
    raise SystemExit(f"{sys.argv[1]}: expected one embedded Python block, found {len(blocks)}.")
compile(blocks[0], sys.argv[1] + "::<embedded-python>", "exec")
print(f"{sys.argv[1]}: shell and embedded Python syntax OK")
PY
done
