#!/usr/bin/env bash
set -Eeuo pipefail
PACKAGE="${PACKAGE:-io.nuvia.design.demo.tv}"
EVENTS="${BENCHMARK_EVENTS:-480}"
INTERVAL="${BENCHMARK_INTERVAL_SECONDS:-0.30}"
ACTIVITY="$PACKAGE/io.nuvia.design.tv.TvDemoActivity"
export BENCHMARK_INTERVAL_SECONDS="$INTERVAL"
mkdir -p artifacts
adb shell pidof "$PACKAGE" >/dev/null

# The viewport smoke leaves focus on library-item-13. Walk focus back to
# the selected Library tab with real D-pad UP input. Then move LEFT once to
# Home and verify focus follows selection before beginning the benchmark.
adb logcat -c
TAB_FOCUS_READY=0
for attempt in $(seq 1 20); do
  adb shell input keyevent 19
  sleep 0.30
  APP_LOG="$(adb logcat -d -s NuviaDesignTvDemo:I '*:S' 2>/dev/null || true)"
  if printf '%s\\n' "$APP_LOG" | grep -Fq 'focused_tab=library;selected_tab=library'; then
    TAB_FOCUS_READY=1
    break
  fi
done
if [ "$TAB_FOCUS_READY" -ne 1 ]; then
  adb logcat -d -t 12000 > artifacts/benchmark-tv-focus-handoff-logcat.txt || true
  echo "TV benchmark could not return D-pad focus from the list to the selected Library tab." >&2
  exit 1
fi
adb shell input keyevent 21
sleep 0.30
APP_LOG="$(adb logcat -d -s NuviaDesignTvDemo:I '*:S' 2>/dev/null || true)"
if ! printf '%s\\n' "$APP_LOG" | grep -Fq 'focused_tab=home;selected_tab=home'; then
  adb logcat -d -t 12000 > artifacts/benchmark-tv-focus-handoff-logcat.txt || true
  echo "D-pad LEFT did not move focus from Library to Home after returning from the list." >&2
  exit 1
fi
printf '%s\\n' "$APP_LOG" > artifacts/benchmark-tv-focus-handoff-logcat.txt

# Warm-up is excluded from measured framestats, and proves left/right D-pad
# events really traverse the tab bar before the counters are reset.
for key in 22 21 22 21; do adb shell input keyevent "$key"; sleep 0.30; done
sleep 2
WARMUP_LOG="$(adb logcat -d -s NuviaDesignTvDemo:I '*:S')"
printf '%s\n' "$WARMUP_LOG" > artifacts/benchmark-tv-focus-warmup-logcat.txt
printf '%s\n' "$WARMUP_LOG" | grep -Fq 'focused_tab=library;selected_tab=library' || {
  echo "D-pad warm-up did not focus the Library tab." >&2
  exit 1
}
printf '%s\n' "$WARMUP_LOG" | grep -Fq 'focused_tab=home;selected_tab=home' || {
  echo "D-pad warm-up did not return focus to the Home tab." >&2
  exit 1
}
adb logcat -c
adb shell dumpsys gfxinfo "$PACKAGE" reset > artifacts/benchmark-gfxinfo-reset.txt
# Warm-up ends with focus on the Home tab. Do not send UP here: HeroBanner
# actions are intentionally focusable above the tab strip, so UP would move
# focus into the Hero and make the following horizontal probe test the wrong row.
# RIGHT then LEFT proves the tab strip still owns focus after gfxinfo reset.
adb shell input keyevent 22
sleep 0.30
adb shell input keyevent 21
sleep 0.30
adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/benchmark-tv-focus-probe-logcat.txt
grep -Fq "focused_tab=library;selected_tab=library" artifacts/benchmark-tv-focus-probe-logcat.txt || {
  adb shell dumpsys window > artifacts/benchmark-tv-focus-probe-window.txt 2>&1 || true
  echo "Post-reset D-pad probe did not focus the Library tab." >&2
  exit 1
}
grep -Fq "focused_tab=home;selected_tab=home" artifacts/benchmark-tv-focus-probe-logcat.txt || {
  adb shell dumpsys window > artifacts/benchmark-tv-focus-probe-window.txt 2>&1 || true
  echo "Post-reset D-pad probe did not return focus to the Home tab." >&2
  exit 1
}
: > artifacts/benchmark-input-events.txt
# Keep input generation inside the emulator to avoid one ADB round-trip per key.
# 480 left/right tab-focus events at a realistic 300 ms cadence exercise TV navigation.
# gfxinfo framestats exposes only a rolling window (120 CSV rows on this API 36 image).
# Capture overlapping snapshots while the sustained D-pad workload is still running,
# then deduplicate by FrameTimelineVsyncId. This preserves >300 real frames without
# weakening the minimum or changing the smoke-test guard.
adb shell "i=0; while [ \"\$i\" -lt \"$EVENTS\" ]; do case \$((i % 2)) in 0) key=22;; 1) key=21;; esac; input keyevent \"\$key\"; echo event=\$i keycode=\$key; i=\$((i + 1)); sleep \"$INTERVAL\"; done" > artifacts/benchmark-input-events.txt &
BENCHMARK_START_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
export BENCHMARK_START_NS
INPUT_PID=$!
CAPTURE_INDEX=0
LAST_CAPTURE_TOTAL=0
while kill -0 "$INPUT_PID" 2>/dev/null; do
  TOTAL_RENDERED="$(adb shell dumpsys gfxinfo "$PACKAGE" 2>/dev/null | sed -n 's/^Total frames rendered:[[:space:]]*//p' | head -n 1 | tr -d '\r' || true)"
  if [[ "$TOTAL_RENDERED" =~ ^[0-9]+$ ]] && [ "$((TOTAL_RENDERED - LAST_CAPTURE_TOTAL))" -ge 40 ]; then
    printf -v SNAPSHOT 'artifacts/benchmark-framestats-batch-%03d.txt' "$CAPTURE_INDEX"
    adb shell dumpsys gfxinfo "$PACKAGE" framestats > "$SNAPSHOT"
    LAST_CAPTURE_TOTAL="$TOTAL_RENDERED"
    CAPTURE_INDEX="$((CAPTURE_INDEX + 1))"
  fi
  sleep 1
