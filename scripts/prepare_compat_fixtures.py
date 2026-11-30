#!/usr/bin/env python3
"""Fetch exact optional-mod fixtures into a disposable GitHub-hosted runtime only.

No third-party JAR is copied to evidence, committed, repackaged, or published.
The existing Anya Storage artifact is version-matching source evidence, not proof
that Anya's installed file has this hash. This helper never reads a local profile.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import sys
import tomllib
import urllib.request
import zipfile


STORAGE_REPOSITORY = "WeepingAngeIs/zSortange"
STORAGE_ARTIFACT = 15274681386
STORAGE_RUN = 46172436835
STORAGE_COMMIT = "5a8c11702aacf920d67b5e5e0720e229b06c42a3"
STORAGE_ARCHIVE_SHA256 = "a1e33b6e23da6df9596c55e2e913882c05e6f79eb0ab80d879effdca8d4a3895"
STORAGE_FILE = "anya-storage-plus-0.3.0-beta.9-camera.jar"
MAX_DOWNLOAD = 40 * 1024 * 1024

# Exact public download coordinates are recorded in the supplied pack audit and
# endorsed by the corresponding CurseForge file pages. The resolver's final CDN
# URL is captured at download time; acceptance always requires the audited hash.
PUBLIC_FIXTURES = (
    {
        "mod_id": "accessories",
        "version": "1.1.0-beta.53+1.21.1",
        "filename": "accessories-neoforge-1.1.0-beta.53+1.21.1.jar",
        "url": "https://www.cursemaven.com/curse/maven/accessories-938917/7583320/accessories-938917-7583320.jar",
        "source": "https://www.curseforge.com/minecraft/mc-mods/accessories/files/7583320",
        "sha256": "10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0",
    },
    {
        "mod_id": "owo",
        "version": "0.12.15.5-beta.1+1.21",
        "filename": "owo-lib-neoforge-0.12.15.5-beta.1+1.21.jar",
        "url": "https://www.cursemaven.com/curse/maven/owo-lib-532610/6785734/owo-lib-532610-6785734.jar",
        "source": "https://www.curseforge.com/minecraft/mc-mods/owo-lib/files/6785734",
        "sha256": "de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d",
    },
)


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def fetch(url: str, token: str | None = None) -> tuple[bytes, str]:
    request = urllib.request.Request(url, headers={"User-Agent": "Inventory-Flow-hosted-compat-fixture"})
    if token:
        if not url.startswith("https://api.github.com/"):
            raise RuntimeError("GitHub credentials may only be sent to api.github.com")
        # Do not forward the repository token to GitHub's temporary blob redirect.
        request.add_unredirected_header("Authorization", "Bearer " + token)
        request.add_header("Accept", "application/vnd.github+json")
        request.add_header("X-GitHub-Api-Version", "2022-11-28")
    with urllib.request.urlopen(request, timeout=60) as response:
        final_url = response.geturl()
        if not final_url.startswith("https://"):
            raise RuntimeError("Fixture download redirected away from HTTPS")
        data = response.read(MAX_DOWNLOAD + 1)
    if len(data) > MAX_DOWNLOAD:
        raise RuntimeError("Fixture download exceeded the size bound")
    # Signed artifact query strings are deliberately excluded from evidence.
    return data, final_url.split("?", 1)[0]


def inspect_jar(data: bytes, mod_id: str, version: str) -> None:
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        found = [mod for mod in metadata.get("mods", []) if mod.get("modId") == mod_id]
        if len(found) != 1 or found[0].get("version") != version:
            raise RuntimeError(f"Unexpected {mod_id} metadata; exact fixture version required")


def write_json(path: Path, value: dict) -> None:
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def storage_fixture(token: str) -> tuple[bytes, dict]:
    base = f"https://api.github.com/repos/{STORAGE_REPOSITORY}/actions/artifacts/{STORAGE_ARTIFACT}"
    raw, _ = fetch(base, token)
    artifact = json.loads(raw)
    run = artifact.get("workflow_run", {})
    if (artifact.get("id") != STORAGE_ARTIFACT
            or artifact.get("name") != "anya-storage-plus-camera-only"
            or artifact.get("expired") is not False
            or artifact.get("digest") != "sha256:" + STORAGE_ARCHIVE_SHA256
            or run.get("id") != STORAGE_RUN
            or run.get("head_sha") != STORAGE_COMMIT):
        raise RuntimeError("Anya Storage artifact provenance differs or the artifact has expired")
    archive, _ = fetch(base + "/zip", token)
    if digest(archive) != STORAGE_ARCHIVE_SHA256:
        raise RuntimeError("Anya Storage artifact ZIP digest mismatch")
    with zipfile.ZipFile(io.BytesIO(archive)) as bundle:
        def unique_file(basename: str) -> bytes:
            names = [name for name in bundle.namelist() if PurePosixPath(name).name == basename]
            if len(names) != 1:
                raise RuntimeError(f"Expected one artifact member named {basename}")
            info = bundle.getinfo(names[0])
            if info.file_size > MAX_DOWNLOAD:
                raise RuntimeError("Artifact member exceeds the size bound")
            return bundle.read(info)

        source = unique_file("SOURCE_COMMIT.txt").decode("utf-8").strip()
        checksums = unique_file("SHA256SUMS.txt").decode("utf-8")
        if source != STORAGE_COMMIT:
            raise RuntimeError("Packaged Anya Storage source commit differs")
        matches = []
        for line in checksums.splitlines():
            match = re.fullmatch(r"([0-9a-f]{64})\s+\*?(.+)", line)
            if match and PurePosixPath(match.group(2)).name == STORAGE_FILE:
                matches.append(match.group(1))
        if len(matches) != 1:
            raise RuntimeError("Packaged Anya Storage JAR checksum is absent or ambiguous")
        data = unique_file(STORAGE_FILE)
    if digest(data) != matches[0]:
        raise RuntimeError("Anya Storage JAR differs from its packaged SHA256SUMS.txt")
    inspect_jar(data, "anyastorage", "0.3.0-beta.9-camera")
    return data, {
        "mod_id": "anyastorage", "version": "0.3.0-beta.9-camera", "filename": STORAGE_FILE,
        "sha256": digest(data), "repository": STORAGE_REPOSITORY, "commit": STORAGE_COMMIT,
        "run": f"https://github.com/{STORAGE_REPOSITORY}/actions/runs/{STORAGE_RUN}",
        "artifact_id": STORAGE_ARTIFACT, "artifact_zip_sha256": STORAGE_ARCHIVE_SHA256,
        "artifact_expires_at": artifact.get("expires_at"),
        "installed_profile_byte_identity": "Not supplied; version matches the uploaded client log",
    }


def main() -> int:
    if os.environ.get("GITHUB_ACTIONS") != "true" or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted":
        raise SystemExit("Optional fixtures are restricted to free GitHub-hosted Actions.")
    parser = argparse.ArgumentParser()
    parser.add_argument("--directory", default="run-compat")
    parser.add_argument("--evidence", default="evidence")
    args = parser.parse_args()
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    directory = Path(args.directory).resolve()
    evidence = Path(args.evidence).resolve()
    if directory != workspace / "run-compat" or not evidence.is_relative_to(workspace):
        raise SystemExit("Refusing a fixture runtime outside the isolated repository run-compat directory")
    if directory.is_symlink() or evidence.is_symlink():
        raise SystemExit("Fixture directories must not be symlinks")
    mods = directory / "mods"
    for prior in (mods, directory / "saves"):
        if prior.exists() and any(prior.iterdir()):
            raise SystemExit("Refusing to reuse existing optional mods or saved worlds")
    evidence.mkdir(parents=True, exist_ok=True)
    provenance = {
        "status": "preparing", "scope": "Optional-mod safe-fallback fixture; not full-pack parity",
        "runtime_directory": "run-compat", "server": "Disposable integrated NeoForge server",
        "inventory_flow_on_integrated_server_classpath": True,
        "inventory_flow_is_client_only": True,
        "separate_vanilla_dedicated_server_test": True,
        "old_replacement_mods": [], "third_party_binaries_in_evidence": False,
        "overlays": "EMI/JEI/REI are not included in this focused optional-screen fixture",
        "fixtures": [],
    }
    try:
        token = os.environ.get("GITHUB_TOKEN")
        if not token:
            raise RuntimeError("GITHUB_TOKEN is required to read the existing Anya Storage Actions artifact")
        # Verify all bytes before putting any JAR in the ephemeral mods directory.
        prepared = []
        for fixture in PUBLIC_FIXTURES:
            data, final_url = fetch(fixture["url"])
            if digest(data) != fixture["sha256"]:
                raise RuntimeError(f"Audited SHA-256 mismatch for {fixture['mod_id']}")
            inspect_jar(data, fixture["mod_id"], fixture["version"])
            prepared.append((fixture["filename"], data))
            provenance["fixtures"].append({**fixture, "resolved_download_url": final_url})
        storage, storage_metadata = storage_fixture(token)
        prepared.append((STORAGE_FILE, storage))
        provenance["fixtures"].append(storage_metadata)
        mods.mkdir(parents=True, exist_ok=True)
        for name, data in prepared:
            (mods / name).write_bytes(data)
        # This freshly-created CI runtime is not a user pack or installation.
        (directory / "options.txt").write_text(
            "onboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\n"
            "renderDistance:2\nsimulationDistance:3\nmaxFps:30\nenableVsync:false\n"
            "guiScale:2\nsoundCategory_master:0.0\n", encoding="utf-8")
        provenance["status"] = "prepared"
        write_json(evidence / "compat-fixture-provenance.json", provenance)
        print("Prepared exact Accessories, owo and Anya Storage runtime fixtures; no binaries in evidence.")
        return 0
    except Exception as failure:
        provenance["status"] = "blocked"
        provenance["reason"] = str(failure)
        write_json(evidence / "compat-fixture-provenance.json", provenance)
        print("Optional compatibility fixture blocked: " + str(failure), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
