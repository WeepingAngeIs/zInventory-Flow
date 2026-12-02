#!/usr/bin/env python3
"""Compare hosted observations and index original captures without granting removal.

This report does not convert matching no-ops into feature parity. Both launches
must finish, prove the expected physical JAR origins, and preserve protected
slots and stack totals. A completed comparison may still expose intentional
feature losses. No game, build, or download is performed by this script.
"""

from __future__ import annotations

import argparse
import hashlib
import html
import json
import os
from pathlib import Path
import struct
import sys


REPOSITORY = "WeepingAngeIs/zInventory-Flow"
BRANCH = "inventory-flow/client-prototype-20261130"
CANDIDATE_COMMIT = "85d3375bb2c185adb1232de58324a74dbf7ba066"
CANDIDATE_SHA256 = "ba4f4457ffe9fac527bbb4af701278334546889b65bc737da31023025749dbd3"
CANDIDATE_JAR = "inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar"
REUSABLE_CANDIDATE_RUN = "46817007341"
REUSABLE_CANDIDATE_COMMIT = "aab2163ac18334ac9445c565c059b75c6fac90cd"
REUSABLE_CANDIDATE_ARTIFACT = "15572474734"
REUSABLE_CANDIDATE_ZIP_SHA256 = "174353d0f12a5a423bcdca92f1ee8b7b73dfd088516cc011df51e94134906fa7"
LEGACY_IDS = {"mousetweaks", "mousetweaks_x_accessories_fix", "invmove", "invmove_compat"}
NATIVE_IDS = {"accessories", "anyastorage", "owo", "accessories_compat_layer", "cloth_config"}
EXPECTED_SCENARIOS = (
    "inventory-movement-default",
    "inventory-movement-enabled",
    "inventory-left-drag-gather",
    "inventory-right-drag-distribute",
    "inventory-middle-click-sort",
    "inventory-search-typing",
    "chest-wheel-down",
    "chest-wheel-up",
    "chest-shift-left-drag",
    "chest-middle-click-sort",
    "chest-movement-enabled",
    "accessories-experimental-left-drag-gather",
    "accessories-experimental-right-drag-distribute",
    "accessories-experimental-wheel-down",
    "accessories-experimental-middle-click",
    "accessories-experimental-movement-enabled",
    "accessories-original-left-drag-gather",
    "accessories-original-wheel-down",
    "accessories-original-movement-enabled",
    "storage-middle-click-favorite",
    "storage-wheel-navigation",
    "storage-search-typing",
    "storage-movement-enabled",
)
PRIOR_EVIDENCE = (
    {
        "run": f"https://github.com/{REPOSITORY}/actions/runs/46524399019",
        "commit": "4c2311789c306a6e1a8dff50a1f53d99d3253681",
        "scope": "Earlier development-source runtime and headless evidence: ordinary inventory "
                 "tests against a separate vanilla dedicated server, delayed loopback, native "
                 "optional screens, and focused overlay checks.",
        "reuse": "Referenced without rerunning. These are not observations from the new packaged A/B launches.",
        "screenshots": "22 original in-game PNGs in the earlier artifact; headless Java checks have no screenshot.",
    },
    {
        "run": f"https://github.com/{REPOSITORY}/actions/runs/46526610693",
        "commit": CANDIDATE_COMMIT,
        "artifact": f"https://github.com/{REPOSITORY}/actions/runs/46526610693/artifacts/15430147188",
        "scope": "Source of the exact packaged candidate. Its evidence bundle carries forward the "
                 "earlier runtime results and adds four settings-only visual captures.",
        "reuse": "Referenced without rebuilding the product or repeating completed jobs.",
        "screenshots": "26 retained original PNGs; four earlier blurred settings images are superseded. "
                       "The separate settings visual run is not evidence for the headless tests.",
    },
)
PRIOR_FAILED_ATTEMPTS = (
    {
        "run": f"https://github.com/{REPOSITORY}/actions/runs/46812104777",
        "commit": "30610df40501b3a66443cbc034af1f2449e926f5",
        "artifact": f"https://github.com/{REPOSITORY}/actions/runs/46812104777/artifacts/15573112574",
        "status": "startup_failed_before_world",
        "scope": "Both clients reached exact-mod loading, but the generated options file omitted its data version. "
                 "OptionsKeyLwjgl3Fix attempted to parse key.keyboard.d as a number and failed before a world or scenarios ran.",
        "completed_scenarios": 0, "screenshot": None,
        "screenshots": "No screenshot: neither launch produced an in-game capture before the startup failure.",
        "not_reused_as_passing_evidence": True,
    },
)
PRIOR_PARTIAL_ATTEMPTS = (
    {
        "run": f"https://github.com/{REPOSITORY}/actions/runs/{REUSABLE_CANDIDATE_RUN}",
        "commit": REUSABLE_CANDIDATE_COMMIT,
        "artifact": f"https://github.com/{REPOSITORY}/actions/runs/{REUSABLE_CANDIDATE_RUN}/artifacts/{REUSABLE_CANDIDATE_ARTIFACT}",
        "artifact_zip_sha256": REUSABLE_CANDIDATE_ZIP_SHA256,
        "status": "candidate_completed_legacy_readiness_failed",
        "candidate_completed_scenarios": 23, "candidate_original_pngs": 26,
        "legacy_completed_scenarios": 0, "legacy_failure_pngs": 1,
        "scope": "The exact packaged candidate completed all 23 observations with 26 original PNGs. "
                 "The legacy client hit a loading-to-pause readiness race before its first measured scenario and produced one failure PNG.",
        "reuse_scope": "Only the validated candidate files can be reused. The legacy failure image is diagnostic, not a completed legacy scenario.",
    },
)
LIMITATIONS = (
    "This is a bounded disposable fixture, not the complete Unyielding pack or the current personal profile.",
    "The clients use a NeoForge ModDevGradle launch with a separate diagnostic driver. "
    "The product and control mods are external packaged JARs; this is not a production-launcher certification.",
    "Candidate and legacy clients launch separately. Their synthetic worlds and native screens "
    "do not replace a full-pack dedicated-server comparison.",
    "Inputs are automated X11 keyboard/mouse events in the hosted display, exercising the real game's "
    "input path. They are not manual player sessions or simulated inventory-model results.",
    "Earlier dedicated-server, latency/resynchronization, overlay, and headless results are referenced "
    "with their own commits and runs; their scope is not attributed to these new launches.",
    "Inventory Flow intentionally cedes Accessories and Anya Storage custom screens to their native "
    "menus. A native action observed in both clients does not establish Inventory Flow support for that screen.",
    "The four legacy input mods do not establish the pack's SophisticatedCore middle-click sort. "
    "Anya Storage middle-click favorite is a separate native action.",
    "Function observed in both launches means the recorded action criterion occurred in both. "
    "Consult the raw outcome metrics for behavior differences; it is not blanket or full-pack parity.",
    "Screenshots show rendered visual state. Authoritative snapshots and observations provide the "
    "item, movement, and safety evidence; an image alone cannot prove conservation or network behavior.",
    "No installation, pack cutover, merge, release, or removal clearance is performed or granted.",
)


