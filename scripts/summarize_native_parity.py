#!/usr/bin/env python3
"""Consolidate original native-parity, dedicated and headless evidence without relabeling it."""
from __future__ import annotations

import html
import json
import os
from pathlib import Path
import shutil
import struct
import xml.etree.ElementTree as ET
import zipfile

from prepare_parity_fixtures import BRANCH, LEGACY, NATIVE, REPOSITORY, STORAGE, sha256
from reuse_parity_candidate import SCENARIOS
from reuse_parity_legacy import SIX_GAPS, KNOWN_WHEEL, SOURCE_RUN, SOURCE_COMMIT

EXTRA_GUARDS = (
    "accessories-experimental-focused-control",
    "accessories-experimental-protected-slot-crossing",
    "storage-settings-drawer-movement-guard",
)
JAR = "inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar"
LIMITATIONS = [
    "No four-mod removal clearance. This is a bounded disposable fixture, not the actual complete Unyielding pack.",
    "Anya Storage uses the authorized beta.9-camera artifact matching the recorded version. Installed live JAR byte identity was not supplied.",
    "Accessories Flow dragging is restricted to the 27 ordinary main-player slots. Hotbar, crafting, equipment, shift-transfer, wheel and sort remain native.",
    "Storage item controls, ownership/session rules, favorites and scrolling remain native. Flow movement is limited to a physically opened cube view of the pinned version; drawers, remote/tablet/private views remain disabled.",
    "Accessories original-screen selection uses its real server opening API. Experimental opening is physical F12; all measured native-fixture gestures are real X11 input.",
    "The reused legacy wheel case changed a crafting input. Its old ledger omits that input; it is not evidence of item loss or duplication. The failing raw result is retained, excluded from the six passing baselines, and is not reproduced as a desired behavior.",
    "The old legacy held-key-close observation did not clear movement until physical release. The new candidate must pass its own close/focus guards.",
    "The focused native A/B uses separate launches with an integrated server. The separate mod-free dedicated test uses matching production class bytes plus an excluded diagnostic driver and programmatic inventory gestures, with real physical movement/focus input.",
    "No new native-screen EMI/JEI/Reliable EMI, SophisticatedCore sort, full-pack, remote Storage, proprietary currency/ghost/locked-slot or other-version parity is claimed. Unknown screens and versions fail closed.",
    "No live, Windows TEST, staging, release, merge, or publication was performed. Only synthetic disposable fixture data is included.",
]


