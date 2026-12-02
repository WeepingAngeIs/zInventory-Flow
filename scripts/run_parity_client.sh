#!/usr/bin/env bash
# Launch one disposable client inside the workflow's existing Xvfb display.
# This wrapper does not alter driver results, game settings, or scenario criteria.
# Prerequisites on the hosted runner: Java/Gradle, Xvfb, xdotool, ImageMagick,
# Python 3, and util-linux setsid. Invoke with: bash scripts/run_parity_client.sh candidate
set -Eeuo pipefail

if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted \
   || ${GITHUB_REPOSITORY:-} != WeepingAngeIs/zInventory-Flow \
   || ${GITHUB_REF_NAME:-} != inventory-flow/client-prototype-20261130 \
   || -z ${GITHUB_WORKSPACE:-} || -z ${DISPLAY:-} ]]; then
    printf '%s\n' 'Refusing launch outside the authorized GitHub-hosted branch and existing X11 display.' >&2
    exit 64
fi

if [[ $# != 1 || ( $1 != candidate && $1 != legacy ) ]]; then
    printf '%s\n' 'Usage: bash scripts/run_parity_client.sh candidate|legacy' >&2
    exit 64
fi
for parity_command in gradle python3 xdotool import setsid; do
    if ! command -v "$parity_command" >/dev/null 2>&1; then
        printf 'Missing hosted launcher prerequisite: %s\n' "$parity_command" >&2
        exit 69
    fi
done

parity_variant=$1
parity_workspace=$(realpath -e -- "$GITHUB_WORKSPACE")
parity_output="$parity_workspace/parity-evidence/$parity_variant"
parity_runtime="$parity_workspace/parity-harness/run-$parity_variant"
parity_log="$parity_output/launch.log"
parity_child=''
parity_started=$SECONDS
parity_terminal_seen=-1
parity_terminal_status=''
parity_next_heartbeat=0
parity_watchdog_seconds=900
parity_exit_grace_seconds=45

if [[ ! -d $parity_runtime/mods || -L $parity_output || -L $parity_runtime \
   || $(realpath -m -- "$parity_output") != "$parity_output" \
   || $(realpath -m -- "$parity_runtime") != "$parity_runtime" ]]; then
    printf '%s\n' 'Prepared variant directories are missing or indirect.' >&2
    exit 65
fi
mkdir -p -- "$parity_output/screenshots"
if [[ -e $parity_log || -e $parity_output/external-diagnostics.json ]]; then
    printf '%s\n' 'Refusing to replace an existing launch log or diagnostic; retain that attempt.' >&2
    exit 65
fi
if ! mkdir -- "$parity_output/.launcher-lock"; then
    printf '%s\n' 'This variant already has a launcher lock; no duplicate client was started.' >&2
    exit 65
fi

parity_driver_status() {
    python3 - "$parity_output/result.json" <<'PY'
import json
import pathlib
import sys
try:
    value = json.loads(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))
    state = value.get("status", "unknown") if isinstance(value, dict) else "invalid"
    print(state if state in ("completed_observations", "infrastructure_failed", "observations_in_progress") else "unknown")
except (OSError, UnicodeError, json.JSONDecodeError):
    print("unavailable")
PY
}

parity_heartbeat() {
    python3 - "$parity_variant" "$parity_output" "$((SECONDS - parity_started))" "$parity_child" <<'PY'
import json
import pathlib
import sys
variant, directory, elapsed, pid = sys.argv[1:]
root = pathlib.Path(directory)
row = {"variant": variant, "elapsed_seconds": int(elapsed), "launcher_process": pid}
for filename, key in (("progress.json", "driver_progress"), ("result.json", "driver_result")):
    try:
        source = json.loads((root / filename).read_text(encoding="utf-8"))
        names = ("status", "active_step", "screen", "overlay", "player_ready", "level_ready",
                 "integrated_server_ready", "player_tick_count", "finished", "failed_stage")
        row[key] = {name: source[name] for name in names if name in source}
    except (OSError, UnicodeError, ValueError, TypeError):
        row[key] = "not yet available"
try:
    with (root / "launch.log").open("rb") as stream:
        stream.seek(0, 2)
        size = stream.tell()
        stream.seek(max(0, size - 4096))
        # The complete file remains in the artifact; console updates stay small.
        lines = stream.read(4096).decode("utf-8", errors="replace").splitlines()
        row["log_bytes"] = size
        row["recent_log"] = [line[:400] for line in lines[-4:]]
except OSError:
    row["recent_log"] = []
print("PARITY_LAUNCH_HEARTBEAT " + json.dumps(row, ensure_ascii=True))
PY
}

parity_diagnostic() {
    # A separate file preserves the driver's own status and scenario evidence.
    # No desktop/root capture, generated image, crop, overlay, or annotation is used.
    python3 - "$parity_variant" "$parity_output" "$parity_child" "$1" "$2" "$3" \
        "$((SECONDS - parity_started))" <<'PY'
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import sys

variant, directory, launcher_pid, reason, exit_code, forced, elapsed = sys.argv[1:]
root = Path(directory)
run_id = os.environ.get("GITHUB_RUN_ID", "")
commit = os.environ.get("GITHUB_SHA", "")
report = {
    "variant": variant, "actual_run": run_id, "commit": commit,
    "actions_run": "https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/" + run_id,
    "recorded_at_utc": datetime.now(timezone.utc).isoformat(),
    "status": "external_launch_failure", "reason": reason,
    "launcher_exit_code": int(exit_code), "elapsed_seconds": int(elapsed),
    "forced_shutdown_requested": forced == "true",
    "driver_result_modified": False, "scenario_pass_claimed": False,
    "screen_scope": "External launch diagnostic only; not proof of a passed scenario or headless check",
    "captures": [], "capture_status": "no_visible_minecraft_window",
    "full_pack_parity": False, "removal_clearance": False,
}
try:
    value = json.loads((root / "result.json").read_text(encoding="utf-8"))
    report["driver_status_at_capture"] = value.get("status", "unknown")
except (OSError, UnicodeError, ValueError, TypeError):
    report["driver_status_at_capture"] = "unavailable"

def command(*args, timeout=3):
    try:
        result = subprocess.run(args, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                timeout=timeout, check=False, text=True)
        return result.returncode, result.stdout.strip()
    except (OSError, subprocess.TimeoutExpired):
        return -1, ""

def belongs_to_launch(pid):
    try:
        if os.getpgid(pid) == int(launcher_pid):
            return True
        # Also accept a direct descendant if a JVM changed its process group.
        for _ in range(24):
            if pid == int(launcher_pid):
                return True
            status = Path("/proc") / str(pid) / "status"
            parent = next(line for line in status.read_text().splitlines() if line.startswith("PPid:"))
            pid = int(parent.split()[1])
            if pid <= 1:
                break
    except (OSError, ValueError, StopIteration):
        pass
    return False

windows = []
for selector in ("--name", "--class"):
    code, found = command("xdotool", "search", "--onlyvisible", selector, "Minecraft")
    if code == 0:
        windows.extend(value for value in found.splitlines() if value.isdecimal())
selected = None
for window in list(dict.fromkeys(windows))[:4]:
    pid_code, pid_text = command("xdotool", "getwindowpid", window)
    title_code, title = command("xdotool", "getwindowname", window)
    if pid_code == 0 and pid_text.isdecimal() and title_code == 0 and belongs_to_launch(int(pid_text)):
        selected = (window, int(pid_text), title[:240])
        break
if windows and selected is None:
    report["capture_status"] = "no_visible_minecraft_window_with_verified_launch_process"
if selected is not None:
    window, pid, title = selected
    report["observed_window"] = {"id": window, "pid": pid, "title": title,
                                 "visible_search": True, "belongs_to_launcher": True}
    filename = "external-launch-diagnostic.png"
    path = root / "screenshots" / filename
    if path.exists() or path.is_symlink():
        report["capture_status"] = "refused_existing_capture_path"
    else:
        code, _ = command("import", "-silent", "-window", window, str(path), timeout=20)
        try:
            data = path.read_bytes() if code == 0 else b""
            valid = len(data) >= 24 and data[:8] == b"\x89PNG\r\n\x1a\n" and data[12:16] == b"IHDR"
            if valid:
                width, height = struct.unpack(">II", data[16:24])
                valid = width > 0 and height > 0
            if valid:
                report["captures"].append({
                    "file": variant + "/screenshots/" + filename,
                    "scenario": "external-launch-" + reason,
                    "screen_class": None, "actual_run": run_id, "commit": commit,
                    "scope": "Original visible Minecraft X11 window at an external launch failure; "
                             "may show loading, an error, title screen or world. Not a passed scenario.",
                    "evidence_kind": "failure", "source": "ImageMagick import from the verified visible Minecraft window",
                    "pixels": [width, height], "sha256": hashlib.sha256(data).hexdigest(),
                    "original_unedited": True,
                })
                report["capture_status"] = "captured_original_visible_minecraft_window"
            else:
                report["capture_status"] = "window_capture_failed_no_valid_png"
                path.unlink(missing_ok=True)
        except OSError:
            report["capture_status"] = "window_capture_file_unavailable"

if not report["captures"]:
    report["screenshot"] = None
    report["no_screenshot_explanation"] = (
        "No verified visible Minecraft window could be captured. No substitute image was created; "
        "inspect the complete launch log and any driver progress/results."
    )
temporary = root / "external-diagnostics.json.tmp"
temporary.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
temporary.replace(root / "external-diagnostics.json")
print("PARITY_EXTERNAL_DIAGNOSTIC " + json.dumps({
    "variant": variant, "reason": reason, "capture_status": report["capture_status"],
    "capture_files": [capture["file"] for capture in report["captures"]],
    "scenario_pass_claimed": False,
}))
PY
}

parity_stop_client() {
    if [[ -z $parity_child ]]; then
        return
    fi
    # setsid keeps this client's JVMs separate from the wrapper and its Xvfb server.
    kill -TERM -- "-$parity_child" 2>/dev/null || true
    for parity_attempt in {1..10}; do
        if ! kill -0 -- "-$parity_child" 2>/dev/null; then
            break
        fi
        sleep 1
    done
    kill -KILL -- "-$parity_child" 2>/dev/null || true
    wait "$parity_child" 2>/dev/null || true
    parity_child=''
}

parity_cleanup() {
    parity_stop_client
    rmdir -- "$parity_output/.launcher-lock" 2>/dev/null || true
}

parity_interrupted() {
    trap - TERM INT
    parity_diagnostic external_signal 143 true || true
    exit 143
}
trap parity_cleanup EXIT
trap parity_interrupted TERM INT

cd -- "$parity_workspace"
if [[ $parity_variant == candidate ]]; then
    parity_task=runCandidateClient
else
    parity_task=runLegacyClient
fi
setsid gradle --no-daemon -p parity-harness "$parity_task" >"$parity_log" 2>&1 &
parity_child=$!
printf 'PARITY_LAUNCH_STARTED variant=%s watchdog_seconds=%s terminal_exit_grace_seconds=%s\n' \
    "$parity_variant" "$parity_watchdog_seconds" "$parity_exit_grace_seconds"

while kill -0 "$parity_child" 2>/dev/null; do
    parity_elapsed=$((SECONDS - parity_started))
    parity_status=$(parity_driver_status)
    if [[ $parity_terminal_seen == -1 \
       && ( $parity_status == completed_observations || $parity_status == infrastructure_failed ) ]]; then
        parity_terminal_seen=$parity_elapsed
        parity_terminal_status=$parity_status
        printf 'PARITY_DRIVER_TERMINAL variant=%s status=%s elapsed_seconds=%s\n' \
            "$parity_variant" "$parity_status" "$parity_elapsed"
    fi
    if (( parity_terminal_seen >= 0 && parity_elapsed - parity_terminal_seen >= parity_exit_grace_seconds )); then
        parity_diagnostic driver_terminal_process_exit_failure 125 true
        printf 'Driver recorded %s, but its process did not exit within %s seconds; retaining that result and failing the launcher.\n' \
            "$parity_terminal_status" "$parity_exit_grace_seconds" >&2
        exit 125
    fi
    if (( parity_elapsed >= parity_watchdog_seconds )); then
        parity_diagnostic internal_watchdog_timeout 124 true
        printf '%s\n' 'Internal launcher watchdog expired; retaining logs, driver results and any original diagnostic capture.' >&2
        exit 124
    fi
    if (( parity_elapsed >= parity_next_heartbeat )); then
        parity_heartbeat
        parity_next_heartbeat=$((parity_elapsed + 30))
    fi
    sleep 5
done

set +e
wait "$parity_child"
parity_process_status=$?
set -e
# Keep the launcher PID until diagnostics finish so a remaining descendant
# window can still be verified even when the Gradle client has already exited.
parity_status=$(parity_driver_status)
parity_heartbeat
if (( parity_process_status != 0 )); then
    parity_diagnostic process_exit_failure "$parity_process_status" false
    exit "$parity_process_status"
fi
if [[ $parity_status != completed_observations ]]; then
    parity_diagnostic driver_not_completed 1 false
    printf 'Client process exited without completed observations: %s\n' "$parity_status" >&2
    exit 1
fi
parity_child=''
printf 'PARITY_LAUNCH_COMPLETED variant=%s elapsed_seconds=%s status=%s\n' \
    "$parity_variant" "$((SECONDS - parity_started))" "$parity_status"
