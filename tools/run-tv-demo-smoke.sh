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
INSTALL_SUCCESS=0
for attempt in $(seq 1 5); do
  INSTALL_LOG="artifacts/tv-install-attempt-$attempt.txt"
  if timeout 120s adb install -r "$APK" > "$INSTALL_LOG" 2>&1; then
    INSTALL_SUCCESS=1
    break
  fi
  echo "TV APK install attempt $attempt failed; reconnecting the existing emulator transport." >&2
  cat "$INSTALL_LOG" >&2 || true
  adb devices -l >> artifacts/tv-adb-devices.txt 2>&1 || true
  adb reconnect offline >/dev/null 2>&1 || true
  timeout 30s adb wait-for-device >/dev/null 2>&1 || true
  sleep 2
done
if [ "$INSTALL_SUCCESS" -ne 1 ]; then
  adb devices -l > artifacts/tv-adb-devices-final.txt 2>&1 || true
  adb logcat -d -t 12000 > artifacts/tv-install-failure-logcat.txt 2>&1 || true
  echo "TV APK install failed after five transport recovery attempts." >&2
  exit 1
fi
bash tools/probe-physical-selection.sh "$PACKAGE" "$PACKAGE/io.nuvia.design.tv.TvDemoActivity" artifacts/tv-physical-selection-proof.txt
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
IMAGE_PIPELINE_LOG=""
for attempt in $(seq 1 40); do
  IMAGE_PIPELINE_LOG="$(adb logcat -d -s NuviaDesignTvDemo:I '*:S' | grep -F 'image_pipeline_ready' | tail -n 1 || true)"
  if [ -n "$IMAGE_PIPELINE_LOG" ]; then break; fi
  sleep 0.25
done
if [ -z "$IMAGE_PIPELINE_LOG" ]; then
  adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-image-pipeline-logcat.txt
  echo "Android image pipeline did not publish the local Hero fixture." >&2
  exit 1
fi
printf '%s\n' "$IMAGE_PIPELINE_LOG" > artifacts/tv-image-pipeline-proof.txt
# Wait through two 5-second Hero intervals so timed artwork rotation is observable.
sleep 11
adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-hero-rotation-logcat.txt
python3 -c 'import re; from pathlib import Path; log=Path("artifacts/tv-hero-rotation-logcat.txt").read_text(encoding="utf-8"); items=re.findall(r"hero_artwork_changed item=([^\s]+)", log); assert len(set(items)) >= 2, f"Hero rotation did not emit two distinct artwork changes: {items}"; Path("artifacts/tv-hero-rotation-proof.txt").write_text("distinct_artwork_changes="+",".join(dict.fromkeys(items))+"\ntimed_rotation_interval_ms=5000\ncrossfade_duration_ms=700\n", encoding="utf-8")'
# Use D-pad to focus a deep list item, then activate another tab without
# navigating the list back to its top. The saved scroll position must survive.
adb shell input keyevent 22
sleep 0.5
adb shell input keyevent 20
sleep 0.35
for step in $(seq 1 12); do
  adb shell input keyevent 20
  sleep 0.25
done
adb logcat -d -s NuviaDesignTvDemo:I '*:S' > artifacts/tv-focus-down-logcat.txt
grep -F 'focused_tab=library;selected_tab=library' artifacts/tv-focus-down-logcat.txt > /dev/null || {
  echo "D-pad RIGHT did not focus and select the Library tab." >&2
  exit 1
}
grep -F 'viewport_focus tab=library;item=library-item-13;row=12' artifacts/tv-focus-down-logcat.txt > /dev/null || {
  echo "D-pad DOWN did not focus Library row 13; focus log saved for diagnosis." >&2
  exit 1
}
python3 - <<'PY'
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

def adb(*args):
    return subprocess.run(
        ["adb", *args], check=True, text=True, capture_output=True, timeout=30
    )

# Read clickable tab bounds from Android's accessibility hierarchy rather than
# hard-coding pixel coordinates that vary with TV density and layout.
dump = adb("shell", "uiautomator", "dump", "/sdcard/nuvia-window.xml")
hierarchy = adb("shell", "cat", "/sdcard/nuvia-window.xml").stdout
root = ET.fromstring(hierarchy)
bounds_by_label = {}
for node in root.iter():
    label = node.attrib.get("text") or node.attrib.get("content-desc")
    if label not in ("Bibliothèque", "Découvrir"):
        continue
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    if not match:
        continue
    left, top, right, bottom = map(int, match.groups())
    bounds_by_label.setdefault(label, (left, top, right, bottom, node.attrib.get("clickable")))
