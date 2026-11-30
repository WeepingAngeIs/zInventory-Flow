#!/usr/bin/env python3
"""Index original hosted captures without changing them or inventing passed checks."""
import hashlib
import html
import json
import os
from pathlib import Path
import struct
import xml.etree.ElementTree as ET

if os.environ.get("GITHUB_ACTIONS") != "true":
    raise SystemExit("Evidence packaging belongs to the existing free hosted workflow")

root = Path("evidence")
provenance = json.loads((root / "build-provenance.json").read_text())
reuse_path = root / "reuse-provenance.json"
reuse = json.loads(reuse_path.read_text()) if reuse_path.exists() else {}
reused = reuse.get("reused") is True
baseline_root = root / reuse["baseline_root"] if reused else root
baseline_provenance = json.loads((baseline_root / "build-provenance.json").read_text()) if reused else provenance
scopes = {
    "core": ("client-results.json", "Ordinary inventories; separate vanilla dedicated server without Inventory Flow; delayed loopback"),
    "compat": ("compat-result.json", "Actual Accessories and Anya Storage screens; safe fallback and named native controls; integrated server"),
    "overlay": ("overlay-result.json", "Actual version-matching EMI/JEI pair; focused overlay fixture; integrated server"),
}
results = {}
for scope, (filename, description) in scopes.items():
    path = baseline_root / filename
    report = json.loads(path.read_text()) if path.exists() else {}
    status = report.get("status", "passed" if report.get("passed") is True else "failed" if report.get("passed") is False else "not completed")
    results[scope] = {"scope": description, "result_file": path.relative_to(root).as_posix(), "status": status,
                      "error": report.get("error"), "full_pack_parity": False, "reused": reused,
                      "commit": baseline_provenance["commit"], "actions_run": baseline_provenance["run"],
                      "jars": baseline_provenance["jars"]}
if reused:
    visual_path = root / "settings-visual/settings-visual-results.json"
    visual = json.loads(visual_path.read_text()) if visual_path.exists() else {}
    results["settings"] = {"scope": "Separate settings-only visual scenario; no world, server or gameplay test",
                           "status": "passed" if visual.get("passed") is True else "failed or not completed",
                           "result_file": visual_path.relative_to(root).as_posix(), "error": visual.get("error"),
                           "commit": provenance["commit"], "actions_run": provenance["run"], "jars": provenance["jars"], "reused": False}
    results["earlier-settings"] = {"scope": "Earlier settings images retained unchanged. Manual review found blurred text; superseded by the new settings-only captures.",
                                   "status": "superseded_visual_defect", "commit": baseline_provenance["commit"],
                                   "actions_run": baseline_provenance["run"], "jars": baseline_provenance["jars"], "reused": True}

headless = []
for path in sorted(Path("build/test-results/test").glob("TEST-*.xml")):
    suite = ET.parse(path).getroot()
    headless.append({"suite": suite.attrib.get("name"), "tests": int(suite.attrib.get("tests", 0)),
                     "failures": int(suite.attrib.get("failures", 0)), "errors": int(suite.attrib.get("errors", 0)),
                     "skipped": int(suite.attrib.get("skipped", 0)), "result_file": "../" + path.as_posix(),
                     "screenshot": None, "visual_evidence": "No screenshot: headless Java checks"})

captures = []
for path in sorted(root.rglob("*.png")):
    relative = path.relative_to(root).as_posix()
    source_relative = path.relative_to(baseline_root).as_posix() if path.is_relative_to(baseline_root) else relative
    scope = "compat" if source_relative.startswith("compat-screenshots/") else "overlay" if source_relative.startswith("overlay/") else "core"
    source_provenance = baseline_provenance
    if reused and relative.startswith("settings-visual/"):
        scope = "settings"
        source_provenance = provenance
    elif reused and path.is_relative_to(baseline_root) and path.name.startswith("settings-"):
        scope = "earlier-settings"
    data = path.read_bytes()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise SystemExit("Capture is not an original PNG: " + relative)
    width, height = struct.unpack(">II", data[16:24])
    captures.append({"file": relative, "scenario": path.stem.replace("-", " "), "scope": scope,
                     "scope_status": results[scope]["status"], "commit": source_provenance["commit"],
                     "actions_run": source_provenance["run"], "jar": source_provenance["jars"],
                     "sha256": hashlib.sha256(data).hexdigest(), "pixels": [width, height],
                     "capture": "Original Minecraft framebuffer; unedited",
                     "interpretation": "Visual state only. The captured render target can precede the latest client tick, so displayed progress/cursor can be transitional. Consult scoped authoritative snapshots and assertions; an image alone is not proof of conservation, network behavior or full-pack parity."})

