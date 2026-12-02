# Six native parity gaps: bounded beta.2 follow-up

Status: implemented for hosted verification, **not yet passed**. No four-mod removal clearance or cutover is granted.

## Implementation boundary

| Native screen | Flow item scope | Optional movement scope |
|---|---|---|
| Accessories experimental | Plain main-player slots 9–35 only, backed by the current player's Inventory; left/right drag | Exact self-owned valid menu; every focused owo component suspends movement |
| Accessories original | Same bounded 27-slot main inventory and drag behavior | Exact self-owned valid menu; standard text focus guards |
| Anya Storage | None; all proxy, player-display and control cells stay native | Exact physical cube view bound to a recent real right-click; no remote/private/tablet/drawer view |

Accessories requires exactly 1.1.0-beta.53+1.21.1 and owo 0.12.15.5-beta.1+1.21. Storage requires exactly 0.3.0-beta.9-camera. Missing versions/APIs decline Flow controls. The product has no native or legacy hard dependency.

The Accessories bridge reads public owner/target/validity APIs. Experimental pointer routing reads the audited owo root's topmost child, then the public ExtendedSlotComponent.slot() identity. Other screen children, overlays, popups and focused native components retain their input. No native focus, item, permission or slot state is written. The existing acknowledged vanilla PICKUP executor handles permitted requests and observes outside-region slots for divergence.

The owo API was inspected at [the 0.12.15.5-beta.1 source commit](https://github.com/wisp-forest/owo-lib/tree/0030a5775450c7acf83c300c358f57783e124318). Runtime provenance checks the exact published JAR hash.

Storage ownership/session/proxy behavior remains in Storage. The bridge reads view flags and drawer state and sends no Storage actions. Arrow, Tab and Enter movement remaps remain reserved for native navigation. Global movement starts off. Existing saved per-screen allowlists do not automatically gain newly introduced native entries.

## Hosted verification

The existing isolated branch uses one standard ubuntu-24.04 job, Java 21, Minecraft 1.21.1 and NeoForge 21.1.249. It builds beta.2 once and proves the external candidate client and delivered JAR have identical bytes. All four legacy controllers are absent from that launch.

The six baselines come from [run 46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221), harness bdf8d7902934f8516a04d2022b55216c3fc284e6, [artifact 15575572829](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829). That separate launch used all four exact legacy JARs and the same native dependencies. The reuse helper verifies original archive identity, package hashes, shared scenario/setup/measurement source and sanitized settings. It preserves all original files byte-for-byte, without repeating the legacy launch.

| Gap | Required direct observation |
|---|---|
| Experimental Accessories left gather | Gather 8 + 5 + 7 matching apples into cursor 20 |
| Experimental Accessories right distribution | Destination counts [1, 1, 1], cursor 9 from 12 |
| Experimental Accessories movement | Physical W, movement axes, client displacement and authoritative server displacement |
| Original Accessories left gather | Same gather result |
| Original Accessories movement | Same movement criteria |
| Storage physical-cube movement | Same movement criteria with native search unfocused |

New candidate checks also cover ordinary inventory/chest regressions because production focus/input paths changed. Added physical checks cover native focus, held-key focus loss/close, populated crafting output/input and equipment/hotbar crossing, component preservation, and Storage settings opening while W is held. Normal and compact native settings pages receive original captures.

A separate vanilla dedicated fixture checks changed production bytes, latency, resync/divergence, bounded sorting, held cursor, unknown screens, chat/search/rename suppression and key release. Its item gestures are programmatic; movement/focus inputs are physical. It uses an excluded development driver, with every production class compared to the packaged candidate. This scope remains distinct from external-JAR physical native A/B.

Headless tests have XML/HTML/log results and **no screenshot**. New game images and saved legacy originals are consolidated in one inventory-flow-native-parity-&lt;commit&gt; artifact, indexed by their actual run/commit/JAR.

## Retained limitations

The baseline workflow failed on one experimental Accessories wheel case: legacy moved one stone into a crafting input. The old ledger omitted that input, so its conservation failure does not demonstrate loss/duplication; the protected-region change is real. The raw failure remains intact and is excluded from the six passing baselines. Flow does not reproduce that unsafe transfer.

No native Flow wheel, generic sort, hotbar drag, equipment drag or shift-transfer is granted. Native Storage favorite/navigation remain distinct from item transfer/sort. The four legacy mods do not supply generic middle-click sorting; SophisticatedCore and full-pack sort conflicts are outside this fixture.

Full Unyielding, native EMI/JEI/Reliable EMI integration, remote/tablet Storage, native withdrawal dragging, other versions, proprietary currency/ghost/locked menus, personalized bindings and live installed JAR byte identity remain uncertified. Existing historical results keep their original candidate/run. Keep all four legacy mods until complete replacement gates are proved. CUTOVER.md remains documentation-only cutover/rollback guidance.
