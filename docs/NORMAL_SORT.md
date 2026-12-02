# Exact ui.1 normal-inventory middle-click sort

Status: **passed**, including actual physical open, middle-click sort, normal close and reopen against the approved unchanged dedicated server. No product defect was established and no product bytes were changed. The only correction was a diagnostic assumption about Minecraft's normal return of a crafting input.

## Supported boundary

| Screen or region | Current behavior and evidence |
| --- | --- |
| Normal InventoryScreen / InventoryMenu | Flow sorts only the 27 ordinary main-player slots, inventory indices 9–35. Empty cursor is required; hotbar, armor, offhand, crafting input and result preview are excluded. Exact ui.1 physical sort/reopen evidence is below. |
| Audited ordinary vanilla containers | Production policy supports explicitly bounded player or container regions only for exact audited screen/menu pairs and observed matching physical storage-block openings. This continuation did not test a chest, hopper, dispenser or another container. Earlier evidence keeps its own candidate/run. |
| Accessories original and experimental | The audited adapter permits dragging in 27 ordinary player slots. FlowRuntime.sortAt explicitly declines sorting on both native screens. The adapter does not establish generic sorting safety across custom/equipment semantics; wheel, shift-transfer and sort remain native. No native sort was enabled or forced here. |
| Anya Storage | Custom protocol and display/proxy slots remain owned by Storage. Flow does not apply generic inventory sorting to this UI. Its existing native item actions and recent withdrawal evidence are retained. |
| Unknown/custom/ghost/locked/currency menus | Outside the supported sorting policy. No broader compatibility is established by this ordinary-inventory case. |

These boundaries are implemented in [RegionPolicy](../src/main/java/dev/anya/inventoryflow/client/RegionPolicy.java), [FlowRuntime](../src/main/java/dev/anya/inventoryflow/client/FlowRuntime.java) and [NativeScreenPolicy](../src/main/java/dev/anya/inventoryflow/client/NativeScreenPolicy.java). The native-screen limitations describe the current adapter, not a claim that every future integration is impossible.

## Exact identities

| Field | Value |
| --- | --- |
| Authorized branch | inventory-flow/client-prototype-20261130 |
| Completed diagnostic commit | 55c8202c3e27741db93d703a1a66763adb17b9cf |
| Hosted run | [46962422019](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46962422019), completed success, attempt 1 |
| Artifact | [15649783254](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46962422019/artifacts/15649783254) |
| Artifact name | inventory-flow-normal-sort-55c8202c3e27741db93d703a1a66763adb17b9cf |
| Archive bytes / SHA-256 | 12,690,372 / dc9e31908ddf5732f47242c3eb8e05164505cacd94453808cdb30e77d1dcaa60 |
| Candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar, 89,010 bytes |
| JAR SHA-256 | eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source / original build run | e94ac847dd42e1e2373abb2238509ad007e3007d / 46940166133 |
| Observed runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |
| Runner | Standard free GitHub-hosted ubuntu-24.04, approved disposable fixture |

The unchanged JAR was loaded as an external packaged mod; only the separate diagnostic source set was compiled. Production sources, approved dependency bytes/settings and shared dedicated-server/input helpers were unchanged. The passing Accessories gather and right-drag cases were not repeated.

## Observed result

Physical E opened the actual normal InventoryScreen. Physical setup rearranged only the existing approved fixture items: one stone populated the crafting input and its stone-button result preview; the other stone preceded fragmented apples in the main inventory. This required both consolidation and actual ordering. No game inventory data was assigned by the driver.

One physical middle-click produced one sorting operation and **12 server-confirmed ordinary pickup/place requests**. The main region became plain apples 20, differently named apples 9, then stone 1. All remaining main slots were empty, and the cursor was empty. The nine named apples retained their exact component identity instead of merging with plain apples. Every hotbar, armor and offhand slot, plus the populated crafting input/output, matched its pre-sort snapshot.

| Boundary | Owned items | Exact component identities | Main region | Crafting and cursor |
| --- | ---: | ---: | --- | --- |
| Before entry | 35 | 7 | Original approved fixture | Empty |
| Before sort | 35 | 7 | Stone before apples split into 5, 7 and 8; named apples 9 | One stone in crafting; empty cursor |
| After sort | 35 | 7 | Plain apples 20, named apples 9, stone 1 | Crafting input/output unchanged; empty cursor |
| After normal close | 35 | 7 | Plain apples 20, named apples 9, stone 2 | Crafting stone returned exactly once into the compatible main stack |
| After physical reopen | 35 | 7 | Exact post-close inventory unchanged | Crafting/result/cursor empty |

