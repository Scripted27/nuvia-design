#!/usr/bin/env bash
set -Eeuo pipefail
for script in tools/run-render-benchmark.sh tools/run-tv-device-benchmark.sh tools/run-tv-demo-smoke.sh; do
  bash -n "$script"
  python3 - "$script" <<'PY'
import re, sys
from pathlib import Path
source = Path(sys.argv[1]).read_text(encoding="utf-8")
blocks = re.findall(r"(?ms)^python3 - <<'PY'\n(.*?)^PY$", source)
if not blocks:
    raise SystemExit(f"{sys.argv[1]}: expected at least one embedded Python block, found 0.")
for index, block in enumerate(blocks, start=1):
    compile(block, f"{sys.argv[1]}::<embedded-python-{index}>", "exec")
print(f"{sys.argv[1]}: shell and {len(blocks)} embedded Python block(s) syntax OK")
PY
done
