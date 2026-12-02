#!/usr/bin/env python3
"""Index unchanged native parity/guard originals with the last physical Escape boundary."""
from __future__ import annotations

import html
import json
import os
from pathlib import Path
import struct

from prepare_parity_fixtures import BRANCH, LEGACY, NATIVE, REPOSITORY, STORAGE, sha256, write_json
from resume_native_guards import (SOURCE_RUN, SOURCE_COMMIT, SOURCE_ARTIFACT, JAR, JAR_SHA256, JAR_SIZE,
                                  REMAINING, PREVIOUS_RUN, PREVIOUS_FILE_COUNT, PREVIOUS_CAPTURE_COUNT)


def main() -> int:
    if not (os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH):
        raise SystemExit("Consolidation requires the authorized free hosted branch.")
    root = Path(os.environ["GITHUB_WORKSPACE"]).resolve() / "parity-evidence"
    root.mkdir(exist_ok=True)
    commit, run = os.environ["GITHUB_SHA"], os.environ["GITHUB_RUN_ID"]
    url = f"https://github.com/{REPOSITORY}/actions/runs/{run}"
    issues, captures = [], []

    def check(condition: bool, message: str) -> bool:
        if not condition:
            issues.append(message)
        return condition

    def read(name: str) -> dict:
        try:
            value = json.loads((root / name).read_text())
            if not isinstance(value, dict):
                raise ValueError()
            return value
        except (OSError, ValueError):
            issues.append("Missing or invalid evidence: " + name)
            return {}

    def original(name: str, expected: str | None = None) -> bytes | None:
        path = root / name
        if not check(path.is_file() and not path.is_symlink() and path.resolve().is_relative_to(root),
                     "Invalid evidence path: " + name):
            return None
        value = path.read_bytes()
        if expected is not None:
            check(sha256(value) == expected, "Original bytes changed: " + name)
        return value

    reuse = read("native-resume.json")
    retained = read("prior/native-guard-summary.json")
    prior = read("prior/prior/native-parity-summary.json")
    fixture = read("fixture-provenance.json")
    report = read("candidate/result.json")
    check(reuse.get("status") == "verified_reused" and reuse.get("source_commit") == SOURCE_COMMIT
          and reuse.get("source_run_id") == SOURCE_RUN and reuse.get("candidate_sha256") == JAR_SHA256
          and reuse.get("originals_modified") is False, "Completed-evidence reuse was not verified")
    check(reuse.get("source_equivalence", {}).get("product_and_headless_and_dedicated_sources_identical") is True,
          "Unchanged product/source equivalence is not established")
    for record in reuse.get("original_files", []):
        original(record["file"], record["sha256"])
    check(len(reuse.get("original_files", [])) == PREVIOUS_FILE_COUNT, "Prior file set is incomplete")
    product = original("jar/" + JAR, JAR_SHA256)
    check(product is not None and len(product) == JAR_SIZE, "Original candidate JAR is incomplete")
    pin = fixture.get("candidate_deliverable", {})
    check(pin.get("source_commit") == SOURCE_COMMIT and pin.get("source_run_id") == SOURCE_RUN
          and pin.get("source_artifact_id") == SOURCE_ARTIFACT and fixture.get("candidate_rebuilt") is False
          and fixture.get("candidate_reused") is True, "Candidate was substituted or rebuilt")
    check(str(report.get("actual_run")) == run and report.get("commit") == commit
          and report.get("status") == "completed_observations" and report.get("infrastructure_success") is True,
          "Remaining-guard client incomplete: " + str(report.get("failed_stage", report.get("error", "missing"))))
    versions = report.get("runtime_versions", {})
    check(versions.get("minecraft") == "1.21.1" and versions.get("neoforge") == "21.1.249"
          and versions.get("java_major") == 21, "Continuation runtime version is not established")
    packaged = report.get("packaged_candidate", {})
    check(packaged.get("sha256") == JAR_SHA256 and packaged.get("candidate_commit") == SOURCE_COMMIT
          and str(packaged.get("candidate_build_run")) == str(SOURCE_RUN) and packaged.get("loaded_from_mods") is True,
          "Continuation did not load the original exact external JAR")
    loaded = {mod.get("id"): mod for mod in report.get("loaded_mods", [])}
    check(not {pin["mod_id"] for pin in LEGACY}.intersection(loaded), "Continuation mixed legacy input controllers")
    for pin in (*NATIVE, STORAGE):
        actual = loaded.get(pin["mod_id"], {})
        check(actual.get("version") == pin["version"] and actual.get("sha256") == pin["sha256"],
              "Continuation native dependency identity differs: " + pin["mod_id"])
    rows = report.get("scenario_results", [])
    check(tuple(row.get("id") for row in rows) == REMAINING, "Only the unfinished native Escape boundary must run")
    for row in rows:
        check(row.get("input_method") == "physical_x11" and row.get("conservation_passed") is True
              and row.get("protected_unchanged") is True and row.get("outcome", {}).get("guard_observed") is True
              and row.get("outcome", {}).get("server_menu_closed_to_inventory") is True
              and row.get("outcome", {}).get("first_escape_only_closes_drawer") is True
              and row.get("outcome", {}).get("held_W_release_on_second_escape") is True,
              "Remaining guard not proven: " + row["id"])
        snapshots = [read(row[phase]) for phase in ("before", "after")]
        check(all(snap.get("synthetic_data_only") is True for snap in snapshots)
              and snapshots[0].get("component_identity_totals") == snapshots[1].get("component_identity_totals"),
              "Authoritative component totals changed: " + row["id"])
    cleanup = report.get("input_cleanup", [])
    check(bool(cleanup) and all(item.get("movement_keys_released") is True
                              and item.get("physical_w_released", True) is True for item in cleanup),
          "Continuation input cleanup failed")
    check(any(item.get("check") == "after_final_close" for item in cleanup), "Final physical cleanup is missing")

    # The index relocates references; original reports, images, logs and their
    # run/commit/JAR metadata remain byte-for-byte untouched under prior/.
    for shot in retained.get("original_captures", []):
        name = "prior/" + shot["file"]
        if original(name, shot["sha256"]) is not None:
            captures.append({**shot, "file": name, "source_file": shot["file"], "reused": True})
    new_shots = [shot for row in rows for shot in row.get("captures", [])] + report.get("supplemental_captures", [])
    if report.get("failure_screenshot"):
        new_shots.append({"file": report["failure_screenshot"], "scenario": report.get("failed_stage", "failure"),
                          "run": run, "commit": commit, "scope": "Original failure frame; no passing guard claim"})
    for path in sorted((root / "candidate").glob("screenshots/*.png")):
        name = path.relative_to(root).as_posix()
        entries = [entry for entry in new_shots if entry.get("file") == name]
        shot = entries[0] if entries else {"file": name, "scenario": path.stem, "run": run, "commit": commit,
                                         "scope": "External diagnostic frame outside a completed guard"}
        value = original(name)
        if value is None:
            continue
        if not check(len(value) >= 24 and value[:8] == b"\x89PNG\r\n\x1a\n" and value[12:16] == b"IHDR",
                     "Invalid original PNG: " + name):
            continue
        check(str(shot.get("run", shot.get("actual_run"))) == run and shot.get("commit") == commit,
              "New screenshot identity differs: " + name)
        passed = any(row.get("id") == shot.get("scenario") and row.get("outcome", {}).get("guard_observed") is True for row in rows)
        captures.append({**shot, "variant": "candidate-continuation", "actual_run": url,
                         "status": "Guard observed" if passed else "Diagnostic / incomplete coverage",
                         "scope": shot.get("scope", "Actual physical-input native guard; not full-pack parity"),
                         "jar_sha256": JAR_SHA256, "candidate_source_commit": SOURCE_COMMIT,
                         "reused": False, "original_unedited": True, "sha256": sha256(value),
                         "pixels": list(struct.unpack(">II", value[16:24]))})
    check(len(prior.get("closed_six_gap_targets", [])) == 6, "Six original direct parity matches are missing")
    check(len([shot for shot in captures if shot["reused"]]) == PREVIOUS_CAPTURE_COUNT, "Prior capture index is incomplete")
    for scenario in REMAINING:
        check(any(shot.get("scenario") == scenario and not shot["reused"] for shot in captures),
              "Missing original guard screenshot: " + scenario)
    summary = {
        "status": "scoped_followup_passed" if not issues else "incomplete_or_failed",
        "assembly_commit": commit, "assembly_run": url, "artifact_name": "inventory-flow-native-parity-" + commit,
        "candidate": prior.get("candidate", {}), "candidate_rebuilt": False,
        "new_guard_launch": {"commit": commit, "run": url, "scenarios": rows, "input_cleanup": cleanup},
        "retained_source_run": f"https://github.com/{REPOSITORY}/actions/runs/{PREVIOUS_RUN}",
        "retained_product_build_run": f"https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}",
        "retained_raw_summary": "prior/native-guard-summary.json",
        "retained_original_launch_status": "Six native matches and three additional guards passed; the later fixture expected the first drawer Escape to close the entire menu. Both original failures remain unchanged.",
        "six_gap_targets": prior.get("six_gap_targets", []),
        "closed_six_gap_targets": prior.get("closed_six_gap_targets", []),
        "comparisons": prior.get("comparisons", []), "comparisons_base_directory": "prior/prior/",
        "retained_completed_candidate_scenarios": 26, "retained_legacy_scenarios": 23,
        "retained_dedicated_stages": 47, "retained_headless_tests": 24,
        "headless_scope": "Original hosted logs/XML/HTML from run 46842852072; no screenshot exists and no tests were repeated",
        "dedicated_scope": prior.get("dedicated", {}),
        "dedicated_base_directory": "prior/prior/",
        "retained_guard_sources": [
            {"file": "prior/candidate/result.json", "run": f"https://github.com/{REPOSITORY}/actions/runs/{PREVIOUS_RUN}",
             "scope": "Protected native-slot crossing and settings-drawer movement suppression both passed"},
            {"file": "prior/prior/candidate/result.json", "run": f"https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}",
             "scope": "Six direct legacy matches, native focus suppression, held-key focus loss and close"},
        ],
        "original_captures": captures, "integrity_issues": issues,
        "limitations": prior.get("limitations", []), "full_pack_parity": False, "removal_clearance": False,
    }
    write_json(root / "native-guard-summary.json", summary)
    lines = [
        "# Inventory Flow: native parity follow-up",
        "", "Status: " + summary["status"] + ". No four-mod removal clearance.",
        "", "## Exact unchanged candidate",
        "", f"- JAR: {JAR}", f"- Size: {JAR_SIZE} bytes", f"- SHA-256: {JAR_SHA256}",
        f"- Product/build commit: {SOURCE_COMMIT}",
        f"- Product/build and completed native/dedicated run: https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}",
        f"- Final Escape-boundary continuation commit: {commit}", f"- Final continuation run: {url}",
        "", "## Evidence and scope",
        "", "All six targeted behaviors are directly matched against the retained separate legacy launch.",
        "The candidate has 26 retained completed observations, including native focus, protected crossing and settings-drawer suppression.",
        "Only the native two-stage Escape boundary is executed here with the same external candidate JAR.",
        "The earlier failure is retained unchanged under prior/; completing a guard later does not change that run's conclusion.",
        "", "The 47 dedicated stages and 24 headless tests retain run 46842852072 and its exact production-byte proof.",
        "Dedicated item gestures are programmatic with physical movement/focus input; its separate vanilla server has no Inventory Flow.",
        "Headless checks have logs/XML/HTML and no screenshot. Native guards use physical X11 input and original in-game captures.",
        "", f"Original screenshots indexed: {len(captures)}. Open index.html or native-guard-summary.json for each scenario, source run, commit and JAR.",
        "", "## New guard results", "",
    ]
    lines.extend(f"- {scenario}: " + ("observed" if any(row.get("id") == scenario and row.get("outcome", {}).get("guard_observed") is True for row in rows)
                                               else "not proven") for scenario in REMAINING)
    lines.extend(["", "## Integrity issues", ""] + (["- " + issue for issue in issues] or ["None."]))
    lines.extend(["", "## Remaining limits", ""] + ["- " + value for value in summary["limitations"]])
    (root / "NATIVE_PARITY_REPORT.md").write_text("\n".join(lines) + "\n")
    cards = []
    for shot in captures:
        cards.append('<article><h2>' + html.escape(shot["scenario"]) + '</h2><p>' +
                     html.escape(shot.get("status", "Original capture")) + '</p><a href="' + html.escape(shot["file"]) +
                     '"><img loading="lazy" src="' + html.escape(shot["file"]) + '"></a><p>' +
                     html.escape(shot.get("scope", "")) + '</p><p><a href="' + html.escape(shot["actual_run"]) +
                     '">Actual run</a> · commit ' + html.escape(shot["commit"]) + '</p><p>JAR: ' +
                     html.escape(str(shot.get("jar_sha256", shot.get("controller_sha256", "See source identity")))) + '</p></article>')
    page = ('<!doctype html><meta charset="utf-8"><title>Inventory Flow native parity evidence</title>'
            '<style>body{font:16px system-ui;background:#101827;color:#edf2fa;margin:24px}a{color:#9bd6ff}'
            'main{display:grid;grid-template-columns:repeat(auto-fit,minmax(420px,1fr));gap:20px}'
            'article{background:#1c2a40;padding:16px;border-radius:12px;overflow-wrap:anywhere}img{width:100%;height:auto}'
            'h2{font-size:18px}p{line-height:1.5}</style><h1>Inventory Flow: native parity follow-up</h1><p>' +
            html.escape(summary["status"]) + ' · no four-mod removal clearance</p><p><a href="NATIVE_PARITY_REPORT.md">Report</a> · '
            '<a href="native-guard-summary.json">Structured results</a> · <a href="jar/' + JAR + '">Exact test JAR</a></p>'
            '<p>Original captures keep their actual run/commit. Headless checks have no screenshots.</p><main>' +
            "".join(cards) + "</main>")
    (root / "index.html").write_text(page)
    checksums = [sha256(path.read_bytes()) + "  " + path.relative_to(root).as_posix()
                 for path in sorted(root.rglob("*")) if path.is_file() and path != root / "SHA256SUMS.txt"]
    (root / "SHA256SUMS.txt").write_text("\n".join(checksums) + "\n")
    print(f"Native continuation: {summary['status']}; {len(captures)} original PNGs; {len(issues)} integrity issues; no removal clearance.")
    return 1 if issues else 0


if __name__ == "__main__":
    raise SystemExit(main())