def write_json(path: Path, value: object) -> None:
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def read_json(path: Path, issues: list[str], label: str) -> dict:
    if not path.is_file():
        issues.append(label + ": result file missing")
        return {}
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeError, json.JSONDecodeError):
        issues.append(label + ": result file unreadable or invalid JSON")
        return {}
    if not isinstance(value, dict):
        issues.append(label + ": result must be a JSON object")
        return {}
    return value


def run_url(value: object) -> str:
    text = str(value or "")
    if text.isdecimal():
        return f"https://github.com/{REPOSITORY}/actions/runs/{text}"
    return text


def check(condition: bool, issues: list[str], message: str) -> None:
    if not condition:
        issues.append(message)


def native_scope(scenario_id: str) -> str:
    if scenario_id.startswith("accessories-"):
        return "Native Accessories screen; Inventory Flow deliberately disables its own input automation here"
    if scenario_id.startswith("storage-"):
        return "Native Anya Storage screen and protocol; Inventory Flow deliberately disables its own input automation here"
    if scenario_id == "inventory-movement-default":
        return "Default configuration observation: Inventory Flow movement starts disabled"
    return "Ordinary supported screen; positive movement follows the in-game settings entry point"


def classify(candidate: dict, legacy: dict) -> tuple[str, str]:
    a, b = candidate.get("outcome", {}), legacy.get("outcome", {})
    if not isinstance(a, dict) or not isinstance(b, dict):
        return "incomplete", "Outcome object is missing"
    if "guard_observed" in a or "guard_observed" in b:
        key = "guard_observed"
        labels = {
            (True, True): ("guard_observed_in_both", "Typing/input guard observed in both"),
            (False, True): ("candidate_guard_failure", "Legacy guard observed; candidate guard failed"),
            (True, False): ("candidate_guard_only", "Candidate guard observed; legacy guard failed"),
            (False, False): ("guard_failed_in_both", "Guard failed in both launches"),
        }
    else:
        key = "function_observed"
        labels = {
            (True, True): ("function_observed_in_both", "Function observed in both; compare raw metrics"),
            (False, True): ("legacy_function_absent_in_candidate", "Legacy function observed but absent in candidate"),
            (True, False): ("candidate_function_only", "Function observed only in candidate"),
            (False, False): ("neither_observed", "Neither launch demonstrated this function"),
        }
    if not isinstance(a.get(key), bool) or not isinstance(b.get(key), bool):
        return "incomplete", "Concrete paired observation is missing"
    return labels[(a[key], b[key])]


def relative_file(root: Path, reference: object) -> Path | None:
    if not isinstance(reference, str) or not reference or "\x00" in reference:
        return None
    path = Path(reference)
    if not path.is_absolute():
        path = root / path
    resolved = path.resolve()
    if not resolved.is_relative_to(root) or not resolved.is_file():
        return None
    # No indirect outside file, even if a link happens to point into this tree.
    if any(part.is_symlink() for part in (path, *path.parents) if part.is_relative_to(root)):
        return None
    return resolved


def capture_reference(value: object) -> object:
    if isinstance(value, dict):
        return value.get("file", value.get("path"))
    return value


def validate_candidate_reuse(root: Path, issues: list[str], current_run: str, current_commit: str) -> dict:
    path = root / "candidate-reuse.json"
    if not path.exists():
        return {}
    issue_count = len(issues)
    manifest = read_json(path, issues, "candidate reuse")
    check(manifest.get("status") == "reused", issues, "candidate reuse: source was not verified and copied")
    check(run_url(manifest.get("source_run")) == run_url(REUSABLE_CANDIDATE_RUN)
          and manifest.get("source_commit") == REUSABLE_CANDIDATE_COMMIT
          and str(manifest.get("source_artifact_id")) == REUSABLE_CANDIDATE_ARTIFACT
          and manifest.get("source_artifact_zip_sha256") == REUSABLE_CANDIDATE_ZIP_SHA256,
          issues, "candidate reuse: source run, commit or pinned artifact differs")
    check(run_url(manifest.get("current_run")) == current_run and manifest.get("current_commit") == current_commit,
          issues, "candidate reuse: comparison assembly identity differs")
    equivalence = manifest.get("criteria_equivalence", {})
    check(isinstance(equivalence, dict) and equivalence.get("status") == "verified",
          issues, "candidate reuse: unchanged fixture/actions/criteria were not verified")
    copied = manifest.get("copied_files", [])
    if not isinstance(copied, list):
        copied = []
    check(bool(copied), issues, "candidate reuse: copied-file inventory is empty")
    names = set()
    for entry in copied:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            issues.append("candidate reuse: malformed copied-file record")
            continue
        name = entry["path"]
        relative = Path(name)
        valid_path = (not relative.is_absolute() and "\\" not in name and relative.parts
                      and relative.parts[0] == "candidate" and all(part not in (".", "..") for part in relative.parts))
        check(bool(valid_path) and name not in names, issues, "candidate reuse: unsafe or duplicate copied path")
        names.add(name)
        file = relative_file(root, name) if valid_path else None
        if file is None:
            issues.append("candidate reuse: original copied file is missing: " + name)
            continue
        data = file.read_bytes()
        check(len(data) == entry.get("size") and hashlib.sha256(data).hexdigest() == entry.get("sha256"),
              issues, "candidate reuse: original copied bytes differ: " + name)
    actual_names = {file.relative_to(root).as_posix() for file in (root / "candidate").rglob("*") if file.is_file()}
    check(names == actual_names and "candidate/result.json" in names, issues,
          "candidate reuse: copied inventory does not cover the complete original candidate tree")
    result = read_json(root / "candidate/result.json", issues, "candidate reuse source")
    check(result.get("status") == "completed_observations" and result.get("variant") == "candidate"
          and run_url(result.get("actual_run")) == run_url(REUSABLE_CANDIDATE_RUN)
          and result.get("commit") == REUSABLE_CANDIDATE_COMMIT,
          issues, "candidate reuse: original completed result identity differs")
    manifest["validated"] = len(issues) == issue_count
    return manifest


