#!/usr/bin/env python3
"""Reuse a pinned hosted run only after comparing the playable JAR entry bytes.

This is a hosted-only evidence transport and comparison, not a runtime test.
Original evidence remains in its own run directory. The current settings screen
still needs a fresh visual check; every other playable JAR entry must be equal.
Any unavailable baseline or verification difference selects full runtime tests.
"""

from __future__ import annotations

import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import tempfile
import urllib.error
import urllib.parse
import urllib.request
import zipfile


REPOSITORY = "WeepingAngeIs/zInventory-Flow"
BASELINE_RUN = 46524399019
BASELINE_COMMIT = "4c2311789c306a6e1a8dff50a1f53d99d3253681"
BASELINE_ARTIFACT = 15430185242
BASELINE_ARCHIVE_SHA256 = "1a6291f62b07b09f3afc8981f439736e55892cd34e87719515681614e9e0f504"
BASELINE_JAR_SHA256 = "d864f5bd7edf608a9cad5865b026652ed327aa5cca4f71889b14523e4fb75a0e"
JAR_PATH = "build/libs/inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar"
SETTINGS_CLASS = "dev/anya/inventoryflow/client/FlowSettingsScreen.class"
ALLOWED_CHANGE = re.compile(r"dev/anya/inventoryflow/client/FlowSettingsScreen(?:\$[^/]+)?\.class")
RUN_URL = f"https://github.com/{REPOSITORY}/actions/runs/{BASELINE_RUN}"
ARTIFACT_URL = f"{RUN_URL}/artifacts/{BASELINE_ARTIFACT}"
API_ROOT = f"https://api.github.com/repos/{REPOSITORY}"
MAX_ARCHIVE_BYTES = 64 * 1024 * 1024
MAX_EXPANDED_BYTES = 256 * 1024 * 1024
MAX_MEMBER_BYTES = 32 * 1024 * 1024
MAX_JAR_BYTES = 8 * 1024 * 1024
MAX_MEMBERS = 10_000
COPY_PREFIXES = ("evidence/", "build/reports/tests/", "build/test-results/")


class ReuseUnavailable(Exception):
    """A controlled, credential-free reason to run the complete runtime suite."""


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, response, code, message, headers, new_url):
        return None


def require(condition: bool, reason: str) -> None:
    if not condition:
        raise ReuseUnavailable(reason)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def bounded_read(response, limit: int) -> bytes:
    declared = response.headers.get("Content-Length")
    if declared is not None:
        require(declared.isdecimal() and int(declared) <= limit, "download_size_bound")
    output = bytearray()
    while True:
        chunk = response.read(min(1024 * 1024, limit + 1 - len(output)))
        if not chunk:
            return bytes(output)
        output.extend(chunk)
        require(len(output) <= limit, "download_size_bound")


def request_headers(token: str | None = None) -> dict[str, str]:
    headers = {"User-Agent": "Inventory-Flow-hosted-evidence-reuse"}
    if token:
        headers.update({"Authorization": "Bearer " + token,
                        "Accept": "application/vnd.github+json",
                        "X-GitHub-Api-Version": "2022-11-28"})
    return headers


def api_json(opener, path: str, token: str) -> dict:
    request = urllib.request.Request(API_ROOT + path, headers=request_headers(token))
    try:
        with opener.open(request, timeout=30) as response:
            require(response.status == 200, "github_metadata_status")
            data = bounded_read(response, 1024 * 1024)
    except (urllib.error.URLError, TimeoutError):
        raise ReuseUnavailable("github_metadata_unavailable") from None
    value = json.loads(data)
    require(isinstance(value, dict), "github_metadata_shape")
    return value


