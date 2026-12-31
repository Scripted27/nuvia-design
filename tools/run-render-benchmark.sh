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
# gfxinfo framestats exposes only a rolling window (120 CSV rows on this API 35 image).
# Capture overlapping snapshots while the sustained D-pad workload is still running,
# then deduplicate by FrameTimelineVsyncId. This preserves >300 real frames without
# weakening the minimum or changing the smoke-test guard.
adb shell "i=0; while [ \"\\$i\" -lt \"$EVENTS\" ]; do case \\$((i % 4)) in 0) key=22;; 1) key=20;; 2) key=21;; 3) key=19;; esac; input keyevent \"\\$key\"; echo event=\\$i keycode=\\$key; i=\\$((i + 1)); sleep \"$INTERVAL\"; done" > artifacts/benchmark-input-events.txt &
INPUT_PID=$!
CAPTURE_INDEX=0
LAST_CAPTURE_TOTAL=0
while kill -0 "$INPUT_PID" 2>/dev/null; do
  TOTAL_RENDERED="$(adb shell dumpsys gfxinfo "$PACKAGE" 2>/dev/null | sed -n 's/^Total frames rendered:[[:space:]]*//p' | head -n 1 | tr -d '\\r' || true)"
  if [[ "$TOTAL_RENDERED" =~ ^[0-9]+$ ]] && [ "$((TOTAL_RENDERED - LAST_CAPTURE_TOTAL))" -ge 60 ]; then
    printf -v SNAPSHOT 'artifacts/benchmark-framestats-batch-%03d.txt' "$CAPTURE_INDEX"
    adb shell dumpsys gfxinfo "$PACKAGE" framestats > "$SNAPSHOT"
    LAST_CAPTURE_TOTAL="$TOTAL_RENDERED"
    CAPTURE_INDEX="$((CAPTURE_INDEX + 1))"
  fi
  sleep 2
done
wait "$INPUT_PID"
sleep 2
printf -v SNAPSHOT 'artifacts/benchmark-framestats-batch-%03d.txt' "$CAPTURE_INDEX"
adb shell dumpsys gfxinfo "$PACKAGE" framestats > "$SNAPSHOT"
adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/benchmark-gfxinfo-summary-raw.txt
python3 - <<'PY'
import csv, glob, io
from pathlib import Path
snapshots = sorted(glob.glob("artifacts/benchmark-framestats-batch-*.txt"))
if not snapshots:
    raise SystemExit("No periodic framestats snapshots were captured.")
unique = {}
fieldnames = None
for name in snapshots:
    lines = Path(name).read_text(errors="replace").splitlines()
    header = next((i for i, line in enumerate(lines)
                   if "IntendedVsync" in line and "FrameCompleted" in line), None)
    if header is None:
        continue
    end = next((i for i in range(header + 1, len(lines))
                if lines[i].strip() == "---PROFILEDATA---"), len(lines))
    reader = csv.DictReader(io.StringIO("\\n".join(lines[header:end])))
    if fieldnames is None:
        fieldnames = reader.fieldnames
    for row in reader:
        try:
            frame_id = int(row["FrameTimelineVsyncId"])
            start, end_ns = int(row["IntendedVsync"]), int(row["FrameCompleted"])
            flags = int(row.get("Flags", "0") or 0)
            if frame_id > 0 and start > 0 and end_ns >= start and flags == 0:
                unique[frame_id] = row
        except (ValueError, KeyError, TypeError):
            continue
if fieldnames is None:
    raise SystemExit("No valid framestats CSV header found in snapshots.")
rows = [unique[key] for key in sorted(unique)]
with Path("artifacts/benchmark-framestats.csv").open("w", newline="", encoding="utf-8") as out:
    writer = csv.DictWriter(out, fieldnames=fieldnames)
    writer.writeheader()
    writer.writerows(rows)
durations = sorted((int(row["FrameCompleted"]) - int(row["IntendedVsync"])) / 1_000_000
                   for row in rows)
if len(durations) < 300:
    raise SystemExit(f"Need >=300 valid completed frames; got {len(durations)} across {len(snapshots)} snapshots.")
def pct(p):
    return durations[round((len(durations) - 1) * p)]
jank = sum(value > 16.6667 for value in durations)
out = ("benchmark=continuous sustained D-pad focus navigation\\n"
       "renderer_scope=GitHub Actions API 35 AOSP emulator; SwiftShader software renderer only\\n"
       "warmup=excluded (5 seconds plus four directional focus events)\\n"
       f"framestats_snapshots={len(snapshots)}\\n"
       f"valid_completed_frames={len(durations)}\\n"
       f"janky_over_16_67ms={jank}\\n"
       f"janky_percent={jank / len(durations) * 100:.2f}\\n"
       f"p50_frame_ms={pct(.50):.3f}\\n"
       f"p90_frame_ms={pct(.90):.3f}\\n"
       f"p95_frame_ms={pct(.95):.3f}\\n"
       f"max_frame_ms={max(durations):.3f}\\n"
       "source=deduplicated raw framestats IntendedVsync to FrameCompleted; Flags=0; key=FrameTimelineVsyncId\\n")
Path("artifacts/benchmark-measurements.txt").write_text(out, encoding="utf-8")
print(out)
PY
