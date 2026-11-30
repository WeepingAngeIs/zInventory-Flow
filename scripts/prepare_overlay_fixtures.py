#!/usr/bin/env python3
"""Add exact EMI/JEI fixtures to the fresh, disposable hosted compatibility runtime.

The bytes are source-inspection references from the supplied Unyielding manifest,
verified against the authors' CurseForge file pages. Third-party JARs never enter
the evidence artifact or playable Inventory Flow JAR. No user profile is read.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import sys
import tomllib
import urllib.request
import zipfile


FIXTURES = (
    {
        "mod_id": "emi", "version": "1.1.24+1.21.1+neoforge",
        "filename": "emi-1.1.24+1.21.1+neoforge.jar",
        "project_id": 580555, "file_id": 8081408,
        "source": "https://www.curseforge.com/minecraft/mc-mods/emi/files/8081408",
        "url": "https://www.cursemaven.com/curse/maven/emi-580555/8081408/emi-580555-8081408.jar",
        "sha256": "b68691f94f0727fc517cac2ab55bd6658d1179cc8cc715fe610b60c37469bc4c",
    },
    {
        "mod_id": "jei", "version": "19.56.0.441",
        "filename": "jei-1.21.1-neoforge-19.56.0.441.jar",
        "project_id": 238222, "file_id": 8895652,
        "source": "https://www.curseforge.com/minecraft/mc-mods/jei/files/8895652",
        "url": "https://www.cursemaven.com/curse/maven/jei-238222/8895652/jei-238222-8895652.jar",
        "sha256": "f8f2d378f6291bb003e7aeb0675917227df5a428aa0842453ec3235d82ad735b",
    },
)
MAX_BYTES = 16 * 1024 * 1024


def fetch(fixture: dict) -> tuple[bytes, str, list[dict]]:
    request = urllib.request.Request(fixture["url"], headers={"User-Agent": "Inventory-Flow-hosted-overlay-fixture"})
    with urllib.request.urlopen(request, timeout=60) as response:
        if not response.geturl().startswith("https://"):
            raise RuntimeError("Overlay fixture download redirected away from HTTPS")
        final_url = response.geturl().split("?", 1)[0]
        data = response.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES or hashlib.sha256(data).hexdigest() != fixture["sha256"]:
        raise RuntimeError(f"Exact audited byte hash does not match {fixture['mod_id']}")
    embedded = []
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
        matches = [m for m in metadata.get("mods", []) if m.get("modId") == fixture["mod_id"]]
        if len(matches) != 1 or matches[0].get("version") != fixture["version"]:
            raise RuntimeError(f"Exact version metadata does not match {fixture['mod_id']}")
        if "META-INF/jarjar/metadata.json" in jar.namelist():
            nested = json.loads(jar.read("META-INF/jarjar/metadata.json"))
            for entry in nested.get("jars", []):
                path = entry["path"]
                if jar.getinfo(path).file_size > MAX_BYTES:
                    raise RuntimeError("Embedded overlay dependency exceeds the size bound")
                raw = jar.read(path)
                embedded.append({"path": path, "sha256": hashlib.sha256(raw).hexdigest(),
                                 "artifact_version": entry.get("version", {}).get("artifactVersion")})
    return data, final_url, embedded


def main() -> int:
    if os.environ.get("GITHUB_ACTIONS") != "true" or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted":
        raise SystemExit("Overlay fixtures are restricted to free GitHub-hosted Actions.")
    parser = argparse.ArgumentParser()
    parser.add_argument("--directory", default="run-compat")
    parser.add_argument("--evidence", default="evidence")
    args = parser.parse_args()
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    directory = Path(args.directory).resolve()
    evidence = Path(args.evidence).resolve()
    if directory != workspace / "run-compat" or not evidence.is_relative_to(workspace):
        raise SystemExit("Refusing a fixture runtime outside the isolated run-compat directory")
    if directory.is_symlink() or evidence.is_symlink():
        raise SystemExit("Fixture directories must not be symlinks")
    saves = directory / "saves"
    if saves.exists() and any(saves.iterdir()):
        raise SystemExit("Refusing to add overlays to an already-used runtime")
    base_path = evidence / "compat-fixture-provenance.json"
    if not base_path.is_file():
        raise SystemExit("Prepare the exact optional-screen fixture first")
    base = json.loads(base_path.read_text())
    if base.get("status") != "prepared":
        raise SystemExit("The base optional-screen fixture was not prepared successfully")
    mods = directory / "mods"
    expected = {f["filename"] for f in base["fixtures"]}
    if {p.name for p in mods.iterdir()} != expected or any(p.is_symlink() for p in mods.iterdir()):
        raise SystemExit("Unexpected pre-existing runtime files; overlay preparation stopped")

    provenance = {
        "status": "preparing", "scope": "Exact EMI and JEI together; focused overlay guard probe, not full-pack parity",
        "runtime_directory": "run-compat", "fixtures": [],
        "source_pack": "Cobblemon Unyielding-1.0.15.zip",
        "source_pack_sha256": "a8675046c89baef05428269218160e121f1452e7bf6c7ce07f1cb1b171dcc27e",
        "source_manifest_ids_verified": True,
        "third_party_binaries_in_evidence": False,
        "overlay_configuration": "Fresh defaults in the disposable runtime; not the full Unyielding preset",
        "reliable_emi_included": False,
        "full_pack_parity": False,
    }
    try:
        prepared = []
        for fixture in FIXTURES:
            data, final_url, embedded = fetch(fixture)
            prepared.append((fixture["filename"], data))
            provenance["fixtures"].append({**fixture, "resolved_download_url": final_url, "embedded_dependencies": embedded})
        for name, data in prepared:
            (mods / name).write_bytes(data)
        provenance["status"] = "prepared"
        (evidence / "overlay-fixture-provenance.json").write_text(json.dumps(provenance, indent=2) + "\n")
        base["overlays"] = (
            "Exact EMI 1.1.24+1.21.1+neoforge and JEI 19.56.0.441 are included; "
            "their focused probe is documented separately from the custom-screen checks."
        )
        base["overlay_fixture_provenance"] = "overlay-fixture-provenance.json"
        base["overlay_probe_result"] = "overlay-result.json (generated by the hosted runtime)"
        base_path.write_text(json.dumps(base, indent=2) + "\n")
        print("Prepared exact EMI and JEI overlays in the disposable hosted fixture; binaries excluded from evidence.")
        return 0
    except Exception as failure:
        provenance["status"] = "blocked"
        provenance["reason"] = str(failure)
        (evidence / "overlay-fixture-provenance.json").write_text(json.dumps(provenance, indent=2) + "\n")
        print("Overlay fixture blocked: " + str(failure), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
