#!/usr/bin/env bash
set -Eeuo pipefail
PACKAGE="dev.nuvia.design.demo"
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
adb shell am force-stop "$PACKAGE" || true
# am start -W may time out on the hosted software-rendered emulator while the
# activity is still starting. Verify the process and resumed activity directly.
adb shell am start -n "$ACTIVITY" 2>&1 | tee artifacts/startup.txt
PID=""
FOREGROUND=""
WINDOW_FOCUSED=""
for attempt in $(seq 1 90); do
  PID="$(adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true)"
  if [ -n "$PID" ]; then
    FOREGROUND="$(adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$PACKAGE" || true)"
    WINDOW_FOCUSED="$(adb shell dumpsys window windows 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
    if [ -n "$FOREGROUND" ] && [ -n "$WINDOW_FOCUSED" ]; then break; fi
  fi
  sleep 2
done
if [ -z "$PID" ] || [ -z "$FOREGROUND" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb logcat -d -t 16000 > artifacts/logcat.txt || true
  adb shell dumpsys activity activities > artifacts/activity-state.txt 2>&1 || true
  adb shell dumpsys window windows > artifacts/window-state.txt 2>&1 || true
  echo "Demo process, resumed activity and focused app window were not all confirmed within 180 seconds." >&2
  exit 1
fi
printf 'pid=%s\n' "$PID" > artifacts/process.txt
printf '%s\n' "$FOREGROUND" > artifacts/activity-state.txt
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/window-focus.txt
sleep 5
# A cold API 35 emulator can surface a system ANR dialog over the demo.
# Wait/dismiss only that system dialog, then require the demo window to regain focus.
for attempt in $(seq 1 5); do
  SYSTEM_ANR_WINDOW="$(adb shell dumpsys window windows 2>/dev/null | grep -F 'Application Not Responding' || true)"
  [ -z "$SYSTEM_ANR_WINDOW" ] && break
  adb shell input keyevent 4 || true
  sleep 3
done
SYSTEM_ANR_WINDOW="$(adb shell dumpsys window windows 2>/dev/null | grep -F 'Application Not Responding' || true)"
WINDOW_FOCUSED="$(adb shell dumpsys window windows 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
if [ -n "$SYSTEM_ANR_WINDOW" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb shell dumpsys window windows > artifacts/window-state.txt 2>&1 || true
  adb logcat -d -t 16000 > artifacts/logcat.txt || true
  echo "System ANR dialog remains or demo window lost focus; refusing a contaminated screenshot." >&2
  exit 1
fi
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/window-focus.txt
adb shell dumpsys gfxinfo "$PACKAGE" reset
for key in 22 22 20 20 21 21 19 19; do
  adb shell input keyevent "$key"
  sleep 0.25
done
sleep 4
WINDOW_FOCUSED="$(adb shell dumpsys window windows 2>/dev/null | grep 'mCurrentFocus=' | grep -F "$PACKAGE" || true)"
SYSTEM_ANR_WINDOW="$(adb shell dumpsys window windows 2>/dev/null | grep -F 'Application Not Responding' || true)"
if [ -n "$SYSTEM_ANR_WINDOW" ] || [ -z "$WINDOW_FOCUSED" ]; then
  adb shell dumpsys window windows > artifacts/window-state.txt 2>&1 || true
  adb logcat -d -t 16000 > artifacts/logcat.txt || true
  echo "Demo lost window focus or a system ANR dialog appeared during interaction." >&2
  exit 1
fi
printf '%s\n' "$WINDOW_FOCUSED" > artifacts/window-focus.txt
adb exec-out screencap -p > artifacts/compose-demo.png
test -s artifacts/compose-demo.png
adb logcat -d -t 12000 > artifacts/logcat.txt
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
adb shell getprop ro.build.version.sdk > artifacts/api-level.txt
adb shell wm size > artifacts/display-size.txt
adb shell wm density > artifacts/display-density.txt
echo "Demo launch, foreground, screenshot, PSS and gfxinfo checks passed."
