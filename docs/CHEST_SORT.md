# Exact ui.1 ordinary single-chest middle-click sort

Status: **passed on the first hosted attempt**, using the unchanged external ui.1 package, an actual rendered connected client and the approved unchanged disposable dedicated server. This closes one standard single-chest case. It does not confer full-pack replacement parity or removal clearance.

## Evidence reuse and supported boundary

Before scheduling, the repository had no active workflow. The latest exact ui.1 bundle proved normal-inventory sorting and the completed native Accessories gestures, but contained no passing ui.1 chest-sort observation. The retained `chest-middle-click-sort` case belonged to the older beta.2 integrated run 46842852072. Its different candidate and connection scope were preserved.

The new test uses the existing standard chest at the approved disposable fixture coordinates, its ordinary ContainerScreen / ChestMenu pair, and its 27 plain container slots. Actual pointer input aims at the physical block; a real right-click opens it, and the product's existing origin guard accepts that opening naturally. No opening token, pose, inventory or product sort action is injected by the diagnostic driver.

Accessories generic sorting remains explicitly declined. Anya Storage retains its native custom item actions. Neither native UI, normal inventory, nor a previously passing gesture was opened or rerun here. The four legacy input mods remain retained in the user's pack; as in the approved separated fixture, this launch contains only the candidate input controller. No fresh legacy A/B comparison is claimed.

## Exact identities

| Item | Value |
|---|---|
| Repository / branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| Successful run | [46986606276](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46986606276), attempt 1 |
| Tested diagnostic commit | 7313020e166015ef231234cac25a780e66c7bd90 |
| Hosted job | 143841935203, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15664080433](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46986606276/artifacts/15664080433) |
| Artifact name | inventory-flow-chest-sort-7313020e166015ef231234cac25a780e66c7bd90 |
| Original ZIP size / SHA-256 | 13,269,447 bytes / 2fc723eca6fd8f1165be05adf43dbda1a2b803a1c1ad82c42854f569394358be |
| Exact candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| Candidate size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source commit | e94ac847dd42e1e2373abb2238509ad007e3007d |
| Original product build | Run 46940166133, artifact 15637987463 |
| Actual runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

No product rebuild or fix occurred. The separate diagnostic driver compiled in Actions and loaded the exact packaged JAR from its fresh mods directory. Production source, build settings, all completed case drivers, native dependency pins/settings, the dedicated server helper, and the existing physical input helper remained unchanged.

## Native gesture and authoritative result

The existing server setup supplied an empty chest and the same 35 synthetic items. Physical clicks transferred existing items into an intentionally unsorted chest before the measured baseline. No extra items or component values were invented by the client driver. Seven plain apples, one stone and four named protected sentinels remained in the player's inventory.

One physical middle-click in the chest region started **one sorting operation and eight server-confirmed ordinary pickup/place interactions**. The measured event log contains one middle-button press and one release, with no drag. Only chest slots 0–26 were reordered. The cursor was empty before and after sorting and after reopening.

| Boundary | Chest contents in slot order | Player contents | Owned total / exact component identities |
|---|---|---|---|
| Before measured sort | Stone 1; plain apples 8; named apples 9; plain apples 5 | Plain apples 7; stone 1; named stick, compass, helmet and shield, one each | 35 / 7 |
| After sort | Plain apples 13; named apples 9; stone 1; remaining 24 slots empty | All 41 player slots identical to the measured baseline | 35 / 7 |
| After physical close | Authoritative chest records retain 13 / 9 / 1 | Every authoritative player slot unchanged | 35 / 7 |
| After physical reopen | Actual new chest menu retains exact sorted contents and components | Every client slot matches the unchanged authoritative player record | 35 / 7 |

The differently named apples retained their exact component identity instead of merging with ordinary apples. The seven apples and stone remaining in player slots were not pulled into the chest sort. All main, hotbar, equipment and offhand slots—including empty positions—matched their pre-sort snapshots. The reopened container ID changed from 2 to 3, proving an actual fresh opening rather than reuse of the old screen. Full chest contents matched the authoritative server record after close and reopen; the measured case showed no loss, duplication, ghost stack or ground item.

