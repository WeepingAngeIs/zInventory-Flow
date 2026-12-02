# Exact ui.1 ordinary chest wheel transfer and disabled control

Status: **passed on the first hosted attempt** using the unchanged packaged ui.1 JAR in the approved disposable fixture. An actual rendered client connected to the separate dedicated server received one native OS wheel-down event over an ordinary chest stack. It moved exactly one item when enabled and nothing when disabled through the in-game settings. No product fix or rebuild was needed. Keep all four legacy mods; this does not establish replacement parity.

## Evidence reuse and supported boundary

The authorized branch had no active job or equivalent assigned/completed exact-ui.1 wheel case when this check began. The latest artifact, from run 46992246577, retained exact ui.1 normal-inventory/chest sorting, Accessories dragging and supported Storage movement. Its older wheel comparison belonged to beta.2 integrated run 46842852072. That different candidate/connection did not close this exact-package gap.

All **615 prior files and 130 original captures** were retained byte-for-byte. No passing sorting, Accessories, Storage, settings-scale, legacy or headless matrix was repeated. Only the candidate input controller was launched, following the existing separated fixture. The four legacy mods remain retained in the user's pack; no new legacy A/B comparison is claimed.

The measured screen/menu pair was `net.minecraft.client.gui.screens.inventory.ContainerScreen` / `net.minecraft.world.inventory.ChestMenu`, with 27 ordinary chest slots. A non-operator survival player physically opened the existing standard chest. Inventory Flow's observed physical-block origin guard accepted that opening. No Accessories or Anya Storage item screen was opened or overridden.

## Exact identities

| Item | Value |
|---|---|
| Repository / isolated branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| Successful run | [46997589912](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46997589912), attempt 1 |
| Tested diagnostic commit | abc4060bddc705d4c856bca0ec6d881308a4ad39 |
| Hosted job | 143881104458, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15668151649](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46997589912/artifacts/15668151649) |
| Artifact name | inventory-flow-chest-wheel-abc4060bddc705d4c856bca0ec6d881308a4ad39 |
| Original ZIP size / SHA-256 | 15,256,956 bytes / 71cd6e463ff34a66aed55155a53182c0ee69bc64732553ed6aafbddfe08887f3 |
| Exact candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| Candidate size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source commit | e94ac847dd42e1e2373abb2238509ad007e3007d |
| Original product build | Run 46940166133, artifact 15637987463 |
| Actual client/server runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

Actions compiled only the separate diagnostic driver and loaded the exact external packaged JAR. The scoped changes add this driver, its provenance dispatch and the evidence preparation/summary. Product sources, the server helper, physical input helper, approved dependency/settings pins and previously passing drivers remain unchanged.

## Native gesture and disabled control

Existing synthetic fixture items were arranged by physical ordinary clicks: eight plain apples into chest slot 0 and nine named apples into chest slot 1. The compatible player stack at inventory index 10 held five plain apples. No items were added for this check.

The actual preference values were `scrollEnabled=true` and `reverseScroll=false`, corresponding to the existing pack direction: down sends an item out of the hovered region. XTEST input moved the actual pointer over chest slot 0 and generated one downward notch. The diagnostic observed the real screen event, server-confirmed operation status, exact slots and cursor; it did not call the product transfer method, assign inventories/configuration/pose, or send diagnostic inventory packets.

| Phase | Native input / ownership | Chest source | Compatible player stack | Operations |
|---|---|---|---|---|
| Enabled | One `delta_y=-1.0` event, tick 629; consumed by Inventory Flow | 8 → 7 | 5 → 6 | One operation, three server-confirmed ordinary pickup/place interactions |
| Disabled through Esc → Inventory Flow → Wheel: off | One `delta_y=-1.0` event, tick 902; uncanceled for native handling | 7 → 7 | 6 → 6 | Zero new operations |
| Physical close and fresh reopen | New menu ID 4, matching authoritative server records | 7 | 6 | No loss or duplication |

Each measured event window contained exactly one scroll event and zero mouse press/release or key-press events. The cursor was empty at every measured inventory boundary. The enabled screen used menu ID 2; the disabled opening used ID 3; the final physical reopen used ID 4. After the check, Wheel was restored through the actual settings page and all original preference values matched. All physical inputs were released.

## Exact counts, components and protected slots

Before the measured transfer, the chest held 17 items and the player held 18. Afterward, the chest held 16 and the player held 19. Client snapshots and full serialized server records agree on **35 owned items across seven exact component identities** throughout:

