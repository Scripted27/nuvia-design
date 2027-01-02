#!/usr/bin/env bash
set -Eeuo pipefail
PACKAGE="io.nuvia.design.demo"
ACTIVITY="${PACKAGE}/.MainActivity"
APK="demo-android/build/outputs/apk/debug/demo-android-debug.apk"
mkdir -p artifacts
adb wait-for-device
test -s "$APK"
# The hosted emulator can report boot-complete before PackageManager is ready.
# Wait for the binder service to answer, then retry transient install failures.
PACKAGE_MANAGER_READY=0
for attempt in $(seq 1 60); do
  if adb shell cmd package list packages >/dev/null 2>&1; then
    PACKAGE_MANAGER_READY=1
    break
  fi
  sleep 2
done
if [ "$PACKAGE_MANAGER_READY" -ne 1 ]; then
  adb logcat -d -t 12000 > artifacts/install-logcat.txt || true
  adb shell getprop > artifacts/install-getprop.txt 2>&1 || true
  echo "PackageManager did not become responsive within 120 seconds." >&2
  exit 1
fi
INSTALLED=0
for attempt in $(seq 1 5); do
  if adb install -r "$APK"; then
    INSTALLED=1
    break
  fi
  echo "APK install attempt $attempt/5 failed; checking PackageManager before retry." >&2
  adb reconnect offline >/dev/null 2>&1 || true
  sleep $((attempt * 5))
  if ! adb shell cmd package list packages >/dev/null 2>&1; then
    for wait_attempt in $(seq 1 15); do
      sleep 2
      adb shell cmd package list packages >/dev/null 2>&1 && break
    done
  fi
done
if [ "$INSTALLED" -ne 1 ]; then
  adb logcat -d -t 16000 > artifacts/install-logcat.txt || true
  adb shell dumpsys -t 30 package > artifacts/install-package-state.txt 2>&1 || true
  adb get-state > artifacts/install-adb-state.txt 2>&1 || true
  echo "APK installation failed after five attempts." >&2
  exit 1
fi
bash tools/probe-physical-selection.sh "$PACKAGE" "$ACTIVITY" artifacts/physical-selection-proof.txt
adb logcat -c
adb shell am force-stop "$PACKAGE" || true
# Measure cold launch on the runner's monotonic clock, ending only when the
# process, resumed activity and focused app window are all observable.
START_NS="$(date +%s%N)"
adb shell am start -n "$ACTIVITY" 2>&1 | tee artifacts/startup.txt
PID=""
FOREGROUND=""
WINDOW_FOCUSED=""
for attempt in $(seq 1 720); do
  PID="$(adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true)"
  if [ -n "$PID" ]; then
    FOREGROUND="$(adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$PACKAGE" || true)"
    WINDOW_FOCUSED="$(adb shell dumpsys window 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
    if [ -n "$FOREGROUND" ] && [ -n "$WINDOW_FOCUSED" ]; then
      END_NS="$(date +%s%N)"
      break
    fi
  fi
  sleep 0.25
