#!/usr/bin/env python3
"""Reuse all completed native guards; check only the native drawer/menu Escape boundary."""
from __future__ import annotations

import io
import json
import os
from pathlib import Path
import subprocess
import sys
import zipfile

from prepare_parity_fixtures import (
    BRANCH, NATIVE, REPOSITORY, STORAGE, FixtureBlocked, api_json, artifact_jar,
    checked_members, fetch, inspect_jar, require, safe_directory, sha256, write_json, write_settings,
)
from reuse_parity_candidate import SCENARIOS
from reuse_parity_legacy import SIX_GAPS

SOURCE_RUN = 46842852072
SOURCE_COMMIT = "8e12ffb370a04637dd7768b6cd64a794b5a1971f"
SOURCE_ARTIFACT = 15585439866
SOURCE_ARCHIVE_SHA256 = "20cba7078a0a6d9c6639da214ac2588bbde0fb713b58344af83aa3a795f0cde7"
SOURCE_ARCHIVE_SIZE = 6249050
PREVIOUS_RUN = 46846640100
PREVIOUS_COMMIT = "e3c915fa208f6a5704c8cd566a77a7c5a0069135"
PREVIOUS_ARTIFACT = 15586388091
PREVIOUS_ARCHIVE_SHA256 = "0efa3d3d55cbed148a326f04a0effd78baf8c6ff3c50a8abe048a3c196442c2e"
PREVIOUS_ARCHIVE_SIZE = 6702090
PREVIOUS_FILE_COUNT = 228
PREVIOUS_CAPTURE_COUNT = 77
JAR = "inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar"
JAR_SHA256 = "77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7"
JAR_SIZE = 88610
COMPLETED_GUARDS = ("accessories-experimental-protected-slot-crossing", "storage-settings-drawer-movement-guard")
REMAINING = ("storage-settings-drawer-escape-cleanup",)
FAILED_STAGE = "accessories-experimental-protected-slot-crossing-cross-equipped-helmet"
SOURCE_ISSUES = [
    "candidate: client observations incomplete: " + FAILED_STAGE,
    "candidate: required scenario set is incomplete or different",
    "Candidate guard not proven: " + COMPLETED_GUARDS[0],
    "Candidate guard not proven: " + COMPLETED_GUARDS[1],
]
ALLOWED_CHANGES = {
    ".github/workflows/parity.yml", "parity-harness/build.gradle",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java",
    "scripts/resume_native_guards.py", "scripts/summarize_native_guard_resume.py",
}


def source_equivalence(workspace: Path) -> dict:
    def git(*args: str) -> str:
        return subprocess.check_output(["git", *args], cwd=workspace, text=True, stderr=subprocess.DEVNULL).strip()
    require(git("rev-parse", "HEAD") == os.environ["GITHUB_SHA"], "checkout_identity_changed")
    require(git("merge-base", SOURCE_COMMIT, "HEAD") == SOURCE_COMMIT, "source_not_an_ancestor")
    paths = git("diff", "--name-only", SOURCE_COMMIT, "HEAD").splitlines()
    require(all(path in ALLOWED_CHANGES or path == "README.md"
                or path.startswith("docs/") and path.endswith(".md") for path in paths),
            "product_or_shared_fixture_changed_reuse_refused")
    require(not git("diff", "--name-only", SOURCE_COMMIT, "HEAD", "--", "src", "build.gradle",
                    "gradle.properties", "settings.gradle", "scripts/prepare_parity_fixtures.py",
                    "scripts/run_parity_client.sh", "parity-harness/src/main/resources"),
            "production_tests_or_shared_setup_changed")
    return {"source_commit": SOURCE_COMMIT, "current_commit": os.environ["GITHUB_SHA"],
            "changed_paths": paths, "product_and_headless_and_dedicated_sources_identical": True,
            "physical_input_and_dependency_settings_unchanged": True,
            "meaning": "Only diagnostic continuation, the unfinished helmet lookup and documentation changed; the product is not rebuilt."}


