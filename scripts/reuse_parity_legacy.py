#!/usr/bin/env python3
"""Retain the original legacy control, including its documented failing wheel case.

Only the six directly observed, safe passing native cases are parity baselines.
No legacy client is launched and no original result or capture is rewritten.
"""
from __future__ import annotations

import ast
from concurrent.futures import ThreadPoolExecutor
import io
import json
import os
from pathlib import Path
import re
import struct
import sys
import zipfile

from prepare_parity_fixtures import (
    BRANCH, LEGACY, NATIVE, REPOSITORY, STORAGE, FixtureBlocked,
    api_json, checked_members, fetch, require, safe_directory, sha256, write_json,
)
from reuse_parity_candidate import SCENARIOS

SOURCE_RUN = 46819532221
SOURCE_COMMIT = "bdf8d7902934f8516a04d2022b55216c3fc284e6"
SOURCE_ARTIFACT = 15575572829
SOURCE_ARCHIVE_SHA256 = "bff0a47189b3299c0cb64b5770f220c5dbee2b97aeac70287909b245faf2aaf9"
SOURCE_ARCHIVE_SIZE = 4762910
SOURCE_NAME = "inventory-flow-packaged-parity-" + SOURCE_COMMIT
DRIVER = "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java"
SIX_GAPS = (
    "accessories-experimental-left-drag-gather",
    "accessories-experimental-right-drag-distribute",
    "accessories-experimental-movement-enabled",
    "accessories-original-left-drag-gather",
    "accessories-original-movement-enabled",
    "storage-movement-enabled",
)
KNOWN_WHEEL = "accessories-experimental-wheel-down"
SHARED_METHODS = (
    "begin", "end", "gather", "distribute", "wheel", "sort", "shiftDrag", "movement", "movementHold", "typing",
    "storageFavorite", "storageWheel", "closeScreen", "open", "nativeReady", "resetFixture", "seedSort", "teleport",
    "snapshot", "protectedSame", "serverDistance", "addTotal", "data", "copy", "same", "count", "orderedAndMerged",
    "pointPlayer", "pointChest", "point", "verifyHover", "boxCenter", "openOriginal",
)
OLD_SCOPE = "Inventory Flow deliberately cedes this custom screen; compare actual legacy movement result"
NEW_SCOPE = "Compare optional movement in the exact audited native screen/view; unsupported views remain native"


def java_method(source: str, name: str) -> str:
    starts = list(re.finditer(r"^    private static [^\n]*\b" + re.escape(name) + r"\(", source, re.M))
    require(len(starts) == 1, "shared_method_not_unique:" + name)
    start = starts[0].start()
    # All shared methods in this driver have declarations at four spaces; their
    # anonymous callbacks are indented farther. Include the trailing blank line.
    following = re.search(r"^    (?:@SuppressWarnings[^\n]* )?private static ", source[starts[0].end():], re.M)
    end = starts[0].end() + following.start() if following else len(source)
    return source[start:end]


def python_function(source: str, name: str) -> str:
    nodes = [node for node in ast.parse(source).body if isinstance(node, ast.FunctionDef) and node.name == name]
    require(len(nodes) == 1, "shared_setting_function_not_unique")
    node = nodes[0]
    return "\n".join(source.splitlines()[node.lineno - 1:node.end_lineno])


