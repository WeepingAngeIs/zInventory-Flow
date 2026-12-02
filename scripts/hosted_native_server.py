#!/usr/bin/env python3
"""Stock NeoForge plus approved native JARs; no product or diagnostic server mod.

Only synthetic setup uses operator commands. After the before-open boundary the
allowlisted console bridge can only read inventories. Nothing from an installed
profile, world, account or server is consumed. RCON credentials are generated
locally on the disposable runner, never included in evidence or command lines.
"""
from __future__ import annotations

import hashlib
import io
import json
import os
from pathlib import Path
import re
import secrets
import signal
import socket
import struct
import subprocess
import sys
import time
import zipfile

from prepare_parity_fixtures import BRANCH, REPOSITORY, FixtureBlocked, fetch, require, sha256, write_json

VERSION = "21.1.249"
PLAYER = "FlowParityCI"
INSTALLER = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{VERSION}/neoforge-{VERSION}-installer.jar"
INSTALLER_SHA256 = "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a"
STORAGE_CASE = os.environ.get("FLOWPARITY_NATIVE_STORAGE") == "true"
SETTINGS_UI = os.environ.get("FLOWPARITY_SETTINGS_UI") == "true"
STORAGE_MOVEMENT = os.environ.get("FLOWPARITY_STORAGE_MOVEMENT") == "true"
REQUESTS = (("setup", "seed-storage", "before-open", "before-gesture", "after-gesture", "after-close", "after-resync")
            if STORAGE_CASE else ("setup", "before-open", "after-close") if SETTINGS_UI
            else ("setup", "before-open", "after-close", "after-resync"))
STOPPING = False


def atomic_json(path: Path, value: dict) -> None:
    temporary = path.with_suffix(".tmp")
    write_json(temporary, value)
    temporary.replace(path)


class Rcon:
    def __init__(self, password: str):
        self.connection = socket.create_connection(("127.0.0.1", 25575), timeout=10)
        self.connection.settimeout(15)
        self.sequence = 1
        self.send(1, 3, password)
        for _ in range(3):
            packet_id, kind, _ = self.receive()
            require(packet_id != -1, "rcon_authentication_failed")
            if packet_id == 1 and kind == 2:
                return
        raise FixtureBlocked("rcon_authentication_incomplete")

    def send(self, packet_id: int, kind: int, text: str) -> None:
        payload = struct.pack("<ii", packet_id, kind) + text.encode() + b"\0\0"
        self.connection.sendall(struct.pack("<i", len(payload)) + payload)

    def exact(self, count: int) -> bytes:
        value = bytearray()
        while len(value) < count:
            chunk = self.connection.recv(count - len(value))
            require(bool(chunk), "rcon_connection_closed")
            value.extend(chunk)
        return bytes(value)

    def receive(self) -> tuple[int, int, str]:
        length = struct.unpack("<i", self.exact(4))[0]
        require(10 <= length <= 65536, "rcon_packet_size")
        packet = self.exact(length)
        packet_id, kind = struct.unpack("<ii", packet[:8])
        require(packet[-2:] == b"\0\0", "rcon_packet_terminator")
        return packet_id, kind, packet[8:-2].decode("utf-8")

    def command(self, command: str) -> str:
        self.sequence += 1
        self.send(self.sequence, 2, command)
        packet_id, kind, answer = self.receive()
        require(packet_id == self.sequence and kind == 0 and len(answer.encode()) < 4000,
                "rcon_response_identity_or_size")
        return answer

    def close(self) -> None:
        self.connection.close()


def binary_manifest(directory: Path) -> dict:
    files = sorted(directory.rglob("*.jar"))
    files += [directory / "run.sh", directory / "user_jvm_args.txt", directory / "server.properties"]
    files += sorted((directory / "libraries" / "net" / "neoforged" / "neoforge" / VERSION).glob("*_args.txt"))
    return {str(path.relative_to(directory)): sha256(path.read_bytes()) for path in files}


