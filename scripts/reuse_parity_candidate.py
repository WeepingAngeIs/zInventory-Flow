#!/usr/bin/env python3
"""Retain one completed hosted candidate run without rerunning or relabeling it.

The paired legacy launch failed before scenarios. Only its loading-screen wait
is changed. This helper proves that exact source delta, verifies identical
prepared fixtures, and copies the original candidate evidence byte-for-byte.
It never runs Minecraft, changes a result, or copies legacy evidence.
"""

from __future__ import annotations

from concurrent.futures import ThreadPoolExecutor
import io
import json
import os
from pathlib import Path, PurePosixPath
import struct
import sys
import tempfile
import zipfile

from prepare_parity_fixtures import (
    BRANCH, CANDIDATE, LEGACY, NATIVE, REPOSITORY, STORAGE, FixtureBlocked,
    api_json, checked_members, fetch, require, safe_directory, sha256, write_json,
)


SOURCE_RUN = 46817007341
SOURCE_COMMIT = "aab2163ac18334ac9445c565c059b75c6fac90cd"
SOURCE_ARTIFACT = 15572474734
SOURCE_ARTIFACT_NAME = "inventory-flow-packaged-parity-" + SOURCE_COMMIT
SOURCE_ARCHIVE_SHA256 = "174353d0f12a5a423bcdca92f1ee8b7b73dfd088516cc011df51e94134906fa7"
SOURCE_ARCHIVE_SIZE = 2812636
SOURCE_URL = f"https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}"
DRIVER = "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java"
OLD_GUARD = b"                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.player.tickCount < 60) return;\n"
NEW_GUARD = b"                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.player.tickCount < 60 || mc.screen != null || mc.getOverlay() != null) return;\n"
UNCHANGED_SOURCES = (
    "scripts/prepare_parity_fixtures.py",
    "scripts/run_parity_client.sh",
    "parity-harness/build.gradle",
    "parity-harness/settings.gradle",
    "parity-harness/gradle.properties",
    "parity-harness/src/main/resources/META-INF/neoforge.mods.toml",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityX11.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java",
)
SCENARIOS = (
    "inventory-movement-default", "inventory-movement-enabled",
    "inventory-left-drag-gather", "inventory-right-drag-distribute",
    "inventory-middle-click-sort", "inventory-search-typing",
    "chest-wheel-down", "chest-wheel-up", "chest-shift-left-drag",
    "chest-middle-click-sort", "chest-movement-enabled",
    "accessories-experimental-left-drag-gather",
    "accessories-experimental-right-drag-distribute",
    "accessories-experimental-wheel-down", "accessories-experimental-middle-click",
    "accessories-experimental-movement-enabled", "accessories-original-left-drag-gather",
    "accessories-original-wheel-down", "accessories-original-movement-enabled",
    "storage-middle-click-favorite", "storage-wheel-navigation",
    "storage-search-typing", "storage-movement-enabled",
)
SUPPLEMENTAL = ("settings-movement-opt-in", "inventory-focus-loss", "inventory-held-close")
MAX_SOURCE = 512 * 1024


def canonical_hash(value: object) -> str:
    return sha256(json.dumps(value, sort_keys=True, separators=(",", ":")).encode("utf-8"))


def checked_json(data: bytes, reason: str) -> dict:
    value = json.loads(data)
    require(isinstance(value, dict), reason)
    return value


def source_identity(value: dict, reason: str) -> None:
    require(str(value.get("actual_run", value.get("run", ""))) == str(SOURCE_RUN)
            and value.get("commit") == SOURCE_COMMIT, reason)


def read_local(workspace: Path, relative: str, limit: int) -> bytes:
    path = safe_directory(workspace, relative)
    require(path.is_file() and path.stat().st_size <= limit, "current_file_missing_or_large")
    return path.read_bytes()


