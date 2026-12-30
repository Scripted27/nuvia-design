#!/usr/bin/env bash
set -Eeuo pipefail
PACKAGE="${PACKAGE:-io.nuvia.design.demo}"
EVENTS="${BENCHMARK_EVENTS:-2400}"
INTERVAL="${BENCHMARK_INTERVAL_SECONDS:-0.02}"
mkdir -p artifacts
adb shell pidof "$PACKAGE" >/dev/null
# Warm-up is excluded from the measured framestats.
for key in 22 20 21 19; do adb shell input keyevent "$key"; sleep 0.25; done
sleep 5
adb shell dumpsys gfxinfo "$PACKAGE" reset > artifacts/benchmark-gfxinfo-reset.txt
: > artifacts/benchmark-input-events.txt
# Keep input generation inside the emulator to avoid one ADB round-trip per key.
# 2,400 events give headroom for the >=300 valid-frame requirement.
adb shell "i=0; while [ \"\$i\" -lt \"$EVENTS\" ]; do case \$((i % 4)) in 0) key=22;; 1) key=20;; 2) key=21;; 3) key=19;; esac; input keyevent \"\$key\"; echo event=\$i keycode=\$key; i=\$((i + 1)); sleep \"$INTERVAL\"; done" > artifacts/benchmark-input-events.txt
sleep 2
adb shell dumpsys gfxinfo "$PACKAGE" framestats > artifacts/benchmark-framestats.txt
adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/benchmark-gfxinfo-summary-raw.txt
python3 - <<'PY'
import csv, io
from pathlib import Path
lines = Path("artifacts/benchmark-framestats.txt").read_text(errors="replace").splitlines()
header = next((i for i, line in enumerate(lines) if "IntendedVsync" in line and "FrameCompleted" in line), None)
if header is None: raise SystemExit("framestats CSV header missing")
# Keep only the CSV profile section; dumpsys may append a second marker.
end_index = next((i for i in range(header + 1, len(lines)) if lines[i].strip() == "---PROFILEDATA---"), len(lines))
durations = []
for row in csv.DictReader(io.StringIO("\n".join(lines[header:end_index]))):
    try:
        start, end = int(row["IntendedVsync"]), int(row["FrameCompleted"])
        flags = int(row.get("Flags", "0") or 0)
        if start > 0 and end >= start and flags == 0: durations.append((end-start)/1_000_000)
    except (ValueError, KeyError, TypeError): pass
durations.sort()
if len(durations) < 300: raise SystemExit(f"Need >=300 valid completed frames; got {len(durations)}")
def pct(p): return durations[round((len(durations)-1)*p)]
jank = sum(x > 16.6667 for x in durations)
out = ("benchmark=continuous sustained D-pad focus navigation\\n"
       "renderer_scope=GitHub Actions API 35 AOSP emulator; SwiftShader software renderer only\\n"
       "warmup=excluded (5 seconds plus four directional focus events)\\n"
       f"valid_completed_frames={len(durations)}\\n"
       f"janky_over_16_67ms={jank}\\n"
       f"janky_percent={jank/len(durations)*100:.2f}\\n"
       f"p50_frame_ms={pct(.50):.3f}\\n"
       f"p90_frame_ms={pct(.90):.3f}\\n"
       f"p95_frame_ms={pct(.95):.3f}\\n"
       f"max_frame_ms={max(durations):.3f}\\n"
       "source=raw framestats IntendedVsync to FrameCompleted; Flags=0\\n")
Path("artifacts/benchmark-measurements.txt").write_text(out, encoding="utf-8")
print(out)
PY
