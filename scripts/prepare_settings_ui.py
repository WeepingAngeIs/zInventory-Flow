#!/usr/bin/env python3
"""Build identity, strict non-UI byte equivalence, and one fresh hosted visual fixture."""
from __future__ import annotations

import io
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import zipfile

from prepare_parity_fixtures import (
    BRANCH, NATIVE, REPOSITORY, STORAGE, FixtureBlocked, api_json, artifact_jar,
    checked_members, fetch, inspect_jar, require, safe_directory, sha256, write_json, write_settings,
)
from resume_native_guards import SOURCE_RUN, SOURCE_COMMIT, JAR as OLD_JAR, JAR_SHA256 as OLD_SHA, JAR_SIZE as OLD_SIZE
from prepare_storage_dedicated import ALLOWED as PREVIOUS_ALLOWED

VERSION = "0.1.0-beta.2-ui.1"
JAR = f"inventory-flow-neoforge-1.21.1-{VERSION}.jar"
RETAINED_RUN = 46933658999
RETAINED_COMMIT = "f2700d443d8eb8c078bcdf7696e3eee28391bf39"
RETAINED_ARTIFACT = 15636527369
RETAINED_SIZE = 9319076
RETAINED_SHA256 = "1bd6039855cb1758794dd56e2bc7d69eef75e847e0556c166b9a1a0f27967619"
SETTINGS = "src/main/java/dev/anya/inventoryflow/client/FlowSettingsScreen.java"
ALLOWED = PREVIOUS_ALLOWED | {
    SETTINGS, "gradle.properties", "scripts/prepare_settings_ui.py", "scripts/summarize_settings_ui.py",
    "parity-harness/src/main/java/dev/anya/inventoryflow/parity/SettingsUiDriver.java",
}


def compare_jars(old: bytes, new: bytes) -> dict:
    rows, changed, same = [], [], []
    with zipfile.ZipFile(io.BytesIO(old)) as before, zipfile.ZipFile(io.BytesIO(new)) as after:
        a = {n for n, e in checked_members(before).items() if not e.is_dir()}
        b = {n for n, e in checked_members(after).items() if not e.is_dir()}
        require(a == b, "packaged_entry_set_changed")
        for name in sorted(a):
            left, right = before.read(name), after.read(name)
            equal = left == right
            kind = "identical"
            if not equal:
                if re.fullmatch(r"dev/anya/inventoryflow/client/FlowSettingsScreen(?:\$[^/]+)?\.class", name):
                    kind = "owned_settings_ui"
                elif name in {"META-INF/neoforge.mods.toml", "META-INF/MANIFEST.MF"}:
                    require(left.replace(b"0.1.0-beta.2", VERSION.encode()) == right,
                            "non_version_metadata_changed:" + name)
                    kind = "version_only"
                else:
                    raise FixtureBlocked("non_ui_packaged_bytes_changed:" + name)
                changed.append(name)
            else:
                same.append(name)
            rows.append({"entry": name, "before_sha256": sha256(left), "after_sha256": sha256(right),
                         "bytes_equal": equal, "scope": kind})
    require("dev/anya/inventoryflow/client/FlowSettingsScreen.class" in changed, "settings_fix_not_packaged")
    require(all(not any(x in name for x in ("CiHarness", "CompatCiHarness", "OverlayCiProbe", "CiX11Input"))
                for name in same + changed), "diagnostic_class_packaged")
    return {"status": "only_owned_settings_and_version_changed", "all_non_ui_entries_identical": True,
            "source_candidate": {"commit": SOURCE_COMMIT, "run": SOURCE_RUN, "sha256": OLD_SHA},
            "current_sha256": sha256(new), "changed_entries": changed, "identical_entries": len(same), "entries": rows}