def verify_sources(workspace: Path) -> dict:
    paths = (*UNCHANGED_SOURCES, DRIVER)

    def read_source(relative: str) -> tuple[str, bytes]:
        # Fixed public commit URLs only. No credentials, user inputs or branch
        # names are substituted into a source URL, and redirects remain bounded.
        url = f"https://raw.githubusercontent.com/{REPOSITORY}/{SOURCE_COMMIT}/{relative}"
        return relative, fetch(url, limit=MAX_SOURCE)

    with ThreadPoolExecutor(max_workers=4) as executor:
        downloaded = list(executor.map(read_source, paths))
    records = []
    for relative, prior in downloaded:
        current = read_local(workspace, relative, MAX_SOURCE)
        comparison = "identical"
        if relative == DRIVER:
            require(prior.count(OLD_GUARD) == 1 and current.count(NEW_GUARD) == 1,
                    "driver_startup_guard_not_unique")
            require(current == prior.replace(OLD_GUARD, NEW_GUARD, 1), "driver_changed_beyond_startup_guard")
            comparison = "exact_single_startup_guard_replacement"
        else:
            require(current == prior, "shared_source_changed:" + relative)
        records.append({"path": relative, "source_sha256": sha256(prior),
                        "current_sha256": sha256(current), "comparison": comparison,
                        "source_url": f"https://raw.githubusercontent.com/{REPOSITORY}/{SOURCE_COMMIT}/{relative}"})
    # A newly added source/resource can affect the launch even if every listed
    # file is unchanged. Permit only the source tree already audited here.
    expected_tree = {relative for relative in paths if relative.startswith("parity-harness/src/")}
    actual_tree = {str(path.relative_to(workspace)) for path in (workspace / "parity-harness/src").rglob("*")
                   if path.is_file() or path.is_symlink()}
    require(actual_tree == expected_tree, "harness_source_tree_changed")
    return {
        "verified_sources": records,
        "driver_difference": {
            "path": DRIVER, "replacement_count": 1,
            "source_line": OLD_GUARD.decode().strip(), "current_line": NEW_GUARD.decode().strip(),
            "meaning": "Delay plan() until the initial loading screen and overlay close. No action, scenario, assertion, input, setting or comparison criterion changes.",
        },
    }


def fixture_fingerprint(value: dict) -> dict:
    require(value.get("status") == "prepared" and value.get("candidate_rebuilt") is False
            and value.get("full_pack_parity") is False, "fixture_not_prepared_or_scope_changed")
    fixtures = value.get("fixtures", [])
    require(isinstance(fixtures, list), "fixture_pin_list_missing")
    pins = [{key: pin.get(key) for key in ("mod_id", "version", "filename", "sha256", "size")}
            for pin in fixtures]
    require(len({pin["mod_id"] for pin in pins}) == len(pins), "fixture_pin_duplicates")
    return {
        "minecraft": value.get("minecraft"), "neoforge": value.get("neoforge"), "java": value.get("java"),
        "runtime_username": value.get("runtime_username"), "candidate_commit": value.get("candidate_commit"),
        "candidate_deliverable": value.get("candidate_deliverable"),
        "configuration_source": value.get("configuration_source"),
        "identical_native_mod_ids": value.get("identical_native_mod_ids"),
        "fixtures": sorted(pins, key=lambda pin: pin["mod_id"]),
        "variants": value.get("variants"),
    }


def verify_fixtures(workspace: Path, prior: dict, current: dict) -> dict:
    require(str(prior.get("actions_run")) == str(SOURCE_RUN) and prior.get("commit") == SOURCE_COMMIT,
            "source_fixture_identity")
    require(str(current.get("actions_run")) == os.environ["GITHUB_RUN_ID"]
            and current.get("commit") == os.environ["GITHUB_SHA"], "current_fixture_identity")
    before, after = fixture_fingerprint(prior), fixture_fingerprint(current)
    require(before == after, "fixture_fingerprints_changed")
    expected_pins = {pin["mod_id"]: pin for pin in (*NATIVE, *LEGACY, STORAGE, CANDIDATE)}
    actual_pins = {pin["mod_id"]: pin for pin in after["fixtures"]}
    require(actual_pins.keys() == expected_pins.keys(), "prepared_fixture_mod_set_changed")
    for mod_id, pin in expected_pins.items():
        require(all(actual_pins[mod_id][key] == pin[key] for key in ("mod_id", "version", "filename", "sha256")),
                "prepared_fixture_pin_changed")
    verified = []
    for variant in ("candidate", "legacy"):
        profile = current["variants"][variant]
        require(profile["runtime_directory"] == "parity-harness/run-" + variant, "prepared_runtime_path_changed")
        directory = workspace / profile["runtime_directory"]
        require(not (directory / "saves").exists() and not (directory / "logs").exists(), "runtime_already_launched")
        for mod in profile["mods"]:
            relative = profile["runtime_directory"] + "/mods/" + mod["filename"]
            require(sha256(read_local(workspace, relative, 16 * 1024 * 1024)) == mod["sha256"], "prepared_jar_bytes_changed")
        for setting in profile["settings_files"]:
            relative = profile["runtime_directory"] + "/" + setting["filename"]
            require(sha256(read_local(workspace, relative, 1024 * 1024)) == setting["sha256"], "prepared_setting_bytes_changed")
        verified.append({"variant": variant, "profile_sha256": canonical_hash(profile),
                         "settings_sha256": canonical_hash(profile["settings_files"]),
                         "mods_sha256": canonical_hash(profile["mods"])})
    jar_relative = "parity-evidence/jar/" + CANDIDATE["filename"]
    candidate = read_local(workspace, jar_relative, CANDIDATE["size"])
    require(len(candidate) == CANDIDATE["size"] and sha256(candidate) == CANDIDATE["sha256"], "current_candidate_deliverable_changed")
    return {"source_fingerprint_sha256": canonical_hash(before), "current_fingerprint_sha256": canonical_hash(after),
            "identical": True, "prepared_runtime_bytes_verified": True, "variant_fingerprints": verified}