The item ledger contains 20 plain apples, nine named apples, two stones, and one each of the named helmet, compass, stick and shield sentinels. Output previews and duplicate equipment mirrors are excluded from ownership totals. Exact server/component records, not screenshot numerals alone, establish conservation. There was no ground item, and the physical chest and Anya Storage cube were unchanged.

All 105 server binary/launch manifest entries matched before and after. The approved dedicated server contained no Inventory Flow or diagnostic mod, and it and its observation helper stopped cleanly. Console commands after synthetic setup were read-only. Opening, setup, middle-click, close and reopen used physical XTEST input; product getters only observed operation status.

## Corrected diagnostic assumption and retained negative control

The first attempt was [run 46960065778](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46960065778), diagnostic commit 0fa09df18e4de655f4a998e60e831cebb5661903, [artifact 15648566173](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46960065778/artifacts/15648566173). Its workflow failed at authoritative-closed-conservation because the diagnostic expected the returned crafting stone in empty hotbar slot 1. The original server response instead shows the correct merge into the compatible stone stack in main slot 11, from one to two. Its exact totals and all protected sentinels were already conserved. The original failure and helper's incomplete-observation exit remain in the bundle; that run is not relabeled successful.

Only the expectation and corresponding reopen accounting were corrected. The continuation retried this interrupted sort/reopen case on the same package and verified that its closed inventory exactly matches the original server response. No production fix, new candidate or native-screen override was introduced.

The first attempt also completed the physical held-cursor negative control: eight apples held, one middle-click, no sorting operation started, and every item/crafting/cursor component unchanged. Its before/refused snapshots are identical. That guard and its original capture were reused with run 46960065778 and its original commit; the guard was not executed again in run 46962422019.

## Original evidence

The consolidated artifact contains **529 files and 118 original PNGs**: four from the successful continuation, four from the first attempt, and the 110 earlier originals. All 494 files from the first attempt's bundle are retained byte-for-byte under prior/. Archive, file-manifest and all capture hashes were independently verified after download. All eight captures from the two sort attempts were visually reviewed without editing.

| Artifact path | Actual run | Scenario | SHA-256 |
| --- | --- | --- | --- |
| candidate/screenshots/normal-before.png | 46962422019 | Actual unsorted main inventory with protected crafting populated | 783b5466e630f93e4f4bb70953434c8f3f993f8eb0eba055e1176b300ca85f48 |
| candidate/screenshots/normal-after-sort.png | 46962422019 | Server-confirmed sort: main stacks 20, 9 and 1; crafting unchanged | bba28b35804f15bc4be5a85e005df9d28281b55981dde8ff08e1a453b831afe6 |
| candidate/screenshots/normal-after-close.png | 46962422019 | Normal closed screen; server inventory reconciled | ad00453ba0aaa970af289efe43962912ce8d2565ec3ed0763ac0833950fcf292 |
| candidate/screenshots/normal-after-reopen.png | 46962422019 | Reopened main stacks 20, 9 and 2; empty crafting/cursor | 9bd2368d7e631e01322b70120c204d48dc9648a5ebea0f8d9bc3efa7158471b2 |
| prior/candidate/screenshots/sort-held-refused.png | 46960065778 | Retained physical held-cursor negative control | d84352cd930aad713906cb12d83b67d8842f42caa7b461d72aa322cdcdf4370c |

normal-sort-summary.json records scoped_normal_inventory_sort_passed with no integrity issues. NORMAL_SORT_REPORT.md, index.html, SHA256SUMS, physical event logs, exact snapshots, raw read-only server responses and loaded-JAR provenance accompany the original captures. This is actual rendered connected-client evidence. Retained headless checks have logs/results and no screenshot; no separate visual demo is offered as their proof.

## Inputs and remaining scope

The exact approved packages remain Accessories 1.1.0-beta.53+1.21.1, owo 0.12.15.5-beta.1+1.21, Accessories Compat Layer 0.1.12, Cloth Config 15.0.140 and Anya Storage 0.3.0-beta.9-camera. Their unchanged hashes are recorded in fixture-provenance.json and the [approved-input table](NATIVE_DISTRIBUTION.md#approved-inputs). Current live-installed byte identity and complete customized Unyielding behavior are not asserted.

The older integrated beta.2 inventory-middle-click-sort observation from run 46842852072 remains a retained comparison with its original package, layout and connection scope. The completed native gather/distribution, Storage withdrawal, normal/compact settings matrix and older integrated/legacy/headless evidence were preserved. No new legacy A/B, native sort, other container, overlay, wheel, movement, typing, injected latency or full-pack test is claimed.

Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. This result closes the scoped normal-inventory sort/reopen check; it does not give removal clearance or a full-pack parity promise. This result update changes Markdown only and triggers no additional test. No TEST/live/PC changes, deployment, paid runner, default-branch merge or release occurred.