for label in ("Bibliothèque", "Découvrir"):
    if label not in bounds_by_label:
        Path("artifacts/tv-accessibility-hierarchy.xml").write_text(hierarchy, encoding="utf-8")
        raise SystemExit(f"Could not locate the clickable {label} tab in UIAutomator hierarchy.")

def tap_tab(label):
    left, top, right, bottom, clickable = bounds_by_label[label]
    if right <= left or bottom <= top:
        raise SystemExit(f"Invalid accessibility bounds for {label}: {bounds_by_label[label]}")
    x, y = (left + right) // 2, (top + bottom) // 2
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.7)

# Change away and back while row 13 remains the saved focused item and the
# LazyColumn remains scrolled. Touch activation is supported by EngineTabBar.
tap_tab("Découvrir")
tap_tab("Bibliothèque")
time.sleep(0.8)

log = adb("logcat", "-d", "-s", "NuviaDesignTvDemo:I", "*:S").stdout
Path("artifacts/tv-interaction-logcat.txt").write_text(log, encoding="utf-8")
saved = re.findall(
    r"viewport_saved tab=library;reason=tab_change;item=([^;]+);index=(\d+);offset=(\d+)",
    log,
)
restored = re.findall(
    r"viewport_restored tab=library;item=([^;]+);index=(\d+);offset=(\d+)",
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

png = subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, capture_output=True, timeout=30).stdout
if len(png) < 24 or png[:8] != bytes([137, 80, 78, 71, 13, 10, 26, 10]) or png[12:16] != b"IHDR":
    raise SystemExit("TV screenshot is not a valid PNG.")
width, height = struct.unpack(">II", png[16:24])
Path("artifacts/tv-demo.png").write_bytes(png)
Path("artifacts/tv-screenshot-dimensions.txt").write_text(
    f"width={width}\nheight={height}\nbytes={len(png)}\n", encoding="utf-8"
)
if (width, height) != (1920, 1080):
    raise SystemExit(f"TV screenshot must be 1920x1080, got {width}x{height}.")
Path("artifacts/tv-viewport-restore-proof.txt").write_text(
    "tab=library\n"
    f"focused_item={saved_item}\n"
    f"first_visible_index={saved_index}\n"
    f"scroll_offset_px={saved_offset}\n"
    "away_and_back=true\n"
    "focus_and_scroll_restored=true\n",
    encoding="utf-8",
)
print(
    "Viewport restore passed: "
    f"item={saved_item}, index={saved_index}, offset_px={saved_offset}"
)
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

# Exercise both vertical placements, their D-pad axis and viewport retention.
python3 - <<'PY'
import re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path
pkg="io.nuvia.design.demo.tv"; act="io.nuvia.design.tv.TvDemoActivity"
def adb(*a): return subprocess.run(["adb",*a],check=True,text=True,capture_output=True,timeout=40)
def launch(extra):
    args=["shell","am","start","-S","-W"]
    for k,v in extra: args += ["--ez" if isinstance(v,bool) else "--es",k,str(v).lower() if isinstance(v,bool) else v]
    args += ["-n",f"{pkg}/{act}"]
    adb(*args); time.sleep(3)