def json_member(bundle: zipfile.ZipFile, members: dict, name: str) -> dict:
    require(name in members and members[name].file_size <= 4 * 1024 * 1024, "source_json_missing_or_large")
    return checked_json(bundle.read(members[name]), "source_json_not_object")


def verify_package(report: dict) -> None:
    runtime = report.get("runtime_versions", {})
    require(runtime.get("minecraft") == "1.21.1" and runtime.get("neoforge") == "21.1.249"
            and runtime.get("java_major") == 21, "source_runtime_version_mismatch")
    packaged = report.get("packaged_candidate", {})
    require(packaged.get("sha256") == CANDIDATE["sha256"] and packaged.get("file") == CANDIDATE["filename"]
            and packaged.get("candidate_commit") == CANDIDATE["commit"]
            and str(packaged.get("candidate_build_run")) == str(CANDIDATE["run_id"])
            and str(packaged.get("candidate_artifact_id")) == str(CANDIDATE["artifact_id"])
            and packaged.get("loaded_from_mods") is True, "source_candidate_identity_mismatch")
    loaded = report.get("loaded_mods", [])
    require(isinstance(loaded, list) and all(isinstance(mod, dict) for mod in loaded), "source_loaded_mods_missing")
    by_id = {mod.get("id"): mod for mod in loaded}
    require(len(by_id) == len(loaded) and not {pin["mod_id"] for pin in LEGACY}.intersection(by_id),
            "source_candidate_legacy_contamination")
    origins = report.get("package_origins", {})
    for pin in (*NATIVE, STORAGE, CANDIDATE):
        actual, origin = by_id.get(pin["mod_id"], {}), origins.get(pin["mod_id"], {})
        require(actual.get("version") == pin["version"] and actual.get("sha256") == pin["sha256"]
                and origin.get("sha256") == pin["sha256"] and origin.get("module_matches") is True
                and bool(origin.get("loaded_class_code_source")), "source_physical_jar_identity_mismatch")
        suffix = "/parity-harness/run-candidate/mods/" + pin["filename"]
        require(isinstance(origin.get("source_path"), str) and origin["source_path"].endswith(suffix)
                and actual.get("source_path") == origin["source_path"], "source_physical_jar_path_mismatch")


