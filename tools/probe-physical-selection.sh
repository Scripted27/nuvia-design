#!/usr/bin/env bash
# Runs only against the newly installed debug demo. No app data is cleared.
set -Eeuo pipefail
PACKAGE="$1"
ACTIVITY="$2"
ARTIFACT="$3"
python3 - "$PACKAGE" "$ACTIVITY" "$ARTIFACT" <<'PY'
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

package, activity, artifact = sys.argv[1:]
def adb(*args, check=True, timeout=45):
    p = subprocess.run(["adb", *args], text=True, capture_output=True, timeout=timeout)
    if check and p.returncode:
        raise RuntimeError(f"adb {args}: {p.stdout}\n{p.stderr}")
    return p.stdout

def find_text(text, timeout=90):
    deadline = time.monotonic() + timeout
    last = ""
    while time.monotonic() < deadline:
        try:
            adb("shell", "rm", "-f", "/sdcard/nuvia-physical-selection.xml")
            adb("shell", "uiautomator", "dump", "/sdcard/nuvia-physical-selection.xml", timeout=15)
            last = adb("shell", "cat", "/sdcard/nuvia-physical-selection.xml")
            root = ET.fromstring(last)
            for node in root.iter("node"):
                if node.get("text", "").casefold() == text.casefold():
                    bounds = [int(x) for x in re.findall(r"\d+", node.get("bounds", ""))]
                    if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                        return ((bounds[0]+bounds[2])//2, (bounds[1]+bounds[3])//2)
        except (RuntimeError, ET.ParseError, subprocess.TimeoutExpired):
            pass
        time.sleep(0.5)
    Path(artifact + ".last-window.xml").write_text(last, encoding="utf-8")
    raise AssertionError(f"Visible UI text not found: {text!r}")

def tap(text):
    x, y = find_text(text)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.5)

def start():
    adb("shell", "am", "force-stop", package)
    result = adb("shell", "am", "start", "-W", "-n", activity)
    assert "Status: ok" in result, result

def log_proof(message):
    for _ in range(30):
        log = adb("logcat", "-d", "-s", "PhysicalSelection:I", "*:S")
        if message in log:
            return
        time.sleep(.5)
    raise AssertionError(f"Missing selection proof: {message}")

def acknowledge_diagnostic(selection, revision):
    find_text("Diagnostic appareil")
    log_proof(f"bootstrap_prepared selection={selection};revision={revision};")
    log_proof(f"bootstrap_diagnostic_presented selection={selection};revision={revision}")
    tap("Continuer")
    log_proof(f"bootstrap_ready selection={selection};revision={revision};")
    log = adb("logcat", "-d", "-s", "PhysicalSelection:I", "*:S")
    prepared = log.index(f"bootstrap_prepared selection={selection};revision={revision};")
    presented = log.index(f"bootstrap_diagnostic_presented selection={selection};revision={revision}")
    ready = log.index(f"bootstrap_ready selection={selection};revision={revision};")
    assert prepared < presented < ready, f"Diagnostic order invalid for {selection} revision {revision}"
    raw = adb("shell", "run-as", package, "cat", "shared_prefs/physical_device_preferences.xml")
    root = ET.fromstring(raw)
    ack = next(n.get("value") for n in root if n.get("name") == "acknowledged_diagnostic_revision")
    assert int(ack) == revision, f"Diagnostic acknowledgement not persisted: {ack}"

def assert_record(revision, selection):
    for _ in range(30):
        raw = adb("shell", "run-as", package, "cat", "shared_prefs/physical_device_preferences.xml", check=False)
        try:
            root = ET.fromstring(raw)
            record = next(n.text for n in root if n.get("name") == "confirmed_physical_selection")
            schema, rev, timestamp, kind = record.split(":")
            assert schema == "1" and int(rev) == revision and int(timestamp) > 0 and kind == selection
            return
        except (ET.ParseError, StopIteration, ValueError, AssertionError):
            time.sleep(.5)
    raise AssertionError(f"Persisted record mismatch: revision={revision} selection={selection}; {raw}")

# A first-run proof must be obtained from a fresh demo install, not faked by clearing preferences.
existing = adb("shell", "run-as", package, "cat", "shared_prefs/physical_device_preferences.xml", check=False)
assert "confirmed_physical_selection" not in existing, "Use a fresh debug demo install for first-run evidence."
for name in ("library", "history"):
    adb("shell", "run-as", package, "sh", "-c",
        f"'mkdir -p files && echo unrelated-{name}-fixture > files/physical-selection-probe-{name}'")
adb("logcat", "-c")
start()
find_text("Type d’appareil")
log_proof("loaded selection=NONE;revision=0;effective=UNKNOWN")
log_proof("capability_observer_started display=true;audio=true;tv_input=")
log_proof("display_hints count=")
tap("Box ou clé HDMI")
tap("Confirmer")
log_proof("saved selection=BOX_OR_HDMI_STICK;revision=1;effective=BOX_OR_HDMI_STICK")
assert_record(1, "BOX_OR_HDMI_STICK")
acknowledge_diagnostic("BOX_OR_HDMI_STICK", 1)
start()
log_proof("loaded selection=BOX_OR_HDMI_STICK;revision=1;effective=BOX_OR_HDMI_STICK")
tap("Réglages")
tap("Type physique : Box ou clé HDMI")
tap("Projecteur")
tap("Confirmer")
log_proof("saved selection=PROJECTOR;revision=2;effective=PROJECTOR")
assert_record(2, "PROJECTOR")
acknowledge_diagnostic("PROJECTOR", 2)
start()
log_proof("loaded selection=PROJECTOR;revision=2;effective=PROJECTOR")
tap("Réglages")
tap("Type physique : Projecteur")
tap("Automatique")
tap("Confirmer")
log_proof("saved selection=AUTOMATIC;revision=3;effective=UNKNOWN")
assert_record(3, "AUTOMATIC")
acknowledge_diagnostic("AUTOMATIC", 3)
start()
log_proof("loaded selection=AUTOMATIC;revision=3;effective=UNKNOWN")
log_proof("bootstrap_ready selection=AUTOMATIC;revision=3;")
tap("Réglages")
tap("Diagnostic")
find_text("Diagnostic appareil")
tap("Continuer")
assert_record(3, "AUTOMATIC")
for name in ("library", "history"):
    data = adb("shell", "run-as", package, "cat", f"files/physical-selection-probe-{name}").strip()
    assert data == f"unrelated-{name}-fixture", f"Unrelated host fixture changed: {name}"
Path(artifact).write_text(
    "first_run=confirmed_box\nrestart=box_restored\nsettings_change=projector\n"
    "restart=projector_restored\nsettings_change=automatic\nrestart=automatic_restored\n"
    "persisted_revisions=1,2,3\nautomatic_effective=UNKNOWN\n"
    "display_audio_callbacks_registered=true\ntv_input_registration_logged=true\n"
    "diagnostic_prepared_presented_acknowledged_order=true\ndiagnostic_settings_reopened=true\n"
    "unrelated_library_fixture=preserved\nunrelated_history_fixture=preserved\n",
    encoding="utf-8",
)
adb("shell", "am", "force-stop", package)
PY
