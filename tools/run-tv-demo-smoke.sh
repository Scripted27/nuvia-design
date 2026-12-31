#!/usr/bin/env bash
set -Eeuo pipefail
PACKAGE="io.nuvia.design.demo.tv"
APK="demo-tv/build/outputs/apk/debug/demo-tv-debug.apk"
mkdir -p artifacts
DEVICE_READY=0
for attempt in $(seq 1 120); do
  if [ "$(adb get-state 2>/dev/null || true)" = "device" ]; then DEVICE_READY=1; break; fi
  sleep 1
done
if [ "$DEVICE_READY" -ne 1 ]; then
  adb devices -l > artifacts/tv-adb-devices.txt 2>&1 || true
  echo "Android TV ADB device did not become ready." >&2
  exit 1
fi
test -s "$APK"
FEATURES=""
LEANBACK_READY=0
for attempt in $(seq 1 5); do
  if FEATURES="$(timeout 20s adb shell pm list features 2>&1)" \
      && printf '%s\n' "$FEATURES" | grep -Fq "android.software.leanback"; then
    LEANBACK_READY=1
    break
  fi
  adb devices -l >> artifacts/tv-adb-devices.txt 2>&1 || true
  adb reconnect offline >/dev/null 2>&1 || true
  sleep 2
done
printf '%s\n' "$FEATURES" > artifacts/tv-features.txt
printf 'android_serial=%s\n' "${ANDROID_SERIAL:-adb-default}" > artifacts/tv-adb-serial.txt
if [ "$LEANBACK_READY" -ne 1 ]; then
  echo "Android TV Leanback feature was not confirmed after five ADB attempts; raw response saved in artifacts/tv-features.txt." >&2
  exit 1