def verify_identity(variant: str, report: dict, fixture: dict, issues: list[str], reused: bool = False) -> dict:
    check(report.get("variant") == variant, issues, variant + ": variant identity missing or incorrect")
    check(report.get("status") == "completed_observations", issues, variant + ": observations did not complete")
    versions = report.get("runtime_versions", {})
    if not isinstance(versions, dict):
        versions = {}
    check(versions.get("minecraft") == "1.21.1" and versions.get("neoforge") == "21.1.249"
          and versions.get("java_major") == 21, issues, variant + ": actual runtime versions were not proven")
    cleanup = report.get("input_cleanup", [])
    if not isinstance(cleanup, list):
        cleanup = []
    check(bool(cleanup), issues, variant + ": close/change input-release observations are missing")
    for observation in cleanup:
        if isinstance(observation, dict) and "guard_observed" in observation:
            # These transition probes deliberately still hold the physical key.
            # Their guard checks gameplay-state release during close/focus loss.
            valid = (observation.get("guard_observed") is True and observation.get("movement_keys_released") is True
                     if variant == "candidate" else isinstance(observation.get("guard_observed"), bool)
                     and isinstance(observation.get("movement_keys_released"), bool))
        else:
            valid = (isinstance(observation, dict) and observation.get("movement_keys_released") is True
                     and observation.get("physical_w_released") is True)
        check(valid, issues, variant + ": held movement input was not released after a recorded close/change")
    check(any(isinstance(observation, dict) and observation.get("check") == "after_final_close"
              and observation.get("movement_keys_released") is True
              and observation.get("physical_w_released") is True for observation in cleanup),
          issues, variant + ": final input release was not proven")
    for transition in ("physical_focus_loss_while_W_held", "physical_inventory_close_while_W_held"):
        check(any(isinstance(observation, dict) and observation.get("check") == transition for observation in cleanup),
              issues, variant + ": held-input transition observation is missing: " + transition)
    loaded = report.get("loaded_mods", [])
    if not isinstance(loaded, list):
        loaded = []
    mods = {entry.get("id"): entry for entry in loaded if isinstance(entry, dict)}
    check(len(mods) == len(loaded), issues, variant + ": loaded mod IDs missing or duplicated")
    expected_input = {"inventoryflow"} if variant == "candidate" else LEGACY_IDS
    forbidden = LEGACY_IDS if variant == "candidate" else {"inventoryflow"}
    check(expected_input <= mods.keys(), issues, variant + ": expected input controller is not loaded")
    check(not forbidden.intersection(mods), issues, variant + ": candidate and legacy controllers are mixed")
    check(NATIVE_IDS <= mods.keys(), issues, variant + ": required native dependency is not loaded")
    pins = {entry.get("mod_id"): entry for entry in fixture.get("fixtures", []) if isinstance(entry, dict)}
    origins = report.get("package_origins", {})
    if not isinstance(origins, dict):
        origins = {}
    identity = {}
    for mod_id in sorted(expected_input | NATIVE_IDS):
        record, pin = mods.get(mod_id, {}), pins.get(mod_id, {})
        origin = origins.get(mod_id, {})
        if not isinstance(origin, dict):
            origin = {}
        actual_hash = origin.get("sha256", record.get("sha256"))
        actual_path = origin.get("source_path", record.get("source_path"))
        check(bool(pin), issues, variant + ": missing verified pin for " + mod_id)
        check(record.get("version") == pin.get("version") and bool(pin.get("version")),
              issues, variant + ": loaded version differs from fixture for " + mod_id)
        check(actual_hash == pin.get("sha256") and bool(pin.get("sha256")),
              issues, variant + ": loaded physical JAR hash differs from fixture for " + mod_id)
        expected_file = (Path(os.environ["GITHUB_WORKSPACE"]) / "parity-harness"
                         / ("run-" + variant) / "mods" / str(pin.get("filename", ""))).resolve()
        path_matches = isinstance(actual_path, str) and Path(actual_path).resolve() == expected_file
        if reused and isinstance(actual_path, str):
            # The original source run owns this physical path. Do not relabel it
            # as a path observed on the current assembly runner.
            original = Path(actual_path)
            path_matches = (original.is_absolute() and ".." not in original.parts
                            and original.parts[-4:] == ("parity-harness", "run-candidate", "mods", str(pin.get("filename", ""))))
        check(path_matches, issues, variant + ": loaded physical JAR path differs from fixture for " + mod_id)
        check(origin.get("module_matches") is True, issues,
              variant + ": production-class module ownership was not proven for " + mod_id)
        check(bool(origin.get("loaded_class_code_source")), issues,
              variant + ": production-class CodeSource was not recorded for " + mod_id)
        identity[mod_id] = {"version": record.get("version"), "sha256": actual_hash,
                            "source_path": actual_path, "module_name": origin.get("module_name", record.get("module_name")),
                            "module_matches": origin.get("module_matches"),
                            "loaded_class_code_source": origin.get("loaded_class_code_source")}
    if variant == "candidate":
        packaged = report.get("packaged_candidate", {})
        check(isinstance(packaged, dict), issues, "candidate: packaged identity object is missing")
        if isinstance(packaged, dict):
            check(packaged.get("sha256") == CANDIDATE_SHA256, issues, "candidate: exact packaged SHA-256 was not proven")
            check(packaged.get("loaded_from_mods") is True, issues, "candidate: external mods-folder loading was not proven")
            check(packaged.get("candidate_commit") == CANDIDATE_COMMIT, issues, "candidate: source artifact commit differs")
            check(str(packaged.get("candidate_build_run")) == "46526610693", issues, "candidate: source artifact run differs")
    return identity


