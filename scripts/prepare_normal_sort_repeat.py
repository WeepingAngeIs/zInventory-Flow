#!/usr/bin/env python3
"""Reuse exact ui.1 and all passing originals; prepare one consecutive native sort idempotence boundary."""
from __future__ import annotations

import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile

from prepare_parity_fixtures import (
    BRANCH, NATIVE, REPOSITORY, STORAGE, FixtureBlocked, api_json, artifact_jar,
    checked_members, fetch, inspect_jar, require, safe_directory, sha256, write_json, write_settings,
)
SOURCE_RUN = 46940166133
SOURCE_COMMIT = "e94ac847dd42e1e2373abb2238509ad007e3007d"
SOURCE_ARTIFACT = 15637987463
JAR = "inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar"
JAR_SHA256 = "eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956"
JAR_SIZE = 89010
RETAINED_RUN = 47015973434
RETAINED_COMMIT = "3ad99e0dc7f348b012f1e282ec7cf0ab5149de2f"
RETAINED_ARTIFACT = 15676383955
RETAINED_SIZE = 17092865
RETAINED_SHA256 = "91d2850fb4529f127b8f5a6363e1b6068325c6e0567e1208e9e5b7bc9d824b70"
CASE = "ui1-normal-inventory-sort-idempotence"
BASELINE_CASE = "ui1-normal-inventory-middle-sort"
BASELINE_RUN = 46962422019
ALLOWED = {
    ".github/workflows/parity.yml", "parity-harness/build.gradle",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/NativeDedicatedDriver.java",
    "scripts/prepare_ui_inventory.py", "scripts/summarize_ui_inventory.py",
    "scripts/prepare_native_distribution.py", "scripts/summarize_native_distribution.py",
    "scripts/prepare_normal_sort.py", "scripts/summarize_normal_sort.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/InventorySortDriver.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestSortDriver.java",
    "scripts/prepare_chest_sort.py", "scripts/summarize_chest_sort.py",
    "scripts/prepare_storage_movement.py", "scripts/summarize_storage_movement.py",
    "scripts/prepare_chest_wheel.py", "scripts/summarize_chest_wheel.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestWheelDriver.java",
    "scripts/prepare_chest_wheel_up.py", "scripts/summarize_chest_wheel_up.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestWheelUpDriver.java",
    "scripts/prepare_chest_wheel_full.py", "scripts/summarize_chest_wheel_full.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestWheelFullDriver.java",
    "scripts/prepare_normal_sort_off.py", "scripts/summarize_normal_sort_off.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/InventorySortOffDriver.java",
    "scripts/prepare_normal_sort_repeat.py", "scripts/summarize_normal_sort_repeat.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/InventorySortRepeatDriver.java",
    "scripts/hosted_native_server.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/StorageMovementDriver.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java",
}