done
if [ -z "$PID" ] || [ -z "$FOREGROUND" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb logcat -d -t 16000 > artifacts/logcat.txt || true
  adb shell dumpsys activity activities > artifacts/activity-state.txt 2>&1 || true
  adb shell dumpsys window > artifacts/window-state.txt 2>&1 || true
  echo "Demo process, resumed activity and focused app window were not all confirmed within 180 seconds." >&2
  exit 1
fi
if [ -z "${END_NS:-}" ]; then
  echo "Foreground readiness timestamp was not captured." >&2
  exit 1
fi
STARTUP_MS="$(( (END_NS - START_NS) / 1000000 ))"
{
  printf 'measurement=host monotonic elapsed from am-start invocation to confirmed process+resumed-activity+focused-window\n'
  printf 'startup_ms=%s\n' "$STARTUP_MS"
  printf 'poll_interval_ms=250\n'
  printf 'ready_condition=pidof + resumed activity + current focused window all contain %s\n' "$PACKAGE"
} > artifacts/startup-metrics.txt
printf 'pid=%s\n' "$PID" > artifacts/process.txt
printf '%s\n' "$FOREGROUND" > artifacts/activity-state.txt
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/window-focus.txt
sleep 5
# A cold API 35 emulator can surface a system ANR dialog over the demo.
# Wait/dismiss only that system dialog, then require the demo window to regain focus.
for attempt in $(seq 1 5); do
  SYSTEM_ANR_WINDOW="$(adb shell dumpsys window 2>/dev/null | grep -F 'Application Not Responding' || true)"
  [ -z "$SYSTEM_ANR_WINDOW" ] && break
  adb shell input keyevent 4 || true
  sleep 3
done
SYSTEM_ANR_WINDOW="$(adb shell dumpsys window 2>/dev/null | grep -F 'Application Not Responding' || true)"
WINDOW_FOCUSED="$(adb shell dumpsys window 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
if [ -n "$SYSTEM_ANR_WINDOW" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb shell dumpsys window > artifacts/window-state.txt 2>&1 || true
  adb logcat -d -t 16000 > artifacts/logcat.txt || true
  echo "System ANR dialog remains or demo window lost focus; refusing a contaminated screenshot." >&2
  exit 1
fi
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/window-focus.txt
# Keep cold-start rendering diagnostics separate from the steady interaction sample.
adb logcat -d -t 12000 > artifacts/startup-logcat.txt
# Warm up Compose and allow the emulator's software renderer to settle.
for key in 22 20 21 19; do
  adb shell input keyevent "$key"
  sleep 0.30
done
sleep 3
adb logcat -c
# gfxinfo reset prints PRE-reset counters; this is deliberately not the measured sample.
adb shell dumpsys gfxinfo "$PACKAGE" reset > artifacts/gfxinfo-reset.txt
: > artifacts/interaction-events.txt
# 24 deliberate D-pad events at 300 ms spacing provide a broader, repeatable sample.
for round in 1 2 3; do
  for key in 22 22 20 20 21 21 19 19; do
    printf 'round=%s keycode=%s\n' "$round" "$key" >> artifacts/interaction-events.txt
    adb shell input keyevent "$key"
    sleep 0.30
  done
done
sleep 2
WINDOW_FOCUSED="$(adb shell dumpsys window 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
SYSTEM_ANR_WINDOW="$(adb shell dumpsys window 2>/dev/null | grep -F 'Application Not Responding' || true)"
if [ -n "$SYSTEM_ANR_WINDOW" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb shell dumpsys window > artifacts/window-state.txt 2>&1 || true
  adb logcat -d -t 16000 > artifacts/logcat.txt || true
  echo "Demo lost window focus or a system ANR dialog appeared during interaction." >&2
  exit 1
fi
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/window-focus.txt
adb shell wm size > artifacts/display-size.txt
adb shell wm density > artifacts/display-density.txt
adb exec-out screencap -p > artifacts/compose-demo.png
test -s artifacts/compose-demo.png
python3 - <<'PY'
import struct
from pathlib import Path
png = Path("artifacts/compose-demo.png").read_bytes()
if len(png) < 24 or png[:8] != bytes([137, 80, 78, 71, 13, 10, 26, 10]) or png[12:16] != b"IHDR":
    raise SystemExit("Screenshot is not a valid PNG with an IHDR header.")
width, height = struct.unpack(">II", png[16:24])
Path("artifacts/screenshot-dimensions.txt").write_text(
    f"width={width}\nheight={height}\nbytes={len(png)}\n", encoding="utf-8"
)
if (width, height) != (1280, 720):
    raise SystemExit(f"Screenshot dimensions must be 1280x720, got {width}x{height}.")
PY
adb logcat -d -t 12000 > artifacts/interaction-logcat.txt
cp artifacts/interaction-logcat.txt artifacts/logcat.txt
# Preserve app-process renderer diagnostics separately from system-wide noise.
adb logcat -d --pid="$PID" > artifacts/app-logcat.txt
{
  grep -Ei 'EGL_emulation.*app_time_stats|HWUI.*Davey|Choreographer.*Skipped|QueueBufferDuration|Failed to initialize|OpenGLRenderer' artifacts/app-logcat.txt || true
} > artifacts/renderer-diagnostics.txt
{
  printf 'ro.hardware.egl='
  adb shell getprop ro.hardware.egl | tr -d '\\r'
  printf 'debug.hwui.renderer='
  adb shell getprop debug.hwui.renderer | tr -d '\\r'
  printf 'ro.opengles.version='
  adb shell getprop ro.opengles.version | tr -d '\\r'
} > artifacts/renderer-profile.txt
if grep -Eiq "ANR in .*${PACKAGE}|FATAL EXCEPTION.*${PACKAGE}|Process: ${PACKAGE}" artifacts/logcat.txt; then
  echo "ANR or fatal exception detected in the demo process." >&2
  exit 1
fi
adb shell dumpsys -t 60 meminfo "$PACKAGE" > artifacts/meminfo.txt
if grep -q 'DUMP TIMEOUT' artifacts/meminfo.txt || ! grep -Eq 'TOTAL[[:space:]]+[0-9]+' artifacts/meminfo.txt; then
  echo "Memory dump is incomplete or has no TOTAL PSS row." >&2
  exit 1
fi
adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/gfxinfo.txt
FRAME_COUNT="$(sed -n 's/^Total frames rendered:[[:space:]]*//p' artifacts/gfxinfo.txt | head -n 1)"
if ! [[ "$FRAME_COUNT" =~ ^[0-9]+$ ]] || [ "$FRAME_COUNT" -lt 5 ]; then
  echo "gfxinfo has fewer than five rendered frames; sample is not exploitable (count: ${FRAME_COUNT:-missing})." >&2
  exit 1
fi
JANK_LINE="$(grep -m1 '^Janky frames:' artifacts/gfxinfo.txt || true)"
P50_LINE="$(grep -m1 '^50th percentile:' artifacts/gfxinfo.txt || true)"
P90_LINE="$(grep -m1 '^90th percentile:' artifacts/gfxinfo.txt || true)"
P95_LINE="$(grep -m1 '^95th percentile:' artifacts/gfxinfo.txt || true)"
GPU_POLICY_LINE="$(grep -m1 'GPU Context timeout:' artifacts/gfxinfo.txt || true)"
GPU_HISTOGRAM_LINE="$(grep -m1 '^GPU HISTOGRAM:' artifacts/gfxinfo.txt || true)"
GPU_4950_BUCKET="$(printf '%s\n' "$GPU_HISTOGRAM_LINE" | grep -oE '4950ms=[0-9]+' | cut -d= -f2 || true)"
SLOW_UI_LINE="$(grep -m1 '^Number Slow UI thread:' artifacts/gfxinfo.txt || true)"
SLOW_DRAW_LINE="$(grep -m1 '^Number Slow issue draw commands:' artifacts/gfxinfo.txt || true)"
DEADLINE_LINE="$(grep -m1 '^Number Frame deadline missed:' artifacts/gfxinfo.txt || true)"
{
  printf 'total_frames=%s\n' "$FRAME_COUNT"
  printf 'janky_frames=%s\n' "${JANK_LINE#Janky frames: }"
  printf '%s\n' "$P50_LINE" "$P90_LINE" "$P95_LINE"
  printf 'gpu_context_timeout_policy_field=%s (configuration field; not a timeout event count)\n' "${GPU_POLICY_LINE#GPU Context timeout: }"
  printf 'gpu_frames_in_4950ms_overflow_bucket=%s (capped histogram bucket; not a literal measured duration)\n' "${GPU_4950_BUCKET:-missing}"
  printf '%s\n' "$SLOW_UI_LINE" "$SLOW_DRAW_LINE" "$DEADLINE_LINE"
} > artifacts/gfxinfo-summary.txt
adb shell getprop ro.build.version.sdk > artifacts/api-level.txt
echo "Demo launch, foreground, 1280x720 screenshot, startup timing, PSS and post-interaction gfxinfo checks passed."