def main() -> int:
    if not (os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH):
        raise SystemExit("Evidence assembly is restricted to the authorized free hosted branch.")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    root = workspace / "parity-evidence"
    root.mkdir(exist_ok=True)
    commit, run = os.environ["GITHUB_SHA"], os.environ["GITHUB_RUN_ID"]
    run_url = f"https://github.com/{REPOSITORY}/actions/runs/{run}"
    issues, shots, comparisons = [], [], []

    def check(condition: bool, message: str) -> bool:
        if not condition:
            issues.append(message)
        return condition

    def read(path: Path, label: str) -> dict:
        try:
            value = json.loads(path.read_text(encoding="utf-8"))
            if not isinstance(value, dict):
                raise ValueError()
            return value
        except (OSError, ValueError, UnicodeError):
            issues.append(label + ": missing or invalid result")
            return {}

    def relative(value: str) -> Path | None:
        path = root / value
        if not path.is_file() or path.is_symlink() or not path.resolve().is_relative_to(root):
            issues.append("Invalid evidence reference: " + value)
            return None
        return path

    fixture = read(root / "fixture-provenance.json", "fixture")
    check(fixture.get("status") == "prepared" and fixture.get("candidate_rebuilt") is True, "New candidate fixture incomplete")
    candidate = fixture.get("candidate_deliverable", {})
    check(candidate.get("source_commit") == commit and str(candidate.get("source_run_id")) == run,
          "Candidate build run or commit differs from this job")
    jar = root / "jar" / JAR
    jar_hash = sha256(jar.read_bytes()) if jar.is_file() else None
    check(jar_hash is not None and jar_hash == candidate.get("sha256"), "Exact candidate JAR is missing or changed")
    product_class_count = 0
    if jar.is_file():
        try:
            with zipfile.ZipFile(jar) as package:
                for name in package.namelist():
                    check(not any(marker in name for marker in ("CiHarness", "CiX11Input", "OverlayCiProbe", "ParityDriver")),
                          "Diagnostic code leaked into candidate: " + name)
                    if name.endswith(".class"):
                        compiled = workspace / "build/classes/java/main" / name
                        check(compiled.is_file() and compiled.read_bytes() == package.read(name),
                              "Dedicated production class differs from packaged JAR: " + name)
                        product_class_count += 1
        except (OSError, zipfile.BadZipFile):
            issues.append("Candidate package could not be inspected")
    reuse = read(root / "legacy-reuse.json", "legacy reuse")
    check(reuse.get("status") == "verified_reused" and reuse.get("source_run_id") == SOURCE_RUN
          and reuse.get("source_commit") == SOURCE_COMMIT and reuse.get("originals_modified") is False,
          "Legacy reuse is not verified")
    for record in reuse.get("original_files", []):
        path = relative(record["file"])
        check(path is not None and sha256(path.read_bytes()) == record["sha256"], "Reused original changed: " + record["file"])

    sources = {
        "candidate": {"run": run, "commit": commit, "reused": False, "jar_sha256": jar_hash},
        "legacy": {"run": str(SOURCE_RUN), "commit": SOURCE_COMMIT, "reused": True,
                   "controller_sha256": {pin["mod_id"]: pin["sha256"] for pin in LEGACY}},
    }
    reports, rows = {}, {}

    def capture(value: dict, variant: str, status: str, scope: str | None = None) -> None:
        name = value.get("file", "")
        if any(shot["file"] == name for shot in shots):
            return
        path = relative(name)
        if path is None:
            return
        data = path.read_bytes()
        if not check(len(data) >= 24 and data[:8] == b"\x89PNG\r\n\x1a\n" and data[12:16] == b"IHDR",
                     "Invalid original PNG: " + name):
            return
        source = sources[variant]
        check(str(value.get("actual_run", value.get("run"))) == source["run"] and value.get("commit") == source["commit"],
              "Capture source identity differs: " + name)
        shots.append({"file": name, "scenario": value.get("scenario", path.stem), "variant": variant,
                      "screen_class": value.get("screen_class"), "status": status,
                      "scope": scope or value.get("scope", "Actual rendered fixture; observations and snapshots determine the result"),
                      "actual_run": f"https://github.com/{REPOSITORY}/actions/runs/{source['run']}",
                      "commit": source["commit"], "reused": source["reused"], "original_unedited": True,
                      "sha256": sha256(data), "pixels": list(struct.unpack(">II", data[16:24])),
                      "jar_sha256": source.get("jar_sha256"), "controller_sha256": source.get("controller_sha256")})

    for variant in ("candidate", "legacy"):
        report = read(root / variant / "result.json", variant)
        reports[variant] = report
        source = sources[variant]
        check(str(report.get("actual_run")) == source["run"] and report.get("commit") == source["commit"],
              variant + ": observation source identity differs")
        check(report.get("infrastructure_success") is True and report.get("status") == "completed_observations",
              variant + ": client observations incomplete: " + str(report.get("failed_stage", report.get("error", "missing"))))
        runtime = report.get("runtime_versions", {})
        check(runtime.get("minecraft") == "1.21.1" and runtime.get("neoforge") == "21.1.249" and runtime.get("java_major") == 21,
              variant + ": runtime versions not established")
        loaded = {mod.get("id"): mod for mod in report.get("loaded_mods", [])}
        expected = (*NATIVE, STORAGE, *LEGACY) if variant == "legacy" else (*NATIVE, STORAGE)
        for pin in expected:
            actual = loaded.get(pin["mod_id"], {})
            check(actual.get("version") == pin["version"] and actual.get("sha256") == pin["sha256"],
                  variant + ": exact native/control JAR not proven: " + pin["mod_id"])
        if variant == "candidate":
            packaged = report.get("packaged_candidate", {})
            check(packaged.get("sha256") == jar_hash and packaged.get("loaded_from_mods") is True
                  and packaged.get("candidate_commit") == commit, "Candidate did not load the exact deliverable as an external JAR")
            check(not {pin["mod_id"] for pin in LEGACY}.intersection(loaded), "Candidate launch included legacy input mods")
        else:
            check("inventoryflow" not in loaded, "Legacy launch included Inventory Flow")
        rows[variant] = {row["id"]: row for row in report.get("scenario_results", [])}
        expected_ids = set(SCENARIOS) | (set(EXTRA_GUARDS) if variant == "candidate" else set())
        check(set(rows[variant]) == expected_ids, variant + ": required scenario set is incomplete or different")
        for row in rows[variant].values():
            historical_exception = variant == "legacy" and row["id"] == KNOWN_WHEEL
            if not historical_exception:
                check(row.get("conservation_passed") is True and row.get("protected_unchanged") is True,
                      variant + ": component totals/protection failed: " + row["id"])
            check(row.get("input_method") == "physical_x11", variant + ": physical entry point not proven: " + row["id"])
            snapshots = [read(root / row[phase], variant + ": " + row["id"] + " " + phase) for phase in ("before", "after")]
            for snap in snapshots:
                check(snap.get("synthetic_data_only") is True, variant + ": snapshot provenance missing")
            if not historical_exception:
                check(snapshots[0].get("component_identity_totals") == snapshots[1].get("component_identity_totals"),
                      variant + ": authoritative component totals differ: " + row["id"])
            outcome = row.get("outcome", {})
            for shot in row.get("captures", []):
                capture(shot, variant, "historical protection/ledger failure" if historical_exception else
                        "guard observed" if outcome.get("guard_observed") is True else
                        "function observed" if outcome.get("function_observed") is True else "function not observed / native scope")
        for shot in report.get("supplemental_captures", []):
            capture(shot, variant, "Supplemental visual/input evidence; see assertions")
        if report.get("failure_screenshot"):
            capture({"file": report["failure_screenshot"], "scenario": report.get("failed_stage", "incomplete-client"),
                     "run": source["run"], "commit": source["commit"], "scope": "Original frame at failure; no passing scenario claim"},
                    variant, "Client failure")

    required_positive = set(SIX_GAPS) | {scenario for scenario in SCENARIOS
        if (scenario.startswith(("inventory-", "chest-")) and scenario != "inventory-movement-default" and not scenario.endswith("-typing"))}
    required_positive |= {"storage-middle-click-favorite", "storage-wheel-navigation"}
    for scenario in required_positive:
        check(rows["candidate"].get(scenario, {}).get("outcome", {}).get("function_observed") is True,
              "Candidate function not proven: " + scenario)
    for scenario in (*EXTRA_GUARDS, "inventory-search-typing", "storage-search-typing"):
        check(rows["candidate"].get(scenario, {}).get("outcome", {}).get("guard_observed") is True,
              "Candidate guard not proven: " + scenario)
    cleanup = reports["candidate"].get("input_cleanup", [])
    for item in cleanup:
        check(item.get("movement_keys_released") is True and item.get("guard_observed", True) is True,
              "Candidate input release failed: " + str(item.get("check")))
    for prefix in ("accessories-experimental", "accessories-original", "storage"):
        for suffix in ("_physical_focus_loss_while_W_held", "_physical_close_while_W_held"):
            check(any(item.get("check") == prefix + suffix and item.get("guard_observed") is True for item in cleanup),
                  "Missing native input transition: " + prefix + suffix)
    for scenario in SCENARIOS:
        a, b = rows["candidate"].get(scenario, {}), rows["legacy"].get(scenario, {})
        ao, bo = a.get("outcome", {}), b.get("outcome", {})
        if not a or not b:
            state = "incomplete"
        elif scenario == KNOWN_WHEEL:
            state = "Native scope; historical legacy protection failure retained"
        elif scenario == "inventory-movement-default":
            state = "Deliberate safe default: candidate movement starts off"
        elif ao.get("guard_observed") is True and bo.get("guard_observed") is True:
            state = "Both typing guards observed"
        elif ao.get("function_observed") is True and bo.get("function_observed") is True:
            state = "Both functions directly observed"
        elif ao.get("function_observed") is True:
            state = "Candidate feature observed; absent from four-mod control"
        elif bo.get("function_observed") is True:
            state = "Legacy function missing in candidate"
        else:
            state = "No target transfer/sort observed; native scope remains ceded"
        comparisons.append({"id": scenario, "six_gap_target": scenario in SIX_GAPS, "result": state,
                            "candidate_outcome": ao, "legacy_outcome": bo,
                            "candidate_captures": a.get("captures", []), "legacy_captures": b.get("captures", [])})

    # The separate dedicated fixture uses byte-identical production classes but
    # an excluded development driver and programmatic item inputs, named here.
    dedicated_source = workspace / "evidence"
    dedicated = root / "dedicated"
    if dedicated_source.is_dir() and not dedicated.exists():
        shutil.copytree(dedicated_source, dedicated)
    dedicated_result = read(dedicated / "client-results.json", "dedicated client")
    dedicated_gate = read(dedicated / "evidence-gate.json", "dedicated evidence gate")
    check(dedicated_result.get("passed") is True and dedicated_gate.get("passed") is True
          and dedicated_gate.get("jar_sha256") == jar_hash and dedicated_result.get("commit") == commit,
          "Dedicated/latency regression did not pass for this candidate's production bytes")
    sources["dedicated"] = {"run": run, "commit": commit, "reused": False, "jar_sha256": jar_hash}
    for name in dedicated_result.get("screenshots", []):
        capture({"file": "dedicated/" + name, "scenario": Path(name).stem, "run": run, "commit": commit}, "dedicated",
                "Dedicated regression capture", "Actual rendered development client with matching production bytes; "
                "separate mod-free vanilla server, 100ms each direction. Item gestures are programmatic; movement/focus input is physical. Not a headless screenshot.")
    headless = []
    for path in sorted((workspace / "build/test-results/test").glob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        record = {key: int(suite.attrib.get(key, 0)) for key in ("tests", "failures", "errors", "skipped")}
        record.update({"suite": suite.attrib.get("name"), "file": "headless/results/" + path.name, "screenshot": None})
        target = root / record["file"]
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, target)
        check(record["failures"] == 0 and record["errors"] == 0 and record["skipped"] == 0,
              "Headless suite did not pass: " + record["suite"])
        headless.append(record)
    check(sum(suite["tests"] for suite in headless) >= 24, "Headless planner/policy results missing")
    html_reports = workspace / "build/reports/tests/test"
    if html_reports.is_dir():
        shutil.copytree(html_reports, root / "headless/report", dirs_exist_ok=True)
    indexed = {shot["file"] for shot in shots}
    for path in root.rglob("*.png"):
        name = path.relative_to(root).as_posix()
        if name in indexed:
            continue
        variant = name.split("/", 1)[0]
        if variant not in sources:
            issues.append("Unattributed PNG: " + name)
            continue
        source = sources[variant]
        capture({"file": name, "scenario": path.stem, "run": source["run"], "commit": source["commit"]}, variant,
                "Diagnostic / incomplete coverage", "Original frame outside a completed scenario; inspect its actual launch/result logs")
    gap_rows = [row for row in comparisons if row["six_gap_target"]]
    closed = [row["id"] for row in gap_rows if row["result"] == "Both functions directly observed"]
    status = "passed_six_bounded_gaps_and_candidate_guards" if not issues and len(closed) == 6 else "incomplete_or_failed"
    summary = {
        "status": status, "commit": commit, "run": run_url, "artifact_name": "inventory-flow-native-parity-" + commit,
        "candidate": {"filename": JAR, "sha256": jar_hash, "bytes": jar.stat().st_size if jar.is_file() else None,
                      "source_commit": commit, "build_run": run_url,
                      "external_packaged_client": reports["candidate"].get("packaged_candidate"),
                      "matching_production_class_count": product_class_count},
        "legacy_source": sources["legacy"], "six_gap_targets": list(SIX_GAPS), "closed_six_gap_targets": closed,
        "comparisons": comparisons, "candidate_additional_guards": {name: rows["candidate"].get(name) for name in EXTRA_GUARDS},
        "candidate_input_cleanup": cleanup, "original_captures": shots,
        "headless": {"suites": headless, "screenshot": None,
                     "scope": "Java planner and policy tests run in hosted Gradle. Logs/XML/HTML only; no screenshot exists."},
        "dedicated": {"result": "dedicated/client-results.json", "gate": dedicated_gate, "run": run_url,
                      "scope": "Separate vanilla 1.21.1 server, no Inventory Flow/server mods, actual delayed loopback; matching production bytes"},
        "integrity_issues": issues, "limitations": LIMITATIONS, "full_pack_parity": False, "removal_clearance": False,
        "historical_evidence_reused_by_reference": [
            {"run": "https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46524399019",
             "scope": "Earlier beta.1 optional/overlay and dedicated evidence; historical coverage only, not new native-overlay parity"},
            {"run": "https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341",
             "scope": "Original beta.1 packaged-candidate observations; superseded for the changed candidate"},
        ],
    }
    (root / "native-parity-summary.json").write_text(json.dumps(summary, indent=2) + "\n")
    lines = ["# Inventory Flow native parity evidence", "", "**" + status + ". No four-mod removal clearance.**", "",
             f"Candidate: {JAR} · SHA-256 {jar_hash} · commit {commit} · [run {run}]({run_url}).", "",
             f"Legacy original: [run {SOURCE_RUN}](https://github.com/{REPOSITORY}/actions/runs/{SOURCE_RUN}), harness {SOURCE_COMMIT}. "
             "25 original captures and 23 observations retained byte-for-byte; no legacy rerun.", "",
             "## Six targeted gaps", "", "| Scenario | Direct comparison |", "|---|---|"]
    lines += ["| " + row["id"] + " | " + row["result"] + " |" for row in gap_rows]
    lines += ["", "## Integrity and incomplete checks", ""]
    lines += ["- " + issue for issue in issues] or ["All required gates passed within the stated scope."]
    lines += ["", "## Evidence", "", "- [Exact test JAR](jar/" + JAR + ")", "- [Original-capture index](index.html)",
              "- [Machine-readable results and all comparisons](native-parity-summary.json)", "- [Candidate physical observations](candidate/result.json)",
              "- [Original legacy observations](legacy/result.json)", "- [Legacy reuse proof](legacy-reuse.json)",
              "- [Exact dependency and build identities](fixture-provenance.json)", "- [Dedicated-client evidence gate](dedicated/evidence-gate.json)",
              "- [Headless results](headless/report/index.html): no screenshot.", "", "## Remaining scope", ""]
    lines += ["- " + limitation for limitation in LIMITATIONS]
    (root / "NATIVE_PARITY_REPORT.md").write_text("\n".join(lines) + "\n")
    escape = html.escape
    page = ['<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width">',
            '<title>Inventory Flow native parity evidence</title>',
            '<style>body{font:16px/1.5 system-ui;max-width:1120px;margin:28px auto;padding:0 20px;background:#171c27;color:#eff2fa}'
            'a{color:#bfc1ff}code,td{overflow-wrap:anywhere}table{border-collapse:collapse;width:100%}td,th{padding:8px;border-bottom:1px solid #485169;text-align:left}'
            'figure{margin:28px 0;padding:16px;background:#252e40}img{display:block;width:100%;height:auto}figcaption{margin-top:12px}</style>',
            '<h1>Inventory Flow — native parity evidence</h1><p><strong>' + escape(status) + '. No four-mod removal clearance.</strong></p>',
            '<p>Candidate <code>' + JAR + '</code><br>SHA-256 <code>' + escape(str(jar_hash)) + '</code><br>Commit <code>' + commit + '</code> · '
            '<a href="' + run_url + '">Hosted build and candidate run</a></p>',
            '<p><a href="NATIVE_PARITY_REPORT.md">Scope report</a> · <a href="native-parity-summary.json">Complete results</a> · '
            '<a href="legacy-reuse.json">Original legacy reuse proof</a> · <a href="jar/' + JAR + '">Exact test JAR</a></p>',
            '<h2>Six targeted gaps</h2><table><tr><th>Scenario</th><th>Direct observation</th></tr>']
    page += ['<tr><td>' + escape(row["id"]) + '</td><td>' + escape(row["result"]) + '</td></tr>' for row in gap_rows]
    page += ['</table><h2>Integrity and limits</h2><ul>']
    page += ['<li>' + escape(item) + '</li>' for item in issues + LIMITATIONS]
    page += ['</ul><p>Headless tests have logs, XML and HTML results; no screenshot exists. The images below are unedited original '
             'game captures with their actual run, scope, controller identity and result. Screenshots supplement state/input assertions.</p>']
    for shot in shots:
        identity = shot.get("jar_sha256") or json.dumps(shot.get("controller_sha256"), sort_keys=True)
        page += ['<figure><a href="' + escape(shot["file"], quote=True) + '"><img loading="lazy" src="' + escape(shot["file"], quote=True)
                 + '" alt="' + escape(shot["variant"] + ' — ' + shot["scenario"], quote=True) + '"></a><figcaption><strong>'
                 + escape(shot["variant"] + ' — ' + shot["scenario"]) + '</strong><br>' + escape(shot["status"]) + '<br>' + escape(shot["scope"])
                 + '<br>' + ('Reused original' if shot["reused"] else 'Fresh original') + ' · <a href="' + shot["actual_run"] + '">Actual run</a> · commit <code>'
                 + shot["commit"] + '</code><br>Controller JAR SHA-256: <code>' + escape(str(identity)) + '</code><br>PNG SHA-256: <code>'
                 + shot["sha256"] + '</code></figcaption></figure>']
    if not shots:
        page += ['<p>No original in-game screenshot was produced. Read the logs and incomplete checks; no substitute visual was created.</p>']
    page += ['</html>']
    (root / "index.html").write_text("\n".join(page) + "\n")
    sums = ([str(jar_hash) + "  jar/" + JAR] if jar_hash else []) + [shot["sha256"] + "  " + shot["file"] for shot in shots]
    (root / "SHA256SUMS.txt").write_text("\n".join(sums) + "\n")
    print(json.dumps({"status": status, "closed_six_gap_targets": len(closed), "original_captures": len(shots),
                      "integrity_issues": issues, "removal_clearance": False}))
    return 1 if issues else 0


if __name__ == "__main__":
    raise SystemExit(main())