def verify_sources(workspace: Path) -> list[dict]:
    paths = (DRIVER, "scripts/prepare_parity_fixtures.py", "scripts/run_parity_client.sh",
             "parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityX11.java")

    def download(path: str) -> tuple[str, str]:
        return path, fetch(f"https://raw.githubusercontent.com/{REPOSITORY}/{SOURCE_COMMIT}/{path}",
                           limit=512 * 1024).decode("utf-8")

    with ThreadPoolExecutor(max_workers=4) as pool:
        previous = dict(pool.map(download, paths))
    records = []
    for path in paths:
        current = safe_directory(workspace, path).read_text(encoding="utf-8")
        prior = previous[path]
        if path == DRIVER:
            for name in SHARED_METHODS:
                first, second = java_method(prior, name), java_method(current, name)
                if name == "movement":
                    require(first.count(OLD_SCOPE) == 1 and second.count(NEW_SCOPE) == 1, "movement_scope_label_changed")
                    second = second.replace(NEW_SCOPE, OLD_SCOPE)
                require(first == second, "paired_action_or_measurement_changed:" + name)
                records.append({"path": path, "method": name, "sha256": sha256(first.encode()),
                                "comparison": "identical actions, setup and criteria; movement scope label alone updated"})
        elif path.endswith("prepare_parity_fixtures.py"):
            first, second = python_function(prior, "write_settings"), python_function(current, "write_settings")
            require(first == second, "audited_settings_writer_changed")
            records.append({"path": path, "method": "write_settings", "sha256": sha256(first.encode()), "comparison": "identical"})
        elif path.endswith("ParityX11.java"):
            # Tab is used only by the new native focus guard. The complete input
            # implementation for every original paired scenario stays identical.
            addition = '            case GLFW.GLFW_KEY_TAB -> "Tab";\n'
            require(addition not in prior and current.count(addition) == 1
                    and current.replace(addition, "") == prior, "physical_input_implementation_changed:" + path)
            records.append({"path": path, "sha256": sha256(prior.encode()),
                            "comparison": "identical baseline input implementation; additive Tab mapping for new guard only"})
        else:
            require(prior == current, "physical_input_implementation_changed:" + path)
            records.append({"path": path, "sha256": sha256(prior.encode()), "comparison": "identical"})
    return records


