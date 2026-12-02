# Exact ui.1 native Storage movement, typing and controls

Status: **passed on the first hosted attempt** with the unchanged packaged ui.1 JAR, the approved Anya Storage 0.3.0-beta.9-camera fixture, and an actual rendered client connected to the separate dedicated server. This closes one supported owned-cube movement/input case. Keep all four legacy mods; full-pack replacement parity and removal clearance remain unproved.

## Evidence reuse and supported boundary

The authorized branch had no active job before this check. The latest exact ui.1 artifact from run 46986606276 proved the standard chest case and retained normal-inventory sorting and Accessories dragging. Its only Storage movement/typing comparison belonged to older beta.2 integrated run 46842852072. No equivalent completed exact-ui.1 Storage movement case existed in that bundle.

All 564 files and 122 original captures from that completed artifact were retained byte-for-byte. No normal inventory, chest sort, Accessories gesture, settings scale matrix, Storage withdrawal, headless suite or legacy launch was repeated. The new launch uses only the candidate input controller, following the existing separated fixture. The four legacy mods remain retained in the user's pack.

The measured native screen is `dev.anya.storage.Client$Screen` with `dev.anya.storage.StoreMenu`: an ordinary non-operator survival player physically places and opens their own cube. The source remains the exact approved 216-slot physical-cube fixture. Remote/tablet views, permission boundaries and unsupported custom screens are outside this claim. Storage owns its item actions and display proxies; Inventory Flow sorting is not added or invoked.

## Exact identities

| Item | Value |
|---|---|
| Repository / branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| Successful run | [46992246577](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46992246577), attempt 1 |
| Tested diagnostic commit | 8ed5d55ae9235b4f801ed2abb75445a7214f917e |
| Hosted job | 143862073126, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15664684212](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46992246577/artifacts/15664684212) |
| Artifact name | inventory-flow-storage-movement-8ed5d55ae9235b4f801ed2abb75445a7214f917e |
| Original ZIP size / SHA-256 | 14,393,015 bytes / 058b4dc6e9ec7ee5d02392a2e892d1c902b7e512c1eb8fe60ed39d686e8eca29 |
| Exact candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| Candidate size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source commit | e94ac847dd42e1e2373abb2238509ad007e3007d |
| Original product build | Run 46940166133, artifact 15637987463 |
| Actual client/server runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

No product fix or rebuild was needed. Actions compiled only the separate diagnostic driver and loaded the exact external JAR from the fresh candidate mods directory. The driver changes add this case and provenance dispatch. Previously passing drivers, the physical input helper, product sources and native dependency/settings pins remain unchanged.

## Native input and movement boundaries

Actual XTEST input pressed the audited A/left binding for each probe. The diagnostic read physical GLFW state and client movement axes on each tick. The enabled probe moves sideways in open space, avoiding a forward collision with the cube. Each probe releases the key and allows movement to settle. The original event log and per-tick records accompany the result.

Movement was enabled and disabled through physical clicks in Esc → Inventory Flow, using the existing compact settings page. The diagnostic reads configuration/status for assertions; it does not assign movement, configuration, inventories, player pose, native menu state or game packets.

| Phase | Global movement | Observed native behavior | Settled client displacement |
|---|---|---|---|
| Initial supported cube | Off | Physical A observed; no gameplay movement axis | 0 blocks |
| After actual settings opt-in | On | Physical A moved the player while Storage stayed open | 2.80241392993975 blocks |
| Focused native search | On | A typed `aa`; native filtering displayed no matches; no movement axis | 0 blocks |
| Native settings drawer open | On | Native drawer stayed open; no movement axis | 0 blocks |
| Disabled again and cube reopened | Off | Physical A observed; no gameplay movement axis | 0 blocks |

The server independently recorded positions `(0.5, 80, 0.5)` before and after the initial disabled probe, then `(0.5, 80, -2.30241392993975)` after enabled movement, after typing/drawer/close, and after disabled reopen. The client agreed with those authoritative positions. All physical inputs and gameplay key states were released at the measured boundaries.

The native search received and cleared text through ordinary keyboard input. Clicking Storage's own Settings control opened its drawer in the same menu. The first physical Escape dismissed only that drawer; the subsequent native close returned to the world. Pointer events remained uncanceled before Storage handled them. Inventory Flow's item-operation counter changed by **zero**, and no middle-click occurred. Native actions covered here are search typing/clearing and drawer/Escape navigation; transfer, favorite, grid-wheel and organize functions are not new claims.

Original preference values were restored after disabling movement. Native menu IDs progressed from 1 (initial), to 2 (enabled opening), to 3 (disabled fresh reopen). The historical response filename `07-after-resync.json` records that physical reopen; it does not imply a new forced-resync or latency experiment.

## Exact ownership and protected slots

All five read-only server observations have identical raw player inventory, cube inventory/metadata and physical-chest records. Six client/native snapshots preserve the corresponding ownership ledger. The cursor remained empty, every real player slot matched the server, native display/player-mirror slots stayed locked, control identities were preserved, and no ground item appeared.