def read_tabs(name,pos):
    out={}
    xml=""
    for _ in range(20):
        adb("shell","uiautomator","dump","/sdcard/nuvia-window.xml")
        xml=adb("shell","cat","/sdcard/nuvia-window.xml").stdout
        out={}
        for n in ET.fromstring(xml).iter():
            label=n.attrib.get("text") or n.attrib.get("content-desc")
            if label in ("Bibliothèque","Découvrir"):
                m=re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",n.attrib.get("bounds",""))
                if m: out[label]=tuple(map(int,m.groups()))
        if len(out)==2:
            lib,disc=out["Bibliothèque"],out["Découvrir"]
            vertical=abs((lib[0]+lib[2])//2-(disc[0]+disc[2])//2)<=80 and (lib[1]+lib[3])//2 < (disc[1]+disc[3])//2
            on_expected_side=(max(lib[2],disc[2])<960) if pos=="START" else (min(lib[0],disc[0])>960)
            if vertical and on_expected_side:
                Path(f"artifacts/{name}-hierarchy.xml").write_text(xml)
                return out
        time.sleep(.25)
    Path(f"artifacts/{name}-hierarchy.xml").write_text(xml)
    raise SystemExit(f"{name}: vertical {pos} rail did not settle; observed bounds {out}")
def tap(b):
    l,t,r,bt=b; adb("shell","input","tap",str((l+r)//2),str((t+bt)//2)); time.sleep(.6)
for pos in ("START","END"):
    adb("logcat","-c"); launch([("nuvia.test.tabPlacement",pos)])
    expected=f"test_tab_placement requested={pos};effective={pos}"
    placement_log=""
    # Activity recreation can take several seconds on the SwiftShader TV AVD.
    # Wait for the placement trace rather than sampling logcat only once.
    for _ in range(40):
        placement_log=adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
        if expected in placement_log:
            break
        time.sleep(.25)
    Path(f"artifacts/tv-rail-{pos.lower()}-placement-logcat.txt").write_text(placement_log)
    if expected not in placement_log:
        raise SystemExit(f"{pos}: activity did not resolve requested placement after 10s; expected {expected!r}; log={placement_log}")
    bounds=read_tabs("tv-rail-"+pos.lower(),pos)
    lib,disc=bounds["Bibliothèque"],bounds["Découvrir"]
    cx=lambda b:(b[0]+b[2])//2
    cy=lambda b:(b[1]+b[3])//2
    if abs(cx(lib)-cx(disc))>80 or cy(lib)>=cy(disc): raise SystemExit(f"{pos}: vertical alignment/order failed {bounds}")
    if pos=="START" and max(lib[2],disc[2])>=960: raise SystemExit(f"START rail not left: {bounds}")
    if pos=="END" and min(lib[0],disc[0])<=960: raise SystemExit(f"END rail not right: {bounds}")
    adb("shell","input","keyevent","20"); time.sleep(.5)
    log=adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
    Path(f"artifacts/tv-rail-{pos.lower()}-focus.txt").write_text(log)
    if "focused_tab=library;selected_tab=library" not in log: raise SystemExit(f"{pos}: DOWN did not select Library")
    # Enter the content area perpendicular to the rail: START is on the
    # left (RIGHT enters content); END is on the right (LEFT enters content).
    entry_key = "22" if pos == "START" else "21"
    adb("shell","input","keyevent",entry_key); time.sleep(.5)
    # Wait for the Library list to actually receive focus, then advance until
    # row 13 is observed. A fixed DOWN count from the tab itself is not valid:
    # vertical rails consume DOWN/UP to move between tabs.
    focused = False
    for _ in range(20):
        log = adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
        Path(f"artifacts/tv-rail-{pos.lower()}-focus.txt").write_text(log)
        matches = re.findall(r"viewport_focus tab=library;item=([^;]+);row=(\d+)",log)
        if matches and matches[-1] == ("library-item-13","12"):
            focused = True
            break
        adb("shell","input","keyevent","20"); time.sleep(.2)
    if not focused:
        raise SystemExit(f"{pos}: D-pad did not reach Library row 13 after entering content with key {entry_key}; log={log}")
    tap(disc); tap(lib); time.sleep(.8)
    log=adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
    saved=re.findall(r"viewport_saved tab=library;reason=tab_change;item=([^;]+);index=(\d+);offset=(\d+)",log)
    restored=re.findall(r"viewport_restored tab=library;item=([^;]+);index=(\d+);offset=(\d+)",log)
    if not saved or not restored or saved[-1]!=restored[-1] or saved[-1][0]!="library-item-13" or int(saved[-1][1])<=0:
        raise SystemExit(f"{pos}: viewport mismatch saved={saved[-1:]}, restored={restored[-1:]}")
    png=subprocess.run(["adb","exec-out","screencap","-p"],check=True,capture_output=True,timeout=30).stdout
    Path(f"artifacts/tv-rail-{pos.lower()}.png").write_bytes(png)
    Path(f"artifacts/tv-rail-{pos.lower()}-proof.txt").write_text(f"placement={pos}\ntabs={bounds}\nviewport={saved[-1]}\ndpad_down=library\n")
# Native API 36 blur and an explicitly unavailable renderer exercise the opaque fallback.
for mode,force in (("native",False),("fallback",True)):
    adb("logcat","-c"); launch([("nuvia.test.showBackdrop",True),("nuvia.test.forceOpaqueBackdrop",force)])
    log=""
    # Dialog composition/window attachment may lag the activity launch on the
    # software-rendered TV AVD. Wait for its actual resolution trace.
    for _ in range(40):
        log=adb("logcat","-d","-s","NuviaDesignBackdrop:I","*:S").stdout
        if "backdrop_resolution" in log:
            break
        time.sleep(.25)
    Path(f"artifacts/tv-backdrop-{mode}-logcat.txt").write_text(log)
    capability=re.search(r"cross_window_blur_enabled=(true|false)",log)
    window_available=re.search(r"window_available=(true|false)",log)
    hardware_accelerated=re.search(r"hardware_accelerated=(true|false)",log)
    if not capability or not window_available or not hardware_accelerated:
        raise SystemExit(f"{mode}: complete runtime blur capability was not recorded; got {log}")
    native_available=(
        capability.group(1)=="true" and
        window_available.group(1)=="true" and
        hardware_accelerated.group(1)=="true"
    )
    expected="effective=OPAQUE" if force or not native_available else "effective=BLURRED_PREVIEW"
    if expected not in log: raise SystemExit(f"{mode}: expected {expected} for cross-window blur capability={native_available}; got {log}")
    radius=re.search(r"radius_dp=([0-9.]+)",log)
    if not radius: raise SystemExit(f"{mode}: effective blur radius was not recorded; got {log}")
    radius_dp=float(radius.group(1))
    if expected=="effective=BLURRED_PREVIEW" and radius_dp<=0:
        raise SystemExit(f"{mode}: native blur resolved without a positive radius; got {log}")
    if expected=="effective=OPAQUE" and radius_dp!=0:
        raise SystemExit(f"{mode}: opaque fallback retained a blur radius; got {log}")
    png=subprocess.run(["adb","exec-out","screencap","-p"],check=True,capture_output=True,timeout=30).stdout
    Path(f"artifacts/tv-backdrop-{mode}.png").write_bytes(png)
    Path(f"artifacts/tv-backdrop-{mode}-proof.txt").write_text(
        f"api=36\nrequested=BLURRED_PREVIEW\nwindow_available={window_available.group(1)}\nhardware_accelerated={hardware_accelerated.group(1)}\ncross_window_blur_enabled={capability.group(1)}\nnative_blur_capable={native_available}\n{expected}\nradius_dp={radius_dp}\nforced_unavailable={force}\n"
    )

# Leave the TV demo in the exact D-pad state expected by the sustained
# benchmark. The backdrop probe deliberately restarts the activity with a
# dialog open; restore TOP, focus Library row 13, and prove that state first.
adb("logcat","-c")
launch([])
baseline_ready=False
baseline_log=""
for _ in range(40):
    baseline_log=adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
    if "test_tab_placement requested=default;effective=TOP" in baseline_log:
        baseline_ready=True
        break
    time.sleep(.25)
if not baseline_ready:
    Path("artifacts/tv-benchmark-focus-start-logcat.txt").write_text(baseline_log)
    raise SystemExit("TV demo did not return to default TOP placement.")
# Re-enter the tab strip through real D-pad navigation, then descend into
# Library. Do not rely on a one-time initial-focus callback surviving Dialog
# teardown and Activity recreation.
adb("shell","input","keyevent","22")
library_focused=False
for _ in range(20):
    baseline_log=adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
    if "focused_tab=library;selected_tab=library" in baseline_log:
        library_focused=True
        break
    time.sleep(.25)
if not library_focused:
    Path("artifacts/tv-benchmark-focus-start-logcat.txt").write_text(baseline_log)
    raise SystemExit("D-pad RIGHT did not focus the Library tab after the backdrop probes.")
for _ in range(13):
    adb("shell","input","keyevent","20"); time.sleep(.25)
baseline_log=adb("logcat","-d","-s","NuviaDesignTvDemo:I","*:S").stdout
Path("artifacts/tv-benchmark-focus-start-logcat.txt").write_text(baseline_log)
if "viewport_focus tab=library;item=library-item-13;row=12" not in baseline_log:
    raise SystemExit("TV demo did not leave focus on Library row 13 for the sustained benchmark.")
print("START/END geometry, vertical D-pad, viewport restore, backdrop capability and benchmark hand-off probes passed.")
PY

