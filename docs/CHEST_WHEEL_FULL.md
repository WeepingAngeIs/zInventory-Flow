# Exact ui.1 full-destination chest wheel boundary

Status: **passed on the first hosted attempt**. One native wheel-down notch over an ordinary player stack safely did nothing when the destination chest had no empty or compatible slot. The exact packaged ui.1 JAR reported `Wheel transfer: nothing to move`, started no operation, and preserved every source/destination slot, component and cursor state through normal physical close/reopen against the unchanged dedicated server. No product fix or rebuild was needed. Keep all four legacy mods; this is not replacement clearance.

## Scope and retained evidence

Before starting, the authorized branch had no active job or open assignment. Its latest exact ui.1 evidence already proved ordinary upward/downward transfer and the OFF control, but contained no equivalent completed native no-room boundary. The earlier headless planner full-stack check was not treated as native exact-JAR proof.

All **697 files and 141 original PNGs** from [run 47001591554](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47001591554) were retained byte-for-byte. The new run launches only this boundary, reusing the previous [upward result](CHEST_WHEEL_UP.md) and [downward/OFF result](CHEST_WHEEL.md). Sorting, Accessories, Storage, settings-scale, integrated-server, legacy and headless cases were not repeated. The separately launched candidate fixture uses Inventory Flow as its input controller; the four legacy mods remain retained in the user's pack.

The chosen boundary is a **fully occupied incompatible destination**. All 27 chest slots hold one apple; the hovered source is two stone. There is no empty or component-compatible destination for stone, even though the apple stacks themselves are below their stack limits. This does not add a fresh native matching-stack-at-maximum saturation claim.

## Exact identities

| Item | Value |
|---|---|
| Repository / isolated branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| Successful run | [47005082562](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47005082562), attempt 1 |
| Tested diagnostic commit | [517d1e070fe5794302e6bbcef555646b615f5543](https://github.com/WeepingAngeIs/zInventory-Flow/commit/517d1e070fe5794302e6bbcef555646b615f5543) |
| Hosted job | 143907914707, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15672410635](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47005082562/artifacts/15672410635) |
| Artifact name | inventory-flow-chest-wheel-full-517d1e070fe5794302e6bbcef555646b615f5543 |
| Original ZIP size / SHA-256 | 16,457,571 bytes / d84deaaf4c40c185e61a2323214148bd58906fc8b1d870d6c03dbeea6e9d69ce |
| Exact candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| Candidate size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source commit | e94ac847dd42e1e2373abb2238509ad007e3007d |
| Original product build | Run 46940166133, artifact 15637987463 |
| Actual client/server runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

Actions compiled only the separate diagnostic driver. Product sources, packaged JAR, server helper, physical input helper, seed, approved dependency/settings pins and previously passing case implementations remained unchanged. The scoped additions are the no-room diagnostic, its dispatch/provenance, and evidence preparation/summary.

## Native gesture and authoritative result

An ordinary non-operator survival player physically opened the existing standard chest. Ordinary pickup and individual right-click placement distributed the original 20 plain apples into chest slots 0–19 and seven of the original nine named apples into slots 20–26. Two named apples returned to their original player slot. No new items or server setup changes were introduced. The measured screen/menu pair was `net.minecraft.client.gui.screens.inventory.ContainerScreen` / `net.minecraft.world.inventory.ChestMenu`.

With `scrollEnabled=true` and `reverseScroll=false`, the pointer hovered player inventory index 13, chest-menu slot 31, containing two ordinary stone. The diagnostic independently checked the destination's slot acceptance, component compatibility and available capacity: **zero legal destination slots**. One OS XTEST wheel event reached the native screen at tick 2112: `delta_y=-1.0`, consumed by Inventory Flow. The measured window contained one scroll and zero mouse press/release/drag or key-press events.

The existing wheel handler reported **`Wheel transfer: nothing to move`**. Over the following 60 client ticks, the operation counter and completed-click counter had **zero delta**, with no busy operation. Active menu ID 2 and server state ID 1 remained unchanged. No direct product transfer call, game inventory/configuration/pose write, synthetic screen dispatch or diagnostic inventory packet was used.