def signed_download(opener, token: str) -> bytes:
    """Authenticate only the fixed API request, then follow HTTPS without auth."""
    request = urllib.request.Request(
        f"{API_ROOT}/actions/artifacts/{BASELINE_ARTIFACT}/zip",
        headers=request_headers(token))
    try:
        with opener.open(request, timeout=30) as response:
            require(response.status == 200, "artifact_download_status")
            return bounded_read(response, MAX_ARCHIVE_BYTES)
    except urllib.error.HTTPError as redirect:
        try:
            require(redirect.code in (301, 302, 303, 307, 308), "artifact_download_unavailable")
            location = redirect.headers.get("Location", "")
        finally:
            redirect.close()
    except (urllib.error.URLError, TimeoutError):
        raise ReuseUnavailable("artifact_download_unavailable") from None

    # No request below this point carries Authorization. Neither signed URLs nor
    # network exception text are logged or written into the evidence.
    for _ in range(4):
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and bool(parsed.hostname)
                and parsed.username is None and parsed.password is None
                and not parsed.fragment, "artifact_redirect_rejected")
        unsigned = urllib.request.Request(location, headers=request_headers())
        try:
            with opener.open(unsigned, timeout=30) as response:
                require(response.status == 200, "artifact_download_status")
                return bounded_read(response, MAX_ARCHIVE_BYTES)
        except urllib.error.HTTPError as redirect:
            try:
                require(redirect.code in (301, 302, 303, 307, 308), "artifact_download_unavailable")
                next_location = redirect.headers.get("Location", "")
                require(bool(next_location), "artifact_redirect_missing")
                location = urllib.parse.urljoin(location, next_location)
            finally:
                redirect.close()
        except (urllib.error.URLError, TimeoutError):
            raise ReuseUnavailable("artifact_download_unavailable") from None
    raise ReuseUnavailable("artifact_redirect_limit")


def checked_members(archive: zipfile.ZipFile) -> dict[str, zipfile.ZipInfo]:
    infos = archive.infolist()
    require(0 < len(infos) <= MAX_MEMBERS, "zip_member_count")
    members = {}
    total = 0
    for info in infos:
        name = info.filename
        path = PurePosixPath(name)
        require(bool(name) and "\\" not in name and "\x00" not in name
                and not path.is_absolute() and all(part not in ("", ".", "..") for part in name.rstrip("/").split("/")),
                "zip_member_path")
        require(name not in members, "zip_duplicate_member")
        require(not (info.flag_bits & 1), "zip_encrypted_member")
        mode = (info.external_attr >> 16) & 0xFFFF
        require(not stat.S_ISLNK(mode), "zip_symlink_member")
        require(0 <= info.file_size <= MAX_MEMBER_BYTES, "zip_member_size")
        total += info.file_size
        require(total <= MAX_EXPANDED_BYTES, "zip_expanded_size")
        members[name] = info
    return members


def json_member(archive: zipfile.ZipFile, members: dict, name: str) -> dict:
    require(name in members and members[name].file_size <= 4 * 1024 * 1024, "baseline_result_missing_or_large")
    value = json.loads(archive.read(members[name]))
    require(isinstance(value, dict), "baseline_result_shape")
    return value


def verify_results(archive: zipfile.ZipFile, members: dict, baseline_jar: bytes) -> None:
    gate = json_member(archive, members, "evidence/evidence-gate.json")
    client = json_member(archive, members, "evidence/client-results.json")
    compat = json_member(archive, members, "evidence/compat-result.json")
    overlay = json_member(archive, members, "evidence/overlay-result.json")
    build = json_member(archive, members, "evidence/build-provenance.json")
    for result in (gate, client, compat, overlay, build):
        require(result.get("commit") == BASELINE_COMMIT, "baseline_result_commit")
    require(gate.get("passed") is True and client.get("passed") is True, "baseline_core_not_passed")
    require(gate.get("jar") == PurePosixPath(JAR_PATH).name
            and gate.get("jar_sha256") == sha256(baseline_jar), "baseline_gate_jar_mismatch")
    require(client.get("checks") and all(check.get("passed") is True for check in client["checks"]),
            "baseline_core_check_not_passed")
    require(compat.get("status") == "passed_safe_fallback"
            and compat.get("custom_screen_fallback_status") == "passed"
            and compat.get("server_item_snapshots_equal") is True,
            "baseline_custom_screen_not_passed")
    require(compat.get("checks") and all(check.get("status") == "passed" for check in compat["checks"]),
            "baseline_custom_check_not_passed")
    require(overlay.get("status") == "passed" and overlay.get("actions_run") == str(BASELINE_RUN)
            and compat.get("overlay_probe", {}).get("status") == "passed", "baseline_overlay_not_passed")
    require(overlay.get("checks") and all(check.get("status") == "passed" for check in overlay["checks"]),
            "baseline_overlay_check_not_passed")
    require(client.get("full_pack_tested") is False and compat.get("full_pack_parity") is False
            and overlay.get("full_pack_parity") is False, "baseline_scope_mismatch")
    matching_jars = [item for item in build.get("jars", []) if item.get("file") == PurePosixPath(JAR_PATH).name]
    require(build.get("run") == RUN_URL and len(matching_jars) == 1
            and matching_jars[0].get("sha256") == sha256(baseline_jar), "baseline_build_jar_mismatch")