fi
timeout 120s adb install -r "$APK"
adb logcat -c
adb shell am force-stop "$PACKAGE" || true
timeout 45s adb shell pm list packages -3 > artifacts/tv-installed-packages.txt
adb shell dumpsys package "$PACKAGE" > artifacts/tv-package-dump.txt 2>&1 || true
grep -Fq 'Category: "android.intent.category.LEANBACK_LAUNCHER"' artifacts/tv-package-dump.txt || {
  echo "Installed TV package does not expose its LEANBACK_LAUNCHER manifest category." >&2
  exit 1
}
TV_START_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
timeout 45s adb shell am start -W -n "$PACKAGE/io.nuvia.design.tv.TvDemoActivity" > artifacts/tv-startup.txt 2>&1
grep -Fq "Status: ok" artifacts/tv-startup.txt || {
  echo "Explicit Android TV activity launch did not succeed." >&2
  cat artifacts/tv-startup.txt >&2 || true
  exit 1
}
grep -Fq "$PACKAGE" artifacts/tv-startup.txt || {
  echo "Explicit launch output does not identify the TV demo package." >&2
  exit 1
}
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
if [ -z "$PID" ] || [ -z "$FOREGROUND" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb logcat -d -t 12000 > artifacts/tv-logcat.txt || true
  adb shell dumpsys activity activities > artifacts/tv-activity-state.txt 2>&1 || true
  adb shell dumpsys window > artifacts/tv-window-state.txt 2>&1 || true
  echo "Android TV demo did not reach a focused foreground window." >&2
  exit 1
fi
TV_END_NS="$(python3 -c 'import time; print(time.monotonic_ns())')"
STARTUP_MS="$(python3 -c 'import sys; print((int(sys.argv[2]) - int(sys.argv[1])) / 1_000_000)' "$TV_START_NS" "$TV_END_NS")"
printf 'host_monotonic_startup_ms=%s\nready_condition=process + resumed activity + focused window\n' "$STARTUP_MS" > artifacts/tv-startup-measurement.txt
grep -Eq "^host_monotonic_startup_ms=[0-9]+([.][0-9]+)?$" artifacts/tv-startup-measurement.txt
grep -Fq 'ready_condition=process + resumed activity + focused window' artifacts/tv-startup-measurement.txt
printf 'pid=%s\n' "$PID" > artifacts/tv-process.txt
printf '%s\n' "$FOREGROUND" > artifacts/tv-activity-state.txt
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/tv-window-focus.txt
sleep 3
# Select Library, focus a row far enough down to force real LazyColumn scrolling,
# leave the tab bar, switch away, then return and assert exact focus/viewport restore.
adb shell input keyevent 22
sleep 0.5
for attempt in $(seq 1 20); do
  adb logcat -d -s NuviaDesignTvDemo:I '*:S' | grep -Fq 'focused_tab=library;selected_tab=library' && break
  sleep 0.25
done
adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-interaction-logcat.txt
grep -Fq 'focused_tab=library;selected_tab=library' artifacts/tv-interaction-logcat.txt || {
  echo "D-pad RIGHT did not move focus and selection to the Library tab." >&2
  exit 1
}
adb shell input keyevent 20
sleep 0.35
for step in $(seq 1 12); do
  adb shell input keyevent 20
  sleep 0.25
done
adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-interaction-logcat.txt
grep -Fq 'viewport_focus tab=library;item=library-item-13;row=12' artifacts/tv-interaction-logcat.txt || {
  echo "D-pad DOWN did not focus Library row 13; focus log saved for diagnosis." >&2
  exit 1
}
# Move focus back to the tab bar after scrolling the list.
for step in $(seq 1 30); do
  adb shell input keyevent 19
  sleep 0.12
done
TAB_BAR_FOCUSED=0
for attempt in $(seq 1 20); do
  if adb logcat -d -s NuviaDesignTvDemo:I '*:S' | grep -Fq 'focused_tab=library;selected_tab=library'; then
    TAB_BAR_FOCUSED=1
    break
  fi
  sleep 0.25
done
if [ "$TAB_BAR_FOCUSED" -ne 1 ]; then
  adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-interaction-logcat.txt
  echo "D-pad UP did not return focus to the Library tab bar." >&2
  exit 1
fi
# A right/left round trip changes the selected tab and returns to Library.
adb shell input keyevent 22
sleep 0.4
adb shell input keyevent 21
sleep 1
adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-interaction-logcat.txt
python3 - <<'PY'
import re
from pathlib import Path

log = Path("artifacts/tv-interaction-logcat.txt").read_text(encoding="utf-8", errors="replace")
saved = re.findall(
    r"viewport_saved tab=library;reason=tab_change;item=([^;]+);index=(\\d+);offset=(\\d+)",
    log,
)
restored = re.findall(
    r"viewport_restored tab=library;item=([^;]+);index=(\\d+);offset=(\\d+)",
    log,
)
if not saved:
    raise SystemExit("No tab-change viewport_saved record for Library was emitted.")
if not restored:
    raise SystemExit("Returning to Library did not emit viewport_restored.")
saved_item, saved_index, saved_offset = saved[-1]
restored_item, restored_index, restored_offset = restored[-1]
if saved_item != "library-item-13":
    raise SystemExit(f"Saved focus is {saved_item}, expected library-item-13.")
if int(saved_index) <= 0:
    raise SystemExit(f"Saved firstVisibleItemIndex={saved_index}; the list did not prove scrolling.")
if (restored_item, restored_index, restored_offset) != (saved_item, saved_index, saved_offset):
    raise SystemExit(
        "Viewport restore mismatch: "
        f"saved={(saved_item, saved_index, saved_offset)} "
        f"restored={(restored_item, restored_index, restored_offset)}"
    )
Path("artifacts/tv-viewport-restore-proof.txt").write_text(
    "tab=library\\n"
    f"focused_item={saved_item}\\n"
    f"first_visible_index={saved_index}\\n"
    f"scroll_offset_px={saved_offset}\\n"
    "away_and_back=true\\n"
    "focus_and_scroll_restored=true\\n",
    encoding="utf-8",
)
print(
    "Viewport restore passed: "
    f"item={saved_item}, index={saved_index}, offset_px={saved_offset}"
)
PY
adb exec-out screencap -p > artifacts/tv-demo.png
python3 - <<'PY'
import struct
from pathlib import Path
png = Path("artifacts/tv-demo.png").read_bytes()
if len(png) < 24 or png[:8] != bytes([137, 80, 78, 71, 13, 10, 26, 10]) or png[12:16] != b"IHDR":
    raise SystemExit("TV screenshot is not a valid PNG.")
width, height = struct.unpack(">II", png[16:24])
Path("artifacts/tv-screenshot-dimensions.txt").write_text(
    f"width={width}\nheight={height}\nbytes={len(png)}\n", encoding="utf-8"
)
if (width, height) != (1920, 1080):
    raise SystemExit(f"TV screenshot must be 1920x1080, got {width}x{height}.")
PY
adb logcat -d --pid="$PID" > artifacts/tv-app-logcat.txt
timeout 75s adb shell dumpsys -t 60 meminfo "$PACKAGE" > artifacts/tv-meminfo.txt
grep -q 'DUMP TIMEOUT' artifacts/tv-meminfo.txt && {
  echo "Android TV memory dump timed out." >&2
  exit 1
}
grep -Eq 'TOTAL[[:space:]]+[0-9]+' artifacts/tv-meminfo.txt || {
  echo "Android TV memory dump has no TOTAL PSS row." >&2
  exit 1
}
timeout 30s adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/tv-gfxinfo.txt
FRAME_COUNT="$(sed -n 's/^Total frames rendered:[[:space:]]*//p' artifacts/tv-gfxinfo.txt | head -n 1)"
if ! [[ "$FRAME_COUNT" =~ ^[0-9]+$ ]] || [ "$FRAME_COUNT" -lt 5 ]; then
  echo "Android TV gfxinfo has fewer than five rendered frames (count: ${FRAME_COUNT:-missing})." >&2
  exit 1
fi
{
  printf 'renderer_scope=Android TV API 36 emulator; SwiftShader software renderer only\n'
  printf 'leanback_feature=present\n'
  printf 'launcher_category=LEANBACK_LAUNCHER\n'
  printf 'dpad_right=focused and selected library tab\n'
  printf 'total_frames=%s\n' "$FRAME_COUNT"
} > artifacts/tv-demo-summary.txt
adb shell getprop ro.build.version.sdk > artifacts/tv-api-level.txt
adb shell getprop ro.build.characteristics > artifacts/tv-build-characteristics.txt
echo "Android TV Leanback launch, D-pad focus selection, 1920x1080 capture, PSS and gfxinfo checks passed."
