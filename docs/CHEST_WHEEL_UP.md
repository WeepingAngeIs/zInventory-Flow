# Exact ui.1 ordinary chest upward wheel transfer

Status: **passed on the first hosted attempt**. The unchanged packaged ui.1 JAR handled one native upward wheel notch in the approved ordinary-chest fixture. It pulled one matching item into the hovered chest stack, selected the documented last matching source, and preserved every unrelated slot and all components through physical close/reopen against the separate dedicated server. No product change or rebuild was needed. Keep all four legacy mods; this is not replacement clearance.

## Existing behavior and evidence reuse

The README and actual settings example already document upward scrolling as pulling one matching item into the hovered region, with the pack's last-to-first source search. `FlowRuntime.scrollAt` selects `PULL` for positive input when `reverseScroll` is false; the transfer search reverses the opposite region. This existing implementation was not changed.

Before starting, the authorized branch had no active run or open assignment. Its latest exact ui.1 artifact proved downward transfer and the OFF control, but its only upward comparison belonged to the older beta.2 integrated run 46842852072. No equivalent completed exact-ui.1 native upward case existed in the retained bundle.

All **659 files and 137 original PNGs** from [run 46997589912](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46997589912) were retained byte-for-byte. Downward/OFF, sorting, Accessories, Storage, settings-scale, legacy and headless cases were not repeated. The new launch used only the candidate input controller, following the existing separated fixture; the four legacy mods remain retained in the user's pack.

## Exact identities

| Item | Value |
|---|---|
| Repository / isolated branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| Successful run | [47001591554](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47001591554), attempt 1 |
| Tested diagnostic commit | 7c3644632e32fa554bf92173aa86d67d3d6ca962 |
| Hosted job | 143895425518, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15670551109](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47001591554/artifacts/15670551109) |
| Artifact name | inventory-flow-chest-wheel-up-7c3644632e32fa554bf92173aa86d67d3d6ca962 |
| Original ZIP size / SHA-256 | 15,852,115 bytes / d7de78949ff52e7896d4e8097453f67a2a5f90918e913f3e70feb3f314a9408b |
| Exact candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| Candidate size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source commit | e94ac847dd42e1e2373abb2238509ad007e3007d |
| Original product build | Run 46940166133, artifact 15637987463 |
| Actual client/server runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

Actions compiled only the separate diagnostic driver. Product sources, the exact external JAR, server helper, physical input helper, approved dependency/settings pins and previously passing case implementations remained unchanged. The scoped additions are the upward driver, provenance dispatch and evidence preparation/summary.

## Native input and authoritative result

The non-operator survival player physically opened the existing chest, using ordinary clicks to move the same approved synthetic stacks into it: eight plain apples in chest slot 0 and nine component-distinct named apples in slot 1. No new items were introduced. The measured screen/menu pair was `net.minecraft.client.gui.screens.inventory.ContainerScreen` / `net.minecraft.world.inventory.ChestMenu`, with 27 chest slots.

With `scrollEnabled=true` and `reverseScroll=false`, the actual pointer hovered chest slot 0. One OS XTEST wheel-up event reached the native screen: `delta_y=1.0`, tick 634, consumed by Inventory Flow. The measured event window contained one scroll and zero mouse press/release/drag or key-press events. One operation completed **three server-confirmed ordinary pickup/place interactions**. No direct product transfer call, game inventory/configuration/pose write, synthetic screen dispatch or diagnostic inventory packet was used.

| Owned region or stack | Before | After upward notch | Fresh reopen |
|---|---:|---:|---:|
| Hovered plain-apple chest stack, slot 0 | 8 | 9 | 9 |
| Last matching player source, inventory index 11 | 7 | 6 | 6 |
| Earlier matching player stack, index 10 | 5 | 5 | 5 |
| Component-distinct named apples, chest slot 1 | 9 | 9 | 9 |
| All chest items | 17 | 18 | 18 |
| All player items | 18 | 17 | 17 |
| Combined owned items | 35 | 35 | 35 |

