#!/usr/bin/env bash
set -Eeuo pipefail

: "${ANDROID_SERIAL:?Set ANDROID_SERIAL to the authorized physical Android TV device from adb devices.}"
export ANDROID_SERIAL
PACKAGE="io.nuvia.design.demo.tv"
ACTIVITY="$PACKAGE/io.nuvia.design.tv.TvDemoActivity"
APK="${TV_DEMO_APK:-demo-tv/build/outputs/apk/debug/demo-tv-debug.apk}"
EVENTS="${TV_BENCHMARK_EVENTS:-480}"
INTERVAL="${TV_BENCHMARK_INTERVAL:-0.30}"
export TV_BENCHMARK_INTERVAL="$INTERVAL"
OUT="artifacts/tv-device"
mkdir -p "$OUT"

test -s "$APK"
[ "$(adb get-state 2>/dev/null || true)" = "device" ] || {
  echo "Selected ADB serial is not in device state: $ANDROID_SERIAL" >&2
  exit 1
}
CHARACTERISTICS="$(adb shell getprop ro.build.characteristics | tr -d '\r')"
QEMU="$(adb shell getprop ro.kernel.qemu | tr -d '\r')"
if [[ "$QEMU" == "1" || "$CHARACTERISTICS" == *emulator* ]]; then
  echo "Refusing emulator: this harness is reserved for a physical Android TV device." >&2
  exit 1
fi
if [[ "$CHARACTERISTICS" != *tv* ]]; then
  echo "Connected hardware does not report TV build characteristics: $CHARACTERISTICS" >&2
  exit 1
fi
adb shell pm list features | grep -Fq "android.software.leanback" || {
  echo "Connected hardware does not expose Android TV Leanback." >&2
  exit 1
}

{
  printf 'serial=%s\n' "$ANDROID_SERIAL"
  printf 'manufacturer=%s\n' "$(adb shell getprop ro.product.manufacturer | tr -d '\r')"
  printf 'model=%s\n' "$(adb shell getprop ro.product.model | tr -d '\r')"
  printf 'device=%s\n' "$(adb shell getprop ro.product.device | tr -d '\r')"
  printf 'fingerprint=%s\n' "$(adb shell getprop ro.build.fingerprint | tr -d '\r')"
  printf 'api=%s\n' "$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
  printf 'characteristics=%s\n' "$CHARACTERISTICS"
  printf 'hardware_egl=%s\n' "$(adb shell getprop ro.hardware.egl | tr -d '\r')"
  printf 'hwui_renderer=%s\n' "$(adb shell getprop debug.hwui.renderer | tr -d '\r')"
  printf 'display_size=%s\n' "$(adb shell wm size | tr '\n' ';')"
  printf 'display_density=%s\n' "$(adb shell wm density | tr '\n' ';')"
} > "$OUT/device-info.txt"

adb install -r "$APK" | tee "$OUT/install.txt"
adb logcat -c
adb shell am force-stop "$PACKAGE" || true
START_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
adb shell am start -W -n "$ACTIVITY" > "$OUT/startup.txt" 2>&1
PID=""
FOREGROUND=""
WINDOW_FOCUSED=""
for attempt in $(seq 1 240); do
  PID="$(adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true)"
  if [ -n "$PID" ]; then
    FOREGROUND="$(adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$PACKAGE" || true)"
    WINDOW_FOCUSED="$(adb shell dumpsys window 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
    if [ -n "$FOREGROUND" ] && [ -n "$WINDOW_FOCUSED" ]; then break; fi
  fi
  sleep 0.25
