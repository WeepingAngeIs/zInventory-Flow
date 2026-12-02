#!/usr/bin/env python3
"""Reuse exact ui.1 and completed evidence; prepare one settings-return native gather."""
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
RETAINED_RUN = SOURCE_RUN
RETAINED_COMMIT = SOURCE_COMMIT
RETAINED_ARTIFACT = SOURCE_ARTIFACT
RETAINED_SIZE = 10429075
RETAINED_SHA256 = "fd1d57d4396754255f24798f136efd4eac9e9acaec0d538231346800e6e0f688"
CASE = "ui1-settings-return-accessories-protected-gather"
BASELINE_CASE = "accessories-experimental-protected-slot-crossing"
BASELINE_RUN = 46868761315
ALLOWED = {
    ".github/workflows/parity.yml", "parity-harness/build.gradle",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/NativeDedicatedDriver.java",
    "scripts/prepare_ui_inventory.py", "scripts/summarize_ui_inventory.py",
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
                        "parity-harness/src/main/resources", "scripts/hosted_native_server.py",
                        "scripts/run_native_dedicated.sh",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/SettingsUiDriver.java",
                        "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java"), "unchanged_sources_required")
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
            require(len(files) == 383, "retained_file_count_changed")
            summary = json.loads(archive.read("settings-ui-summary.json"))
            require(summary.get("status") == "scoped_settings_ui_passed" and summary.get("integrity_issues") == []
                    and len(summary.get("original_captures", [])) == 100
                    and summary.get("candidate", {}).get("sha256") == JAR_SHA256,
                    "retained_ui_result_changed")
            ui_cases = summary.get("ui_cases", [])
            require(len(ui_cases) == 2 and {r["id"] for r in ui_cases} ==
                    {"owned-settings-normal", "owned-settings-compact"}, "unexpected_prior_ui_case_set")
            require(all(r.get("outcome", {}).get("passed") is True for r in ui_cases), "ui_scale_not_passed")
            chain = json.loads(archive.read("settings-ui-reuse.json"))
            require(chain.get("status") == "verified_ui_only_rebuild" and len(chain.get("original_files", [])) == 342,
                    "retained_evidence_chain_changed")
            for item in chain["original_files"]:
                require(sha256(archive.read(item["file"])) == item["sha256"], "retained_original_changed")
            for shot in summary["original_captures"]:
                require(shot.get("original_unedited") is True and sha256(archive.read(shot["file"])) == shot["sha256"],
                        "retained_capture_changed")
            baseline = json.loads(archive.read("prior/prior/native-dedicated-summary.json"))
            row = baseline.get("case", {})
            require(baseline.get("status") == "scoped_native_dedicated_passed"
                    and baseline.get("integrity_issues") == []
                    and baseline.get("assembly_run") == f"https://github.com/{REPOSITORY}/actions/runs/{BASELINE_RUN}"
                    and row.get("id") == BASELINE_CASE and row.get("conservation_passed") is True
                    and row.get("protected_unchanged") is True and row.get("outcome", {}).get("cursor_apples") == 20,
                    "retained_beta2_native_baseline_changed")
            storage = json.loads(archive.read("prior/storage-dedicated-summary.json"))
            require(storage.get("status") == "scoped_storage_dedicated_passed"
                    and storage.get("integrity_issues") == [], "latest_storage_result_changed")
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
            "scope": "One ui.1 Accessories protected-slot gather after actual owned settings controls and normal exit",
            "settings_ui_only": False, "ui_inventory_regression": True,
            "jar_equivalence": "prior/jar-equivalence.json",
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
        manifest.update({"status": "verified_reused_ui1", "candidate_sha256": JAR_SHA256,
                         "retained_original_captures": 100, "retained_original_files": 383,
                         "comparison_result": "prior/prior/prior/native-dedicated-summary.json",
                         "comparison_run": BASELINE_RUN, "comparison_case": BASELINE_CASE,
                         "settings_ui_result": "prior/settings-ui-summary.json",
                         "latest_storage_result": "prior/prior/storage-dedicated-summary.json",
                         "same_ui1_inventory_case_previously_tested": False})
        write_json(evidence / "ui-inventory-reuse.json", manifest)
        print("Reused exact 89,010-byte ui.1 and all 383 prior files / 100 original PNGs. Prepared one settings-return Accessories gather; no rebuild or completed matrix rerun.")
        return 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        manifest.update({"status": "blocked", "reason": reason})
        write_json(evidence / "ui-inventory-reuse.json", manifest)
        print("UI inventory regression preparation blocked: " + reason, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
