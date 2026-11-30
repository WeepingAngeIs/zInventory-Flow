#!/usr/bin/env python3
"""Hosted CI only: isolated vanilla server, delayed loopback proxy, and console evidence.

No mod is put on this server. The only operator is the synthetic offline-mode test account.
This helper never reads an existing Minecraft instance and refuses to run outside Actions.
"""

from __future__ import annotations

import argparse
import asyncio
import hashlib
import json
import os
from pathlib import Path
import re
import signal
import subprocess
import sys
import time
import urllib.request
import uuid


MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
VERSION = "1.21.1"
PLAYER = "InventoryFlowCI"


def fetch_json(url: str) -> dict:
    with urllib.request.urlopen(url, timeout=60) as response:
        return json.load(response)


def write_json(path: Path, data: object) -> None:
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


async def main() -> int:
    if os.environ.get("GITHUB_ACTIONS") != "true":
        raise SystemExit("This integration helper is restricted to GitHub-hosted Actions.")
    parser = argparse.ArgumentParser()
    parser.add_argument("--directory", default="ci-vanilla-server")
    parser.add_argument("--evidence", default="evidence")
    parser.add_argument("--port", type=int, default=25566, help="Vanilla server loopback port")
    parser.add_argument("--proxy-port", type=int, default=25565, help="Client-facing loopback port")
    parser.add_argument("--latency-ms", type=int, default=100)
    args = parser.parse_args()
    if args.port == args.proxy_port or not 0 <= args.latency_ms <= 1000:
        raise SystemExit("Invalid isolated server/proxy settings")

    directory = Path(args.directory).resolve()
    evidence = Path(args.evidence).resolve()
    if directory.exists() and any(directory.iterdir()):
        raise SystemExit("Refusing to reuse a nonempty server directory")
    directory.mkdir(parents=True, exist_ok=True)
    evidence.mkdir(parents=True, exist_ok=True)

    version_entry = next(v for v in fetch_json(MANIFEST)["versions"] if v["id"] == VERSION)
    metadata = fetch_json(version_entry["url"])
    server_download = metadata["downloads"]["server"]
    jar_path = directory / "server.jar"
    with urllib.request.urlopen(server_download["url"], timeout=90) as response:
        with jar_path.open("wb") as output:
            while chunk := response.read(1024 * 1024):
                output.write(chunk)
    sha1 = hashlib.sha1(jar_path.read_bytes()).hexdigest()
    if sha1 != server_download["sha1"]:
        raise SystemExit("Official vanilla server SHA-1 mismatch")

    # This is a disposable test world created only for the explicitly requested server test.
    (directory / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    properties = {
        "server-ip": "127.0.0.1",
        "server-port": str(args.port),
        "online-mode": "false",
        "enforce-secure-profile": "false",
        "level-name": "inventoryflow-ci-disposable",
        "level-type": "minecraft:flat",
        "generate-structures": "false",
        "gamemode": "survival",
        "difficulty": "peaceful",
        "spawn-protection": "0",
        "max-players": "2",
        "view-distance": "3",
        "simulation-distance": "3",
        "allow-flight": "true",
        "spawn-monsters": "false",
        "spawn-animals": "false",
        "spawn-npcs": "false",
        "enable-rcon": "false",
        "enable-query": "false",
        "broadcast-console-to-ops": "false",
        "max-tick-time": "120000",
        "motd": "Inventory Flow ephemeral vanilla CI server; no mods installed",
    }
    (directory / "server.properties").write_text(
        "".join(f"{key}={value}\n" for key, value in properties.items()), encoding="utf-8"
    )
    offline_uuid = str(uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:" + PLAYER).encode()).digest(), version=3))
    write_json(directory / "ops.json", [{"uuid": offline_uuid, "name": PLAYER, "level": 4, "bypassesPlayerLimit": True}])
    provenance = {
        "minecraft": VERSION,
        "implementation": "Official unmodified vanilla dedicated server",
        "download": server_download["url"],
        "metadata": version_entry["url"],
        "sha1": sha1,
        "sha256": hashlib.sha256(jar_path.read_bytes()).hexdigest(),
        "inventory_flow_installed": False,
        "server_mods": [],
        "synthetic_player": PLAYER,
        "synthetic_player_uuid": offline_uuid,
        "bind_address": "127.0.0.1",
        "server_port": args.port,
        "proxy_port": args.proxy_port,
        "minimum_delay_per_direction_ms": args.latency_ms,
        "delay_scope": "Every TCP stream chunk in each direction, including inventory acknowledgements",
        "full_pack": False,
        "commit": os.environ.get("GITHUB_SHA", "unknown"),
    }
    write_json(evidence / "server-provenance.json", provenance)
    log_path = evidence / "vanilla-server.log"
    log_file = log_path.open("w", encoding="utf-8", buffering=1)
    server = subprocess.Popen(
        ["java", "-Xms512M", "-Xmx1G", "-jar", str(jar_path), "nogui"],
        cwd=directory,
        stdin=subprocess.PIPE,
        stdout=log_file,
        stderr=subprocess.STDOUT,
        text=True,
    )
    write_json(evidence / "server-process.json", {"pid": server.pid, "directory": str(directory)})
    stopping = asyncio.Event()
    loop = asyncio.get_running_loop()
    for signum in (signal.SIGTERM, signal.SIGINT):
        loop.add_signal_handler(signum, stopping.set)

    async def pipe(reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
        try:
            while chunk := await reader.read(65536):
                await asyncio.sleep(args.latency_ms / 1000)
                writer.write(chunk)
                await writer.drain()
        except (ConnectionError, asyncio.CancelledError):
            pass
        finally:
            writer.close()

    async def proxy(client_reader: asyncio.StreamReader, client_writer: asyncio.StreamWriter) -> None:
        try:
            remote_reader, remote_writer = await asyncio.open_connection("127.0.0.1", args.port)
            upstream = asyncio.create_task(pipe(client_reader, remote_writer))
            downstream = asyncio.create_task(pipe(remote_reader, client_writer))
            done, pending = await asyncio.wait([upstream, downstream], return_when=asyncio.FIRST_COMPLETED)
            for task in pending:
                task.cancel()
            await asyncio.gather(*done, *pending, return_exceptions=True)
        except (ConnectionError, OSError):
            client_writer.close()

    async def console_evidence() -> None:
        queue = evidence / "server-console-requests.jsonl"
        snapshots = evidence / "server-console-snapshots.jsonl"
        processed = 0
        log_offset = 0
        pending_tag = None
        while not stopping.is_set() and server.poll() is None:
            if queue.exists():
                lines = queue.read_text(encoding="utf-8").splitlines()
                for line in lines[processed:]:
                    request = json.loads(line)
                    tag = request.get("tag", "")
                    if not re.fullmatch(r"[a-z0-9-]{1,60}", tag):
                        raise RuntimeError("Invalid evidence tag")
                    server.stdin.write(f"say [IF_CI_BEGIN {tag}]\n")
                    server.stdin.write(f"data get entity {PLAYER} Inventory\n")
                    server.stdin.flush()
                    processed += 1
            with log_path.open(encoding="utf-8", errors="replace") as log_read:
                log_read.seek(log_offset)
                for line in log_read.read().splitlines():
                    marker = re.search(r"\[IF_CI_BEGIN ([a-z0-9-]+)\]", line)
                    if marker:
                        pending_tag = marker.group(1)
                    elif pending_tag and "has the following entity data:" in line:
                        with snapshots.open("a", encoding="utf-8") as output:
                            output.write(json.dumps({"tag": pending_tag, "server_console": line.strip()}) + "\n")
                        pending_tag = None
                log_offset = log_read.tell()
            await asyncio.sleep(0.2)

    proxy_server = None
    observer = None
    exit_code = 0
    try:
        deadline = time.monotonic() + 240
        while time.monotonic() < deadline and not stopping.is_set():
            if server.poll() is not None:
                raise RuntimeError(f"Vanilla server exited during startup ({server.returncode})")
            if 'Done (' in log_path.read_text(encoding="utf-8", errors="replace"):
                break
            await asyncio.sleep(0.5)
        else:
            raise RuntimeError("Vanilla server did not finish startup")
        proxy_server = await asyncio.start_server(proxy, "127.0.0.1", args.proxy_port)
        observer = asyncio.create_task(console_evidence())
        write_json(evidence / "server-ready.json", {"ready": True, **provenance})
        print(f"READY vanilla {VERSION}, loopback proxy {args.proxy_port}, {args.latency_ms}ms/direction", flush=True)
        while not stopping.is_set() and server.poll() is None:
            if observer.done():
                observer.result()
                raise RuntimeError("Console evidence observer stopped unexpectedly")
            await asyncio.sleep(0.5)
        if server.poll() is not None and not stopping.is_set():
            raise RuntimeError(f"Vanilla server exited early ({server.returncode})")
    except Exception as error:
        exit_code = 1
        write_json(evidence / "server-error.json", {"error": str(error)})
        print(str(error), file=sys.stderr, flush=True)
    finally:
        stopping.set()
        if proxy_server:
            proxy_server.close()
            await proxy_server.wait_closed()
        if observer:
            observer.cancel()
            await asyncio.gather(observer, return_exceptions=True)
        if server.poll() is None:
            try:
                server.stdin.write("stop\n")
                server.stdin.flush()
                await asyncio.to_thread(server.wait, timeout=30)
            except (OSError, subprocess.TimeoutExpired):
                server.terminate()
                try:
                    await asyncio.to_thread(server.wait, timeout=10)
                except subprocess.TimeoutExpired:
                    server.kill()
                    await asyncio.to_thread(server.wait)
        log_file.close()
        write_json(evidence / "server-stopped.json", {"stopped": server.poll() is not None, "exit_code": server.returncode})
    return exit_code


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