def main() -> int:
    require(os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH,
            "not_authorized_free_hosted_branch")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    evidence = safe_directory(workspace, "parity-evidence")
    require(not evidence.exists(), "evidence_already_exists")
    evidence.mkdir()
    manifest = {"status": "verifying", "source_run_id": SOURCE_RUN, "source_commit": SOURCE_COMMIT,
                "source_artifact_id": SOURCE_ARTIFACT, "source_archive_sha256": SOURCE_ARCHIVE_SHA256,
                "source_run": f"https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}",
                "retained_assembly_run": PREVIOUS_RUN, "retained_assembly_commit": PREVIOUS_COMMIT,
                "retained_artifact_id": PREVIOUS_ARTIFACT, "retained_archive_sha256": PREVIOUS_ARCHIVE_SHA256,
                "assembly_commit": os.environ["GITHUB_SHA"], "assembly_run": os.environ["GITHUB_RUN_ID"],
                "candidate_rebuilt": False, "headless_reexecuted": False, "dedicated_reexecuted": False,
                "legacy_reexecuted": False, "only_new_scenarios": list(REMAINING),
                "originals_modified": False, "original_files": [], "full_pack_parity": False, "removal_clearance": False}
    try:
        manifest["source_equivalence"] = source_equivalence(workspace)
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        run = api_json(REPOSITORY, f"actions/runs/{PREVIOUS_RUN}", token)
        require(run.get("head_sha") == PREVIOUS_COMMIT and run.get("head_branch") == BRANCH
                and run.get("status") == "completed" and run.get("conclusion") == "failure", "source_run_changed")
        artifact = api_json(REPOSITORY, f"actions/artifacts/{PREVIOUS_ARTIFACT}", token)
        require(artifact.get("name") == "inventory-flow-native-parity-" + PREVIOUS_COMMIT
                and artifact.get("expired") is False and artifact.get("size_in_bytes") == PREVIOUS_ARCHIVE_SIZE
                and artifact.get("digest") == "sha256:" + PREVIOUS_ARCHIVE_SHA256
                and artifact.get("workflow_run", {}).get("id") == PREVIOUS_RUN, "source_artifact_changed")
        data = fetch(f"https://api.github.com/repos/{REPOSITORY}/actions/artifacts/{PREVIOUS_ARTIFACT}/zip", token)
        require(len(data) == PREVIOUS_ARCHIVE_SIZE and sha256(data) == PREVIOUS_ARCHIVE_SHA256, "source_archive_changed")
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            members = checked_members(archive)
            prior = json.loads(archive.read("prior/fixture-provenance.json"))
            summary = json.loads(archive.read("prior/native-parity-summary.json"))
            report = json.loads(archive.read("prior/candidate/result.json"))
            guard_summary = json.loads(archive.read("native-guard-summary.json"))
            guard_report = json.loads(archive.read("candidate/result.json"))
            chain = json.loads(archive.read("native-resume.json"))
            require(chain.get("status") == "verified_reused" and chain.get("source_commit") == SOURCE_COMMIT
                    and chain.get("source_archive_sha256") == SOURCE_ARCHIVE_SHA256
                    and len(chain.get("original_files", [])) == 209, "original_build_evidence_chain_changed")
            for record in chain["original_files"]:
                require(sha256(archive.read(record["file"])) == record["sha256"], "original_build_evidence_changed")
            require(guard_summary.get("integrity_issues") == ["Remaining-guard client incomplete: final-close", "Final physical cleanup is missing"]
                    and guard_report.get("status") == "infrastructure_failed" and guard_report.get("failed_stage") == "final-close"
                    and guard_report.get("commit") == PREVIOUS_COMMIT and str(guard_report.get("actual_run")) == str(PREVIOUS_RUN),
                    "unexpected_prior_guard_failure")
            guard_rows = guard_report["scenario_results"]
            require(tuple(row["id"] for row in guard_rows) == COMPLETED_GUARDS, "prior_guard_set_changed")
            for row in guard_rows:
                require(row.get("input_method") == "physical_x11" and row.get("conservation_passed") is True
                        and row.get("protected_unchanged") is True and row.get("outcome", {}).get("guard_observed") is True,
                        "completed_native_guard_not_passed")
                before, after = (json.loads(archive.read(row[phase])) for phase in ("before", "after"))
                require(before.get("synthetic_data_only") is True and after.get("synthetic_data_only") is True
                        and before.get("component_identity_totals") == after.get("component_identity_totals"),
                        "completed_native_guard_totals_changed")
            require(len(guard_summary.get("original_captures", [])) == PREVIOUS_CAPTURE_COUNT, "prior_guard_capture_set_changed")
            for shot in guard_summary["original_captures"]:
                require(sha256(archive.read(shot["file"])) == shot["sha256"], "prior_guard_capture_changed")
            require(summary["integrity_issues"] == SOURCE_ISSUES and summary["commit"] == SOURCE_COMMIT
                    and set(summary["closed_six_gap_targets"]) == set(SIX_GAPS), "source_has_unqualified_results")
            require(report.get("status") == "infrastructure_failed" and report.get("failed_stage") == FAILED_STAGE
                    and str(report.get("actual_run")) == str(SOURCE_RUN) and report.get("commit") == SOURCE_COMMIT
                    and report.get("input_method") == "physical_x11", "unexpected_source_failure")
            rows = report["scenario_results"]
            require(tuple(row["id"] for row in rows) == (*SCENARIOS, "accessories-experimental-focused-control"),
                    "completed_source_scenarios_changed")
            for row in rows:
                require(row.get("conservation_passed") is True and row.get("protected_unchanged") is True
                        and str(row.get("actual_run")) == str(SOURCE_RUN) and row.get("commit") == SOURCE_COMMIT,
                        "completed_source_safety_or_identity_failed")
                before, after = (json.loads(archive.read("prior/" + row[phase])) for phase in ("before", "after"))
                require(before["synthetic_data_only"] is True and after["synthetic_data_only"] is True
                        and before["component_identity_totals"] == after["component_identity_totals"], "source_totals_changed")
                if row["id"] in SIX_GAPS:
                    require(row["outcome"].get("function_observed") is True, "source_six_gap_not_passing")
            require(rows[-1]["outcome"].get("guard_observed") is True, "completed_native_focus_guard_failed")
            dedicated = json.loads(archive.read("prior/dedicated/client-results.json"))
            gate = json.loads(archive.read("prior/dedicated/evidence-gate.json"))
            require(dedicated.get("passed") is True and dedicated.get("commit") == SOURCE_COMMIT
                    and len(dedicated.get("checks", [])) == 47 and all(row["passed"] for row in dedicated["checks"])
                    and gate.get("passed") is True and gate.get("jar_sha256") == JAR_SHA256
                    and summary["candidate"]["matching_production_class_count"] == 34, "dedicated_source_not_passing")
            suites = summary["headless"]["suites"]
            require(sum(suite["tests"] for suite in suites) == 24
                    and all(suite["failures"] == suite["errors"] == suite["skipped"] == 0 for suite in suites),
                    "headless_source_not_passing")
            product = archive.read("jar/" + JAR)
            require(len(product) == JAR_SIZE and sha256(product) == JAR_SHA256
                    and report["packaged_candidate"]["sha256"] == JAR_SHA256
                    and report["packaged_candidate"]["loaded_from_mods"] is True, "source_exact_jar_changed")
            require(len(summary["original_captures"]) == 74, "source_capture_set_changed")
            for shot in summary["original_captures"]:
                require(sha256(archive.read("prior/" + shot["file"])) == shot["sha256"], "source_original_capture_changed")
            files = [name for name, info in members.items() if not info.is_dir()]
            require(len(files) == PREVIOUS_FILE_COUNT, "source_file_set_changed")
            for name in files:
                value = archive.read(members[name])
                target = safe_directory(workspace, str(evidence / "prior" / name))
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(value)
                manifest["original_files"].append({"file": "prior/" + name, "source_file": name,
                                                   "sha256": sha256(value), "bytes": len(value)})

        candidate = {"mod_id": "inventoryflow", "version": "0.1.0-beta.2", "filename": JAR,
                     "size": JAR_SIZE, "sha256": JAR_SHA256, "commit": SOURCE_COMMIT,
                     "run_id": SOURCE_RUN, "artifact_id": SOURCE_ARTIFACT}
        prepared = {"inventoryflow": product}
        candidate_metadata = inspect_jar(product, candidate)
        metadata = []
        old_pins = {pin["mod_id"]: pin for pin in prior["fixtures"]}
        for pin in NATIVE:
            require(all(pin[key] == old_pins[pin["mod_id"]][key] for key in ("filename", "version", "sha256")),
                    "native_pin_changed")
            value = fetch(pin["url"])
            metadata.append(inspect_jar(value, pin))
            prepared[pin["mod_id"]] = value
        require(all(STORAGE[key] == old_pins["anyastorage"][key] for key in ("filename", "version", "sha256")), "storage_pin_changed")
        storage, storage_metadata = artifact_jar(STORAGE, token)
        prepared["anyastorage"] = storage
        metadata.append(storage_metadata)
        metadata.append(candidate_metadata)
        runtime = safe_directory(workspace, "parity-harness/run-candidate")
        require(not runtime.exists(), "runtime_not_fresh")
        mods = runtime / "mods"
        mods.mkdir(parents=True)
        for pin in metadata:
            (mods / pin["filename"]).write_bytes(prepared[pin["mod_id"]])
        profile = {"runtime_directory": "parity-harness/run-candidate", "input_controller_ids": ["inventoryflow"],
                   "expected_mods": {pin["mod_id"]: pin["version"] for pin in metadata},
                   "mods": [{key: pin[key] for key in ("mod_id", "filename", "version", "sha256")} for pin in metadata]}
        write_settings(runtime, "candidate", profile)
        require(profile["mods"] == prior["variants"]["candidate"]["mods"], "candidate_module_set_changed")
        require(profile["settings_files"] == prior["variants"]["candidate"]["settings_files"], "sanitized_settings_changed")
        (evidence / "jar").mkdir()
        (evidence / "jar" / JAR).write_bytes(product)
        fixture = {**prior, "status": "prepared", "scope": "Native drawer/menu Escape cleanup only; original product and all passed guards reused",
                   "commit": os.environ["GITHUB_SHA"], "actions_run": os.environ["GITHUB_RUN_ID"],
                   "run": f"https://github.com/{REPOSITORY}/actions/runs/{os.environ['GITHUB_RUN_ID']}",
                   "candidate_commit": SOURCE_COMMIT, "candidate_rebuilt": False, "candidate_reused": True,
                   "fixtures": metadata, "variants": {"candidate": profile},
                   "candidate_deliverable": {"path": "jar/" + JAR, "sha256": JAR_SHA256, "size": JAR_SIZE,
                                             "source_commit": SOURCE_COMMIT, "source_run_id": SOURCE_RUN,
                                             "source_artifact_id": SOURCE_ARTIFACT}}
        write_json(evidence / "fixture-provenance.json", fixture)
        manifest.update({"status": "verified_reused", "reused_completed_candidate_scenarios": 26,
                         "reused_original_captures": PREVIOUS_CAPTURE_COUNT, "source_workflow_conclusion": "failure",
                         "source_failures_preserved": [FAILED_STAGE, "final-close"], "candidate_sha256": JAR_SHA256})
        write_json(evidence / "native-resume.json", manifest)
        print("Retained exact beta.2 JAR, 26 completed candidate observations, 23 legacy observations, 47 dedicated stages, 24 headless tests and 77 originals. Only the native Escape cleanup will run.")
        return 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        manifest.update({"status": "blocked", "reason": reason})
        write_json(evidence / "native-resume.json", manifest)
        print("Native continuation blocked: " + reason, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