done
END_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
if [ -z "$PID" ] || [ -z "$FOREGROUND" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb logcat -d -t 12000 > "$OUT/startup-logcat.txt" || true
  echo "TV demo did not reach a focused foreground window on the physical device." >&2
  exit 1
fi
STARTUP_MS="$(python3 -c 'import sys; print((int(sys.argv[2]) - int(sys.argv[1])) / 1_000_000)' "$START_NS" "$END_NS")"
printf 'host_monotonic_startup_ms=%s\nready_condition=process + resumed activity + focused window\n' "$STARTUP_MS" > "$OUT/startup-measurement.txt"
printf 'pid=%s\n' "$PID" > "$OUT/process.txt"
printf '%s\n' "$FOREGROUND" > "$OUT/activity-state.txt"
printf '%s\n' "$WINDOW_FOCUSED" > "$OUT/window-focus.txt"

# Excluded warm-up: allow Compose to settle and exercise the real D-pad path.
sleep 5
for key in 22 21 22 21; do adb shell input keyevent "$key"; sleep 0.25; done
sleep 1
adb shell dumpsys gfxinfo "$PACKAGE" reset
: > "$OUT/input-events.txt"

REMOTE_LOOP="i=0; while [ \"\$i\" -lt \"$EVENTS\" ]; do case \$((i % 2)) in 0) key=22;; 1) key=21;; esac; input keyevent \"\$key\"; echo event=\$i keycode=\$key; i=\$((i + 1)); sleep \"$INTERVAL\"; done"
adb shell "$REMOTE_LOOP" > "$OUT/input-events.txt" &
BENCHMARK_START_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
export BENCHMARK_START_NS
INPUT_PID=$!
CAPTURE_INDEX=0
LAST_CAPTURE_TOTAL=0
while kill -0 "$INPUT_PID" 2>/dev/null; do
  TOTAL_RENDERED="$(adb shell dumpsys gfxinfo "$PACKAGE" 2>/dev/null | sed -n 's/^Total frames rendered:[[:space:]]*//p' | head -n 1 | tr -d '\r' || true)"
  if [[ "$TOTAL_RENDERED" =~ ^[0-9]+$ ]] && [ "$((TOTAL_RENDERED - LAST_CAPTURE_TOTAL))" -ge 40 ]; then
    printf -v SNAPSHOT '%s/framestats-batch-%03d.txt' "$OUT" "$CAPTURE_INDEX"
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
printf -v SNAPSHOT '%s/framestats-batch-%03d.txt' "$OUT" "$CAPTURE_INDEX"
adb shell dumpsys gfxinfo "$PACKAGE" framestats > "$SNAPSHOT"
adb shell dumpsys gfxinfo "$PACKAGE" > "$OUT/gfxinfo-summary-raw.txt"
adb shell dumpsys meminfo "$PACKAGE" > "$OUT/meminfo-raw.txt"
adb logcat -d --pid="$PID" > "$OUT/app-logcat.txt"
adb exec-out screencap -p > "$OUT/tv-demo.png"

python3 - <<'PY'
import csv, glob, io, re, struct, os
from pathlib import Path
out = Path("artifacts/tv-device")
snapshots = sorted(glob.glob(str(out / "framestats-batch-*.txt")))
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
            start, completed = int(row["IntendedVsync"]), int(row["FrameCompleted"])
            flags = int(row.get("Flags", "0") or 0)
            if frame_id > 0 and start > 0 and completed >= start and flags == 0:
                unique[frame_id] = row
        except (ValueError, KeyError, TypeError):
            continue
if fieldnames is None:
    raise SystemExit("No framestats CSV header found on the physical device.")
rows = [unique[key] for key in sorted(unique)]
with (out / "framestats.csv").open("w", newline="", encoding="utf-8") as f:
    writer = csv.DictWriter(f, fieldnames=fieldnames)
    writer.writeheader()
    writer.writerows(rows)
if len(rows) < 300:
    raise SystemExit(f"Physical TV benchmark needs >=300 valid raw frames; got {len(rows)}.")
summary = (out / "gfxinfo-summary-raw.txt").read_text(errors="replace")
def integer(pattern, label):
    match = re.search(pattern, summary, re.MULTILINE)
    if not match:
        raise SystemExit(f"Missing {label} in gfxinfo summary.")
    return int(match.group(1))
def milliseconds(pattern, label):
    match = re.search(pattern, summary, re.MULTILINE)
    if not match:
        raise SystemExit(f"Missing {label} in gfxinfo summary.")
    return float(match.group(1))
total = integer(r"^Total frames rendered:\s*(\d+)", "total frame count")
janky = integer(r"^Janky frames:\s*(\d+)", "janky frame count")
p50 = milliseconds(r"^50th percentile:\s*([0-9.]+)ms", "p50")
p90 = milliseconds(r"^90th percentile:\s*([0-9.]+)ms", "p90")
p95 = milliseconds(r"^95th percentile:\s*([0-9.]+)ms", "p95")

def pct(values, p):
    return values[round((len(values) - 1) * p)]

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

high_input_latency = integer(r"^Number High input latency:\s*(\d+)", "high input latency count")
slow_draw_commands = integer(r"^Number Slow issue draw commands:\s*(\d+)", "slow issue draw commands count")
deadline_missed = integer(r"^Number Frame deadline missed:\s*(\d+)", "frame deadline missed count")
gpu_p50_raw = milliseconds(r"^50th gpu percentile:\s*([0-9.]+)ms", "GPU p50")
gpu_p90_raw = milliseconds(r"^90th gpu percentile:\s*([0-9.]+)ms", "GPU p90")
gpu_p95_raw = milliseconds(r"^95th gpu percentile:\s*([0-9.]+)ms", "GPU p95")
gpu_percentiles_valid = max(gpu_p50_raw, gpu_p90_raw, gpu_p95_raw) < 4950
def gpu_label(value):
    return f"{value:.3f}" if value < 4950 else "overflow_sentinel_4950ms"
gpu_histogram = re.search(r"^GPU HISTOGRAM:.*?4950ms=(\d+)", summary, re.MULTILINE)
gpu_overflow = int(gpu_histogram.group(1)) if gpu_histogram else 0
event_count = sum(1 for line in (out / "input-events.txt").read_text().splitlines() if line.startswith("event="))
duration_seconds = (int(os.environ["BENCHMARK_END_NS"]) - int(os.environ["BENCHMARK_START_NS"])) / 1e9
if total < 300 or janky > total:
    raise SystemExit(f"Invalid gfxinfo summary: total={total}, janky={janky}.")
latencies = sorted((int(row["FrameCompleted"]) - int(row["IntendedVsync"])) / 1e6 for row in rows)
mem = (out / "meminfo-raw.txt").read_text(errors="replace")
mm = re.search(r"TOTAL PSS:\s*(\d+)\s+TOTAL RSS:\s*(\d+)", mem)
if not mm:
    raise SystemExit("Could not parse physical-device PSS/RSS from meminfo.")
png = (out / "tv-demo.png").read_bytes()
if len(png) < 24 or png[:8] != bytes([137,80,78,71,13,10,26,10]) or png[12:16] != b"IHDR":
    raise SystemExit("Physical TV screenshot is not a valid PNG.")
width, height = struct.unpack(">II", png[16:24])
(out / "screenshot-dimensions.txt").write_text(
    f"width={width}\nheight={height}\nbytes={len(png)}\n", encoding="utf-8"
)
report = (
    "renderer_scope=physical Android TV device; not an emulator; renderer properties recorded in device-info.txt\n"
    "warmup=excluded (5 seconds plus four left/right focus events)\n"
    f"input_events={event_count}\n"
    f"input_cadence_ms={float(os.environ.get('TV_BENCHMARK_INTERVAL', '0.30')) * 1000:.0f}\n"
    f"input_duration_seconds={duration_seconds:.1f}\n"
    f"framestats_snapshots={len(snapshots)}\n"
    f"valid_completed_frames={len(rows)}\n"
    f"gfxinfo_total_frames={total}\n"
    f"gfxinfo_janky_frames={janky}\n"
    f"gfxinfo_janky_percent={janky/total*100:.2f}\n"
    f"gfxinfo_frame_time_p50_ms={p50:.3f}\n"
    f"gfxinfo_frame_time_p90_ms={p90:.3f}\n"
    f"gfxinfo_frame_time_p95_ms={p95:.3f}\n"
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
    f"completion_latency_p50_ms={pct(latencies,.50):.3f}\n"
    f"completion_latency_p90_ms={pct(latencies,.90):.3f}\n"
    f"completion_latency_p95_ms={pct(latencies,.95):.3f}\n"
    f"pss_kb={int(mm.group(1))}\n"
    f"rss_kb={int(mm.group(2))}\n"
    f"screenshot_width={width}\n"
    f"screenshot_height={height}\n"
    "source=raw gfxinfo summary plus deduplicated framestats keyed by FrameTimelineVsyncId\n"
)
(out / "measurements.txt").write_text(report, encoding="utf-8")
print(report)
PY

echo "Physical Android TV sustained benchmark completed. Evidence: $OUT"