def index_scenarios(variant: str, report: dict, root: Path, issues: list[str],
                    capture_records: dict[str, dict], actual_run: str, harness_commit: str) -> dict:
    rows = report.get("scenario_results", [])
    if not isinstance(rows, list):
        rows = []
    indexed = {}
    for row in rows:
        if not isinstance(row, dict) or not isinstance(row.get("id"), str):
            issues.append(variant + ": malformed scenario result")
            continue
        scenario_id = row["id"]
        if scenario_id in indexed:
            issues.append(variant + ": duplicate scenario " + scenario_id)
            continue
        indexed[scenario_id] = row
        prefix = variant + "/" + scenario_id + ": "
        check(row.get("input_method") == "physical_x11", issues, prefix + "physical input entry point was not recorded")
        check(bool(row.get("screen_class")), issues, prefix + "actual screen class was not recorded")
        check(row.get("conservation_passed") is True, issues, prefix + "item/component conservation was not proven")
        check(row.get("protected_unchanged") is True, issues, prefix + "protected-slot preservation was not proven")
        if "-movement-" in scenario_id or scenario_id.endswith("-typing"):
            outcome = row.get("outcome", {})
            if not isinstance(outcome, dict):
                outcome = {}
            for flag in ("physical_w_observed", "physical_w_released", "movement_keys_released"):
                check(outcome.get(flag) is True, issues, prefix + flag + " was not proven")
        check(run_url(row.get("actual_run")) == actual_run, issues, prefix + "capture/test run identity differs")
        check(row.get("commit") == harness_commit, issues, prefix + "test harness commit identity differs")
        for key in ("before", "after"):
            reference = row.get(key)
            if isinstance(reference, dict):
                reference = reference.get("file", reference.get("path"))
            check(relative_file(root, reference) is not None, issues, prefix + key + " authoritative snapshot is missing")
        captures = row.get("captures", [])
        if not isinstance(captures, list):
            captures = []
        check(bool(captures), issues, prefix + "original visual capture is missing")
        for reference in captures:
            path = relative_file(root, capture_reference(reference))
            if path is None or path.suffix.lower() != ".png":
                issues.append(prefix + "capture file is missing or outside the evidence artifact")
                continue
            relative = path.relative_to(root).as_posix()
            if relative in capture_records:
                issues.append(prefix + "capture reused across different scenario records")
                continue
            data = path.read_bytes()
            if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
                issues.append(prefix + "capture is not an original PNG")
                continue
            width, height = struct.unpack(">II", data[16:24])
            capture_records[relative] = {
                "file": relative, "scenario": scenario_id, "variant": variant,
                "screen_class": row.get("screen_class"), "action": row.get("action"),
                "scope": native_scope(scenario_id), "actual_run": run_url(row.get("actual_run")),
                "harness_commit": str(row.get("commit") or "unrecorded"),
                "candidate_commit": CANDIDATE_COMMIT if variant == "candidate" else None,
                "candidate_sha256": CANDIDATE_SHA256 if variant == "candidate" else None,
                "sha256": hashlib.sha256(data).hexdigest(), "pixels": [width, height],
                "capture": "Original in-game framebuffer capture; unchanged",
                "interpretation": "Rendered state only; read the paired authoritative snapshots and raw outcomes.",
            }
    for scenario_id in EXPECTED_SCENARIOS:
        check(scenario_id in indexed, issues, variant + ": missing planned scenario " + scenario_id)
    return indexed


def index_supplemental(variant: str, report: dict, root: Path, issues: list[str],
                       capture_records: dict[str, dict], actual_run: str, harness_commit: str,
                       external: bool = False) -> None:
    values = report.get("supplemental_captures", [])
    if not isinstance(values, list):
        issues.append(variant + ": supplemental captures must be a list")
        values = []
    values = [dict(value, evidence_kind="failure" if external else "setup")
              for value in values if isinstance(value, dict)]
    if isinstance(report.get("failure_screenshot"), str):
        values.append({"file": report["failure_screenshot"], "scenario": report.get("failed_stage", "startup failure"),
                       "screen_class": report.get("screen"), "run": report.get("actual_run"),
                       "commit": report.get("commit"), "evidence_kind": "failure",
                       "scope": "Failure diagnostic from the actual incomplete launch; not proof of a passed scenario"})
    for value in values:
        prefix = variant + ": supplemental capture: "
        path = relative_file(root, value.get("file"))
        if path is None or path.suffix.lower() != ".png":
            issues.append(prefix + "original file is missing or outside the evidence artifact")
            continue
        relative = path.relative_to(root).as_posix()
        check(run_url(value.get("actual_run", value.get("run"))) == actual_run,
              issues, prefix + "actual run identity differs")
        check(value.get("commit") == harness_commit, issues, prefix + "harness commit differs")
        check(bool(value.get("scenario")) and bool(value.get("scope")), issues, prefix + "scenario or scope is missing")
        if relative in capture_records:
            issues.append(prefix + "file is attributed to multiple observations")
            continue
        data = path.read_bytes()
        if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
            issues.append(prefix + "original file is not a PNG")
            continue
        width, height = struct.unpack(">II", data[16:24])
        digest = hashlib.sha256(data).hexdigest()
        if external:
            check(value.get("sha256") == digest and value.get("pixels") == [width, height],
                  issues, prefix + "external original capture hash or dimensions differ")
            check(value.get("original_unedited") is True, issues, prefix + "external original-capture status is missing")
        capture_records[relative] = {
            "file": relative, "scenario": str(value.get("scenario", "unidentified")), "variant": variant,
            "screen_class": value.get("screen_class"), "action": None,
            "scope": value.get("scope"), "actual_run": run_url(value.get("actual_run", value.get("run"))),
            "harness_commit": str(value.get("commit") or "unrecorded"),
            "candidate_commit": CANDIDATE_COMMIT if variant == "candidate" and not external else None,
            "candidate_sha256": CANDIDATE_SHA256 if variant == "candidate" and not external else None,
            "intended_candidate": {"commit": CANDIDATE_COMMIT, "sha256": CANDIDATE_SHA256}
                                  if variant == "candidate" and external else None,
            "sha256": digest, "pixels": [width, height],
            "capture": "Original visible Minecraft X11 window capture; unchanged" if external
                       else "Original in-game framebuffer capture; unchanged",
            "source": value.get("source") if external else "Minecraft framebuffer",
            "evidence_kind": value["evidence_kind"],
            "interpretation": "External failure diagnostic only; may show loading, an error or title screen. "
                              "It proves no completed scenario or loaded-package identity." if external else
                              "Supplemental " + value["evidence_kind"] + " evidence only; not a paired action result or headless-test proof.",
        }