def main() -> int:
    require(os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH,
            "not_authorized_hosted_branch")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    evidence = safe_directory(workspace, "parity-evidence")
    destination = safe_directory(workspace, "parity-evidence/legacy")
    require(not destination.exists(), "legacy_evidence_already_exists")
    manifest = {
        "status": "verifying", "source_run_id": SOURCE_RUN, "source_commit": SOURCE_COMMIT,
        "source_run": f"https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}",
        "source_artifact_id": SOURCE_ARTIFACT, "source_artifact_zip_sha256": SOURCE_ARCHIVE_SHA256,
        "assembly_run": os.environ["GITHUB_RUN_ID"], "assembly_commit": os.environ["GITHUB_SHA"],
        "legacy_reexecuted": False, "originals_modified": False, "full_pack_parity": False, "removal_clearance": False,
        "qualified_six_gap_baselines": list(SIX_GAPS),
        "historical_exception": {
            "scenario": KNOWN_WHEEL, "source_workflow_conclusion": "failure",
            "meaning": "Legacy wheel moved one stone into a crafting input; the old ledger omits crafting inputs. "
                       "Its protection gate failed and its ledger falsely suggests a missing stone. Not deletion/duplication evidence, "
                       "not passing parity evidence, and not a behavior to reproduce. Original results remain unchanged.",
        },
    }
    try:
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        run = api_json(REPOSITORY, f"actions/runs/{SOURCE_RUN}", token)
        require(run.get("head_sha") == SOURCE_COMMIT and run.get("status") == "completed"
                and run.get("conclusion") == "failure", "source_run_identity_changed")
        artifact = api_json(REPOSITORY, f"actions/artifacts/{SOURCE_ARTIFACT}", token)
        require(artifact.get("name") == SOURCE_NAME and artifact.get("expired") is False
                and artifact.get("digest") == "sha256:" + SOURCE_ARCHIVE_SHA256
                and artifact.get("workflow_run", {}).get("id") == SOURCE_RUN, "source_artifact_identity_changed")
        data = fetch(f"https://api.github.com/repos/{REPOSITORY}/actions/artifacts/{SOURCE_ARTIFACT}/zip", token)
        require(len(data) == SOURCE_ARCHIVE_SIZE and sha256(data) == SOURCE_ARCHIVE_SHA256, "source_archive_changed")
        manifest["shared_action_source_checks"] = verify_sources(workspace)
        current = json.loads((evidence / "fixture-provenance.json").read_text())
        require(current.get("status") == "prepared" and current.get("candidate_rebuilt") is True, "new_candidate_not_prepared")
        with zipfile.ZipFile(io.BytesIO(data)) as bundle:
            members = checked_members(bundle)
            prior = json.loads(bundle.read("fixture-provenance.json"))
            require(prior["configuration_source"] == current["configuration_source"], "source_pack_settings_identity_changed")
            require(prior["variants"]["legacy"] == current["variants"]["legacy"], "legacy_fixture_or_settings_changed")
            for variant in ("candidate", "legacy"):
                require(prior["variants"][variant]["settings_files"] == current["variants"][variant]["settings_files"],
                        "variant_settings_changed")
            before = {pin["mod_id"]: pin for pin in prior["fixtures"]}
            after = {pin["mod_id"]: pin for pin in current["fixtures"]}
            for pin in (*NATIVE, *LEGACY, STORAGE):
                require(all(before[pin["mod_id"]][key] == after[pin["mod_id"]][key] == pin[key]
                            for key in ("filename", "version", "sha256")), "dependency_pin_changed")
            report = json.loads(bundle.read("legacy/result.json"))
            require(str(report.get("actual_run")) == str(SOURCE_RUN) and report.get("commit") == SOURCE_COMMIT
                    and report.get("status") == "completed_observations" and report.get("infrastructure_success") is True
                    and report.get("input_method") == "physical_x11" and report.get("full_pack_parity") is False,
                    "legacy_observations_not_complete")
            rows = report["scenario_results"]
            require(tuple(row["id"] for row in rows) == SCENARIOS, "legacy_scenario_set_changed")
            loaded = {mod["id"]: mod for mod in report["loaded_mods"]}
            require("inventoryflow" not in loaded, "legacy_contaminated_by_candidate")
            for pin in (*NATIVE, *LEGACY, STORAGE):
                mod = loaded.get(pin["mod_id"], {})
                origin = report["package_origins"].get(pin["mod_id"], {})
                require(mod.get("version") == pin["version"] and mod.get("sha256") == pin["sha256"]
                        and origin.get("sha256") == pin["sha256"] and origin.get("module_matches") is True,
                        "legacy_physical_package_identity_changed")
            for row in rows:
                require(str(row.get("actual_run")) == str(SOURCE_RUN) and row.get("commit") == SOURCE_COMMIT,
                        "legacy_row_identity_changed")
                if row["id"] != KNOWN_WHEEL:
                    require(row["conservation_passed"] is True and row["protected_unchanged"] is True, "unexpected_legacy_safety_failure")
                if row["id"] in SIX_GAPS:
                    require(row["outcome"].get("function_observed") is True, "six_gap_baseline_not_passing")
                for phase in ("before", "after"):
                    snapshot = json.loads(bundle.read(row[phase]))
                    require(snapshot.get("synthetic_data_only") is True, "legacy_snapshot_not_synthetic")
                for shot in row["captures"]:
                    require(str(shot.get("run")) == str(SOURCE_RUN) and shot.get("commit") == SOURCE_COMMIT,
                            "legacy_capture_identity_changed")
            selected = [name for name, info in members.items() if name.startswith("legacy/") and not info.is_dir()]
            require(len(selected) == 75 and sum(name.endswith(".png") for name in selected) == 25,
                    "legacy_original_file_set_changed")
            originals = []
            for name in sorted(selected):
                value = bundle.read(members[name])
                require(Path(name).suffix in (".json", ".jsonl", ".log", ".png"), "unexpected_legacy_file_type")
                if name.endswith(".png"):
                    require(value[:8] == b"\x89PNG\r\n\x1a\n" and value[12:16] == b"IHDR", "legacy_capture_invalid")
                    require(all(0 < n <= 8192 for n in struct.unpack(">II", value[16:24])), "legacy_capture_dimensions")
                target = safe_directory(workspace, str(evidence / name))
                require(not target.exists(), "legacy_original_would_be_replaced")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(value)
                originals.append({"file": name, "sha256": sha256(value), "bytes": len(value)})
            (evidence / "legacy-source-fixture.json").write_bytes(bundle.read("fixture-provenance.json"))
        manifest.update({"status": "verified_reused", "original_files": originals,
                         "same_native_dependencies_and_sanitized_settings": True,
                         "source_workflow_failed_case_retained": KNOWN_WHEEL})
        write_json(evidence / "legacy-reuse.json", manifest)
        print("Retained 23 original legacy observations and 25 original captures; six safe direct baselines qualified. No legacy rerun.")
        return 0
    except Exception as error:
        manifest.update({"status": "blocked", "reason": str(error) if isinstance(error, FixtureBlocked) else type(error).__name__})
        write_json(evidence / "legacy-reuse.json", manifest)
        print("Legacy reuse blocked: " + manifest["reason"], file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