| Owned region or stack | Before | After wheel | Fresh reopen |
|---|---:|---:|---:|
| Hovered player stone, inventory index 13 | 2 | 2 | 2 |
| Plain apples in 20 occupied chest slots | 20 | 20 | 20 |
| Named apples in seven occupied chest slots | 7 | 7 | 7 |
| Remaining named apples, player index 12 | 2 | 2 | 2 |
| All chest items | 27 | 27 | 27 |
| All player items | 8 | 8 | 8 |
| Combined owned items | 35 | 35 | 35 |
| Held cursor items | 0 | 0 | 0 |

Every one of the **27 chest slots and 41 player slots**, including empty slots and populated hotbar, armor and offhand sentinels, retained its exact count/components. All seven identities stayed conserved: 20 plain apples, nine named apples, two stone, and one each of the named stick, compass, helmet and shield.

Read-only authoritative snapshots before the gesture, after closing, and after reopening matched the complete client slot/component records. The raw inventory, chest and untouched cube SNBT records were also identical at all three boundaries. Ground items were absent at each authoritative snapshot. The cursor remained empty, chest metadata stayed unchanged, and the freshly opened menu ID 3 matched the server without loss, duplication or lingering client-only items.

Here, resynchronization means **normal physical close/reopen with fresh authoritative menu contents**. The historical `04-after-resync.json` filename does not imply injected resync packets, adversarial traffic or a new latency experiment. Preferences were unchanged and physical inputs were released on completion.

The server had neither Inventory Flow nor the diagnostic mod. All **105 binary/launch manifest entries** matched before and after, and the server/helper exited successfully. After the unchanged synthetic setup, the console transcript contains only read-only observations.

## Original captures and integrity

The named artifact contains **735 files and 145 original PNGs: four from this run and 141 retained**. After download, the original ZIP digest, exact JAR, every capture, all 697 retained files and **6,450 nested manifest entries** were verified. All four new 1280 × 720 captures were visually reviewed without editing.

| Original under candidate/screenshots/ | Scenario | SHA-256 |
|---|---|---|
| chest-wheel-full-before.png | All 27 destination slots occupied; hovered stone source contains two | bc62c0f70f68a134b621fd2e55e2341d3b6c50d2ff346fa449a0da0ecfee7d89 |
| chest-wheel-full-after.png | Identical items and visible `Wheel transfer: nothing to move` status | 99bbbbc6abd4874c0da11bd300a6961806d2502f639fed07a8766aabf083ef2f |
| chest-wheel-full-after-close.png | Actual return to the world with authoritative closed-state confirmation | cee641ad70b2acf0b6912045e796b7563fea4ea2772007b0d8b0a0bbd36ba453 |
| chest-wheel-full-reopened.png | Fresh chest opening with the exact unchanged contents | 788a7840fd112e8c6cb6b77523279ce4a91eb557c66b103f36d8d5177128792e |

All four belong to run 47005082562, diagnostic commit 517d1e070fe5794302e6bbcef555646b615f5543 and the ui.1 hash above. The closed-world frame has the same bytes as an earlier deterministic fixture view, but was freshly captured from this run's framebuffer. Earlier originals retain their actual run/commit/JAR identities under `prior/`.

`chest-wheel-full-summary.json` reports `scoped_chest_wheel_full_passed` with no integrity issues. `CHEST_WHEEL_FULL_REPORT.md`, `index.html`, `SHA256SUMS`, native input logs, three exact snapshots, before/after preferences, raw server responses and binary manifests are included. The PNGs show the actual rendered connected-client scenario; exact conservation and component assertions come from the corresponding client/server records. Retained headless checks have logs/results and no screenshot. No separate visual demo is substituted for them.

## Approved inputs and limits

The actual loaded dependency versions and hashes remain the approved pins:

| Dependency | Version | SHA-256 |
|---|---|---|
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compat Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

Storage retains approved source commit 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. This new case opens only an ordinary vanilla chest; it introduces no private assets or user worlds.

This result establishes one no-legal-destination boundary with an empty cursor, ordinary slots, existing pack direction and one wheel notch. Matching-stack saturation, reverse preference, fractional/repeated input, overlays, other containers, custom screens, injected latency and full-pack parity are outside this new result. It adds no feature, broad parity claim or removal clearance. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. No TEST/live/PC execution, paid runner, installation, merge or release was performed.