def main() -> int:
    require(os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH,
            "not_authorized_free_hosted_branch")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    evidence = safe_directory(workspace, "parity-evidence")
    require(not evidence.exists(), "evidence_already_exists")
    evidence.mkdir()
    commit, run_id = os.environ["GITHUB_SHA"], os.environ["GITHUB_RUN_ID"]
    manifest = {
        "status": "verifying", "assembly_commit": commit, "assembly_run": run_id,
        "candidate_rebuilt": True, "retained_run": RETAINED_RUN, "retained_commit": RETAINED_COMMIT,
        "retained_artifact": RETAINED_ARTIFACT, "retained_archive_sha256": RETAINED_SHA256,
        "original_files": [], "originals_modified": False, "full_pack_parity": False, "removal_clearance": False,
        "previous_gameplay_tests_reexecuted": False, "legacy_reexecuted": False, "headless_reexecuted": False,
        "scope": "Owned settings UI only; all existing gameplay evidence retains its original exact candidate and run",
    }
    try:
        def git(*args: str) -> str:
            return subprocess.check_output(["git", *args], cwd=workspace, text=True, stderr=subprocess.DEVNULL).strip()
        require(git("rev-parse", "HEAD") == commit, "checkout_identity_changed")
        require(git("merge-base", RETAINED_COMMIT, "HEAD") == RETAINED_COMMIT, "retained_commit_not_ancestor")
        changes = git("diff", "--name-only", SOURCE_COMMIT, "HEAD").splitlines()
        require(all(p in ALLOWED or p == "README.md" or p.startswith("docs/") and p.endswith(".md") for p in changes),
                "unscoped_source_change")
        production = git("diff", "--name-only", SOURCE_COMMIT, "HEAD", "--", "src", "build.gradle", "settings.gradle",
                         "gradle.properties", "scripts/prepare_parity_fixtures.py", "scripts/run_parity_client.sh",
                         "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityX11.java",
                         "parity-harness/src/main/resources").splitlines()
        require(set(production) == {SETTINGS, "gradle.properties"}, "non_ui_product_or_shared_fixture_changed")
        old_properties = subprocess.check_output(["git", "show", SOURCE_COMMIT + ":gradle.properties"], cwd=workspace)
        require(old_properties.replace(b"mod_version=0.1.0-beta.2\n", ("mod_version=" + VERSION + "\n").encode())
                == (workspace / "gradle.properties").read_bytes(), "unexpected_build_property_change")
        manifest["source_equivalence"] = {"changed_paths": changes, "production_changed_paths": production,
                                          "physical_input_and_native_settings_unchanged": True}
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        retained_run = api_json(REPOSITORY, f"actions/runs/{RETAINED_RUN}", token)
        require(retained_run.get("head_sha") == RETAINED_COMMIT and retained_run.get("head_branch") == BRANCH
                and retained_run.get("status") == "completed" and retained_run.get("conclusion") == "success",
                "retained_run_changed_or_unfinished")
        artifact = api_json(REPOSITORY, f"actions/artifacts/{RETAINED_ARTIFACT}", token)
        require(artifact.get("expired") is False and artifact.get("size_in_bytes") == RETAINED_SIZE
                and artifact.get("digest") == "sha256:" + RETAINED_SHA256
                and artifact.get("workflow_run", {}).get("id") == RETAINED_RUN, "retained_artifact_changed")
        data = fetch(f"https://api.github.com/repos/{REPOSITORY}/actions/artifacts/{RETAINED_ARTIFACT}/zip", token)
        require(len(data) == RETAINED_SIZE and sha256(data) == RETAINED_SHA256, "retained_archive_changed")
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            files = [name for name, entry in checked_members(archive).items() if not entry.is_dir()]
            require(len(files) == 342, "retained_file_count_changed")
            summary = json.loads(archive.read("storage-dedicated-summary.json"))
            require(summary.get("status") == "scoped_storage_dedicated_passed" and summary.get("integrity_issues") == []
                    and len(summary.get("original_captures", [])) == 88
                    and summary.get("case", {}).get("conservation_passed") is True
                    and summary.get("case", {}).get("protected_unchanged") is True, "retained_storage_pass_changed")
            chain = json.loads(archive.read("native-resume.json"))
            require(chain.get("status") == "verified_reused" and len(chain.get("original_files", [])) == 300,
                    "retained_evidence_chain_changed")
            for item in chain["original_files"]:
                require(sha256(archive.read(item["file"])) == item["sha256"], "retained_original_changed")
            for shot in summary["original_captures"]:
                require(shot.get("original_unedited") is True and sha256(archive.read(shot["file"])) == shot["sha256"],
                        "retained_capture_changed")
            prior = json.loads(archive.read("fixture-provenance.json"))
            old_product = archive.read("jar/" + OLD_JAR)
            require(len(old_product) == OLD_SIZE and sha256(old_product) == OLD_SHA, "original_candidate_changed")
            for name in files:
                value = archive.read(name)
                target = safe_directory(workspace, str(evidence / "prior" / name))
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(value)
                manifest["original_files"].append({"file": "prior/" + name, "source_file": name,
                                                   "bytes": len(value), "sha256": sha256(value)})
        product = (workspace / "build/libs" / JAR).read_bytes()
        equivalence = compare_jars(old_product, product)
        write_json(evidence / "jar-equivalence.json", equivalence)
        candidate = {"mod_id": "inventoryflow", "version": VERSION, "filename": JAR,
                     "size": len(product), "sha256": sha256(product), "commit": commit, "run_id": run_id}
        metadata, prepared = [], {"inventoryflow": product}
        prior_pins = {p["mod_id"]: p for p in prior["fixtures"]}
        for pin in NATIVE:
            require(all(pin[k] == prior_pins[pin["mod_id"]][k] for k in ("version", "filename", "sha256")), "native_pin_changed")
            value = fetch(pin["url"])
            metadata.append(inspect_jar(value, pin))
            prepared[pin["mod_id"]] = value
        require(all(STORAGE[k] == prior_pins["anyastorage"][k] for k in ("version", "filename", "sha256")), "storage_pin_changed")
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
        require([p for p in profile["mods"] if p["mod_id"] != "inventoryflow"]
                == [p for p in prior["variants"]["candidate"]["mods"] if p["mod_id"] != "inventoryflow"]
                and profile["settings_files"] == prior["variants"]["candidate"]["settings_files"],
                "shared_native_packages_or_settings_changed")
        (evidence / "jar").mkdir()
        (evidence / "jar" / JAR).write_bytes(product)
        (evidence / "server/requests").mkdir(parents=True)
        (evidence / "server/responses").mkdir()
        fixture = {
            **prior, "status": "prepared", "commit": commit, "actions_run": run_id,
            "run": f"https://github.com/{REPOSITORY}/actions/runs/{run_id}",
            "scope": "Owned compact/translucent settings at two actual rendered GUI scales, native physical entry and controls",
            "candidate_commit": commit, "candidate_reused": False, "candidate_rebuilt": True,
            "fixtures": metadata, "variants": {"candidate": profile},
            "server_packages": [p for p in profile["mods"] if p["mod_id"] != "inventoryflow"],
            "server_inventory_flow_installed": False, "server_diagnostic_mod_installed": False,
            "candidate_deliverable": {"path": "jar/" + JAR, "sha256": sha256(product), "size": len(product),
                                     "source_commit": commit, "source_run_id": run_id},
            "jar_equivalence": "jar-equivalence.json", "settings_ui_only": True,
        }
        write_json(evidence / "fixture-provenance.json", fixture)
        manifest.update({"status": "verified_ui_only_rebuild", "candidate_sha256": sha256(product),
                         "retained_original_captures": 88, "retained_original_files": 342,
                         "jar_equivalence": "jar-equivalence.json"})
        write_json(evidence / "settings-ui-reuse.json", manifest)
        print("Retained 342 files / 88 original captures. New packaged UI candidate; all non-UI entries byte-identical. No completed gameplay matrix rerun.")
        return 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        manifest.update({"status": "blocked", "reason": reason})
        write_json(evidence / "settings-ui-reuse.json", manifest)
        print("Settings UI preparation blocked: " + reason, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
