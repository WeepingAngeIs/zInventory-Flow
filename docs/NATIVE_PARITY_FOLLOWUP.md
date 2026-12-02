# Six native parity gaps: bounded beta.2 follow-up

Status: **all six targeted native behaviors directly matched** in run 46842852072.
The focused-control, protected-slot crossing and Storage drawer guards also passed.
The final native two-stage Escape boundary passed in run 46849079845. The completed
scope is 27 candidate observations across three launches, with unchanged product
bytes. No four-mod removal clearance or cutover is granted; keep the old mods.

The subsequent [native dedicated continuation](NATIVE_DEDICATED.md) passed one
physical Accessories protected-slot case in run 46868761315, with this same
packaged JAR and an unchanged separate server. It compared the retained
integrated result without repeating this matrix. Its consolidated artifact has
84 original PNGs; the 80-capture integrated batch below retains its original
identity and scope.

The later [Storage dedicated case](STORAGE_DEDICATED.md), run 46933658999, also
passed native one-item withdrawal and exact player/cube conservation through
close and reopen. Its four fresh captures bring the consolidated batch to 88
original PNGs. The native transfer remains owned by Storage; no previous matrix
was rerun and this does not add generic Flow item controls to its proxy slots.

## Exact candidate and completed evidence

| Property | Value |
|---|---|
| JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar |
| Bytes | 88,610 |
| SHA-256 | 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7 |
| Product/build commit | 8e12ffb370a04637dd7768b6cd64a794b5a1971f |
| Build, physical candidate observations and dedicated regression | [Run 46842852072](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072) |
| Original evidence | [Artifact 15585439866](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072/artifacts/15585439866), 74 original PNGs |
| Final successful continuation | [Run 46849079845](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46849079845) |
| Final harness/assembly commit | 76c658e430ef9a35c49763b1edf7b0af8f7e0a16 |
| Consolidated evidence | [Artifact 15587104362](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46849079845/artifacts/15587104362) |
| Artifact name | inventory-flow-native-parity-76c658e430ef9a35c49763b1edf7b0af8f7e0a16 |
| Archive bytes / SHA-256 | 7,263,113 / 2bff829633020c89ee905ec6786e15fc7536678c375e32a4cdcc735d3a93f325 |
| Original captures | 80 PNGs, including explicitly labeled diagnostic failure frames; no edited/generated images |

The original source workflow remains failed: the fixture searched for the equipped helmet
as an ordinary player-inventory slot, but the real screen exposes a native slot
wrapper. Its 24 completed observations remain independently usable; its failure
frame and raw result remain unchanged. The next fixture located the unique visible
equipped sentinel and verified the actual hovered slot. Both unfinished guards
passed in [run 46846640100](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46846640100),
harness e3c915fa208f6a5704c8cd566a77a7c5a0069135. That run then timed out because
the diagnostic cleanup expected the first Escape to close the entire Storage
menu; the native first Escape correctly dismisses only its settings drawer.
This failed raw result is also retained unchanged.

The successful final continuation ran only that native Escape boundary with the
exact original JAR. Physical W was held while the first Escape dismissed the
drawer and the second closed the menu. Owned movement inputs were released while
physical W remained held; the server returned to InventoryMenu. Full player,
chest and cube contents, item components, favorites and the empty cursor were
unchanged. These fixture corrections changed no product code, ownership rule,
permission or slot implementation, and did not repeat any completed scenarios.

| Six-gap target | Candidate before → after | Separate legacy control |
|---|---|---|
| Experimental Accessories left gather | 8 + 5 + 7 matching apples → cursor 20, sources empty | Same cursor and source counts |
| Experimental Accessories right distribution | Held 12 → destinations [1, 1, 1], cursor 9 | Same destination and cursor counts |
| Experimental Accessories movement | Physical W → authoritative displacement about 3.01827 blocks | About 3.01827 blocks |
| Original Accessories left gather | 8 + 5 + 7 matching apples → cursor 20, sources empty | Same cursor and source counts |
| Original Accessories movement | Physical W → authoritative displacement about 3.01827 blocks | About 3.01827 blocks |
| Storage physical cube movement | Physical W → authoritative displacement about 2.20 blocks | About 2.20 blocks |

All 27 completed candidate observations preserved recorded component totals and
protected slots. The real native focused button suppressed W movement to zero.
The populated crafting input/output, native armor wrapper, hotbar and a differently
named apple stack stayed unchanged while a physical gather crossed them. Opening
Storage's real settings drawer while W remained held suppressed movement, with
zero authoritative displacement during the measured drawer interval.
Held-key focus loss and close guards passed in both Accessories layouts and the
physical Storage cube. The separate dedicated regression passed all 47 scenario
stages with 34 production classes matching the exact JAR. All 24 headless tests
passed; they have logs/XML/HTML and no screenshot.

Runtime geometry recorded three ordinary main-player slots at relative X = -2,
with correct on-screen bounds and topmost native slot identity. This confirmed
why the earlier beta.2 attempt declined experimental dragging.

## Implementation boundary

| Native screen | Flow item scope | Optional movement scope |
|---|---|---|
| Accessories experimental | Plain main-player slots 9–35 only, backed by the current player's Inventory; left/right drag | Exact self-owned valid menu; every focused owo component suspends movement |
| Accessories original | Same bounded 27-slot main inventory and drag behavior | Exact self-owned valid menu; standard text focus guards |
| Anya Storage | None; all proxy, player-display and control cells stay native | Exact physical cube view bound to a recent real right-click; no remote/private/tablet/drawer view |