def index_external(variant: str, root: Path, issues: list[str], capture_records: dict[str, dict],
                   actual_run: str, harness_commit: str) -> dict:
    path = root / variant / "external-diagnostics.json"
    if not path.exists():
        return {}
    report = read_json(path, issues, variant + " external launcher")
    check(report.get("variant") == variant and run_url(report.get("actual_run")) == actual_run
          and report.get("commit") == harness_commit, issues, variant + ": external diagnostic identity differs")
    check(report.get("status") == "external_launch_failure" and report.get("driver_result_modified") is False
          and report.get("scenario_pass_claimed") is False, issues, variant + ": external diagnostic scope is invalid")
    # A completed driver result remains intact, but forced/failed process exit
    # cannot be converted into successful launch completion by this indexer.
    issues.append(variant + ": external launcher failure: " + str(report.get("reason", "unspecified")))
    captures = report.get("captures", [])
    if not isinstance(captures, list):
        issues.append(variant + ": external diagnostic captures must be a list")
        captures = []
    index_supplemental(variant, {"supplemental_captures": captures}, root, issues,
                       capture_records, actual_run, harness_commit, external=True)
    return report


def outcome_text(row: dict | None) -> str:
    if not row:
        return "Missing"
    return json.dumps(row.get("outcome", {}), sort_keys=True, ensure_ascii=False)


def md_cell(value: object) -> str:
    return str(value).replace("|", "\\|").replace("\n", " ")