The chest's non-item metadata and untouched Anya Storage cube were unchanged. The server contained no Inventory Flow or diagnostic mod. All 105 binary/launch manifest entries matched before and after, and both the server and helper exited cleanly with code 0. After synthetic setup, console observations used only read-only data queries. The historical response filename `04-after-resync.json` records the actual physical reopen in this case; no extra latency or forced-resync test is implied.

## Original evidence

The named artifact contains **564 files and 122 original PNGs: four from this run plus 118 retained**. All 529 files from run 46962422019 are preserved byte-for-byte under `prior/`. The ZIP digest, nested file manifests and every capture hash were independently verified after download. All four new 1280 x 720 captures were visually reviewed without editing.

| Original file | Observed scenario | SHA-256 |
|---|---|---|
| candidate/screenshots/chest-before.png | Exact ui.1 standard chest before sorting: stone one, plain apples eight and five, named apples nine; player has seven apples and one stone plus protected equipment | 12fbcf5cb91662f44b5102e6dcb43cfbff3ab03c4f296dc8d95ec99b7559638d |
| candidate/screenshots/chest-after-sort.png | Physical middle click consolidated thirteen plain apples, retained nine named apples separately, then one stone; all 41 player slots unchanged | dbbeb5d5cb7b45b85f0c19d29140eaa920d2b32ba3567adaabf99752f749683e |
| candidate/screenshots/chest-after-close.png | Chest physically closed; read-only dedicated audit confirms twenty-three chest items plus twelve player items, exact components and no drops | cee641ad70b2acf0b6912045e796b7563fea4ea2772007b0d8b0a0bbd36ba453 |
| candidate/screenshots/chest-after-reopen.png | Actual standard chest reopened in a fresh menu: thirteen plain apples, nine component-distinct apples and one stone; all player slots and exact components match the server | 6e76456aadecffced95c5aa70aefe2f8f73c82c0832805a7dcd87e15f5ff6f89 |

All four new captures belong to run 46986606276, diagnostic commit 7313020e166015ef231234cac25a780e66c7bd90 and the exact ui.1 JAR hash above. Screenshots document the rendered screens; exact component and ownership assertions come from the accompanying snapshots and authoritative records.

`chest-sort-summary.json` reports `scoped_chest_sort_passed` with no integrity issues. `CHEST_SORT_REPORT.md`, `index.html`, `SHA256SUMS`, `candidate/events.jsonl`, three exact client snapshots, raw server responses, server manifests and loaded-package provenance are included. This is rendered connected-client evidence. Retained headless checks keep their original logs/results and have no screenshot; no separate visual demonstration is used as their proof.

## Exact approved native inputs

| Mod | Version | SHA-256 |
|---|---|---|
| accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| accessories_compat_layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| cloth_config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| anyastorage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

These match the already approved fixture pins and are verified again at preparation and actual client load. The dedicated server uses the same five native packages. This does not establish byte identity with an unavailable current live installation or run the full customized Cobblemon Unyielding pack.

## Retained results and remaining limits

The latest normal-inventory sort/reopen and its older held-cursor guard, Accessories gather/right distribution, compact settings matrix, Anya Storage withdrawal and earlier integrated/legacy/headless results retain their original candidate/run labels and were not repeated. The older beta.2 integrated chest result agrees on bounded reordering/consolidation and conservation; its different layout, candidate and connection scope remain explicit.

This single-chest case does not test double chests, other vanilla container types, server plugins that substitute custom semantics, locked/currency/ghost slots, Accessories or Storage sorting, recipe overlays, movement/typing, or new latency injection. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. No replacement/removal promise is made. No Anya PC, TEST or live environment was accessed or changed; no paid runner, deployment, merge or release occurred. This result-only Markdown update triggers no additional job.