| Owned region | Exact unchanged contents | Total |
|---|---|---|
| Player | 20 plain apples; 9 component-distinct named apples; 2 stone; named stick, compass, helmet and shield, one each | 35 |
| Physical cube | 7 named diamonds; 4 differently named diamonds; 11 named gold ingots | 22 |
| Physical chest | Empty throughout | 0 |
| Combined | Ten exact item/component identities before, after movement, after close and after fresh reopen | 57 |

Every player and cube source slot, including protected hotbar/equipment/offhand sentinels, retained its exact count/components. Cube ownership, capacity and other persisted metadata were unchanged. No loss, duplication or client/server inventory disagreement was observed in this case.

Storage decorates its locked display proxies with native instruction lore. The diagnostic compares a serialized copy after excluding that display-only decoration and never writes it back. Actual server-owned component records are compared in full. Proxy icons and inventory mirrors are not counted again as owned items.

The dedicated server contains neither Inventory Flow nor the diagnostic mod. All **105 binary/launch manifest entries** match before and after, and server/helper exits are both zero. The sole helper extension adds conditional read-only `data get entity FlowParityCI Pos` queries to the existing observation sequence. Its original setup, native seed, request order, permissions and binary preparation are unchanged. After setup, the console transcript contains only read-only data queries.

## Original evidence

The named artifact contains **615 files and 130 original PNGs: eight from this run plus 122 retained**. The ZIP digest, all nested manifests (4,362 manifest entries), candidate hash and every capture hash were verified after download. All eight new 1280 × 720 originals were visually reviewed without editing.

| Original file under candidate/screenshots/ | Scenario | SHA-256 |
|---|---|---|
| storage-default-disabled.png | Supported native cube with movement initially off | 768d13ff6a681e3dc651c9a5b30f1c5f840df69b38666938e97cf065c5550edc |
| storage-movement-opt-in.png | Actual Inventory Flow settings after physical movement opt-in | 80bd63202bb6a424f69a508b4aeca0faac041cbdd8af2984fde9bfbf91804cf4 |
| storage-enabled-before.png | Native cube before enabled physical A input | 6bc985eeaf21499a9d45aa198fbb7d5d228d4ee1622c3df859bf67dde194a76f |
| storage-enabled-after.png | Native cube after client/server-confirmed movement | a65beb55c90f19f6ef1fb15fe544f47d31e2d778eeee073107425e28f7f15f81 |
| storage-search-typing.png | Focused search received `aa` while movement stayed suppressed | b480ab2561dbe696326dd4c851ade85cb32850c2baf77fedf4ed497fe7051964 |
| storage-native-drawer.png | Native drawer open; held A remained suppressed | 27696c633fef7d20696a654fab6c9023b57db886254d351a1e77b128d471cc15 |
| storage-after-close.png | Actual return to world with authoritative ownership unchanged | e6efdc58a9c2802c854759d9699dad4f2c5b569b110e50ed931c4304df608ff0 |
| storage-disabled-reopen.png | Fresh native opening with movement disabled and all contents preserved | de947de69be1c8e6176fdbc4610e13efa960f1dbef150028a36dcefb868f2c8c |

All eight belong to run 46992246577, diagnostic commit 8ed5d55ae9235b4f801ed2abb75445a7214f917e and the exact ui.1 hash above. Screenshots show the real rendered scenarios; exact movement, component and conservation assertions come from their associated physical event/per-tick logs, server responses and snapshots.

`storage-movement-summary.json` reports `scoped_storage_movement_passed` with no integrity issues. `STORAGE_MOVEMENT_REPORT.md`, `index.html`, `SHA256SUMS`, `candidate/movement-probes.json`, `candidate/events.jsonl`, six snapshots, before/after preference records, raw server responses and server manifests are included. This is rendered connected-client evidence, not a simulated or headless movement test. Retained headless results remain logs/results with no screenshot; no separate visual demo is substituted for their scope.

## Approved inputs and retained comparison

| Mod | Exact version | SHA-256 |
|---|---|---|
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compat Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

The same five native packages were verified for both client and server. Storage comes from the already approved zSortange commit 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. No unverified replacement input was substituted.

The retained beta.2 integrated run 46842852072 observed W/forward movement of 2.199999988079071 blocks and focused-search text `ww` with zero movement. It uses JAR SHA-256 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7. Those individual cases remain valid within their original scope even though a later guard failed that historical overall run. They corroborate the same intended input ownership, but have a different candidate, direction and connection; this check does not relabel them as ui.1 or a fresh legacy A/B comparison.

Previously passing exact ui.1 normal inventory/chest sorting and Accessories gather/distribution remain retained. The earlier Storage item-withdrawal evidence remains linked to its beta.2 JAR. This continuation adds no sorting, item-transfer or unknown-screen support. There is no new latency, focus-loss matrix, remote/tablet coverage, actual full customized Unyielding run or current live-installed byte-identity proof. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats; no removal clearance is issued.