def main() -> int:
    require(os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted"
            and os.environ.get("GITHUB_REPOSITORY") == REPOSITORY and os.environ.get("GITHUB_REF_NAME") == BRANCH,
            "not_authorized_free_hosted_branch")
    require(not STORAGE_MOVEMENT or STORAGE_CASE and not SETTINGS_UI, "invalid_storage_movement_observation_scope")
    workspace = Path(os.environ["GITHUB_WORKSPACE"]).resolve()
    directory = workspace / "native-dedicated-server"
    output = workspace / "parity-evidence/server"
    require(directory.is_dir() and {p.name for p in directory.iterdir()} == {"mods"}, "server_not_fresh")
    fixture = json.loads((output.parent / "fixture-provenance.json").read_text())
    packages = fixture["server_packages"]
    expected = {p["filename"]: p["sha256"] for p in packages}
    actual = {p.name: sha256(p.read_bytes()) for p in (directory / "mods").iterdir()}
    require(actual == expected and {p["mod_id"] for p in packages} ==
            {"accessories", "owo", "accessories_compat_layer", "cloth_config", "anyastorage"},
            "unapproved_server_package")
    require(not any("inventoryflow" in name.replace("-", "").lower() for name in actual),
            "server_product_or_diagnostic_mod_present")
    server = log = remote = None
    before_binaries = None
    exit_code = 1
    provenance = {
        "minecraft": "1.21.1", "neoforge": VERSION, "java_major": 21,
        "implementation": "Official NeoForge dedicated distribution, unchanged approved native packages",
        "inventory_flow_installed": False, "diagnostic_mod_installed": False,
        "server_packages": packages, "synthetic_player": PLAYER, "synthetic_data_only": True,
        "server_address": "127.0.0.1:25566", "rcon_scope": "Disposable loopback fixture; credential excluded",
        "native_binary_changes": False, "minimum_injected_latency_ms": 0,
        "full_pack_parity": False, "removal_clearance": False,
        "commit": os.environ["GITHUB_SHA"], "actual_run": os.environ["GITHUB_RUN_ID"],
        "native_storage_case": STORAGE_CASE, "settings_ui_only": SETTINGS_UI,
    }
    try:
        checksum = fetch(INSTALLER + ".sha256", limit=512).decode("ascii").strip().split()[0]
        require(bool(re.fullmatch(r"[a-fA-F0-9]{64}", checksum)), "official_installer_checksum_unavailable")
        data = fetch(INSTALLER)
        require(sha256(data) == checksum.lower() == INSTALLER_SHA256, "official_installer_hash_mismatch")
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            profile = json.loads(jar.read("install_profile.json"))
            require(profile.get("minecraft") == "1.21.1", "installer_minecraft_version_changed")
        installer = directory / f"neoforge-{VERSION}-installer.jar"
        installer.write_bytes(data)
        provenance.update({"installer_url": INSTALLER, "installer_sha256": sha256(data),
                           "official_checksum_url": INSTALLER + ".sha256"})
        atomic_json(output / "server-provenance.json", provenance)
        with (output / "installer.log").open("w") as install_log:
            result = subprocess.run(["java", "-jar", str(installer), "--installServer"], cwd=directory,
                                    stdout=install_log, stderr=subprocess.STDOUT, timeout=480)
        require(result.returncode == 0, "official_server_preparation_failed")
        require((directory / "run.sh").is_file(), "official_launch_script_missing")
        password = secrets.token_hex(32)
        properties = {
            "server-ip": "127.0.0.1", "server-port": "25566", "online-mode": "false",
            "enforce-secure-profile": "false", "level-name": "native-parity-disposable",
            "level-type": "minecraft:flat", "generate-structures": "false",
            "gamemode": "survival", "difficulty": "peaceful", "spawn-protection": "0",
            "max-players": "1", "view-distance": "3", "simulation-distance": "3",
            "allow-flight": "true", "spawn-monsters": "false", "spawn-animals": "false",
            "spawn-npcs": "false", "enable-rcon": "true", "rcon.port": "25575",
            "rcon.password": password, "enable-query": "false",
            "broadcast-console-to-ops": "false", "broadcast-rcon-to-ops": "false",
            "max-tick-time": "120000", "motd": "Disposable native Inventory Flow verification",
        }
        (directory / "server.properties").write_text("".join(f"{k}={v}\n" for k, v in properties.items()))
        (directory / "user_jvm_args.txt").write_text("-Xms512M\n-Xmx2G\n-Djava.awt.headless=true\n")
        (directory / "eula.txt").write_text("eula=true\n")
        java = subprocess.run(["java", "-version"], capture_output=True, text=True, check=True)
        require('version "21.' in java.stderr, "server_java_major_changed")
        provenance["java_runtime_output"] = java.stderr.strip()
        log = (output / "dedicated-server.log").open("w", buffering=1)
        server = subprocess.Popen(["bash", "run.sh", "nogui"], cwd=directory, stdin=subprocess.PIPE,
                                  stdout=log, stderr=subprocess.STDOUT, text=True, start_new_session=True)
        provenance["server_pid"] = server.pid
        deadline = time.monotonic() + 240
        while time.monotonic() < deadline and not STOPPING:
            require(server.poll() is None, "native_server_exited_during_startup")
            if "Done (" in (output / "dedicated-server.log").read_text(errors="replace"):
                break
            time.sleep(0.5)
        else:
            raise FixtureBlocked("native_server_startup_timeout")
        remote = Rcon(password)
        password = ""
        properties.pop("rcon.password")
        before_binaries = binary_manifest(directory)
        atomic_json(output / "server-binaries-before.json", before_binaries)
        startup = (output / "dedicated-server.log").read_text(errors="replace")
        require("21.1.249" in startup and "1.21.1" in startup, "native_server_runtime_version_not_logged")
        require("accessories" in startup.lower() and "anyastorage" in startup.lower(),
                "native_server_packages_not_logged")
        provenance["server_startup_complete"] = True
        provenance["server_packages_verified_before_client"] = True
        atomic_json(output / "server-provenance.json", provenance)
        atomic_json(output / "server-ready.json", {"ready": True, **provenance})
        print("READY unchanged NeoForge 21.1.249 native server; no Inventory Flow/diagnostic server mod.", flush=True)

        def command(text: str, phase: str) -> str:
            answer = remote.command(text)
            with (output / "console-transcript.jsonl").open("a") as stream:
                stream.write(json.dumps({"phase": phase, "command": text, "response": answer,
                                         "synthetic_data_only": True}) + "\n")
            return answer

        def named(item: str, label: str) -> str:
            return f"minecraft:{item}[minecraft:custom_name='{json.dumps(label)}']"

        setup = [
            "gamerule doMobSpawning false", "gamerule doDaylightCycle false",
            "gamerule doWeatherCycle false", "gamerule spawnChunkRadius 0",
            "gamerule sendCommandFeedback false", "gamerule logAdminCommands false",
            "time set day", "weather clear", f"gamemode survival {PLAYER}",
            "fill -8 79 -8 8 79 8 minecraft:stone", "fill -8 80 -8 8 84 8 minecraft:air",
            "setblock 0 80 3 minecraft:chest", "setblock 3 80 0 anyastorage:uwu_cube",
            f"tp {PLAYER} 0.5 80 0.5 180 0", f"clear {PLAYER}",
            f"item replace entity {PLAYER} hotbar.0 with {named('stick', 'Protected hotbar sentinel')} 1",
            f"item replace entity {PLAYER} hotbar.2 with {named('compass', 'Protected hotbar component')} 1",
            f"item replace entity {PLAYER} armor.head with {named('iron_helmet', 'Protected equipment sentinel')} 1",
            f"item replace entity {PLAYER} weapon.offhand with {named('shield', 'Protected offhand sentinel')} 1",
            f"item replace entity {PLAYER} inventory.0 with minecraft:apple 8",
            f"item replace entity {PLAYER} inventory.1 with minecraft:apple 5",
            f"item replace entity {PLAYER} inventory.2 with minecraft:apple 7",
            f"item replace entity {PLAYER} inventory.3 with {named('apple', 'Different components must not gather')} 9",
            f"item replace entity {PLAYER} inventory.4 with minecraft:stone 2",
        ]
        if SETTINGS_UI:
            require(not STORAGE_CASE, "conflicting_fixture_modes")
            # Recognizable world geometry for the transparency audit. These are
            # vanilla blocks in this disposable world, not imported assets.
            setup.append("fill -8 79 -8 8 79 8 minecraft:quartz_block")
            for x, color in ((-7, "red"), (-4, "lime"), (-1, "blue"), (2, "yellow"), (5, "magenta")):
                setup.append(f"fill {x} 80 -5 {x + 2} 85 -5 minecraft:{color}_concrete")
        if STORAGE_CASE:
            # The real player places the cube through its ordinary block item.
            # Native setPlacedBy establishes ownership; no owner/permission NBT is injected.
            setup.remove("setblock 3 80 0 anyastorage:uwu_cube")
            setup[setup.index(f"tp {PLAYER} 0.5 80 0.5 180 0")] = f"tp {PLAYER} 0.5 80 0.5 -90 28.369"
            setup.append(f"item replace entity {PLAYER} hotbar.8 with anyastorage:uwu_cube 1")
        processed = 0
        while not STOPPING and server.poll() is None:
            if processed == len(REQUESTS):
                time.sleep(0.2)
                continue
            tag = REQUESTS[processed]
            name = f"{processed + 1:02d}-{tag}"
            request_path = output / "requests" / (name + ".json")
            if not request_path.exists():
                time.sleep(0.2)
                continue
            request = json.loads(request_path.read_text())
            require(request == {"request_id": name, "tag": tag, "synthetic_data_only": True},
                    "unapproved_console_request")
            response = {"request_id": name, "tag": tag, "synthetic_data_only": True,
                        "status": "completed", "server_pid": server.pid}
            if tag == "setup":
                for text in setup:
                    command(text, "synthetic_setup_only")
                response["setup_commands"] = len(setup)
            elif tag == "seed-storage":
                placed = command("data get block 3 80 0", "synthetic_seed_precondition")
                require("block data: {" in placed and "Owner:" in placed and "Capacity:216" in placed.replace(" ", ""),
                        "owned_physical_cube_not_placed")
                response["physically_placed_cube_snbt"] = placed[placed.index("{"):]
                seed = [
                    "item replace block 3 80 0 container.0 with " + named("diamond", "Native withdrawal target") + " 7",
                    "item replace block 3 80 0 container.1 with " + named("diamond", "Protected cube component sentinel") + " 4",
                    "item replace block 3 80 0 container.8 with " + named("gold_ingot", "Untouched cube sentinel") + " 11",
                ]
                for text in seed:
                    command(text, "synthetic_seed_only")
                response["setup_commands"] = len(seed)
                response["ownership_set_by_native_physical_placement"] = True
            else:
                inventory = command(f"data get entity {PLAYER} Inventory", "read_only_" + tag)
                chest = command("data get block 0 80 3", "read_only_" + tag)
                cube = command("data get block 3 80 0", "read_only_" + tag)
                ground = command("data get entity @e[type=minecraft:item,limit=1] Item", "read_only_" + tag)
                require("entity data: [" in inventory and "block data: {" in chest and "block data: {" in cube,
                        "authoritative_snapshot_unavailable")
                response.update({
                    "inventory_snbt": inventory[inventory.index("["):],
                    "chest_snbt": chest[chest.index("{"):], "cube_snbt": cube[cube.index("{"):],
                    "ground_item_query": ground, "ground_items_absent": ground.strip() == "No entity was found",
                    "read_only": True,
                })
            if STORAGE_MOVEMENT and response.get("read_only") is True:
                position = command(f"data get entity {PLAYER} Pos", "read_only_" + tag)
                require("entity data: [" in position, "authoritative_position_unavailable")
                response["position_snbt"] = position[position.index("["):]
            atomic_json(output / "responses" / (name + ".json"), response)
            processed += 1
            print("Native server observation: " + tag, flush=True)
        require(STOPPING, "native_server_exited_before_shutdown")
        require(processed == len(REQUESTS), "native_server_observations_incomplete")
        exit_code = 0
    except Exception as error:
        reason = str(error) if isinstance(error, FixtureBlocked) else type(error).__name__
        atomic_json(output / "server-error.json", {"reason": reason, "synthetic_data_only": True})
        print("Native server fixture stopped: " + reason, file=sys.stderr, flush=True)
    finally:
        if remote:
            remote.close()
        if server and server.poll() is None:
            try:
                server.stdin.write("stop\n")
                server.stdin.flush()
                server.wait(timeout=40)
            except (OSError, subprocess.TimeoutExpired):
                os.killpg(server.pid, signal.SIGTERM)
                try:
                    server.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    os.killpg(server.pid, signal.SIGKILL)
                    server.wait()
        if log:
            log.close()
        unchanged = False
        if before_binaries:
            after_binaries = binary_manifest(directory)
            atomic_json(output / "server-binaries-after.json", after_binaries)
            unchanged = before_binaries == after_binaries
        atomic_json(output / "server-stopped.json", {
            "stopped": server is None or server.poll() is not None,
            "server_exit_code": server.returncode if server else None, "helper_exit_code": exit_code,
            "binaries_and_launch_settings_unchanged": unchanged,
            "inventory_flow_installed": False, "diagnostic_mod_installed": False,
        })
        if not unchanged:
            exit_code = 1
    return exit_code


def stop(_signum, _frame) -> None:
    global STOPPING
    STOPPING = True


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, stop)
    signal.signal(signal.SIGINT, stop)
    raise SystemExit(main())
