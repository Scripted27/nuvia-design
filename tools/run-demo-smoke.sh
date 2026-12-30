#!/usr/bin/env bash
set -Eeuo pipefail

PACKAGE="dev.nuvia.design.demo"
ACTIVITY="${PACKAGE}/.MainActivity"
APK="demo-android/build/outputs/apk/debug/demo-android-debug.apk"
mkdir -p artifacts
adb wait-for-device
test -s "$APK"
adb install -r "$APK"
adb shell am force-stop "$PACKAGE" || true

set +e
START_OUTPUT="$(adb shell am start -W -n "$ACTIVITY" 2>&1 | tr -d '\r')"
START_STATUS=$?
set -e
printf '%s\n' "$START_OUTPUT" | tee artifacts/startup.txt
if [ "$START_STATUS" -ne 0 ] || ! grep -q 'Status: ok' artifacts/startup.txt; then
  adb logcat -d -t 8000 > artifacts/logcat.txt || true
  echo "Activity launch was not confirmed." >&2
  exit 1
fi

sleep 8
PID="$(adb shell pidof "$PACKAGE" | tr -d '\r')"
if [ -z "$PID" ]; then
  adb logcat -d -t 8000 > artifacts/logcat.txt || true
  echo "Demo process is absent after launch." >&2
  exit 1
fi
ACTIVITY_STATE="$(adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' || true)"
printf '%s\n' "$ACTIVITY_STATE" > artifacts/activity-state.txt
if ! grep -q "$PACKAGE" artifacts/activity-state.txt; then
  adb logcat -d -t 8000 > artifacts/logcat.txt || true
  echo "Demo is not the resumed foreground activity." >&2
  exit 1
fi

adb shell dumpsys gfxinfo "$PACKAGE" reset
adb shell input keyevent 22
adb shell input keyevent 22
adb shell input keyevent 22
sleep 4
adb exec-out screencap -p > artifacts/compose-demo.png
test -s artifacts/compose-demo.png
adb logcat -d -t 8000 > artifacts/logcat.txt
if grep -Eiq 'ANR in|am_anr|FATAL EXCEPTION' artifacts/logcat.txt; then
  echo "ANR or fatal exception detected during demo smoke run." >&2
  exit 1
fi

adb shell dumpsys -t 60 meminfo "$PID" > artifacts/meminfo.txt
if grep -q 'DUMP TIMEOUT' artifacts/meminfo.txt || ! grep -Eq 'TOTAL[[:space:]]+[0-9]+' artifacts/meminfo.txt; then
  echo "Memory dump is incomplete or has no TOTAL PSS row." >&2
  exit 1
fi
adb shell dumpsys gfxinfo "$PACKAGE" > artifacts/gfxinfo.txt
if ! grep -Eq 'Total frames rendered|Total frames' artifacts/gfxinfo.txt; then
  echo "gfxinfo has no frame statistics." >&2
  exit 1
fi
adb shell getprop ro.build.version.sdk > artifacts/api-level.txt
adb shell wm size > artifacts/display-size.txt
adb shell wm density > artifacts/display-density.txt
printf 'pid=%s\n' "$PID" > artifacts/process.txt
echo "Demo launch, foreground, screenshot, PSS and gfxinfo checks passed."