Accessories requires exactly 1.1.0-beta.53+1.21.1 and owo 0.12.15.5-beta.1+1.21. Storage requires exactly 0.3.0-beta.9-camera. Missing versions/APIs decline Flow controls. The product has no native or legacy hard dependency.

The Accessories bridge reads public owner/target/validity APIs. Experimental pointer routing reads the audited owo root's topmost child, then the public ExtendedSlotComponent.slot() identity. Other screen children, overlays, popups and focused native components retain their input. No native focus, item, permission or slot state is written. The existing acknowledged vanilla PICKUP executor handles permitted requests and observes outside-region slots for divergence.

The owo API was inspected at [the 0.12.15.5-beta.1 source commit](https://github.com/wisp-forest/owo-lib/tree/0030a5775450c7acf83c300c358f57783e124318). Runtime provenance checks the exact published JAR hash.

The experimental layout uses slot coordinates relative to the vanilla GUI origin.
For that exact audited screen only, ordinary main-player slots are checked against
their actual on-screen bounds and topmost native component identity, including
when a relative coordinate is negative. Standard screens retain their original
coordinate restriction. Hidden, inactive, fake, locked or custom slots receive
no exception, and a changed layout or obscured region stops a pending operation.

Storage ownership/session/proxy behavior remains in Storage. The bridge reads view flags and drawer state and sends no Storage actions. Arrow, Tab and Enter movement remaps remain reserved for native navigation. Global movement starts off. Existing saved per-screen allowlists do not automatically gain newly introduced native entries.

## Hosted verification

The existing isolated branch uses one standard ubuntu-24.04 job, Java 21, Minecraft 1.21.1 and NeoForge 21.1.249. Run 46842852072 built beta.2 once and proved the external candidate client and delivered JAR have identical bytes. All four legacy controllers were absent from that launch. Run 46846640100 reused this exact JAR and tested only protected-slot crossing and the Storage settings-drawer guard. Run 46849079845 reused those results and tested only the unfinished Escape boundary. Both continuations proved unchanged product/shared setup sources and neither rebuilt the product nor repeated headless, dedicated, legacy or completed candidate scenarios.

All launches used hash-pinned Accessories 1.1.0-beta.53+1.21.1, owo 0.12.15.5-beta.1+1.21, Accessories Compatibility Layer 0.1.12 and Cloth Config 15.0.140. Storage was the authorized 0.3.0-beta.9-camera JAR, SHA-256 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912, from zSortange run 46172436835 / artifact 15274681386. It matches the recorded version; the current installed live JAR's byte identity was not supplied. Exact source URLs and all native/legacy hashes remain in the fixture provenance. No private installed profile, player data or credentials were uploaded.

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

Headless tests have XML/HTML/log results and **no screenshot**. The final named artifact contains 244 files and 80 original game PNGs, indexed by actual scenario/run/commit/JAR in index.html and native-guard-summary.json. All 228 files from the preceding artifact, including the 209-file original evidence set nested within it, were retained byte-for-byte. The 80 image hashes were independently checked after download. The last run added three original frames: drawer open, first Escape with menu still open, and second Escape with the menu closed. Its two intermediate frames are supporting diagnostic captures, not independent test passes. No image is presented as proof of a headless check.

## Retained limitations

The baseline workflow failed on one experimental Accessories wheel case: legacy moved one stone into a crafting input. The old ledger omitted that input, so its conservation failure does not demonstrate loss/duplication; the protected-region change is real. The raw failure remains intact and is excluded from the six passing baselines. Flow does not reproduce that unsafe transfer.

No native Flow wheel, generic sort, hotbar drag, equipment drag or shift-transfer is granted. Native Storage favorite/navigation remain distinct from item transfer/sort. The four legacy mods do not supply generic middle-click sorting; SophisticatedCore and full-pack sort conflicts are outside this fixture.

Full Unyielding, native EMI/JEI/Reliable EMI integration, remote/tablet Storage, native withdrawal dragging, other versions, proprietary currency/ghost/locked menus, personalized bindings and live installed JAR byte identity remain uncertified. The published 391-entry pack is accessible and reconstructible in principle; a full-pack A/B has not been run. The six-case native comparison uses an integrated NeoForge server. The later [dedicated continuation](NATIVE_DEDICATED.md) verifies one physical Accessories protected-slot gesture with the exact external JAR on an unchanged native-mod dedicated server; the subsequent [Storage dedicated case](STORAGE_DEDICATED.md) verifies one native one-item withdrawal through close/reopen. Other native dedicated gestures and the complete matrix remain incomplete. The separate vanilla dedicated test uses byte-matched production classes and programmatic inventory gestures. Original Accessories opening uses its real server opening API; Experimental opening and Storage block opening are physical, as are all measured native interactions. Full remapping through the normal UI and every individual movement/jump/sprint binding have not been walked. Mouse/scancode movement bindings and InvMove background hiding remain unsupported. Existing historical results keep their original candidate/run. Keep all four legacy mods until complete replacement gates are proved. CUTOVER.md remains documentation-only cutover/rollback guidance.