def compare_jars(baseline: bytes, current: bytes, provenance: dict) -> None:
    with zipfile.ZipFile(io.BytesIO(baseline)) as before, zipfile.ZipFile(io.BytesIO(current)) as after:
        prior = checked_members(before)
        present = checked_members(after)
        require(SETTINGS_CLASS in prior and SETTINGS_CLASS in present, "settings_class_missing")
        changed = []
        for name in sorted(set(prior) | set(present)):
            if name not in prior or name not in present or before.read(prior[name]) != after.read(present[name]):
                changed.append(name)
        provenance["changed_entries"] = changed
        provenance["compared_entry_count"] = len(set(prior) | set(present))
        prohibited = [name for name in changed if ALLOWED_CHANGE.fullmatch(name) is None]
        provenance["unapproved_changed_entries"] = prohibited
        require(not prohibited, "non_settings_jar_entries_changed")


def copy_evidence(archive: zipfile.ZipFile, members: dict, evidence: Path) -> tuple[int, int]:
    destination = evidence / "reused" / str(BASELINE_RUN)
    require(not destination.exists() and not destination.is_symlink(), "prior_reuse_directory_already_exists")
    selected = [info for name, info in members.items()
                if name.startswith(COPY_PREFIXES) and not info.is_dir()]
    require(bool(selected), "baseline_evidence_missing")
    for info in selected:
        path = PurePosixPath(info.filename)
        require(path.suffix.lower() not in (".jar", ".zip", ".mca", ".mcc", ".mcr", ".dat", ".dat_old")
                and not {"saves", "world", "worlds", "playerdata", "region", "poi", "dimensions"}.intersection(path.parts),
                "baseline_evidence_contains_binary_or_world")
    destination.parent.mkdir(exist_ok=True)
    require(not destination.parent.is_symlink(), "reuse_directory_symlink")
    with tempfile.TemporaryDirectory(prefix="inventory-flow-reuse-", dir=evidence) as staging:
        root = Path(staging) / str(BASELINE_RUN)
        root.mkdir()
        for info in selected:
            target = root.joinpath(*PurePosixPath(info.filename).parts)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(archive.read(info))
        # Publish the verified copied tree once, without overwriting any original
        # result, screenshot, JAR, or current build report.
        root.rename(destination)
    return len(selected), sum(info.file_size for info in selected)


