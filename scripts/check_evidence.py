#!/usr/bin/env python3
"""Fail the hosted integration job unless scoped runtime evidence is complete and successful."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import struct
import zipfile


REQUIRED_CHECKS = {
    "join-unmodified-dedicated-server",
    "server-created-component-fixtures",
    "middle-click-player-sort",
    "held-cursor-sort-refusal",
    "wheel-push-one-with-real-latency",
    "wheel-pull-one-with-real-latency",
    "bounded-chest-sort",
    "right-drag-three-slots",
    "left-drag-partial-gather",
    "outside-click-interrupts-confirmed-pickup",
    "outside-click-preserves-cursor-and-totals",
    "server-divergence-cancels-automation",
    "unknown-container-is-disabled",
    "screen-change-cancellation-confirmed",
    "physical-inventory-movement-confirmed",
    "chat-typing-suppresses-movement",
    "chat-position-stays-still",
    "anvil-rename-typing-suppresses-movement",
    "anvil-input-returned-unchanged",
    "recipe-search-suppresses-movement",
    "custom-focused-text-control-denied",
    "focus-loss-confirmed",
    "remap-sort-key",
    "settings-normal-layout",
    "settings-320x240-layout",
    "settings-screen-controls-layout",
    "settings-examples-layout",
}
REQUIRED_SNAPSHOTS = {
    "before-sort", "after-sort", "before-scroll", "after-scroll", "after-drag", "after-gather", "after-cancel"
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(message)


def main() -> None:
    require(os.environ.get("GITHUB_ACTIONS") == "true", "This evidence gate runs only in hosted Actions")
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", nargs="?", default="evidence")
    parser.add_argument("--jar")
    args = parser.parse_args()
    directory = Path(args.directory)
    result_path = directory / "client-results.json"
    require(result_path.is_file(), "Client never produced a result file; inspect client-progress.json and logs")
    results = json.loads(result_path.read_text(encoding="utf-8"))
    require(results.get("passed") is True, "Client integration failed: " + str(results.get("error", results)))
    checks = {check["name"] for check in results.get("checks", []) if check.get("passed") is True}
    require(REQUIRED_CHECKS <= checks, "Missing successful runtime checks: " + str(sorted(REQUIRED_CHECKS - checks)))
    require(results.get("full_pack_tested") is False, "This synthetic fixture must not be labeled a full-pack test")
    require(REQUIRED_SNAPSHOTS <= set(results.get("snapshots", {})), "Missing received-state inventory snapshots")

    server = json.loads((directory / "server-provenance.json").read_text(encoding="utf-8"))
    require(server.get("minecraft") == "1.21.1", "Wrong dedicated server version")
    require(server.get("inventory_flow_installed") is False and server.get("server_mods") == [], "Server was not mod-free")
    require(server.get("minimum_delay_per_direction_ms", 0) >= 100, "Latency fixture was not active")
    require(server.get("bind_address") == "127.0.0.1", "Dedicated fixture was not restricted to loopback")
    require(server.get("commit") == results.get("commit"), "Client/server evidence comes from different commits")

    console_path = directory / "server-console-snapshots.jsonl"
    require(console_path.is_file(), "Missing independent server-console snapshots")
    console = {entry["tag"]: entry for entry in map(json.loads, console_path.read_text(encoding="utf-8").splitlines())}
    require(REQUIRED_SNAPSHOTS <= set(console), "Missing independent server snapshots: " + str(sorted(REQUIRED_SNAPSHOTS - set(console))))
    require("minecraft:apple" in console["before-sort"]["server_console"], "Before snapshot lacks the server-created apple fixture")
    require("minecraft:diamond_pickaxe" in console["before-sort"]["server_console"], "Before snapshot lacks component-bearing tool fixture")

    sizes = {}
    for name in results.get("screenshots", []):
        image_path = directory / name
        require(image_path.parent == directory and image_path.is_file(), "Missing or invalid screenshot: " + name)
        with image_path.open("rb") as image:
            header = image.read(24)
        require(header.startswith(b"\x89PNG\r\n\x1a\n"), "Screenshot is not a PNG: " + name)
        sizes[name] = list(struct.unpack(">II", header[16:24]))
    require(len(sizes) >= 9, "Not enough settled-frame screenshots")
    require(sizes.get("settings-320x240.png") == [640, 480], "Compact screenshot does not match a 320x240 GUI at scale 2")

    report = {
        "passed": True,
        "commit": results.get("commit"),
        "runtime_checks": sorted(checks),
        "server_snapshot_tags": sorted(console),
        "screenshot_sizes": sizes,
        "scope": "Original client mod against an unmodified separate vanilla server over a delayed loopback proxy",
        "full_pack_parity": "Not performed by this fixture",
    }
    if args.jar:
        jar = Path(args.jar)
        require(jar.is_file(), "Test JAR does not exist")
        with zipfile.ZipFile(jar) as archive:
            names = archive.namelist()
            require(not any("CiHarness" in name for name in names), "CI harness leaked into the delivered JAR")
            require("dev/anya/inventoryflow/client/FlowRuntime.class" in names, "Production runtime absent from JAR")
            require("META-INF/neoforge.mods.toml" in names, "NeoForge metadata absent from JAR")
        report["jar"] = jar.name
        report["jar_sha256"] = hashlib.sha256(jar.read_bytes()).hexdigest()
    (directory / "evidence-gate.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"passed": True, "runtime_checks": len(checks), "screenshots": len(sizes), "server_mods": 0}))


if __name__ == "__main__":
    main()