def main() -> int:
    require(os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH,
            "not_authorized_free_hosted_branch")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    evidence = safe_directory(workspace, "parity-evidence")
    require(not evidence.exists(), "evidence_already_exists")
    evidence.mkdir()
    manifest = {
        "status": "verifying", "source_commit": SOURCE_COMMIT, "source_run_id": SOURCE_RUN,
        "source_artifact_id": SOURCE_ARTIFACT, "assembly_commit": os.environ["GITHUB_SHA"],
        "assembly_run": os.environ["GITHUB_RUN_ID"], "candidate_rebuilt": False,
        "retained_run": RETAINED_RUN, "retained_commit": RETAINED_COMMIT,
        "retained_artifact": RETAINED_ARTIFACT, "retained_archive_sha256": RETAINED_SHA256,
        "integrated_reexecuted": False, "legacy_reexecuted": False, "headless_reexecuted": False,
        "previous_vanilla_dedicated_reexecuted": False, "new_native_dedicated_case": CASE,
        "settings_visual_matrix_reexecuted": False, "storage_withdrawal_reexecuted": False,
        "ui1_settings_gather_reexecuted": False, "ui1_native_distribution_reexecuted": False,
        "held_cursor_guard_reexecuted": False, "normal_inventory_sort_reexecuted": True, "first_sort_purpose": "Necessary setup for the uncovered consecutive second-click boundary; no independent matrix rerun", "single_chest_sort_reexecuted": False, "storage_movement_reexecuted": False,
        "normal_inventory_sort_off_reexecuted": False, "chest_wheel_full_reexecuted": False,
        "chest_wheel_down_reexecuted": False, "chest_wheel_disabled_reexecuted": False, "chest_wheel_up_reexecuted": False,
        "continuation_reason": "Exact ui.1 single sort and OFF/cursor controls are proven; add only consecutive second-sort idempotence with the first invocation as required setup",
        "original_files": [], "originals_modified": False, "full_pack_parity": False, "removal_clearance": False,
    }
    try:
        def git(*args: str) -> str:
            return subprocess.check_output(["git", *args], cwd=workspace, text=True, stderr=subprocess.DEVNULL).strip()
        require(git("rev-parse", "HEAD") == os.environ["GITHUB_SHA"], "checkout_identity_changed")
        require(git("merge-base", RETAINED_COMMIT, "HEAD") == RETAINED_COMMIT, "retained_commit_not_ancestor")
        changes = git("diff", "--name-only", SOURCE_COMMIT, "HEAD").splitlines()
        require(all(p in ALLOWED or p == "README.md" or p.startswith("docs/") and p.endswith(".md") for p in changes),
                "product_or_shared_fixture_changed")
        require(not git("diff", "--name-only", SOURCE_COMMIT, "HEAD", "--", "src", "build.gradle",
                        "settings.gradle", "gradle.properties", "scripts/prepare_parity_fixtures.py",
                        "scripts/run_parity_client.sh",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityX11.java",
                        "parity-harness/src/main/resources",
                        "scripts/run_native_dedicated.sh",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/SettingsUiDriver.java"), "unchanged_sources_required")
        require(not git("diff", "--name-only", RETAINED_COMMIT, "HEAD", "--",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/NativeDedicatedDriver.java",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/StorageDedicatedDriver.java",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/InventorySortDriver.java",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestSortDriver.java",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/StorageMovementDriver.java",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestWheelDriver.java",
                        "scripts/prepare_chest_wheel.py", "scripts/summarize_chest_wheel.py",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestWheelUpDriver.java",
                        "scripts/prepare_chest_wheel_up.py", "scripts/summarize_chest_wheel_up.py",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ChestWheelFullDriver.java",
                        "scripts/prepare_chest_wheel_full.py", "scripts/summarize_chest_wheel_full.py",
                        "scripts/prepare_normal_sort.py", "scripts/summarize_normal_sort.py",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/InventorySortOffDriver.java",
                        "scripts/prepare_normal_sort_off.py", "scripts/summarize_normal_sort_off.py",
                        "scripts/hosted_native_server.py"),
                "passing_native_drivers_must_remain_unchanged")
        # Permit only the scoped read-only Pos observation; original setup, binary
        # preparation, native seed, request order and permissions are identical.
        original_server = git("show", SOURCE_COMMIT + ":scripts/hosted_native_server.py")
        observed_server = (workspace / "scripts/hosted_native_server.py").read_text().strip()
        for addition in ('\nSTORAGE_MOVEMENT = os.environ.get("FLOWPARITY_STORAGE_MOVEMENT") == "true"', '    require(not STORAGE_MOVEMENT or STORAGE_CASE and not SETTINGS_UI, "invalid_storage_movement_observation_scope")\n', '            if STORAGE_MOVEMENT and response.get("read_only") is True:\n                position = command(f"data get entity {PLAYER} Pos", "read_only_" + tag)\n                require("entity data: [" in position, "authoritative_position_unavailable")\n                response["position_snbt"] = position[position.index("["):]\n'):
            require(observed_server.count(addition) == 1, "position_observer_extension_changed")
            observed_server = observed_server.replace(addition, "", 1)
        require(observed_server == original_server, "server_fixture_changed_beyond_read_only_position")
        manifest["source_equivalence"] = {"changed_paths": changes, "product_unchanged": True,
                                          "physical_input_and_native_settings_unchanged": True}
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        run = api_json(REPOSITORY, f"actions/runs/{RETAINED_RUN}", token)
        require(run.get("head_sha") == RETAINED_COMMIT and run.get("head_branch") == BRANCH
                and run.get("status") == "completed" and run.get("conclusion") == "success", "retained_run_changed")
        artifact = api_json(REPOSITORY, f"actions/artifacts/{RETAINED_ARTIFACT}", token)
        require(artifact.get("expired") is False and artifact.get("size_in_bytes") == RETAINED_SIZE
                and artifact.get("digest") == "sha256:" + RETAINED_SHA256
                and artifact.get("workflow_run", {}).get("id") == RETAINED_RUN, "retained_artifact_changed")
        data = fetch(f"https://api.github.com/repos/{REPOSITORY}/actions/artifacts/{RETAINED_ARTIFACT}/zip", token)
        require(len(data) == RETAINED_SIZE and sha256(data) == RETAINED_SHA256, "retained_archive_changed")
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            members = checked_members(archive)
            files = [name for name, entry in members.items() if not entry.is_dir()]
            require(len(files) == 774, "retained_file_count_changed")
            summary = json.loads(archive.read("normal-sort-off-summary.json"))
            require(summary.get("status") == "scoped_normal_sort_off_passed"
                    and summary.get("integrity_issues") == []
                    and len(summary.get("original_captures", [])) == 149
                    and summary.get("assembly_commit") == RETAINED_COMMIT
                    and summary.get("assembly_run") == f"https://github.com/{REPOSITORY}/actions/runs/{RETAINED_RUN}"
                    and summary.get("candidate", {}).get("sha256") == JAR_SHA256,
                    "retained_sort_off_result_changed")
            completed = json.loads(archive.read("candidate/result.json"))
            require(completed.get("status") == "completed_observations"
                    and completed.get("infrastructure_success") is True
                    and completed.get("normal_inventory_sort_off") is True
                    and completed.get("scenario_results", [{}])[0].get("conservation_passed") is True
                    and completed.get("scenario_results", [{}])[0].get("id") == "ui1-normal-inventory-sort-off"
                    and completed.get("scenario_results", [{}])[0].get("outcome", {}).get("disabled_control_no_sort") is True,
                    "retained_sort_off_not_complete")
            chain = json.loads(archive.read("normal-sort-off-reuse.json"))
            require(chain.get("status") == "verified_reused_ui1_normal_sort_off" and len(chain.get("original_files", [])) == 735,
                    "retained_evidence_chain_changed")
            for item in chain["original_files"]:
                require(sha256(archive.read(item["file"])) == item["sha256"], "retained_original_changed")
            for shot in summary["original_captures"]:
                require(shot.get("original_unedited") is True and sha256(archive.read(shot["file"])) == shot["sha256"],
                        "retained_capture_changed")
            matches = []
            for name in files:
                if not name.endswith("candidate/result.json"):
                    continue
                historical = json.loads(archive.read(name))
                if historical.get("packaged_candidate", {}).get("sha256") == JAR_SHA256:
                    require(not any((row.get("id") == CASE or "sort" in row.get("id", "").lower()
                                     and ("idempoten" in row.get("id", "").lower() or "repeat" in row.get("id", "").lower()))
                                    and row.get("conservation_passed") is True
                                    and row.get("outcome", {}).get("second_sort_idempotent") is True
                                    for row in historical.get("scenario_results", [])), "same_exact_second_sort_already_passed")
                if str(historical.get("actual_run")) != str(BASELINE_RUN):
                    continue
                for row in historical.get("scenario_results", []):
                    if row.get("id") == BASELINE_CASE:
                        require(historical.get("packaged_candidate", {}).get("sha256") == JAR_SHA256, "positive_control_candidate_changed")
                        matches.append((name, row))
            require(len(matches) == 1, "exact_enabled_sort_control_ambiguous")
            baseline_file, baseline = matches[0]
            require(baseline.get("conservation_passed") is True and baseline.get("protected_unchanged") is True
                    and baseline.get("outcome", {}).get("function_observed") is True
                    and baseline.get("outcome", {}).get("operation_delta") == 1
                    and baseline.get("outcome", {}).get("server_confirmed_clicks") == 12
                    and baseline.get("outcome", {}).get("held_cursor_negative_control_reused") is True,
                    "retained_enabled_sort_baseline_changed")
            positive_directory = Path(baseline_file).parent
            negative_file = str(positive_directory.parent / "prior/candidate/result.json")
            negative = json.loads(archive.read(negative_file))
            guard = negative.get("observed_metrics", {}).get("held_cursor_negative_control", {})
            require(negative.get("actual_run") == "46960065778"
                    and negative.get("commit") == "0fa09df18e4de655f4a998e60e831cebb5661903"
                    and negative.get("failed_stage") == "authoritative-closed-conservation"
                    and negative.get("packaged_candidate", {}).get("sha256") == JAR_SHA256
                    and guard.get("held_count") == 8 and guard.get("unchanged") is True
                    and guard.get("operation_not_started") is True, "retained_cursor_guard_changed")
            negative_directory = Path(negative_file).parent
            require(json.loads(archive.read(str(negative_directory / "snapshots/sort-held-before.json")))
                    == json.loads(archive.read(str(negative_directory / "snapshots/sort-held-refused.json"))),
                    "retained_cursor_guard_snapshots_changed")
            manifest["comparison_result"] = "prior/" + baseline_file
            manifest["held_cursor_result"] = "prior/" + negative_file
            manifest["enabled_before_snapshot"] = "prior/" + str(positive_directory / "snapshots/normal-before.json")
            prior = json.loads(archive.read("fixture-provenance.json"))
            product = archive.read("jar/" + JAR)
            require(len(product) == JAR_SIZE and sha256(product) == JAR_SHA256, "candidate_bytes_changed")
            for name in files:
                value = archive.read(name)
                target = safe_directory(workspace, str(evidence / "prior" / name))
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(value)
                manifest["original_files"].append({"file": "prior/" + name, "source_file": name,
                                                   "bytes": len(value), "sha256": sha256(value)})
        candidate = {"mod_id": "inventoryflow", "version": "0.1.0-beta.2-ui.1", "filename": JAR,
                     "size": JAR_SIZE, "sha256": JAR_SHA256, "commit": SOURCE_COMMIT,
                     "run_id": SOURCE_RUN, "artifact_id": SOURCE_ARTIFACT}
        metadata, prepared = [], {"inventoryflow": product}
        prior_pins = {p["mod_id"]: p for p in prior["fixtures"]}
        for pin in NATIVE:
            require(all(pin[k] == prior_pins[pin["mod_id"]][k] for k in ("version", "filename", "sha256")),
                    "native_pin_changed")
            value = fetch(pin["url"])
            metadata.append(inspect_jar(value, pin))
            prepared[pin["mod_id"]] = value
        require(all(STORAGE[k] == prior_pins["anyastorage"][k] for k in ("version", "filename", "sha256")),
                "storage_pin_changed")
        storage, storage_meta = artifact_jar(STORAGE, token)
        metadata.append(storage_meta)
        prepared["anyastorage"] = storage
        metadata.append(inspect_jar(product, candidate))
        runtime = safe_directory(workspace, "parity-harness/run-candidate")
        server = safe_directory(workspace, "native-dedicated-server")
        require(not runtime.exists() and not server.exists(), "runtime_not_fresh")
        (runtime / "mods").mkdir(parents=True)
        (server / "mods").mkdir(parents=True)
        for pin in metadata:
            target = runtime / "mods" / pin["filename"]
            target.write_bytes(prepared[pin["mod_id"]])
            if pin["mod_id"] != "inventoryflow":
                shutil.copyfile(target, server / "mods" / pin["filename"])
        profile = {
            "runtime_directory": "parity-harness/run-candidate", "input_controller_ids": ["inventoryflow"],
            "expected_mods": {p["mod_id"]: p["version"] for p in metadata},
            "mods": [{k: p[k] for k in ("mod_id", "filename", "version", "sha256")} for p in metadata],
        }
        write_settings(runtime, "candidate", profile)
        require(profile["mods"] == prior["variants"]["candidate"]["mods"]
                and profile["settings_files"] == prior["variants"]["candidate"]["settings_files"],
                "shared_client_packages_or_settings_changed")
        (evidence / "jar").mkdir()
        (evidence / "jar" / JAR).write_bytes(product)
        (evidence / "server" / "requests").mkdir(parents=True)
        (evidence / "server" / "responses").mkdir()
        fixture = {
            **prior, "status": "prepared", "commit": os.environ["GITHUB_SHA"],
            "actions_run": os.environ["GITHUB_RUN_ID"],
            "run": f"https://github.com/{REPOSITORY}/actions/runs/{os.environ['GITHUB_RUN_ID']}",
            "scope": "One exact ui.1 consecutive native two-sort sequence; first sort is required setup, second must be idempotent; prior OFF/cursor and wheel/Storage evidence retained",
            "settings_ui_only": False, "ui_inventory_regression": False, "native_distribution": False, "normal_inventory_sort": False, "chest_sort": False, "storage_movement": False, "chest_wheel": False, "chest_wheel_up": False, "chest_wheel_full": False, "normal_inventory_sort_off": False, "normal_inventory_sort_repeat": True,
            "native_storage_case": False, "read_only_position_observation_added": False,
            "jar_equivalence": "prior/" + prior["jar_equivalence"],
            "client_launch_difference": "owo.debug=false matches the pinned library's production registration; no handshake property override",
            "candidate_commit": SOURCE_COMMIT, "candidate_reused": True, "candidate_rebuilt": False,
            "fixtures": metadata, "variants": {"candidate": profile},
            "server_packages": [p for p in profile["mods"] if p["mod_id"] != "inventoryflow"],
            "server_inventory_flow_installed": False, "server_diagnostic_mod_installed": False,
            "candidate_deliverable": {"path": "jar/" + JAR, "sha256": JAR_SHA256, "size": JAR_SIZE,
                                     "source_commit": SOURCE_COMMIT, "source_run_id": SOURCE_RUN,
                                     "source_artifact_id": SOURCE_ARTIFACT},
        }
        write_json(evidence / "fixture-provenance.json", fixture)
        manifest.update({"status": "verified_reused_ui1_normal_sort_repeat", "candidate_sha256": JAR_SHA256,
                         "retained_original_captures": 149, "retained_original_files": 774,
                         "comparison_run": BASELINE_RUN, "comparison_case": BASELINE_CASE,
                         "normal_sort_off_result": "prior/normal-sort-off-summary.json",
                         "chest_wheel_full_result": "prior/" + summary["chest_wheel_full_result"],
                         "chest_wheel_up_result": "prior/" + summary["chest_wheel_up_result"],
                         "chest_wheel_result": "prior/" + summary["chest_wheel_result"],
                         "storage_movement_result": "prior/" + summary["storage_movement_result"],
                         "chest_sort_result": "prior/" + summary["chest_sort_result"],
                         "normal_inventory_result": "prior/" + summary["normal_inventory_result"],
                         "ui1_distribution_result": "prior/" + summary["ui1_distribution_result"],
                         "ui1_gather_result": "prior/" + summary["ui1_gather_result"],
                         "settings_ui_result": "prior/" + summary["settings_ui_result"],
                         "latest_storage_result": "prior/" + summary["latest_storage_result"],
                         "same_ui1_consecutive_second_sort_previously_completed": False,
                         "server_helper_unchanged": True})
        write_json(evidence / "normal-sort-repeat-reuse.json", manifest)
        print("Reused exact 89,010-byte ui.1 and all 774 prior files / 149 original PNGs. One second-sort boundary with first sort as required setup; no product rebuild or other passed case rerun.")
        return 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        manifest.update({"status": "blocked", "reason": reason})
        write_json(evidence / "normal-sort-repeat-reuse.json", manifest)
        print("Consecutive sort preparation blocked: " + reason, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