def write_reports(root: Path, summary: dict) -> None:
    write_json(root / "parity-summary.json", summary)
    sources = summary["variant_sources"]

    def source_markdown(variant: str) -> str:
        source = sources[variant]
        return (("Reused" if source["reused"] else "Fresh") + " [run "
                + source["actual_run"].rsplit("/", 1)[-1] + "](" + source["actual_run"]
                + "), harness `" + source["harness_commit"] + "`")

    lines = ["# Inventory Flow packaged candidate and legacy observations", "",
             "**" + summary["status"] + ". No four-mod removal clearance.**", "",
             "The exact existing candidate and the four legacy controllers were scheduled in separate "
             "native Minecraft client launches. Only the disposable test driver is compiled from source. "
             "The table records observed action criteria; a matching no-op is never counted as feature parity.", "",
             "## Exact identities", "", "| Item | Identity |", "| --- | --- |",
             "| Candidate | `" + CANDIDATE_JAR + "` |",
             "| Candidate source commit | `" + CANDIDATE_COMMIT + "` |",
             "| Candidate SHA-256 | `" + CANDIDATE_SHA256 + "` |",
             "| Candidate build | [46526610693](" + PRIOR_EVIDENCE[1]["run"] + ") |",
             "| Comparison assembly commit | `" + summary["harness_commit"] + "` |",
             "| Comparison assembly run | [" + summary["actions_run"].rsplit("/", 1)[-1] + "](" + summary["actions_run"] + ") |",
             "| Candidate observations | " + source_markdown("candidate") + " |",
             "| Legacy observations | " + source_markdown("legacy") + " |",
             "| Target runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21 |",
             "| Observed candidate runtime | " + md_cell(json.dumps(summary["actual_runtime_versions"]["candidate"], sort_keys=True)) + " |",
             "| Observed legacy runtime | " + md_cell(json.dumps(summary["actual_runtime_versions"]["legacy"], sort_keys=True)) + " |", "",
             "[Machine-readable comparison](parity-summary.json) · [Original capture gallery](index.html) · "
             "[Fixture provenance](fixture-provenance.json)", "",
             "## Observed behavior", "",
             "| Scenario | Candidate — " + source_markdown("candidate") + " | Four legacy mods — "
             + source_markdown("legacy") + " | Comparison | Scope |",
             "| --- | --- | --- | --- | --- |"]
    for pair in summary["comparisons"]:
        lines.append("| " + " | ".join(md_cell(value) for value in (
            pair["id"], outcome_text(pair.get("candidate")), outcome_text(pair.get("legacy")),
            pair["description"], pair["scope"])) + " |")
    lines += ["", "## Supplemental input safety observations", "",
              "These are real focus/close setup-transition observations from the identified variant runs, "
              "separate from the 23 paired feature scenarios.", "",
              "| Variant | Check | Observed values |", "| --- | --- | --- |"]
    for variant, checks in summary["supplemental_input_safety"].items():
        for observation in checks:
            if isinstance(observation, dict) and ("guard_observed" in observation or observation.get("check") == "after_final_close"):
                lines.append("| " + md_cell(variant) + " | " + md_cell(observation.get("check")) + " | "
                             + md_cell(json.dumps(observation, sort_keys=True)) + " |")
    lines += ["", "## Evidence integrity", ""]
    if summary["integrity_issues"]:
        lines += ["- " + issue for issue in summary["integrity_issues"]]
    else:
        lines += ["Both scheduled launches completed the planned observations, loaded the expected packaged "
                  "controllers and native dependencies, and supplied their recorded safety checks and original captures."]
    if any(summary["external_launch_diagnostics"].values()):
        lines += ["", "## External launch diagnostics", "",
                  "These are failure-only observations from the launcher. They do not replace driver results or prove a passed scenario.", ""]
        for variant, diagnostic in summary["external_launch_diagnostics"].items():
            if diagnostic:
                lines += ["- [" + variant + " diagnostic](" + variant + "/external-diagnostics.json): "
                          + str(diagnostic.get("reason", "unspecified")) + "; "
                          + str(diagnostic.get("capture_status", "capture status unavailable")) + ". "
                          + str(diagnostic.get("no_screenshot_explanation", "Original window capture is indexed separately as failure evidence."))]
    if summary["candidate_reuse"]:
        lines += ["", "## Candidate evidence reuse", "",
                  "[Candidate reuse manifest](candidate-reuse.json) records the pinned source artifact, "
                  "criteria-equivalence proof and every copied file hash. Original candidate results, snapshots, "
                  "captures, run IDs and harness commits are retained unchanged. The comparison assembly run "
                  "does not claim to have executed those candidate scenarios again.", "",
                  "Manifest validated: **" + str(summary["candidate_reuse"].get("validated") is True) + "**."]
    lines += ["", "## Limitations and scope", ""]
    lines += ["- " + text for text in summary["limitations"]]
    lines += ["", "## Earlier evidence reused by reference", ""]
    for prior in PRIOR_EVIDENCE:
        lines += ["- [Run " + prior["run"].rsplit("/", 1)[-1] + "](" + prior["run"] + "), commit `"
                  + prior["commit"] + "`: " + prior["scope"] + " " + prior["screenshots"] + " " + prior["reuse"]]
    lines += ["", "## Earlier failed attempt — not passing evidence", ""]
    for attempt in PRIOR_FAILED_ATTEMPTS:
        lines += ["- [Run " + attempt["run"].rsplit("/", 1)[-1] + "](" + attempt["run"] + "), commit `"
                  + attempt["commit"] + "`, [artifact 15573112574](" + attempt["artifact"] + "): "
                  + attempt["scope"] + " Zero completed scenarios. " + attempt["screenshots"]]
    lines += ["", "## Earlier partial attempt and candidate reuse source", ""]
    for attempt in PRIOR_PARTIAL_ATTEMPTS:
        lines += ["- [Run " + attempt["run"].rsplit("/", 1)[-1] + "](" + attempt["run"] + "), commit `"
                  + attempt["commit"] + "`, [artifact " + REUSABLE_CANDIDATE_ARTIFACT + "](" + attempt["artifact"] + "): "
                  + attempt["scope"] + " " + attempt["reuse_scope"]]
    lines += ["", "No headless tests are newly executed by this comparison. Historical headless results have "
              "logs/results and no screenshot. New PNGs belong only to the scenarios and actual run identified in the index.", "",
              "## Files", "", "- [Candidate observations](candidate/result.json)",
              "- [Exact tested candidate JAR](jar/" + CANDIDATE_JAR + ")",
              "- [Legacy observations](legacy/result.json)",
              "- [Candidate launch log](candidate/launch.log)",
              "- [Legacy launch log](legacy/launch.log)",
              "- [Original capture hashes](SHA256SUMS.txt)", ""]
    (root / "PARITY_REPORT.md").write_text("\n".join(lines), encoding="utf-8")

    escape = html.escape

    def source_html(variant: str) -> str:
        source = sources[variant]
        return (("Reused" if source["reused"] else "Fresh") + ' <a href="'
                + escape(source["actual_run"], quote=True) + '">run '
                + escape(source["actual_run"].rsplit("/", 1)[-1]) + '</a><br>harness <code>'
                + escape(source["harness_commit"]) + '</code>')

    page = ['<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width">',
            '<title>Inventory Flow packaged parity evidence</title>',
            '<style>body{background:#151923;color:#edf0f6;font:16px/1.5 system-ui;max-width:1180px;margin:28px auto;padding:0 20px}'
            'a{color:#b8b6ff}code,small,td{overflow-wrap:anywhere}table{border-collapse:collapse;width:100%}'
            'td,th{padding:8px;text-align:left;border-bottom:1px solid #465069}figure{margin:24px 0;padding:16px;background:#242b3c}'
            'img{display:block;width:100%;height:auto}figcaption{margin-top:12px}small{color:#c3cbdf}</style>',
            '<h1>Inventory Flow — packaged candidate / legacy evidence</h1>',
            '<p><strong>' + escape(summary["status"]) + '. No four-mod removal clearance.</strong></p>',
            '<p><a href="' + escape(summary["actions_run"], quote=True) + '">Comparison assembly run</a> · assembly commit <code>'
            + escape(summary["harness_commit"]) + '</code></p>',
            '<p>Exact candidate <code>' + CANDIDATE_JAR + '</code><br>Source commit <code>' + CANDIDATE_COMMIT
            + '</code><br>SHA-256 <code>' + CANDIDATE_SHA256 + '</code></p>',
            '<p><a href="PARITY_REPORT.md">Detailed report</a> · <a href="parity-summary.json">Machine-readable comparison</a> · '
            '<a href="fixture-provenance.json">Dependency identities</a> · <a href="SHA256SUMS.txt">Original capture hashes</a> · '
            '<a href="jar/' + CANDIDATE_JAR + '">Exact tested candidate JAR</a></p>',
            '<p>Candidate observations: ' + source_html("candidate") + '</p><p>Legacy observations: '
            + source_html("legacy") + '</p>',
            '<h2>Observed behavior</h2><table><tr><th>Scenario</th><th>Candidate evidence</th><th>Legacy evidence</th><th>Comparison</th><th>Scope</th></tr>']
    for pair in summary["comparisons"]:
        page += ['<tr><td>' + escape(pair["id"]) + '</td><td>' + source_html("candidate")
                 + '</td><td>' + source_html("legacy") + '</td><td>' + escape(pair["description"])
                 + '</td><td>' + escape(pair["scope"]) + '</td></tr>']
    page += ['</table><h2>Integrity and limitations</h2><ul>']
    page += ['<li>' + escape(text) + '</li>' for text in summary["integrity_issues"] + summary["limitations"]]
    page += ['</ul><h2>Original game and diagnostic captures</h2>',
             '<p>All captures below retain their original bytes. Scenario captures accompany the action observations '
             'and authoritative snapshots. External window diagnostics identify failure scope and prove no scenario. '
             'No headless test is represented by a screenshot.</p>']
    for shot in summary["original_captures"]:
        pair = next((item for item in summary["comparisons"] if item["id"] == shot["scenario"]), {})
        controller_identities = ", ".join(mod_id + " " + str(identity["sha256"])
                                         for mod_id, identity in summary["loaded_package_identities"].get(shot["variant"], {}).items()
                                         if mod_id in LEGACY_IDS | {"inventoryflow"} and identity.get("sha256"))
        page += ['<figure><a href="' + escape(shot["file"], quote=True) + '"><img loading="lazy" src="'
                 + escape(shot["file"], quote=True) + '" alt="' + escape(shot["variant"] + " — " + shot["scenario"], quote=True)
                 + '"></a><figcaption><strong>' + escape(shot["variant"] + " — " + shot["scenario"])
                 + '</strong><br>' + ("Reused original capture; source run and commit retained" if shot.get("reused")
                                      else "Fresh capture from this comparison assembly run")
                 + '<br>' + escape(str(shot["scope"])) + '<br>'
                 + escape(pair.get("description", "Supplemental " + shot.get("evidence_kind", "unpaired") + " evidence; not a paired comparison"))
                 + '<br>Actual screen <code>' + escape(str(shot["screen_class"] or "Not identified; external window diagnostic")) + '</code><br><a href="'
                 + escape(shot["actual_run"], quote=True) + '">Actual capture run</a> · harness commit <code>'
                 + escape(shot["harness_commit"]) + '</code><br>Controller JAR identities: '
                 + escape(controller_identities or "Not established by this launch diagnostic; expected fixture identities are recorded separately")
                 + '<br><small>' + escape(shot["interpretation"]) + '<br>Original PNG · '
                 + str(shot["pixels"][0]) + ' × ' + str(shot["pixels"][1]) + ' · SHA-256 '
                 + shot["sha256"] + '</small></figcaption></figure>']
    if not summary["original_captures"]:
        page += ['<p>No original in-game screenshot was produced by this attempt. Read the launch logs and incomplete-coverage findings.</p>']
    page += ['<h2>Earlier evidence retained without repeating its jobs</h2><ul>']
    for prior in PRIOR_EVIDENCE:
        page += ['<li><a href="' + escape(prior["run"], quote=True) + '">Run ' + prior["run"].rsplit("/", 1)[-1]
                 + '</a> · commit <code>' + prior["commit"] + '</code>: ' + escape(prior["scope"] + " " + prior["screenshots"])
                 + '</li>']
    page += ['</ul><h2>Earlier failed attempt — not passing evidence</h2><ul>']
    for attempt in PRIOR_FAILED_ATTEMPTS:
        page += ['<li><a href="' + escape(attempt["run"], quote=True) + '">Run ' + attempt["run"].rsplit("/", 1)[-1]
                 + '</a> · commit <code>' + attempt["commit"] + '</code> · <a href="'
                 + escape(attempt["artifact"], quote=True) + '">Artifact 15573112574</a>: '
                 + escape(attempt["scope"] + " Zero completed scenarios. " + attempt["screenshots"]) + '</li>']
    page += ['</ul><h2>Earlier partial attempt and candidate reuse source</h2><ul>']
    for attempt in PRIOR_PARTIAL_ATTEMPTS:
        page += ['<li><a href="' + escape(attempt["run"], quote=True) + '">Run ' + attempt["run"].rsplit("/", 1)[-1]
                 + '</a> · commit <code>' + attempt["commit"] + '</code> · <a href="'
                 + escape(attempt["artifact"], quote=True) + '">Artifact ' + REUSABLE_CANDIDATE_ARTIFACT + '</a>: '
                 + escape(attempt["scope"] + " " + attempt["reuse_scope"]) + '</li>']
    if summary["candidate_reuse"]:
        page += ['</ul><p><a href="candidate-reuse.json">Candidate reuse manifest, original-file hashes and criteria-equivalence proof</a>. '
                 'Original candidate observations and captures retain their source run and harness commit. '
                 'Manifest validated: <strong>' + str(summary["candidate_reuse"].get("validated") is True) + '</strong>.</p><ul>']
    page += ['</ul></html>']
    (root / "index.html").write_text("\n".join(page) + "\n", encoding="utf-8")
    checksums = [shot["sha256"] + "  " + shot["file"] for shot in summary["original_captures"]]
    if summary["candidate"].get("deliverable_verified") is True:
        checksums.insert(0, CANDIDATE_SHA256 + "  jar/" + CANDIDATE_JAR)
    (root / "SHA256SUMS.txt").write_text("\n".join(checksums) + ("\n" if checksums else ""), encoding="utf-8")