def verify_candidate(bundle: zipfile.ZipFile, members: dict) -> tuple[list[str], dict]:
    report = json_member(bundle, members, "candidate/result.json")
    source_identity(report, "source_candidate_run_or_commit_mismatch")
    require(report.get("variant") == "candidate" and report.get("status") == "completed_observations"
            and report.get("infrastructure_success") is True and report.get("input_method") == "physical_x11"
            and report.get("full_pack_parity") is False and report.get("removal_clearance") is False,
            "source_candidate_not_complete")
    verify_package(report)
    progress = json_member(bundle, members, "candidate/progress.json")
    source_identity(progress, "source_progress_identity")
    require(progress.get("finished") is True and progress.get("completed_observations") == len(SCENARIOS)
            and progress.get("active_step") == "complete", "source_progress_incomplete")
    scenarios = report.get("scenario_results", [])
    require(isinstance(scenarios, list) and len(scenarios) == len(SCENARIOS)
            and tuple(row.get("id") for row in scenarios) == SCENARIOS, "source_scenario_set_incomplete")
    expected_files = {"candidate/result.json", "candidate/progress.json", "candidate/events.jsonl", "candidate/launch.log"}
    captures = []
    for row in scenarios:
        source_identity(row, "source_scenario_identity")
        require(row.get("conservation_passed") is True and row.get("protected_unchanged") is True
                and row.get("input_method") == "physical_x11", "source_scenario_safety_not_passed")
        outcome = row.get("outcome", {})
        if row["id"] in ("inventory-search-typing", "storage-search-typing"):
            require(outcome.get("guard_observed") is True, "source_typing_guard_not_passed")
        else:
            require(isinstance(outcome.get("function_observed"), bool), "source_function_observation_missing")
        snapshots = []
        for phase in ("before", "after"):
            name = f"candidate/snapshots/{row['id']}-{phase}.json"
            require(row.get(phase) == name, "source_snapshot_reference_mismatch")
            value = json_member(bundle, members, name)
            source_identity(value, "source_snapshot_identity")
            require(value.get("synthetic_data_only") is True, "source_snapshot_not_synthetic")
            snapshots.append(value)
            expected_files.add(name)
        first, second = snapshots
        require(isinstance(first.get("component_identity_totals"), dict)
                and first["component_identity_totals"] == second.get("component_identity_totals"),
                "source_authoritative_totals_diverged")
        require(first.get("container_id") == second.get("container_id")
                and first.get("menu_class") == second.get("menu_class"), "source_measured_menu_changed")
        require(isinstance(row.get("captures"), list) and len(row["captures"]) == 1, "source_scenario_capture_missing")
        captures.extend(row["captures"])
    supplemental = report.get("supplemental_captures", [])
    require(isinstance(supplemental, list) and tuple(capture.get("scenario") for capture in supplemental) == SUPPLEMENTAL,
            "source_supplemental_capture_set")
    captures.extend(supplemental)
    require(len(captures) == 26, "source_capture_count")
    for capture in captures:
        source_identity(capture, "source_capture_identity")
        name = "candidate/screenshots/" + capture["scenario"] + ".png"
        require(capture.get("file") == name and name in members, "source_capture_reference_mismatch")
        data = bundle.read(members[name])
        require(len(data) >= 24 and data[:8] == b"\x89PNG\r\n\x1a\n" and data[12:16] == b"IHDR", "source_capture_invalid_png")
        width, height = struct.unpack(">II", data[16:24])
        require(1 <= width <= 8192 and 1 <= height <= 8192, "source_capture_dimensions")
        expected_files.add(name)
    cleanup = report.get("input_cleanup", [])
    require(isinstance(cleanup, list) and bool(cleanup), "source_cleanup_missing")
    for observation in cleanup:
        require(observation.get("movement_keys_released") is True, "source_cleanup_movement_not_released")
        if "guard_observed" in observation:
            require(observation["guard_observed"] is True, "source_transition_guard_not_passed")
        else:
            require(observation.get("physical_w_released") is True, "source_cleanup_physical_key_not_released")
    for check in ("physical_focus_loss_while_W_held", "physical_inventory_close_while_W_held", "after_final_close"):
        require(sum(observation.get("check") == check for observation in cleanup) == 1, "source_required_cleanup_missing")
    selected = {name for name, info in members.items() if name.startswith("candidate/") and not info.is_dir()}
    require(selected == expected_files and len(selected) == 76, "source_candidate_file_set_changed")
    source_jar = "jar/" + CANDIDATE["filename"]
    require(source_jar in members and members[source_jar].file_size == CANDIDATE["size"]
            and sha256(bundle.read(members[source_jar])) == CANDIDATE["sha256"], "source_deliverable_jar_mismatch")
    return sorted(selected), {"completed_scenarios": len(scenarios), "original_pngs": len(captures),
                              "all_conservation_and_protection_checks_passed": True,
                              "typing_and_transition_guards_passed": True,
                              "candidate_result_sha256": sha256(bundle.read(members["candidate/result.json"]))}


