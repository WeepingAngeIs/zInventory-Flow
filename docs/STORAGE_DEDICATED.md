# Native Storage withdrawal on the unchanged dedicated fixture

**Passed: one physical right-click withdrew exactly one item from an owned Anya
Storage cube.** Exact item/component totals, occupied protected player slots,
equipment, offhand, other cube stacks and ownership metadata were preserved
through normal close and physical reopen. This is a scoped native-menu
compatibility result. Keep all four legacy input mods; removal is not cleared.

## Exact candidate, run and artifact

| Property | Identity |
|---|---|
| Product JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar |
| Product bytes | 88,610 |
| Product SHA-256 | 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7 |
| Product/build commit | 8e12ffb370a04637dd7768b6cd64a794b5a1971f |
| Original build | [Run 46842852072](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072), artifact 15585439866 |
| New successful run | [Run 46933658999](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46933658999) |
| Tested diagnostic commit | f2700d443d8eb8c078bcdf7696e3eee28391bf39 |
| Branch | inventory-flow/client-prototype-20261130 |
| Named artifact | inventory-flow-storage-dedicated-f2700d443d8eb8c078bcdf7696e3eee28391bf39 |
| Artifact | [15636527369](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46933658999/artifacts/15636527369) |
| ZIP bytes | 9,319,076 |
| ZIP SHA-256 | 1bd6039855cb1758794dd56e2bc7d69eef75e847e0556c166b9a1a0f27967619 |
| Contents | 342 files, 88 original PNGs: 4 fresh and 84 retained |

The exact external product JAR was reused without rebuilding. Only the excluded
client diagnostic project was compiled on standard free GitHub-hosted
ubuntu-24.04. Runtime was Minecraft 1.21.1, NeoForge 21.1.249 and Temurin Java
21.0.13.1+2-LTS. The separate stock NeoForge server contained the five approved
native packages below, with no Inventory Flow or diagnostic server mod. All 105
binary/launch-configuration hashes matched before and after execution; client,
server, helper and artifact integrity steps completed successfully.

## Actual input and observed counts

An ordinary non-operator survival player physically placed the native cube. The
cube's own placement code established its owner UUID; the fixture did not inject
owner or permission fields. Ordinary operator commands then seeded only
synthetic inventory stacks. All subsequent console observations were read-only.
The client physically right-clicked the actual cube to open
dev.anya.storage.Client$Screen / dev.anya.storage.StoreMenu.

The measured input was exactly one uncanceled right-button press and release at
the real chestCellBounds(0) rectangle. The native menu revision advanced from 2
to 3. The source contained seven diamonds named Native withdrawal target. The
gesture removed one, with the exact original item components, and inserted it
into previously empty player slot 1. No cursor stack was created.

| Authoritative ledger | Before gesture | After gesture | After close | After reopen |
|---|---:|---:|---:|---:|
| Target cube stack | 7 | 6 | 6 | 6 |
| All player items | 35 | 36 | 36 | 36 |
| All cube items | 22 | 21 | 21 | 21 |
| Combined owned items | 57 | 57 | 57 | 57 |
| Exact item/component identities | 10 | 10 | 10 | 10 |

Every previously occupied player slot kept the same item, count and components,
including the protected hotbar stick and compass, nine differently named
apples, helmet and shield. The four differently named diamonds in cube slot 1
and eleven named gold ingots in cube slot 8 remained unchanged. The cube's owner,
capacity and other saved metadata stayed equal, and the separate physical chest
was unchanged. No ground-item entity appeared.

Full player inventory matched the authoritative server before the action,
afterward, after normal Escape close and after a new native menu opened. The
reopened source still displayed six. Native control IDs were unchanged; display
and player-mirror slots still rejected vanilla pickup actions. Proxy display
copies, tooltip lore and control icons were excluded from owned-item totals.
The raw server SNBT, parsed component ledgers, client observations and physical
event log are all included. Screenshots support the visual observations; they
are not the sole item-conservation proof.