| Exact item/component identity | Conserved total |
|---|---|
| Plain apples | 20 |
| Apples named `Different components must not gather` | 9 |
| Plain stone | 2 |
| Named protected hotbar stick | 1 |
| Named protected hotbar compass | 1 |
| Named protected equipment helmet | 1 |
| Named protected offhand shield | 1 |

Only chest slot 0 and player inventory index 10 changed. All other 26 chest slots and 40 player slots, including populated hotbar, armor and offhand sentinels, retained their exact count/components. The nine named apples remained separate and unchanged. The comparison covers every slot, including empty ones, and the full components of the owned stacks; it does not infer component preservation from screenshots alone.

Read-only server observations before transfer, after the enabled close, and after the disabled control/final reopen confirmed these same contents. No ground items or client/server inventory disagreement appeared. Chest metadata and the untouched empty cube were unchanged. The historical filename `04-after-resync.json` records the fresh physical reopen in this case; no new forced-resync or latency experiment is claimed.

The dedicated server had neither Inventory Flow nor the diagnostic mod. All **105 binary/launch manifest entries** match before and after, and the server/helper exited successfully. The server helper is unchanged from the approved fixture; its optional read-only position extension was off for this chest case. All post-setup console queries were read-only.

## Original captures and integrity

The named artifact contains **659 files and 137 original PNGs: seven new and 130 retained**. The original ZIP digest, all 5,020 nested manifest entries, candidate hash and every capture hash were verified after download. All seven new 1280 × 720 originals were visually reviewed without editing.

| Original file under candidate/screenshots/ | Scenario | SHA-256 |
|---|---|---|
| chest-wheel-before.png | Hovered eight-apple source; compatible player stack five | 8a6338e9266003a4449c3e58fca7272e95deea913f262e8b5fe4b4b931813044 |
| chest-wheel-after.png | Enabled native transfer: source seven, destination six, server-confirmed completion | 1c3fc45405066552bd02a71ec17f9e2bc223960415eb2d273d2f75929111a36e |
| chest-wheel-after-close.png | Actual return to world after the enabled operation | cee641ad70b2acf0b6912045e796b7563fea4ea2772007b0d8b0a0bbd36ba453 |
| chest-wheel-disabled-settings.png | Actual compact settings page with Wheel off | 2528ec368992495800e3d4fb89864578888727581a64083695994d4364b398a5 |
| chest-wheel-disabled-before.png | Same hovered source before the disabled notch | c8110fac0c174ccde37eeec3ebda0143437ce4df03b772102d62bf7524e28bf1 |
| chest-wheel-disabled-after.png | No transfer after the disabled notch | c8110fac0c174ccde37eeec3ebda0143437ce4df03b772102d62bf7524e28bf1 |
| chest-wheel-reopened.png | Fresh physical opening with all final contents preserved | 676c98ae019f7ee2ccf37d3feae5e620ad6b73426500f3baf2ae92a0ed8adf15 |

All seven belong to run 46997589912, diagnostic commit abc4060bddc705d4c856bca0ec6d881308a4ad39 and the exact ui.1 hash above. The disabled before/after frames are separate original framebuffer captures with identical bytes, consistent with the unchanged rendered state. Their event log proves that the second wheel input occurred; an identical picture alone would not prove that control. All prior captures remain separately identified under `prior/` with their actual runs and candidates.

`chest-wheel-summary.json` reports `scoped_chest_wheel_passed` with no integrity issues. The bundle includes `CHEST_WHEEL_REPORT.md`, `index.html`, `SHA256SUMS`, `candidate/wheel-events.json`, `candidate/events.jsonl`, five exact snapshots, before/disabled/after preferences, raw server responses and server manifests. These are rendered connected-client captures, not a visual substitute for a headless test. Retained headless checks have logs/results and no screenshot.

## Approved inputs and remaining limits

| Mod | Exact version | SHA-256 |
|---|---|---|
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compat Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

The same approved packages were verified at preparation and actual runtime load. Storage retains source commit 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. No private storage assets or user worlds were introduced.

The retained beta.2 integrated wheel-down observation used stone (8 → 7, opposite stack 15 → 16) and candidate SHA-256 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7. That individual result remains valid within its historical scope even though a later guard failed its overall run. It was not repeated or relabeled as exact ui.1 proof.

This new evidence covers one ordinary chest, one downward notch in the pack direction, and the same notch with Wheel disabled. Upward pull, reverse preference, fractional input, multiple notches, other containers, recipe overlays, injected latency, full customized Unyielding parity and current live-installed byte identity remain outside this result. No sorting or native Accessories/Storage support was added. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats; no removal clearance is issued.