def verify_and_copy(workspace: Path, evidence: Path, provenance: dict) -> None:
    current_path = workspace / JAR_PATH
    require(current_path.is_file() and not current_path.is_symlink()
            and current_path.resolve().is_relative_to(workspace)
            and current_path.stat().st_size <= MAX_JAR_BYTES, "current_jar_missing_or_invalid")
    current = current_path.read_bytes()
    provenance["current_jar_sha256"] = sha256(current)
    token = os.environ.get("GITHUB_TOKEN")
    require(bool(token), "github_token_unavailable")
    opener = urllib.request.build_opener(NoRedirect())
    run = api_json(opener, f"/actions/runs/{BASELINE_RUN}", token)
    require(run.get("id") == BASELINE_RUN and run.get("head_sha") == BASELINE_COMMIT
            and run.get("status") == "completed" and run.get("conclusion") == "success"
            and run.get("repository", {}).get("full_name") == REPOSITORY, "baseline_run_not_verified")
    artifact = api_json(opener, f"/actions/artifacts/{BASELINE_ARTIFACT}", token)
    source_run = artifact.get("workflow_run", {})
    require(artifact.get("id") == BASELINE_ARTIFACT and artifact.get("expired") is False
            and artifact.get("digest") == "sha256:" + BASELINE_ARCHIVE_SHA256
            and source_run.get("id") == BASELINE_RUN and source_run.get("head_sha") == BASELINE_COMMIT,
            "baseline_artifact_not_verified")
    size = artifact.get("size_in_bytes")
    require(isinstance(size, int) and 0 < size <= MAX_ARCHIVE_BYTES, "baseline_artifact_size")
    data = signed_download(opener, token)
    require(sha256(data) == BASELINE_ARCHIVE_SHA256, "baseline_archive_sha256_mismatch")
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        members = checked_members(archive)
        require(JAR_PATH in members and members[JAR_PATH].file_size <= MAX_JAR_BYTES, "baseline_jar_missing_or_large")
        baseline = archive.read(members[JAR_PATH])
        require(sha256(baseline) == BASELINE_JAR_SHA256, "baseline_jar_sha256_mismatch")
        provenance["baseline_jar_sha256"] = sha256(baseline)
        verify_results(archive, members, baseline)
        compare_jars(baseline, current, provenance)
        files, copied_bytes = copy_evidence(archive, members, evidence)
        provenance.update({"copied_files": files, "copied_bytes": copied_bytes,
                           "baseline_gates": {"core": "passed", "custom_screens": "passed_safe_fallback",
                                              "overlay": "passed"}, "reused": True})


def main() -> int:
    if (os.environ.get("GITHUB_ACTIONS") != "true"
            or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"
            or os.environ.get("GITHUB_REPOSITORY") != REPOSITORY):
        raise SystemExit("Evidence reuse is restricted to this repository's free GitHub-hosted Actions.")
    workspace_value = os.environ.get("GITHUB_WORKSPACE", "")
    output = os.environ.get("GITHUB_OUTPUT", "")
    commit = os.environ.get("GITHUB_SHA", "")
    if not workspace_value or not output or re.fullmatch(r"[0-9a-f]{40}", commit) is None:
        raise SystemExit("Required GitHub Actions paths or current commit are missing.")
    workspace = Path(workspace_value).resolve()
    evidence = workspace / "evidence"
    if Path.cwd().resolve() != workspace or evidence.is_symlink():
        raise SystemExit("Evidence reuse must run from the isolated repository workspace.")
    evidence.mkdir(exist_ok=True)
    report = evidence / "reuse-provenance.json"
    if report.is_symlink():
        raise SystemExit("Refusing a symlinked reuse provenance file.")
    provenance = {
        "reused": False,
        "baseline_commit": BASELINE_COMMIT,
        "baseline_run": RUN_URL,
        "baseline_artifact": ARTIFACT_URL,
        "baseline_artifact_zip_sha256": BASELINE_ARCHIVE_SHA256,
        "baseline_jar_sha256": None,
        "current_commit": commit,
        "current_jar_sha256": None,
        "changed_entries": [],
        "baseline_root": f"reused/{BASELINE_RUN}/evidence",
        "allowed_changed_entries": "Only FlowSettingsScreen.class and its nested class files",
        "requires_current_settings_visual_check": True,
        "runtime_evidence_newly_captured": False,
        "scope": "Network, custom-screen and overlay evidence reused from the original pinned run, not new captures for the current commit. All non-settings playable JAR entry bytes must be identical. Settings rendering requires a fresh visual scenario; full-pack parity is not claimed.",
    }
    try:
        verify_and_copy(workspace, evidence, provenance)
    except ReuseUnavailable as failure:
        provenance["reason"] = str(failure)
    except Exception as failure:
        # Exception text may contain a signed download URL. Retain only its type.
        provenance["reason"] = "verification_error_" + type(failure).__name__
    report.write_text(json.dumps(provenance, indent=2) + "\n", encoding="utf-8")
    with Path(output).open("a", encoding="utf-8") as command_file:
        command_file.write("reuse=" + str(provenance["reused"]).lower() + "\n")
    if provenance["reused"]:
        print("Pinned runtime evidence retained under its original run; fresh settings visual check required.")
    else:
        print("Runtime evidence reuse was not verified; full runtime tests are required. Reason: " + provenance["reason"])
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