Storage owns this transfer and its destination policy. In this version, manual
withdrawal can fill an available hotbar slot. Its protected-slot preferences
apply to automatic deposits, so this run does not claim that an empty hotbar
slot must reject a manual withdrawal. Inventory Flow continues to cede all
Storage item actions to Storage rather than dispatching vanilla cursor clicks
against its locked proxy slots. This preserves the observed native function;
it does not add Storage drag, wheel-transfer or generic sorting.

Source checked at the exact authorized Storage commit:
[StoreMenu.java](https://github.com/WeepingAngeIs/zSortange/blob/5a8c11702aacf920d67b5e5e0720e229b06c42a3/src/main/java/dev/anya/storage/StoreMenu.java),
[ChestPanel.java](https://github.com/WeepingAngeIs/zSortange/blob/5a8c11702aacf920d67b5e5e0720e229b06c42a3/src/main/java/dev/anya/storage/ChestPanel.java)
and [MainInventory.java](https://github.com/WeepingAngeIs/zSortange/blob/5a8c11702aacf920d67b5e5e0720e229b06c42a3/src/main/java/dev/anya/storage/MainInventory.java).

## Original in-game evidence

All four fresh PNGs are unedited 1280 x 720 game frames from run 46933658999 and
diagnostic commit f2700d443d8eb8c078bcdf7696e3eee28391bf39, with the unchanged
product SHA above. All were visually reviewed after download.

| Artifact path | Actual scenario |
|---|---|
| candidate/screenshots/storage-before.png | Open native physical cube before withdrawal; source 7, player destination empty |
| candidate/screenshots/storage-after.png | Native right-click acknowledged; source 6, one exact item in player inventory |
| candidate/screenshots/storage-after-close.png | Native menu closed normally, real cube visible, acquired item retained |
| candidate/screenshots/storage-after-resync.png | Same cube physically reopened; source 6 and player item still agree with server |

The artifact also contains storage-dedicated-summary.json,
STORAGE_DEDICATED_REPORT.md, index.html, SHA256SUMS, raw authoritative responses,
snapshots and logs. Its status is scoped_storage_dedicated_passed with no
integrity issues. All 300 files from the preceding Accessories dedicated
artifact were retained byte-for-byte under prior/. All 88 original-image hashes
and all 300 retained-file hashes were independently checked after download,
with no mismatches.

The prior [Accessories dedicated pass](NATIVE_DEDICATED.md), integrated native
matrix, separate four-mod legacy control, vanilla dedicated regression and
headless results were retained without rerunning them. This new Storage gesture
has no prior integrated/legacy A/B pass asserted. Headless checks remain
log/result evidence with **no screenshot**. There was no separate visual demo.

## Approved native package identities

| Package | Exact version | SHA-256 |
|---|---|---|
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compatibility Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

Storage remains the authorized zSortange artifact 15274681386 from run
46172436835, source 5a8c11702aacf920d67b5e5e0720e229b06c42a3. The installed live
JAR's byte identity was not supplied and is not inferred from its version. The
diagnostic client retains the already-proved owo.debug=false production setting
with no handshake overrides; the stock server and native JARs are unchanged.

## Remaining scope

This single case establishes native one-item withdrawal and close/reopen
conservation in a self-owned physical cube. It does not establish permission
denials, remote/tablet views, locked backpack host slots, arbitrary custom slots,
native drag/wheel/sort parity or the complete native dedicated matrix. No new
movement, latency, overlay or full Unyielding test was performed.

Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats.
Accessories and Anya Storage remain independent dependencies in the pack. The
existing cutover/rollback document remains instructions only. No TEST/live/PC
change, user installation, merge or release occurred. Uploaded evidence uses
synthetic fixture data only; no private profile, recording, player save, server
credential or unapproved native asset was imported or published.
