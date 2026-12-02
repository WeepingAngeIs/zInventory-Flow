#!/usr/bin/env python3
"""Retain the exact candidate and integrated evidence; prepare one native dedicated case."""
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
from resume_native_guards import SOURCE_RUN, SOURCE_COMMIT, SOURCE_ARTIFACT, JAR, JAR_SHA256, JAR_SIZE

RETAINED_RUN = 46867223492
RETAINED_COMMIT = "0ab8787c935238cec986753e4ccb46d0bcc67e3b"
RETAINED_ARTIFACT = 15596569304
RETAINED_SIZE = 8177934
RETAINED_SHA256 = "370bffe07d5baaf9c032c01f92394283a6ad9ac20b323da898a1928a5894d77b"
CASE = "accessories-experimental-protected-slot-crossing"
ALLOWED = {
    ".github/workflows/parity.yml", "parity-harness/build.gradle",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/NativeDedicatedDriver.java",
    "scripts/resume_native_guards.py", "scripts/summarize_native_guard_resume.py",
    "scripts/prepare_native_dedicated.py", "scripts/hosted_native_server.py",
    "scripts/run_native_dedicated.sh", "scripts/summarize_native_dedicated.py",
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
                        "parity-harness/src/main/resources"), "unchanged_sources_required")
        manifest["source_equivalence"] = {"changed_paths": changes, "product_unchanged": True,
                                          "physical_input_and_native_settings_unchanged": True}
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        run = api_json(REPOSITORY, f"actions/runs/{RETAINED_RUN}", token)
        require(run.get("head_sha") == RETAINED_COMMIT and run.get("head_branch") == BRANCH
                and run.get("status") == "completed" and run.get("conclusion") == "failure", "retained_run_changed")
        artifact = api_json(REPOSITORY, f"actions/artifacts/{RETAINED_ARTIFACT}", token)
        require(artifact.get("expired") is False and artifact.get("size_in_bytes") == RETAINED_SIZE
                and artifact.get("digest") == "sha256:" + RETAINED_SHA256
                and artifact.get("workflow_run", {}).get("id") == RETAINED_RUN, "retained_artifact_changed")
        data = fetch(f"https://api.github.com/repos/{REPOSITORY}/actions/artifacts/{RETAINED_ARTIFACT}/zip", token)
        require(len(data) == RETAINED_SIZE and sha256(data) == RETAINED_SHA256, "retained_archive_changed")
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            members = checked_members(archive)
            files = [name for name, entry in members.items() if not entry.is_dir()]
            require(len(files) == 266, "retained_file_count_changed")
            summary = json.loads(archive.read("native-dedicated-summary.json"))
            completed = json.loads(archive.read("prior/native-guard-summary.json"))
            failed = json.loads(archive.read("candidate/result.json"))
            require(completed.get("status") == "scoped_followup_passed" and completed.get("integrity_issues") == []
                    and len(completed.get("closed_six_gap_targets", [])) == 6
                    and len(completed.get("original_captures", [])) == 80, "completed_summary_changed")
            require(summary.get("status") == "incomplete" and len(summary.get("original_captures", [])) == 81
                    and failed.get("status") == "infrastructure_failed"
                    and failed.get("failed_stage") == "connect-unchanged-native-dedicated-server"
                    and failed.get("scenario_results") == [], "unexpected_previous_dedicated_failure")
            chain = json.loads(archive.read("native-resume.json"))
            require(chain.get("status") == "verified_reused" and len(chain.get("original_files", [])) == 244,
                    "retained_evidence_chain_changed")
            for item in chain["original_files"]:
                require(sha256(archive.read(item["file"])) == item["sha256"], "retained_original_changed")
            for shot in summary["original_captures"]:
                require(shot.get("original_unedited") is True and sha256(archive.read(shot["file"])) == shot["sha256"],
                        "retained_capture_changed")
            integrated = json.loads(archive.read("prior/prior/candidate/result.json"))
            row = next(r for r in integrated["scenario_results"] if r["id"] == CASE)
            require(str(integrated["actual_run"]) == "46846640100"
                    and integrated["commit"] == "e3c915fa208f6a5704c8cd566a77a7c5a0069135"
                    and row["input_method"] == "physical_x11" and row["conservation_passed"] is True
                    and row["protected_unchanged"] is True and row["outcome"]["guard_observed"] is True
                    and row["outcome"]["cursor_apples"] == 20, "retained_integrated_case_not_passed")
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
        candidate = {"mod_id": "inventoryflow", "version": "0.1.0-beta.2", "filename": JAR,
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
            "scope": "One physical native protected-slot gather against an unchanged dedicated NeoForge server",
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
        manifest.update({"status": "verified_reused", "candidate_sha256": JAR_SHA256,
                         "retained_completed_candidate_observations": 27, "retained_original_captures": 81,
                         "retained_join_failure": "46867223492: development owo handshake_off channel mismatch; no gesture ran",
                         "comparison_result": "prior/prior/prior/candidate/result.json",
                         "comparison_run": 46846640100, "comparison_case": CASE})
        write_json(evidence / "native-resume.json", manifest)
        print("Reused exact beta.2 and all 266 original files, including the failed join. Prepared the still-unfinished dedicated gesture with normal owo client production registration.")
        return 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        manifest.update({"status": "blocked", "reason": reason})
        write_json(evidence / "native-resume.json", manifest)
        print("Native dedicated preparation blocked: " + reason, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
