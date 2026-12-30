#!/usr/bin/env bash
set -Eeuo pipefail
PACKAGE="dev.nuvia.design.demo"
ACTIVITY="\${PACKAGE}/.MainActivity"
APK="demo-android/build/outputs/apk/debug/demo-android-debug.apk"
mkdir -p artifacts
adb wait-for-device
test -s "$APK"
adb install -r "$APK"
adb shell am force-stop "$PACKAGE" || true
# am start -W may time out on the hosted software-rendered emulator while the
# activity is still starting. Verify the process and resumed activity directly.
adb shell am start -n "$ACTIVITY" 2>&1 | tee artifacts/startup.txt
PID=""
FOREGROUND=""
for attempt in $(seq 1 90); do
  PID="$(adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true)"
  if [ -n "$PID" ]; then
    FOREGROUND="$(adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$PACKAGE" || true)"
    if [ -n "$FOREGROUND" ]; then break; fi
  fi
  sleep 2
done
if [ -z "$PID" ] || [ -z "$FOREGROUND" ]; then
  adb logcat -d -t 12000 > artifacts/logcat.txt || true
  adb shell dumpsys activity activities > artifacts/activity-state.txt 2>&1 || true
  echo "Demo process/resumed foreground activity was not confirmed within 180 seconds." >&2
  exit 1
fi
printf 'pid=%s\n' "$PID" > artifacts/process.txt
printf '%s\n' "$FOREGROUND" > artifacts/activity-state.txt
sleep 5
adb shell dumpsys gfxinfo "$PACKAGE" reset
adb shell input keyevent 22
adb shell input keyevent 22
adb shell input keyevent 22
sleep 4
adb exec-out screencap -p > artifacts/compose-demo.png
test -s artifacts/compose-demo.png
adb logcat -d -t 12000 > artifacts/logcat.txt
if grep -Eiq "ANR in .*\${PACKAGE}|FATAL EXCEPTION.*\${PACKAGE}|Process: \${PACKAGE}" artifacts/logcat.txt; then
  echo "ANR or fatal exception detected in the demo process." >&2
  exit 1
fi
adb shell dumpsys -t 60 meminfo "$PACKAGE" > artifacts/meminfo.txt
if grep -q 'DUMP TIMEOUT' artifacts/meminfo.txt || ! grep -Eq 'TOTAL[[:space:]]+[0-9]+' artifacts/meminfo.txt; then
  echo "Memory dump is incomplete or has no TOTAL PSS row." >&2
  exit 1
fi
adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/gfxinfo.txt
if ! grep -Eq 'Total frames rendered:[[:space:]]*[1-9][0-9]*' artifacts/gfxinfo.txt; then
  echo "gfxinfo has no positive rendered-frame count." >&2
  exit 1
fi
adb shell getprop ro.build.version.sdk > artifacts/api-level.txt
adb shell wm size > artifacts/display-size.txt
adb shell wm density > artifacts/display-density.txt
echo "Demo launch, foreground, screenshot, PSS and gfxinfo checks passed."
