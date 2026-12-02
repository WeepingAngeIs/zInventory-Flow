#!/usr/bin/env python3
"""Prepare pinned, separate client fixtures on free GitHub-hosted Actions only.

This is fixture preparation, not a game test or installation. No installed
profile is read. Third-party JARs remain in disposable runtime directories;
only names, public coordinates, hashes and sanitized settings enter evidence.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import sys
import tomllib
import urllib.error
import urllib.parse
import urllib.request
import zipfile


REPOSITORY = "WeepingAngeIs/zInventory-Flow"
BRANCH = "inventory-flow/client-prototype-20261130"
MAX_DOWNLOAD = 40 * 1024 * 1024
MAX_MEMBER = 16 * 1024 * 1024
MAX_EXPANDED = 128 * 1024 * 1024

CANDIDATE = {
    "mod_id": "inventoryflow", "version": "0.1.0-beta.1",
    "filename": "inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar",
    "size": 79242,
    "sha256": "ba4f4457ffe9fac527bbb4af701278334546889b65bc737da31023025749dbd3",
    "repository": REPOSITORY, "run_id": 46526610693,
    "commit": "85d3375bb2c185adb1232de58324a74dbf7ba066",
    "artifact_id": 15430147188,
    "artifact_name": "inventory-flow-evidence-85d3375bb2c185adb1232de58324a74dbf7ba066",
    "artifact_zip_sha256": "ee32090324b8af40719ae2d98e744942d200f8371fd14a31a9870a9abdf94622",
    "artifact_member": "build/libs/inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar",
}

STORAGE = {
    "mod_id": "anyastorage", "version": "0.3.0-beta.9-camera",
    "filename": "anya-storage-plus-0.3.0-beta.9-camera.jar",
    "sha256": "7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912",
    "repository": "WeepingAngeIs/zSortange", "run_id": 46172436835,
    "commit": "5a8c11702aacf920d67b5e5e0720e229b06c42a3",
    "artifact_id": 15274681386, "artifact_name": "anya-storage-plus-camera-only",
    "artifact_zip_sha256": "a1e33b6e23da6df9596c55e2e913882c05e6f79eb0ab80d879effdca8d4a3895",
}

NATIVE = (
    {
        "mod_id": "accessories", "version": "1.1.0-beta.53+1.21.1",
        "filename": "accessories-neoforge-1.1.0-beta.53+1.21.1.jar",
        "url": "https://www.cursemaven.com/curse/maven/accessories-938917/7583320/accessories-938917-7583320.jar",
        "source": "https://www.curseforge.com/minecraft/mc-mods/accessories/files/7583320",
        "pack_manifest_coordinate": "938917:7583320",
        "sha256": "10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0",
    },
    {
        "mod_id": "owo", "version": "0.12.15.5-beta.1+1.21",
        "filename": "owo-lib-neoforge-0.12.15.5-beta.1+1.21.jar",
        "url": "https://www.cursemaven.com/curse/maven/owo-lib-532610/6785734/owo-lib-532610-6785734.jar",
        "source": "https://www.curseforge.com/minecraft/mc-mods/owo-lib/files/6785734",
        "pack_manifest_coordinate": "532610:6785734",
        "sha256": "de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d",
    },
    {
        "mod_id": "accessories_compat_layer", "version": "0.1.12",
        "filename": "accessories_compat_layer-neoforge-0.1.12+1.21.1.jar",
        "url": "https://www.cursemaven.com/curse/maven/accessories-compat-layer-1315611/7585673/accessories-compat-layer-1315611-7585673.jar",
        "source": "https://www.curseforge.com/minecraft/mc-mods/accessories-compat-layer/files/7585673",
        "pack_manifest_coordinate": "1315611:7585673",
        "sha256": "d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae",
        "size": 405416,
    },
    {
        "mod_id": "cloth_config", "version": "15.0.140",
        "filename": "cloth-config-15.0.140-neoforge.jar",
        "url": "https://cdn.modrinth.com/data/9s6osm5g/versions/izKINKFg/cloth-config-15.0.140-neoforge.jar",
        "source": "https://modrinth.com/mod/cloth-config/version/izKINKFg",
        "pack_manifest_coordinate": "348521:5729127",
        "sha256": "65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4",
        "size": 1163890,
        "role": "Required by the legacy movement mods; same bytes retained in both fixtures",
    },
)

LEGACY = (
    {
        "mod_id": "mousetweaks", "version": "2.26.1",
        "filename": "MouseTweaks-neoforge-mc1.21-2.26.1.jar",
        "url": "https://cdn.modrinth.com/data/aC3cM3Vq/versions/9I21YYxf/MouseTweaks-neoforge-mc1.21-2.26.1.jar",
        "source": "https://modrinth.com/mod/mouse-tweaks/version/9I21YYxf",
        "pack_manifest_coordinate": "60089:5637846",
        "sha256": "68e6f4201c5de97b77929a7215c9552495696ca6a3bf3ae4eacc34e135f6cc8b",
        "size": 73938, "published_minecraft_versions": ["1.21", "1.21.1"],
    },
    {
        "mod_id": "mousetweaks_x_accessories_fix", "version": "1.4.0",
        "filename": "mousetweaks-x-accessories-fix-1.4.0.jar",
        "url": "https://www.cursemaven.com/curse/maven/mousetweaks-x-accessories-fix-1462896/8291252/mousetweaks-x-accessories-fix-1462896-8291252.jar",
        "source": "https://www.curseforge.com/minecraft/mc-mods/mousetweaks-x-accessories-fix/files/8291252",
        "pack_manifest_coordinate": "1462896:8291252",
        "sha256": "070f96386db7356dd202511fdbc94ab80771f8b7d221ea8a22fa2cd470314bcb",
        "size": 12155, "published_minecraft_1_21_1": True,
    },
    {
        "mod_id": "invmove", "version": "0.9.3",
        "filename": "InvMove-0.9.3+1.21.1-NeoForge.jar",
        "url": "https://cdn.modrinth.com/data/REfW2AEX/versions/C7ePwvWW/InvMove-0.9.3%2B1.21.1-NeoForge.jar",
        "source": "https://modrinth.com/mod/invmove/version/C7ePwvWW",
        "pack_manifest_coordinate": "581854:7418949",
        "sha256": "e84329e06d40346a88b3eda5985500ded34efad2ad30c43f1dd3a486eff58d1b",
        "size": 87005, "published_minecraft_versions": ["1.21", "1.21.1"],
    },
    {
        "mod_id": "invmove_compat", "version": "0.5.0",
        "filename": "InvMoveCompats-0.5.0+1.21.8-NeoForge.jar",
        "url": "https://cdn.modrinth.com/data/6IpcGP7T/versions/GjTuFGdp/InvMoveCompats-0.5.0%2B1.21.8-NeoForge.jar",
        "source": "https://modrinth.com/mod/invmovecompats/version/GjTuFGdp",
        "pack_manifest_coordinate": "581875:7219799",
        "sha256": "4ceb5103eb9f266427d0b8f6dfc4f8454d04b540c5e9107c0bc7942f5cfbd2e0",
        "size": 103185,
        "published_minecraft_versions": ["1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8"],
        "filename_scope": "Author publishes this exact +1.21.8 binary for NeoForge 1.21.0 through 1.21.8",
    },
)


class FixtureBlocked(Exception):
    """An intentionally credential-free diagnostic safe to include in evidence."""


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, response, code, message, headers, new_url):
        return None


def require(condition: bool, reason: str) -> None:
    if not condition:
        raise FixtureBlocked(reason)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def bounded_read(response, limit: int) -> bytes:
    declared = response.headers.get("Content-Length")
    if declared is not None:
        require(declared.isdecimal() and int(declared) <= limit, "download_size_bound")
    data = bytearray()
    while True:
        chunk = response.read(min(1024 * 1024, limit + 1 - len(data)))
        if not chunk:
            return bytes(data)
        data.extend(chunk)
        require(len(data) <= limit, "download_size_bound")


def fetch(url: str, token: str | None = None, limit: int = MAX_DOWNLOAD) -> bytes:
    """Never propagate credentials across redirects or log signed URLs/errors."""
    opener = urllib.request.build_opener(NoRedirect())
    location = url
    for hop in range(5):
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and bool(parsed.hostname)
                and parsed.username is None and parsed.password is None
                and not parsed.fragment, "download_url_rejected")
        headers = {"User-Agent": "Inventory-Flow-hosted-parity-fixture"}
        if token and hop == 0:
            require(parsed.hostname == "api.github.com" and parsed.port in (None, 443)
                    and parsed.path.startswith("/repos/") and not parsed.query,
                    "credential_destination_rejected")
            headers.update({"Authorization": "Bearer " + token,
                            "Accept": "application/vnd.github+json",
                            "X-GitHub-Api-Version": "2022-11-28"})
        request = urllib.request.Request(location, headers=headers)
        try:
            with opener.open(request, timeout=30) as response:
                require(response.status == 200, "download_status")
                return bounded_read(response, limit)
        except urllib.error.HTTPError as redirect:
            try:
                require(redirect.code in (301, 302, 303, 307, 308), "download_unavailable")
                next_location = redirect.headers.get("Location", "")
                require(bool(next_location), "download_redirect_missing")
                location = urllib.parse.urljoin(location, next_location)
            finally:
                redirect.close()
        except (urllib.error.URLError, TimeoutError, OSError):
            raise FixtureBlocked("download_unavailable") from None
    raise FixtureBlocked("download_redirect_limit")


def api_json(repository: str, suffix: str, token: str) -> dict:
    value = json.loads(fetch(f"https://api.github.com/repos/{repository}/{suffix}", token, 1024 * 1024))
    require(isinstance(value, dict), "github_metadata_shape")
    return value


def checked_members(archive: zipfile.ZipFile) -> dict[str, zipfile.ZipInfo]:
    infos = archive.infolist()
    require(0 < len(infos) <= 10000, "zip_member_count")
    members = {}
    expanded = 0
    for info in infos:
        name = info.filename
        path = PurePosixPath(name)
        require(bool(name) and "\\" not in name and "\x00" not in name
                and not path.is_absolute()
                and all(part not in ("", ".", "..") for part in name.rstrip("/").split("/")),
                "zip_member_path")
        require(name not in members and not (info.flag_bits & 1), "zip_duplicate_or_encrypted_member")
        require(not stat.S_ISLNK((info.external_attr >> 16) & 0xFFFF), "zip_symlink_member")
        require(0 <= info.file_size <= MAX_MEMBER, "zip_member_size")
        expanded += info.file_size
        require(expanded <= MAX_EXPANDED, "zip_expanded_size")
        members[name] = info
    return members


def inspect_jar(data: bytes, pin: dict) -> dict:
    require(sha256(data) == pin["sha256"], pin["mod_id"] + "_sha256_mismatch")
    require("size" not in pin or len(data) == pin["size"], pin["mod_id"] + "_size_mismatch")
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        members = checked_members(jar)
        require("META-INF/neoforge.mods.toml" in members, pin["mod_id"] + "_neoforge_metadata_missing")
        metadata = tomllib.loads(jar.read(members["META-INF/neoforge.mods.toml"]).decode("utf-8"))
        selected = [mod for mod in metadata.get("mods", []) if mod.get("modId") == pin["mod_id"]]
        require(len(selected) == 1 and selected[0].get("version") == pin["version"],
                pin["mod_id"] + "_version_mismatch")
        majors = set()
        for name, member in members.items():
            if name.endswith(".class") and not name.startswith("META-INF/versions/"):
                with jar.open(member) as content:
                    header = content.read(8)
                require(len(header) == 8 and header[:4] == b"\xca\xfe\xba\xbe", "class_header_invalid")
                majors.add(int.from_bytes(header[6:8], "big"))
        require(bool(majors) and max(majors) <= 65, pin["mod_id"] + "_requires_newer_than_java21")
    return {**pin, "size": len(data), "class_file_majors": sorted(majors),
            "declared_dependencies": metadata.get("dependencies", {}).get(pin["mod_id"], [])}


def artifact_jar(pin: dict, token: str) -> tuple[bytes, dict]:
    repository = pin["repository"]
    run = api_json(repository, f"actions/runs/{pin['run_id']}", token)
    require(run.get("id") == pin["run_id"] and run.get("head_sha") == pin["commit"]
            and run.get("status") == "completed" and run.get("conclusion") == "success"
            and run.get("repository", {}).get("full_name") == repository,
            pin["mod_id"] + "_source_run_not_verified")
    artifact = api_json(repository, f"actions/artifacts/{pin['artifact_id']}", token)
    source = artifact.get("workflow_run", {})
    require(artifact.get("id") == pin["artifact_id"]
            and artifact.get("name") == pin["artifact_name"]
            and artifact.get("expired") is False
            and artifact.get("digest") == "sha256:" + pin["artifact_zip_sha256"]
            and source.get("id") == pin["run_id"] and source.get("head_sha") == pin["commit"],
            pin["mod_id"] + "_artifact_not_verified")
    archive = fetch(f"https://api.github.com/repos/{repository}/actions/artifacts/{pin['artifact_id']}/zip", token)
    require(sha256(archive) == pin["artifact_zip_sha256"], pin["mod_id"] + "_archive_sha256_mismatch")
    with zipfile.ZipFile(io.BytesIO(archive)) as bundle:
        members = checked_members(bundle)

        def unique(basename: str) -> bytes:
            names = [name for name in members if PurePosixPath(name).name == basename]
            require(len(names) == 1, pin["mod_id"] + "_artifact_member_ambiguous")
            return bundle.read(members[names[0]])

        if "artifact_member" in pin:
            require(pin["artifact_member"] in members, "candidate_packaged_jar_missing")
            data = bundle.read(members[pin["artifact_member"]])
        else:
            require(unique("SOURCE_COMMIT.txt").decode("utf-8").strip() == pin["commit"],
                    "storage_packaged_commit_mismatch")
            checksums = unique("SHA256SUMS.txt").decode("utf-8")
            matches = [match.group(1) for line in checksums.splitlines()
                       if (match := re.fullmatch(r"([0-9a-f]{64})\s+\*?(.+)", line))
                       and PurePosixPath(match.group(2)).name == pin["filename"]]
            require(matches == [pin["sha256"]], "storage_packaged_checksum_mismatch")
            data = unique(pin["filename"])
    metadata = inspect_jar(data, pin)
    metadata.update({"run": f"https://github.com/{repository}/actions/runs/{pin['run_id']}",
                     "artifact_expires_at": artifact.get("expires_at")})
    return data, metadata


def write_json(path: Path, value: dict) -> None:
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def safe_directory(workspace: Path, relative: str) -> Path:
    path = Path(relative)
    if not path.is_absolute():
        path = workspace / path
    require(path.is_relative_to(workspace) and path.resolve().is_relative_to(workspace), "directory_outside_workspace")
    for component in (path, *path.parents):
        require(not component.is_symlink(), "directory_symlink")
        if component == workspace:
            break
    return path


def hosted_candidate(workspace: Path, relative: str) -> tuple[bytes, dict]:
    """Read the newly built product once; every launch and deliverable uses these same bytes."""
    filename = "inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar"
    path = safe_directory(workspace, relative)
    require(path == workspace / "build/libs" / filename and path.is_file(), "unexpected_hosted_candidate")
    data = path.read_bytes()
    pin = {
        "mod_id": "inventoryflow", "version": "0.1.0-beta.2", "filename": filename,
        "size": len(data), "sha256": sha256(data), "repository": REPOSITORY,
        "commit": os.environ["GITHUB_SHA"], "run_id": int(os.environ["GITHUB_RUN_ID"]),
        "run": f"https://github.com/{REPOSITORY}/actions/runs/{os.environ['GITHUB_RUN_ID']}",
        "source": "Built once on this standard GitHub-hosted runner; external packaged JAR in the candidate client",
    }
    metadata = inspect_jar(data, pin)
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        require(jar.testzip() is None, "candidate_zip_corrupt")
        count = 0
        for name in jar.namelist():
            require(not any(marker in name for marker in ("CiHarness", "OverlayCiProbe", "CiX11Input", "ParityDriver")),
                    "diagnostic_code_in_product")
            if name.endswith(".class"):
                compiled = workspace / "build/classes/java/main" / name
                require(compiled.is_file() and compiled.read_bytes() == jar.read(name), "compiled_product_bytes_differ")
                count += 1
    metadata["compiled_production_classes_identical"] = count
    return data, metadata


def main() -> int:
    if (os.environ.get("GITHUB_ACTIONS") != "true"
            or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"
            or os.environ.get("GITHUB_REPOSITORY") != REPOSITORY
            or os.environ.get("GITHUB_REF_NAME") != BRANCH):
        raise SystemExit("Parity fixtures are restricted to the authorized branch on GitHub-hosted Actions.")
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default="parity-harness")
    parser.add_argument("--evidence", default="parity-evidence")
    parser.add_argument("--built-candidate")
    args = parser.parse_args()
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    root = safe_directory(workspace, args.root)
    evidence = safe_directory(workspace, args.evidence)
    require(root == workspace / "parity-harness", "unexpected_parity_root")
    require(evidence == workspace / "parity-evidence", "unexpected_evidence_root")
    variants = {name: root / ("run-" + name) for name in ("candidate", "legacy")}
    for directory in variants.values():
        safe_directory(workspace, str(directory))
        require(not directory.exists() or not any(directory.iterdir()), "runtime_not_fresh")
    evidence.mkdir(parents=True, exist_ok=True)
    provenance = {
        "status": "preparing", "scope": "Separate packaged-candidate and four-legacy-mod disposable clients",
        "commit": os.environ.get("GITHUB_SHA"), "candidate_commit": CANDIDATE["commit"],
        "actions_run": os.environ.get("GITHUB_RUN_ID"),
        "run": f"https://github.com/{REPOSITORY}/actions/runs/{os.environ.get('GITHUB_RUN_ID', '')}",
        "minecraft": "1.21.1", "neoforge": "21.1.249", "java": 21,
        "runtime_username": "FlowParityCI", "full_pack_parity": False,
        "installed_profile_byte_identity": "Not supplied; version and filenames match the audited November 28 log",
        "private_inputs_in_evidence": False, "third_party_binaries_in_evidence": False,
        "candidate_rebuilt": False, "fixtures": [], "variants": {},
        "configuration_source": {
            "scope": "Necessary setting values transcribed from the supplied source pack; no private input files uploaded",
            "pack": "Cobblemon Unyielding 1.0.15",
            "pack_sha256": "a8675046c89baef05428269218160e121f1452e7bf6c7ce07f1cb1b171dcc27e",
            "manifest_sha256": "86df698dfa4367147b4149df00c97c3e892495209bee967023863b14a1341271",
            "uploaded_log_sha256": "c2dc32dcb549c868de5bab01eb3a93ad5ba535c5cce733964b3e9db1e68e3816",
            "source_members_sha256": {
                "MouseTweaks.cfg": "4069ce1a439d8c37453c1b1e9f2037e0942674c7e48723a39b37eab245792ad4",
                "invmove.json": "b4306cfc19619ad78fad885566aabd12e642956c1bd8a11b533b5f37cd451621",
                "invmove/vanilla.json": "d1151ee0b7aa54a262ade99ba45014b32bf8774a90040f0b65c733d9ab9e2258",
                "invmove/unrecognized.json": "46dba7918ffc4e391660807c5252ad70c81ce2ce9b2a333abb5f97ffdee9b9f7",
                "defaultoptions/keybindings.txt": "62b2631cf3c30dcf82c7896d28e42e304398f70d0f548f2f40973a9a6480cfbe",
                "defaultoptions/options.txt": "6550a6688efaa8ce342ab389cb57d1dfef0f65a39225655daee68db60e5d81f4",
                "accessories.json5": "9ca14293603e6665aaa4605ec208e63f5ea139340495f8e793aa04cad8417df8",
            },
        },
        "limitations": [
            "The focused fixture is not the complete 391-file Unyielding pack.",
            "EMI, JEI, Reliable EMI and other pack integrations are not loaded in this focused A/B fixture.",
            "SophisticatedCore owns the pack's native middle-click sort and is outside this four-mod control.",
            "Source-pack defaults do not prove the currently active personal keybindings.",
        ],
    }
    try:
        token = os.environ.get("GITHUB_TOKEN")
        require(bool(token), "github_token_missing")
        prepared: dict[str, bytes] = {}
        native_ids = []
        for pin in (*NATIVE, *LEGACY):
            data = fetch(pin["url"])
            metadata = inspect_jar(data, pin)
            prepared[pin["mod_id"]] = data
            provenance["fixtures"].append(metadata)
            if pin in NATIVE:
                native_ids.append(pin["mod_id"])
        candidate = CANDIDATE
        for pin in (STORAGE,):
            data, metadata = artifact_jar(pin, token)
            prepared[pin["mod_id"]] = data
            provenance["fixtures"].append(metadata)
        if args.built_candidate:
            data, candidate = hosted_candidate(workspace, args.built_candidate)
            metadata = candidate
            provenance["candidate_commit"] = candidate["commit"]
            provenance["candidate_rebuilt"] = True
        else:
            data, metadata = artifact_jar(candidate, token)
        prepared["inventoryflow"] = data
        provenance["fixtures"].append(metadata)
        native_ids.append("anyastorage")
        pins = {pin["mod_id"]: pin for pin in (*NATIVE, *LEGACY, STORAGE, candidate)}
        # All provenance and JAR hashes have been verified before either runtime
        # is created. The candidate's immutable packaged bytes are shared by the
        # actual external-mod launch and the deliverable, without a second build.
        for variant, directory in variants.items():
            ids = native_ids + (["inventoryflow"] if variant == "candidate" else [pin["mod_id"] for pin in LEGACY])
            mods = directory / "mods"
            mods.mkdir(parents=True)
            for mod_id in ids:
                (mods / pins[mod_id]["filename"]).write_bytes(prepared[mod_id])
            provenance["variants"][variant] = {
                "runtime_directory": str(directory.relative_to(workspace)),
                "input_controller_ids": [mod_id for mod_id in ids if mod_id not in native_ids],
                "expected_mods": {mod_id: pins[mod_id]["version"] for mod_id in ids},
                "mods": [{"mod_id": mod_id, "filename": pins[mod_id]["filename"],
                          "version": pins[mod_id]["version"],
                          "sha256": pins[mod_id]["sha256"]} for mod_id in ids],
            }
            write_settings(directory, variant, provenance["variants"][variant])
        require(all(provenance["variants"]["candidate"]["mods"][i] == provenance["variants"]["legacy"]["mods"][i]
                    for i in range(len(native_ids))), "native_fixtures_differ")
        provenance["identical_native_mod_ids"] = native_ids
        # Only the already-authorized Inventory Flow candidate is a deliverable.
        # Dependency/legacy JARs are intentionally absent from the evidence tree.
        jar_directory = evidence / "jar"
        require(not jar_directory.is_symlink(), "evidence_jar_directory_symlink")
        jar_directory.mkdir(exist_ok=True)
        candidate_path = jar_directory / candidate["filename"]
        require(not candidate_path.exists(), "candidate_deliverable_already_exists")
        candidate_path.write_bytes(prepared["inventoryflow"])
        provenance["candidate_deliverable"] = {
            "path": "jar/" + candidate["filename"], "sha256": candidate["sha256"],
            "size": candidate["size"], "source_commit": candidate["commit"],
            "source_run_id": candidate["run_id"], "source_artifact_id": candidate.get("artifact_id"),
        }
        provenance["status"] = "prepared"
        write_json(evidence / "fixture-provenance.json", provenance)
        print("Prepared exact packaged candidate and separate legacy control; native dependency hashes are identical.")
        return 0
    except Exception as error:
        # Unknown exception text might contain a signed URL, local path or input.
        # Only our bounded reason codes are exported; no exception traceback.
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        provenance.update({"status": "blocked", "reason": reason})
        write_json(evidence / "fixture-provenance.json", provenance)
        print("Parity fixture blocked: " + reason, file=sys.stderr)
        return 1


def write_settings(directory: Path, variant: str, result: dict) -> None:
    """Only sanitized, audited input defaults; never import a private profile."""
    # The supplied 1.0.15 defaultoptions/options.txt declares data version 3955.
    # Without this field Minecraft attempts the old numeric LWJGL key migration
    # and rejects the modern key.keyboard.* values before loading the settings.
    options = (
        "version:3955\nonboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\n"
        "renderDistance:2\nsimulationDistance:5\nmaxFps:30\nenableVsync:false\n"
        "guiScale:2\nsoundCategory_master:0.0\n"
        "key_key.forward:key.keyboard.w\nkey_key.left:key.keyboard.a\n"
        "key_key.back:key.keyboard.s\nkey_key.right:key.keyboard.d\n"
        "key_key.jump:key.keyboard.space\nkey_key.sneak:key.keyboard.left.control\n"
        "key_key.sprint:key.keyboard.left.shift\nkey_key.inventory:key.keyboard.e\n"
        "key_accessories.key.open_accessories_screen:key.keyboard.f12\n"
        "key_keybind.invmove.toggleMove:key.keyboard.unknown\n"
    )
    (directory / "options.txt").write_text(options, encoding="utf-8")
    result["options_sha256"] = sha256(options.encode())
    result["minecraft_options_data_version"] = 3955
    result["settings_scope"] = "Necessary input defaults transcribed from hash-verified source pack; not a current user profile"
    result["movement_default"] = variant == "legacy"
    result["unknown_screen_movement_default"] = variant == "legacy"
    result["candidate_config_created"] = False
    result["settings_files"] = [{"filename": "options.txt", "sha256": sha256(options.encode())}]
    config = directory / "config"
    config.mkdir()

    def setting(relative: str, value: dict | str) -> None:
        content = value if isinstance(value, str) else json.dumps(value, indent=2) + "\n"
        destination = config / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(content, encoding="utf-8")
        result["settings_files"].append({"filename": "config/" + relative,
                                         "sha256": sha256(content.encode())})

    # Normal JSON is accepted by the mod's JSON5 reader. Unrelated pack assets,
    # personal values and integration entries for absent mods are not imported.
    setting("accessories.json5", {
        "useExperimentalCaching": False,
        "clientOptions": {"equipControl": "MUST_NOT_CROUCH", "showCosmeticAccessories": True},
        "screenOptions": {
            "selectedScreenType": "EXPERIMENTAL_V1", "showUnusedSlots": False,
            "allowSlotScrolling": True, "allowSideBarCraftingGrid": True,
            "inventoryButtonOffset": {"x": 66, "y": 8},
            "creativeInventoryButtonOffset": {"x": 96, "y": 6},
            "isDarkMode": False, "showGroupTabs": True,
            "showEquippedStackSlotType": True, "entityLooksAtMouseCursor": False,
        },
    })
    setting("accessories_compat.json5", {
        "dumpDataWhenNullEntries": False, "addPocketSlot": False,
        "showPocketSlotInTooltip": False,
    })
    if variant == "legacy":
        setting("MouseTweaks.cfg", "RMBTweak=1\nLMBTweakWithItem=1\nLMBTweakWithoutItem=1\n"
                "WheelTweak=1\nWheelSearchOrder=1\nWheelScrollDirection=0\nScrollItemScaling=0\nDebug=0\n")
        setting("invmove.json", {
            "general": {"enable": True, "debugDisplay": False},
            "movement": {"enable": True, "jump": True, "sneak": "Maintain",
                         "sneak_disallowed": "Maintain", "sneak_flying": "Pressed",
                         "dismount": False, "textFieldDisables": True,
                         "unrecognizedScreenDefault": True},
            "background": {"enable": True, "hideOnPause": "Show", "unrecognizedScreenDefault": True},
            "allowedKeysOverrides": {},
        })
        vanilla = ("inventory", "horseInventory", "creative", "crafting", "chest", "shulker",
                   "dispenser", "hopper", "enchantment", "anvil", "beacon", "brewing", "furnace",
                   "blastFurnace", "smoker", "loom", "cartography", "grindstone", "stonecutter",
                   "smithing", "villager", "book", "advancements")
        setting("invmove/vanilla.json", {
            "movement": {"recipeBook": True, **dict.fromkeys(vanilla, True)},
            "backgroundHide": dict.fromkeys(vanilla, True),
        })
        setting("invmove/unrecognized.json", {
            "allowMovement": {
                "io.wispforest.accessories.client.gui.ScreenVariantSelectionScreen": True,
                "io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen": True,
                "io.wispforest.accessories.compat.config.client.ExtendedConfigScreen": True,
            },
            "hideBackground": {},
        })
        result["settings_omissions"] = [
            "Unknown-screen entries for absent pack mods are not imported.",
            "Anya Storage is absent from the shipped unrecognized-screen map; legacy uses its shipped true default.",
        ]
    else:
        result["settings_omissions"] = [
            "Inventory Flow keeps its packaged safe defaults; movement must be enabled through the in-game settings page.",
        ]


if __name__ == "__main__":
    raise SystemExit(main())
