# Exact ui.1 named-stack chest wheel transfer

Status: **passed on the first hosted attempt**. One native wheel-down notch over the fixture's existing named-apple stack moved exactly one apple into an empty ordinary player main slot. The source changed from nine to eight and the destination from empty to one, preserving the complete custom-name component. Every unrelated chest/player slot, protected item and empty cursor stayed unchanged through physical close and fresh reopen. Client snapshots and authoritative dedicated-server records agree on all **35 items across seven exact component identities**.

The packaged ui.1 JAR is unchanged. Keep all four legacy mods; this single case does not establish replacement parity.

## Reconciliation and scope

The authorized branch was idle, with no active job or open assignment for this check. Retained exact-ui.1 downward/upward wheel evidence transferred plain apples while the named apples remained untouched; the full-destination boundary used stone. Those records did not prove transfer of the named component itself.

Only this missing named-stack transfer ran. Its complete before-layout matched the retained ordinary downward/OFF baseline from [run 46997589912](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46997589912), diagnostic abc4060bddc705d4c856bca0ec6d881308a4ad39. The same approved items were arranged through native interactions; the test did not add a new seed or product feature. Passing plain-wheel directions/OFF/full-destination, normal/chest sorting, Accessories, Storage, settings, integrated, legacy and headless exercises were retained without rerun.

## Exact identities

| Item | Value |
|---|---|
| Repository / isolated branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| New case | [Run 47068656836](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47068656836), success, attempt 1 |
| Tested diagnostic commit | [ae713b11837f2e69c9e02a1db23a85c80ed307dd](https://github.com/WeepingAngeIs/zInventory-Flow/commit/ae713b11837f2e69c9e02a1db23a85c80ed307dd) |
| Job | 144122115505, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15700152820](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47068656836/artifacts/15700152820) |
| Artifact name | inventory-flow-chest-wheel-named-ae713b11837f2e69c9e02a1db23a85c80ed307dd |
| Original ZIP size | 18,271,935 bytes |
| Original ZIP SHA-256 | 5b6adc965e5c9e707552ede5f3a2c22884091cffca00a4167da998a092d49363 |
| Exact JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| JAR size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source | [e94ac847dd42e1e2373abb2238509ad007e3007d](https://github.com/WeepingAngeIs/zInventory-Flow/commit/e94ac847dd42e1e2373abb2238509ad007e3007d) |
| Original package build | [46940166133](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46940166133), artifact 15637987463 |
| Actual runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

The exact packaged JAR was loaded from the candidate fixture's mods directory without rebuilding it. Only the separate diagnostic compiled in GitHub Actions. Product sources, shared physical-input helpers, server setup and previously passed diagnostic drivers remained unchanged.

## Native input and authoritative conservation

A non-operator survival fixture player physically aimed at and right-clicked the standard chest, opening the actual `ContainerScreen` / `ChestMenu`. Scroll was enabled and `reverseScroll` was false. The complete configuration was identical before and after.

The measured event was one native OS XTEST wheel-down notch: delta Y -1.0 at tick 637, hovering chest/menu slot 1. Inventory Flow consumed the event. The measured gesture window recorded one scroll and zero mouse presses, releases, drags or key events. It completed one operation through three ordinary server-confirmed pickup/place clicks.

| Boundary | Source and destination | Other ownership and protection checks |
|---|---|---|
| Before | Chest slot 1: nine named apples; player main inventory index 9: empty | Chest plain apples: eight; player plain apples: five and seven; stone: two; populated protected hotbar, armor and offhand |
| After the single wheel notch | Chest named apples: eight; player index 9: one identically named apple | All other 26 chest slots and 40 player slots exactly unchanged, including empty slots; cursor empty |
| Closed and freshly reopened | Named counts remain eight and one; player total 18 → 19, chest total 17 → 16 | All 35 items / seven exact component identities conserved; no dropped items; raw server inventory/chest components match client snapshots |
| Menu lifecycle | Active menu ID 2 during transfer; new menu ID 3 after fresh native reopen | Reopen verifies persisted server contents rather than the original client menu alone |

The transferred source and destination use `minecraft:apple` and the exact `minecraft:custom_name` value `"Different components must not gather"`. The complete serialized item data matches after normalizing only count. Plain apples remain in their original stacks, so the named item does not merge into a component-incompatible stack.

Protected sentinels include the named hotbar stick and compass, helmet and offhand shield. The unused Anya Storage cube and the chest's non-item metadata remained unchanged. All **105 dedicated-server binary/launch-manifest entries** matched before and after. The server contained neither Inventory Flow nor the diagnostic mod; the server and helper both exited zero.

## Original evidence

The consolidated artifact contains **851 files and 157 original PNGs: four new and 153 retained**. All **813 prior files** from the consecutive-sort artifact were retained byte-for-byte. Download verification checked the ZIP digest, exact packaged JAR, every prior file and **8,885 nested SHA256SUMS entries**, then independently reconciled raw authoritative SNBT with the client slot/component snapshots. This audit ran no game or build locally.

The four new originals are unedited 1280 × 720 rendered-client captures:

| Original artifact path | Scenario | SHA-256 |
|---|---|---|
| candidate/screenshots/chest-wheel-named-before.png | Source named apples nine with visible custom-name tooltip; destination empty | 22feb956cd5bb1a3eb256765d435a1788dd3314e6d20b1d8edcd7b22065df9cc |
| candidate/screenshots/chest-wheel-named-after.png | Source eight, destination one; visible server-confirmed completion | adb47fe79496dfd21cae909e3347eacf8184ee79adee14c273a075c0cb60b5b9 |
| candidate/screenshots/chest-wheel-named-after-close.png | Actual world view after normal close | cee641ad70b2acf0b6912045e796b7563fea4ea2772007b0d8b0a0bbd36ba453 |
| candidate/screenshots/chest-wheel-named-reopened.png | Freshly reopened chest with eight named apples and the transferred player apple | ab2ca99ff64ee53f0f5401ffdd9d4da483f13891d2fca8122d0e77a29d16ff4f |

All four were captured in run 47068656836 with diagnostic ae713b11837f2e69c9e02a1db23a85c80ed307dd and the exact ui.1 hash above, and were visually reviewed after download. The closed-world frame is byte-identical to earlier captures of this unchanged fixture view; it was freshly captured in this run. Counts and component conservation are established by the recorded snapshots and authoritative queries, not inferred from that world frame.

`chest-wheel-named-summary.json` reports `scoped_chest_wheel_named_passed` with no integrity issues. `CHEST_WHEEL_NAMED_REPORT.md`, `index.html`, `candidate/result.json`, native events, full slot/component snapshots, configuration snapshots, raw server responses and hash manifests accompany the original PNGs. Retained images retain their actual run/candidate identities. Historical headless-only checks have logs/results and no screenshot; no separate visual demonstration substitutes for their evidence.

## Approved inputs and limits

| Dependency | Exact version | SHA-256 |
|---|---|---|
| accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| accessories_compat_layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| cloth_config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| anyastorage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

Anya Storage remains approved source 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. Approved Accessories and Storage were loaded, but their menus were not exercised again. Their protected/custom native slot behavior and unsupported generic sorting remain unchanged.

This proves one custom-name-bearing apple transferred into an empty ordinary player main slot. It does not establish all item/component types, merging into a matching partially filled named stack, the named-stack upward path, repeated notches, reversed settings, injected latency, overlays or full Unyielding parity. The fixture used Inventory Flow as its sole input controller; retained legacy-control evidence was not rerun or generalized to removal clearance.

No user PC, TEST/live profile, private world, new private asset, paid runner, installation, merge or release was involved. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats.