done
wait "$INPUT_PID"
BENCHMARK_END_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
export BENCHMARK_END_NS
sleep 2
printf -v SNAPSHOT 'artifacts/benchmark-framestats-batch-%03d.txt' "$CAPTURE_INDEX"
adb shell dumpsys gfxinfo "$PACKAGE" framestats > "$SNAPSHOT"
adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/benchmark-gfxinfo-summary-raw.txt
BENCHMARK_PID="$(adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true)"
if [ -n "$BENCHMARK_PID" ]; then
  adb logcat -d --pid="$BENCHMARK_PID" > artifacts/benchmark-app-logcat.txt
  adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/benchmark-tv-focus-logcat.txt
fi
{
  printf 'ro.hardware.egl=%s\n' "$(adb shell getprop ro.hardware.egl | tr -d '\r')"
  printf 'debug.hwui.renderer=%s\n' "$(adb shell getprop debug.hwui.renderer | tr -d '\r')"
  printf 'ro.opengles.version=%s\n' "$(adb shell getprop ro.opengles.version | tr -d '\r')"
  printf 'build.fingerprint=%s\n' "$(adb shell getprop ro.build.fingerprint | tr -d '\r')"
} > artifacts/benchmark-renderer-profile.txt
python3 - <<'PY'
import csv, glob, io, os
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
    reader = csv.DictReader(io.StringIO("\n".join(lines[header:end])))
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
def pct(values, p):
    return values[round((len(values) - 1) * p)]
# Use gfxinfo's own frame-time histogram and jank classification as authoritative.
# FrameCompleted - IntendedVsync is separately reported as completion latency,
# not mislabeled as a frame duration or used as a 16.67 ms jank threshold.
summary = Path("artifacts/benchmark-gfxinfo-summary-raw.txt").read_text(errors="replace")
import re
def required_int(pattern, label):
    match = re.search(pattern, summary, re.MULTILINE)
    if not match:
        raise SystemExit(f"Missing {label} in raw gfxinfo summary.")
    return int(match.group(1))
summary_frames = required_int(r"^Total frames rendered:\s*(\d+)", "total frame count")
summary_janky = required_int(r"^Janky frames:\s*(\d+)", "janky frame count")
def required_ms(pattern, label):
    match = re.search(pattern, summary, re.MULTILINE)
    if not match:
        raise SystemExit(f"Missing {label} in raw gfxinfo summary.")
    return float(match.group(1))
frame_p50 = required_ms(r"^50th percentile:\s*([0-9.]+)ms", "p50")
frame_p90 = required_ms(r"^90th percentile:\s*([0-9.]+)ms", "p90")
frame_p95 = required_ms(r"^95th percentile:\s*([0-9.]+)ms", "p95")

def stage_percentiles(start_field, end_field):
    values = sorted((int(row[end_field]) - int(row[start_field])) / 1e6
                    for row in rows
                    if row.get(start_field, "").isdigit()
                    and row.get(end_field, "").isdigit()
                    and int(row[end_field]) >= int(row[start_field]))
    if not values:
        raise SystemExit(f"No valid framestats for {start_field}->{end_field}.")
    return pct(values, .50), pct(values, .90), pct(values, .95)
traversal_p50, traversal_p90, traversal_p95 = stage_percentiles("PerformTraversalsStart", "DrawStart")
issue_swap_p50, issue_swap_p90, issue_swap_p95 = stage_percentiles("IssueDrawCommandsStart", "SwapBuffers")
swap_complete_p50, swap_complete_p90, swap_complete_p95 = stage_percentiles("SwapBuffers", "FrameCompleted")