index = {"artifact": "inventory-flow-evidence-" + provenance["commit"], "commit": provenance["commit"],
         "actions_run": provenance["run"], "jars": provenance["jars"], "runtime_scopes": results,
         "headless_checks": headless, "original_captures": captures,
         "runtime_identity": provenance["screenshots"], "full_pack_parity": False,
         "runtime_reuse": reuse if reused else None,
         "ready_to_remove_old_mods": False,
         "privacy": "Disposable synthetic account and worlds only. No player saves, third-party JARs, pack assets or credentials included."}
history_path = Path("docs/verification-history.json")
index["previous_attempts"] = json.loads(history_path.read_text()) if history_path.exists() else []
(root / "evidence-index.json").write_text(json.dumps(index, indent=2) + "\n")

escape = html.escape
cards = []
for shot in captures:
    cards.append('<figure><a href="' + escape(shot["file"], quote=True) + '"><img loading="lazy" src="'
                 + escape(shot["file"], quote=True) + '" alt="' + escape(shot["scenario"], quote=True)
                 + '"></a><figcaption><strong>' + escape(shot["scenario"]) + '</strong><br>'
                 + escape(results[shot["scope"]]["scope"]) + '<br>Scope result: ' + escape(shot["scope_status"])
                 + '<br><a href="' + escape(shot["actions_run"], quote=True) + '">Actual capture run</a> · commit <code>'
                 + escape(shot["commit"]) + '</code><br>JAR SHA-256 <code>'
                 + escape(', '.join(jar["sha256"] for jar in shot["jar"])) + '</code>'
                 + '<br><small>' + escape(shot["interpretation"]) + '</small>'
                 + '<br><small>Original PNG · ' + str(shot["pixels"][0]) + ' × ' + str(shot["pixels"][1])
                 + ' · SHA-256 ' + shot["sha256"] + '</small></figcaption></figure>')
page = '<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Inventory Flow hosted evidence</title>'
page += '<style>body{background:#141721;color:#e9edf5;font:16px/1.5 system-ui;margin:32px auto;max-width:1100px;padding:0 20px}a{color:#b7adff}code,small{overflow-wrap:anywhere}figure{margin:30px 0;padding:14px;background:#222737;border-radius:10px}img{width:100%;height:auto}figcaption{margin-top:10px}small{color:#bdc5d8}</style>'
page += '<h1>Inventory Flow — original hosted captures</h1><p>Commit <code>' + escape(provenance["commit"]) + '</code><br><a href="' + escape(provenance["run"], quote=True) + '">GitHub Actions run</a></p>'
page += '<p>These are original in-game captures, accompanied by scoped runtime results. The Java planner and policy tests are headless and have no screenshot. No full-pack parity or four-mod removal approval is claimed.</p>'
page += '<p>' + escape(provenance["screenshots"]) + '</p><p><a href="evidence-index.json">Machine-readable index and hashes</a> · <a href="build-provenance.json">Exact JAR identity</a></p>'
page += '<p><a href="docs/README.md">Controls and implementation</a> · <a href="docs/COMPATIBILITY.md">Limits and remaining gates</a> · <a href="docs/CUTOVER.md">Cutover and rollback instructions only</a></p><h2>Verification scopes</h2><ul>'
for key, result in results.items():
    page += '<li><strong>' + escape(key) + ': ' + escape(result["status"]) + '</strong> — ' + escape(result["scope"])
    if result.get("result_file"):
        page += ' · <a href="' + escape(result["result_file"], quote=True) + '">Result</a>'
    page += '</li>'
page += '</ul>'
page += ''.join(cards) or '<p>No screenshot was produced in this run. Read the logs and result files.</p>'
page += '<h2>Earlier evidence, retained without repeating those jobs</h2><ul>'
for attempt in index["previous_attempts"]:
    page += '<li><a href="' + escape(attempt["run"], quote=True) + '">' + escape(attempt["commit"][:12]) + '</a>: ' + escape(attempt["result"]) + '. ' + escape(attempt["screenshots"]) + '</li>'
page += '</ul>'
(root / "index.html").write_text(page + '\n')
print(json.dumps({"original_captures": len(captures), "headless_suites": len(headless), "scope_status": {k: v["status"] for k, v in results.items()}}))