def main() -> int:
    if (os.environ.get("GITHUB_ACTIONS") != "true" or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"
            or os.environ.get("GITHUB_REPOSITORY") != REPOSITORY or os.environ.get("GITHUB_REF_NAME") != BRANCH):
        raise SystemExit("Candidate evidence reuse is restricted to the authorized GitHub-hosted branch.")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    evidence = safe_directory(workspace, "parity-evidence")
    require(evidence.is_dir(), "prepared_evidence_directory_missing")
    destination = safe_directory(workspace, "parity-evidence/candidate")
    require(not destination.exists() or not any(destination.iterdir()), "candidate_evidence_already_exists")
    manifest_path = evidence / "candidate-reuse.json"
    require(not manifest_path.exists() and not manifest_path.is_symlink(), "reuse_manifest_already_exists")
    manifest = {
        "status": "verifying", "source_run": SOURCE_URL, "source_run_id": SOURCE_RUN,
        "source_commit": SOURCE_COMMIT, "source_artifact_id": SOURCE_ARTIFACT,
        "source_artifact_name": SOURCE_ARTIFACT_NAME, "source_artifact_zip_sha256": SOURCE_ARCHIVE_SHA256,
        "current_run": f"https://github.com/{REPOSITORY}/actions/runs/{os.environ['GITHUB_RUN_ID']}",
        "current_commit": os.environ["GITHUB_SHA"], "copied_files": [],
        "candidate_reexecuted": False, "legacy_evidence_copied": False,
        "original_metadata_preserved": True, "full_pack_parity": False, "removal_clearance": False,
        "scope": "Reuse completed candidate observations from their original run; only legacy is launched in the new run",
    }
    try:
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        source_run = api_json(REPOSITORY, f"actions/runs/{SOURCE_RUN}", token)
        require(source_run.get("id") == SOURCE_RUN and source_run.get("head_sha") == SOURCE_COMMIT
                and source_run.get("head_branch") == BRANCH and source_run.get("status") == "completed"
                and source_run.get("conclusion") == "failure"
                and source_run.get("repository", {}).get("full_name") == REPOSITORY, "source_run_identity")
        jobs = api_json(REPOSITORY, f"actions/runs/{SOURCE_RUN}/jobs", token)
        candidate_steps = [step for job in jobs.get("jobs", []) for step in job.get("steps", [])
                           if step.get("name") == "Actual packaged Inventory Flow client launch"]
        require(len(candidate_steps) == 1 and candidate_steps[0].get("conclusion") == "success", "source_candidate_step_not_passed")
        artifact = api_json(REPOSITORY, f"actions/artifacts/{SOURCE_ARTIFACT}", token)
        run_info = artifact.get("workflow_run", {})
        require(artifact.get("id") == SOURCE_ARTIFACT and artifact.get("name") == SOURCE_ARTIFACT_NAME
                and artifact.get("expired") is False and artifact.get("size_in_bytes") == SOURCE_ARCHIVE_SIZE
                and artifact.get("digest") == "sha256:" + SOURCE_ARCHIVE_SHA256
                and run_info.get("id") == SOURCE_RUN and run_info.get("head_sha") == SOURCE_COMMIT,
                "source_artifact_identity")
        sources = verify_sources(workspace)
        archive = fetch(f"https://api.github.com/repos/{REPOSITORY}/actions/artifacts/{SOURCE_ARTIFACT}/zip", token)
        require(len(archive) == SOURCE_ARCHIVE_SIZE and sha256(archive) == SOURCE_ARCHIVE_SHA256, "source_archive_digest")
        current_raw = read_local(workspace, "parity-evidence/fixture-provenance.json", 1024 * 1024)
        current_fixture = checked_json(current_raw, "current_fixture_json")
        with zipfile.ZipFile(io.BytesIO(archive)) as bundle:
            members = checked_members(bundle)
            prior_fixture = json_member(bundle, members, "fixture-provenance.json")
            fixture_proof = verify_fixtures(workspace, prior_fixture, current_fixture)
            selected, result_proof = verify_candidate(bundle, members)
            manifest["source_run_conclusion"] = source_run["conclusion"]
            manifest["source_candidate_step_conclusion"] = candidate_steps[0]["conclusion"]
            manifest["source_artifact_expires_at"] = artifact.get("expires_at")
            manifest["criteria_equivalence"] = {
                "status": "verified",
                "method": "Pinned raw-source byte comparison with one exact startup readiness guard; identical prepared fixtures and verified completed candidate observations",
                "details": {**sources, "fixtures": fixture_proof, "completed_candidate": result_proof},
            }
            # Atomic publication after every check. Result JSON, logs, snapshots,
            # screenshot pixels and their original run/commit fields are untouched.
            with tempfile.TemporaryDirectory(prefix="candidate-reuse-", dir=evidence) as staging:
                staged = Path(staging) / "candidate"
                staged.mkdir()
                for name in selected:
                    data = bundle.read(members[name])
                    relative = PurePosixPath(name).relative_to("candidate")
                    target = staged.joinpath(*relative.parts)
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_bytes(data)
                    manifest["copied_files"].append({"path": name, "sha256": sha256(data), "size": len(data)})
                if destination.exists():
                    destination.rmdir()  # Only the empty destination was permitted.
                staged.rename(destination)
        manifest.update({"status": "reused", "copied_file_count": len(manifest["copied_files"]), "copied_png_count": 26})
        write_json(manifest_path, manifest)
        print("Retained the completed candidate's 23 observations and 26 original PNGs from run 46817007341 without rerunning or relabeling them.")
        return 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        manifest.update({"status": "blocked", "reason": reason})
        write_json(manifest_path, manifest)
        print("Candidate evidence reuse blocked: " + reason, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