def main() -> int:
    if (os.environ.get("GITHUB_ACTIONS") != "true"
            or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"
            or os.environ.get("GITHUB_REPOSITORY") != REPOSITORY
            or os.environ.get("GITHUB_REF_NAME") != BRANCH):
        raise SystemExit("Parity reporting is restricted to the authorized branch on GitHub-hosted Actions.")
    parser = argparse.ArgumentParser()
    parser.add_argument("--evidence", default="parity-evidence")
    args = parser.parse_args()
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    root = Path(args.evidence).resolve()
    if root != workspace / "parity-evidence" or root.is_symlink():
        raise SystemExit("Unexpected parity evidence directory.")
    root.mkdir(parents=True, exist_ok=True)
    issues: list[str] = []
    fixture = read_json(root / "fixture-provenance.json", issues, "fixture")
    check(fixture.get("status") == "prepared", issues, "fixture: exact dependency preparation did not complete")
    check(fixture.get("candidate_commit") == CANDIDATE_COMMIT, issues, "fixture: exact candidate commit differs")
    check(fixture.get("candidate_rebuilt") is False, issues, "fixture: existing candidate was not reused unchanged")
    candidate_path = relative_file(root, "jar/" + CANDIDATE_JAR)
    candidate_data = candidate_path.read_bytes() if candidate_path is not None else b""
    deliverable_verified = (len(candidate_data) == 79242
                            and hashlib.sha256(candidate_data).hexdigest() == CANDIDATE_SHA256)
    check(deliverable_verified, issues, "artifact: exact packaged candidate deliverable is missing or differs")
    current_run = run_url(os.environ.get("GITHUB_RUN_ID"))
    harness_commit = os.environ.get("GITHUB_SHA", "")
    reuse = validate_candidate_reuse(root, issues, current_run, harness_commit)
    candidate_reused = reuse.get("validated") is True
    variant_sources = {
        "candidate": {"actual_run": run_url(REUSABLE_CANDIDATE_RUN) if candidate_reused else current_run,
                      "harness_commit": REUSABLE_CANDIDATE_COMMIT if candidate_reused else harness_commit,
                      "reused": candidate_reused},
        "legacy": {"actual_run": current_run, "harness_commit": harness_commit, "reused": False},
    }
    reports, indexed, identities, external = {}, {}, {}, {}
    capture_records: dict[str, dict] = {}
    for variant in ("candidate", "legacy"):
        report = read_json(root / variant / "result.json", issues, variant)
        reports[variant] = report
        source = variant_sources[variant]
        check(run_url(report.get("actual_run")) == source["actual_run"] and report.get("commit") == source["harness_commit"],
              issues, variant + ": original observation run/commit differs from validated source")
        identities[variant] = verify_identity(variant, report, fixture, issues, reused=source["reused"])
        indexed[variant] = index_scenarios(variant, report, root, issues, capture_records, source["actual_run"], source["harness_commit"])
        index_supplemental(variant, report, root, issues, capture_records, source["actual_run"], source["harness_commit"])
        external[variant] = index_external(variant, root, issues, capture_records, source["actual_run"], source["harness_commit"])
    for capture in capture_records.values():
        capture["reused"] = variant_sources[capture["variant"]]["reused"]
        capture["comparison_assembly_run"] = current_run
        capture["comparison_assembly_commit"] = harness_commit
    for mod_id in sorted(NATIVE_IDS):
        a, b = identities["candidate"].get(mod_id, {}), identities["legacy"].get(mod_id, {})
        check(bool(a.get("sha256")) and a.get("sha256") == b.get("sha256"), issues,
              "Native physical JAR differs between launches: " + mod_id)
    comparisons = []
    all_ids = list(EXPECTED_SCENARIOS) + sorted((indexed["candidate"].keys() | indexed["legacy"].keys()) - set(EXPECTED_SCENARIOS))
    for scenario_id in all_ids:
        candidate, legacy = indexed["candidate"].get(scenario_id), indexed["legacy"].get(scenario_id)
        classification, description = classify(candidate or {}, legacy or {})
        if (scenario_id == "inventory-movement-default"
                and classification == "legacy_function_absent_in_candidate"):
            classification = "default_configuration_difference"
            description = "Movement starts disabled in candidate; compare the enabled movement scenario"
        if classification == "incomplete":
            issues.append(scenario_id + ": incomplete paired function or guard observation")
        if classification in ("candidate_guard_failure", "candidate_guard_only", "guard_failed_in_both"):
            issues.append(scenario_id + ": input safety guard failed in at least one launch")
        candidate_function_required = (scenario_id.startswith(("inventory-", "chest-"))
                                       and scenario_id != "inventory-movement-default"
                                       and not scenario_id.endswith("-typing"))
        candidate_outcome = (candidate or {}).get("outcome", {})
        if candidate_function_required and (not isinstance(candidate_outcome, dict)
                                            or candidate_outcome.get("function_observed") is not True):
            issues.append(scenario_id + ": candidate did not demonstrate the required supported-screen function")
        comparisons.append({"id": scenario_id, "classification": classification, "description": description,
                            "scope": native_scope(scenario_id), "candidate": candidate, "legacy": legacy,
                            "evidence_sources": variant_sources})
    for path in root.rglob("*.png"):
        if path.relative_to(root).as_posix() not in capture_records:
            issues.append("Unattributed original capture: " + path.relative_to(root).as_posix())
    counts: dict[str, int] = {}
    for pair in comparisons:
        counts[pair["classification"]] = counts.get(pair["classification"], 0) + 1
    losses = [pair["id"] for pair in comparisons if pair["classification"] == "legacy_function_absent_in_candidate"]
    incomplete_functions = [pair["id"] for pair in comparisons if pair["classification"] in ("incomplete", "neither_observed")]
    status = ("incomplete_or_failed_evidence" if issues else "completed_comparison_with_gaps"
              if losses or incomplete_functions else "completed_bounded_comparison")
    limitations = list(LIMITATIONS)
    for source in (fixture, *reports.values()):
        values = source.get("limitations", [])
        if isinstance(values, list):
            limitations.extend(text for text in values if isinstance(text, str) and text not in limitations)
    summary = {
        "status": status, "artifact": "inventory-flow-packaged-parity-" + harness_commit,
        "harness_commit": harness_commit, "actions_run": current_run,
        "comparison_assembly_commit": harness_commit, "comparison_assembly_run": current_run,
        "variant_sources": variant_sources, "candidate_reuse": reuse or None,
        "candidate": {"filename": CANDIDATE_JAR, "commit": CANDIDATE_COMMIT,
                      "sha256": CANDIDATE_SHA256, "build_run": PRIOR_EVIDENCE[1]["run"],
                      "deliverable": "jar/" + CANDIDATE_JAR, "deliverable_verified": deliverable_verified,
                      "reused_packaged_bytes": fixture.get("candidate_rebuilt") is False},
        "environment": {"minecraft": "1.21.1", "neoforge": "21.1.249", "java": 21,
                        "launch": "ModDevGradle diagnostic-driver sourceSet with external packaged mods",
                        "input": "Automated X11 keyboard/mouse input through the real game; action scope is recorded per scenario"},
        "loaded_package_identities": identities, "comparisons": comparisons,
        "actual_runtime_versions": {variant: report.get("runtime_versions", {}) for variant, report in reports.items()},
        "supplemental_input_safety": {variant: report.get("input_cleanup", []) for variant, report in reports.items()},
        "external_launch_diagnostics": external,
        "classification_counts": counts, "legacy_functions_absent_in_candidate": losses,
        "functions_not_demonstrated_in_both": incomplete_functions,
        "integrity_issues": issues, "original_captures": sorted(capture_records.values(), key=lambda item: item["file"]),
        "prior_evidence_reused_by_reference": list(PRIOR_EVIDENCE),
        "prior_failed_attempts": list(PRIOR_FAILED_ATTEMPTS),
        "prior_partial_attempts": list(PRIOR_PARTIAL_ATTEMPTS),
        "headless": {"new_checks": 0, "screenshot": None,
                     "scope": "Historical headless logs/results are linked with their actual runs. No new headless screenshot exists."},
        "full_pack_parity": False, "removal_clearance": False, "limitations": limitations,
        "privacy": "Disposable synthetic account and fixture only. No player saves, credentials, recordings, "
                   "or third-party mod JARs are included in this evidence artifact.",
    }
    write_reports(root, summary)
    print(json.dumps({"status": status, "original_captures": len(capture_records),
                      "classification_counts": counts, "integrity_issue_count": len(issues),
                      "removal_clearance": False}))
    if issues:
        print("Parity evidence is incomplete or has an integrity/safety failure; see PARITY_REPORT.md.", file=sys.stderr)
    return 1 if issues else 0


if __name__ == "__main__":
    raise SystemExit(main())