All seven exact component identities stayed conserved: 20 plain apples, nine named apples, two stone, and one each of the named protected stick, compass, helmet and shield. Only chest slot 0 and player inventory index 11 changed. The other **26 chest slots and 40 player slots**, including populated hotbar, armor and offhand sentinels, retained their exact counts/components. Empty slots were included in the comparison. The cursor was empty at each measured boundary.

The enabled menu stayed at ID 2 during the transfer; the fresh physical reopening used ID 3. Read-only dedicated-server snapshots before the gesture, after closing, and after reopening matched the complete client slot/component records. There were no drops or client/server inventory disagreements. Chest metadata and the untouched empty cube stayed unchanged. Preferences were never toggled, and before/after configuration values matched exactly. Physical inputs were released on completion.

The server had neither Inventory Flow nor the diagnostic mod. All **105 binary/launch manifest entries** matched before and after, and the server/helper both exited successfully. Its existing helper was unchanged; after synthetic setup, the console transcript contains only read-only observations. The historical `04-after-resync.json` filename records physical reopening in this case, not a new forced-resync or latency experiment.

## Original captures and integrity

The named artifact contains **697 files and 141 original PNGs: four from this run and 137 retained**. The original ZIP digest, exact JAR, every capture, all retained files and **5,716 nested manifest entries** were verified after download. All four new 1280 × 720 images were visually reviewed without editing.

| Original under candidate/screenshots/ | Scenario | SHA-256 |
|---|---|---|
| chest-wheel-up-before.png | Hovered chest apples eight; player source seven; earlier matching stack five | 104b31dd677734da5f2bcb95968f00560e2d5925a072cb2a4c774e1428bab2cd |
| chest-wheel-up-after.png | Chest apples nine and selected player source six; server-confirmed completion | 22d3ecfab0bc1876e3d085d4b35e29f17d02d901e4229562b4787eb3454db95b |
| chest-wheel-up-after-close.png | Actual return to the world with authoritative closed-state confirmation | cee641ad70b2acf0b6912045e796b7563fea4ea2772007b0d8b0a0bbd36ba453 |
| chest-wheel-up-reopened.png | Fresh opening with the exact transferred contents preserved | b07c286152b408b43c0efb136a008482a4c78a8c3a074bdf191db589751b3023 |

All four belong to run 47001591554, diagnostic commit 7c3644632e32fa554bf92173aa86d67d3d6ca962 and the ui.1 hash above. The closed-world frame has the same bytes as an earlier deterministic fixture view, but is a fresh framebuffer capture from this run. Earlier originals remain separately identified under `prior/` with their actual runs/candidates.

`chest-wheel-up-summary.json` reports `scoped_chest_wheel_up_passed` with no integrity issues. `CHEST_WHEEL_UP_REPORT.md`, `index.html`, `SHA256SUMS`, native input logs, `candidate/wheel-events.json`, three exact snapshots, before/after preferences, raw server responses and binary manifests are included. These rendered-client originals show the actual scenarios; exact conservation/component assertions come from the corresponding snapshots and server records. Retained headless checks have logs/results and no screenshot.

## Approved inputs and scope limits

The same approved packages were verified at preparation and actual runtime load: Accessories **1.1.0-beta.53+1.21.1**, owo **0.12.15.5-beta.1+1.21**, Accessories Compat Layer **0.1.12**, Cloth Config **15.0.140**, and Anya Storage **0.3.0-beta.9-camera**. Their exact hashes are unchanged from the [downward/OFF report](CHEST_WHEEL.md#approved-inputs-and-remaining-limits) and recorded in this artifact. Storage retains approved source commit 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. No private assets or user worlds were introduced.

The retained beta.2 integrated upward observation used a player stone stack (8 → 9, opposite-region stone total 15 → 14), a different hovered region/connection and JAR hash 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7. Its individual passing result remains within that original scope; a later guard failed that historical overall run. This continuation does not relabel it as exact ui.1 or fresh legacy A/B evidence.

This result covers one ordinary chest and one upward notch in the documented pack direction. It adds no reversed preference, fractional input, multiple-notch, overlay, injected-latency, custom-screen or full customized Unyielding claim. No native Accessories/Storage item behavior was opened or overridden. Current live-installed byte identity and full replacement parity remain unverified. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats; no removal clearance is issued.