high_input_latency = required_int(r"^Number High input latency:\s*(\d+)", "high input latency count")
slow_draw_commands = required_int(r"^Number Slow issue draw commands:\s*(\d+)", "slow issue draw commands count")
deadline_missed = required_int(r"^Number Frame deadline missed:\s*(\d+)", "frame deadline missed count")
gpu_p50_raw = required_ms(r"^50th gpu percentile:\s*([0-9.]+)ms", "GPU p50")
gpu_p90_raw = required_ms(r"^90th gpu percentile:\s*([0-9.]+)ms", "GPU p90")
gpu_p95_raw = required_ms(r"^95th gpu percentile:\s*([0-9.]+)ms", "GPU p95")
gpu_percentiles_valid = max(gpu_p50_raw, gpu_p90_raw, gpu_p95_raw) < 4950
def gpu_label(value):
    return f"{value:.3f}" if value < 4950 else "overflow_sentinel_4950ms"
gpu_histogram = re.search(r"^GPU HISTOGRAM:.*?4950ms=(\d+)", summary, re.MULTILINE)
gpu_overflow = int(gpu_histogram.group(1)) if gpu_histogram else 0
event_count = sum(1 for line in Path("artifacts/benchmark-input-events.txt").read_text().splitlines() if line.startswith("event="))
focus_log = Path("artifacts/benchmark-tv-focus-logcat.txt").read_text(errors="replace").splitlines()
focus_events = sum(1 for line in focus_log if "I NuviaDesignTvDemo: focused_tab=" in line)
if event_count != int(os.environ.get("BENCHMARK_EVENTS", "480")):
    raise SystemExit(f"Expected {os.environ.get('BENCHMARK_EVENTS', '480')} injected D-pad events; got {event_count}.")
if focus_events < event_count:
    raise SystemExit(f"Tab-bar focus did not consume the full D-pad workload: {focus_events} focus events for {event_count} injected keys.")
duration_seconds = (int(os.environ["BENCHMARK_END_NS"]) - int(os.environ["BENCHMARK_START_NS"])) / 1e9
if summary_frames < 300:
    raise SystemExit(f"gfxinfo summary reports only {summary_frames} frames; need >=300.")
if summary_janky > summary_frames:
    raise SystemExit("gfxinfo janky-frame count exceeds total frames.")
out = ("benchmark=continuous sustained D-pad focus navigation\n"
       "renderer_scope=GitHub Actions Android TV API 36 emulator; SwiftShader software renderer only\n"
       "warmup=excluded (5 seconds plus four left/right focus events)\n"
       f"input_events={event_count}\n"
       f"input_cadence_ms={float(os.environ.get('BENCHMARK_INTERVAL_SECONDS', '0.30')) * 1000:.0f}\n"
       f"input_duration_seconds={duration_seconds:.1f}\n"
       f"framestats_snapshots={len(snapshots)}\n"
       f"valid_completed_frames={len(durations)}\n"
       f"gfxinfo_total_frames={summary_frames}\n"
       f"gfxinfo_janky_frames={summary_janky}\n"
       f"gfxinfo_janky_percent={summary_janky / summary_frames * 100:.2f}\n"
       f"gfxinfo_frame_time_p50_ms={frame_p50:.3f}\n"
       f"gfxinfo_frame_time_p90_ms={frame_p90:.3f}\n"
       f"gfxinfo_frame_time_p95_ms={frame_p95:.3f}\n"
       f"gfxinfo_high_input_latency_frames={high_input_latency}\n"
       f"gfxinfo_slow_issue_draw_commands={slow_draw_commands}\n"
       f"gfxinfo_frame_deadline_missed={deadline_missed}\n"
       f"gfxinfo_gpu_percentiles_valid={str(gpu_percentiles_valid).lower()}\n"
       f"gfxinfo_gpu_p50_ms={gpu_label(gpu_p50_raw)}\n"
       f"gfxinfo_gpu_p90_ms={gpu_label(gpu_p90_raw)}\n"
       f"gfxinfo_gpu_p95_ms={gpu_label(gpu_p95_raw)}\n"
       f"framestats_traversal_p50_ms={traversal_p50:.3f}\n"
       f"framestats_traversal_p90_ms={traversal_p90:.3f}\n"
       f"framestats_traversal_p95_ms={traversal_p95:.3f}\n"
       f"framestats_issue_to_swap_p50_ms={issue_swap_p50:.3f}\n"
       f"framestats_issue_to_swap_p90_ms={issue_swap_p90:.3f}\n"
       f"framestats_issue_to_swap_p95_ms={issue_swap_p95:.3f}\n"
       f"framestats_swap_to_complete_p50_ms={swap_complete_p50:.3f}\n"
       f"framestats_swap_to_complete_p90_ms={swap_complete_p90:.3f}\n"
       f"framestats_swap_to_complete_p95_ms={swap_complete_p95:.3f}\n"
       f"gfxinfo_gpu_4950ms_overflow_bucket_frames={gpu_overflow}\n"
       f"completion_latency_p50_ms={pct(durations, .50):.3f}\n"
       f"completion_latency_p90_ms={pct(durations, .90):.3f}\n"
       f"completion_latency_p95_ms={pct(durations, .95):.3f}\n"
       f"completion_latency_max_ms={max(durations):.3f}\n"
       "source=raw framestats deduplicated by FrameTimelineVsyncId; frame-time percentiles/jank copied from raw dumpsys gfxinfo summary\n")
Path("artifacts/benchmark-measurements.txt").write_text(out, encoding="utf-8")
print(out)
PY
