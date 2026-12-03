# Exact ui.1 normal-inventory enabled / OFF reconciliation

Status: **the missing native Sort OFF control passed on its first hosted attempt**. Exact ui.1 enabled middle-click sorting and the held-cursor refusal were already proven and were retained without rerunning. The new control starts from the same exact unsorted item/component layout, disables Sort through the real settings page, and confirms one ordinary native middle-click leaves every slot and the cursor unchanged. No product defect or required product change was established. Keep all four legacy mods; this is not replacement clearance.

## Reconciliation before running

The existing authorized branch had no active run or open assignment. The exact-candidate evidence inventory showed these distinct cases:

| Case | Original evidence | Observation | Action in this continuation |
|---|---|---|---|
| Sort enabled, ordinary InventoryScreen | [46962422019](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46962422019), commit 55c8202c3e27741db93d703a1a66763adb17b9cf | Physical middle-click consumed; one operation and 12 server-confirmed clicks; main stacks become 20 plain apples, nine named apples, one stone | Retained unchanged |
| Held-cursor refusal | [46960065778](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46960065778), commit 0fa09df18e4de655f4a998e60e831cebb5661903 | Eight apples held; physical middle-click starts no sort; cursor and all components unchanged | Retained unchanged |
| Sort OFF, ordinary InventoryScreen | No equivalent exact native result in the retained bundle | Needed a native settings toggle and middle-click with the same sortable layout | Only new case below |

The cursor refusal passed within a workflow that later failed on an incorrect diagnostic expectation about the normal crafting return. That original failure remains preserved; the whole run is not relabeled green. The corrected enabled-sort continuation subsequently passed. See [the original reconciliation and captures](NORMAL_SORT.md).

This is an **across-run enabled/OFF comparison** on the same packaged JAR and exact pre-gesture item/component layout, not a fresh paired replay. All **735 files and 145 original captures** from the latest [wheel-boundary artifact](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47005082562/artifacts/15672410635) were retained byte-for-byte. Chest-wheel, Storage and all other previously passing cases were not repeated.

## Exact identities

| Item | Value |
|---|---|
| Repository / isolated branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| New OFF-control run | [47015973434](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47015973434), success, attempt 1 |
| Tested diagnostic commit | [3ad99e0dc7f348b012f1e282ec7cf0ab5149de2f](https://github.com/WeepingAngeIs/zInventory-Flow/commit/3ad99e0dc7f348b012f1e282ec7cf0ab5149de2f) |
| Hosted job | 143945441113, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15676383955](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47015973434/artifacts/15676383955) |
| Artifact name | inventory-flow-normal-sort-off-3ad99e0dc7f348b012f1e282ec7cf0ab5149de2f |
| Original ZIP size / SHA-256 | 17,092,865 bytes / 91d2850fb4529f127b8f5a6363e1b6068325c6e0567e1208e9e5b7bc9d824b70 |
| Exact JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| JAR size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source / original build | e94ac847dd42e1e2373abb2238509ad007e3007d / run 46940166133, artifact 15637987463 |
| Actual client/server runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

Only the separate diagnostic driver was compiled. Product sources and JAR, server/input helpers, synthetic seed, approved dependency/settings pins and all earlier case implementations remained unchanged. The new launch uses only the candidate input controller in the existing separately launched fixture; it does not change the four legacy mods retained in the user's pack.

## Native OFF control and conservation

The non-operator survival player used the physical pause-menu entry and real Inventory Flow settings button to turn **Sort off**. Read-only configuration observations verified that only `sortEnabled` changed. Physical E opened the normal `InventoryScreen` / `InventoryMenu`; ordinary clicks arranged the original approved stacks exactly as in the retained enabled test. The full player inventory, crafting inputs/result preview, cursor and owned-component ledger matched that enabled pre-sort snapshot.

The pointer then hovered ordinary main inventory index/menu slot 9. **One native XTEST middle-click** reached the real screen at tick 599, button 2, uncanceled. Over the following 60 client ticks the operation counter and completed-click counter both had **zero delta**, with no busy operation. The measured window had one press and one release, with no key, drag or wheel input. No direct product sort call, game inventory/configuration/pose assignment or diagnostic inventory packet was used.

| State | Before OFF click | After OFF click | After normal close/reopen |
|---|---|---|---|
| Main index 9 | Stone 1 | Stone 1 | Stone 2 after normal crafting return |
| Main indices 10 / 11 / 14 | Plain apples 5 / 7 / 8 | 5 / 7 / 8 | 5 / 7 / 8 |
| Main index 12 | Named apples 9 | 9, exact same components | 9, exact same components |
| Crafting input / output preview | Stone 1 / stone-button preview | Both unchanged | Both empty after normal close |
| Cursor | Empty | Empty | Empty |
| Owned items / exact identities | 35 / 7 | 35 / 7 | 35 / 7 |

All **41 player slots**, all four crafting inputs, the output preview and cursor were identical before and after the OFF click. The populated hotbar stick/compass, helmet and offhand shield retained their exact components. The output preview and duplicate equipment mirrors are excluded from ownership totals. The seven owned identities are 20 plain apples, nine named apples, two stone, and the four named protected sentinels.

Normal closing returned the single crafting stone exactly once into the compatible unsorted stack at main index 9. That vanilla return is the only expected slot-count change after the OFF probe; it is not sorting. Reopening preserved the unsorted layout and matched the authoritative server inventory exactly. Ground items were absent at the pre-entry, closed and reopened authoritative snapshots. The physical chest and untouched native Storage cube were unchanged. The settings page then restored the original Sort preference through native input, with all other preferences unchanged and physical inputs released.

The separate dedicated server had neither Inventory Flow nor the diagnostic mod. Its **105 binary/launch manifest entries** matched before and after, and server/helper exits were both zero. Console observations after the original synthetic setup were read-only. The historical `04-after-resync.json` response records normal physical reopening here; no forced-resync or adversarial traffic was introduced.

## Original rendered evidence

The single named artifact contains **774 files and 149 original PNGs: four new and 145 retained**. Download verification checked the exact ZIP and JAR hashes, all 735 retained files, every capture and **7,223 nested manifest entries**. The four new 1280 × 720 images and the retained enabled-sort frame were visually reviewed without editing.

| New original under candidate/screenshots/ | Scenario | SHA-256 |
|---|---|---|
| normal-sort-off-settings.png | Actual settings showing Sort off and Middle Button binding | 008bd817ca9708172751a2bf54ed9852e1df7eefbb7ab17820c91f810b39b5cc |
| normal-off-before.png | Unsorted ordinary stacks and populated protected slots before input | be8246df2bb77ea0ad17779583a8d81bbcf6b9f5b45a50c6477c41e2d163c560 |
| normal-off-after.png | Same unsorted contents after the native OFF middle-click | aa3023c3c752b94d1d9ce1c3d3ea4aa39bba165f88bd74d888d6e79a4306af73 |
| normal-off-reopened.png | Reopened unsorted inventory after the one normal crafting return | 5c4e46d1b9b3bf47de09450ce501ce01d2bea359aa9fc86c11a5efa3f45c84df |

All four new captures belong to run 47015973434, diagnostic commit 3ad99e0dc7f348b012f1e282ec7cf0ab5149de2f and the exact ui.1 hash above. The before frame still shows the completion badge from physical item setup; the OFF probe's separate counters establish that no new sort operation started. The settings frame preserves the original synthetic fixture's native toast/chat overlays. Neither frame was cleaned or edited.

The original enabled-sort frame remains attributed to run 46962422019, SHA-256 bba28b35804f15bc4be5a85e005df9d28281b55981dde8ff08e1a453b831afe6. The original held-cursor refusal remains attributed to run 46960065778, SHA-256 d84352cd930aad713906cb12d83b67d8842f42caa7b461d72aa322cdcdf4370c. Both are included under the retained `prior/` hierarchy, with their complete original records.

`normal-sort-off-summary.json` reports `scoped_normal_sort_off_passed` with no integrity issues. `NORMAL_SORT_OFF_REPORT.md`, `index.html`, `SHA256SUMS`, native events, exact snapshots, all three configuration states, server responses and binary manifests accompany the captures. These are actual rendered connected-client observations. Retained headless checks have logs/results and no screenshot; there is no substitute visual demo.

## Approved dependencies and limits

The unchanged actual loaded dependencies were Accessories **1.1.0-beta.53+1.21.1**, owo **0.12.15.5-beta.1+1.21**, Accessories Compat Layer **0.1.12**, Cloth Config **15.0.140**, and Anya Storage **0.3.0-beta.9-camera**. Their exact hashes match the [approved-input table](CHEST_WHEEL_FULL.md#approved-inputs-and-limits) and this artifact's provenance. Storage retains approved source 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386.

The verified scope is ordinary player inventory sorting when enabled, native no-sort behavior when OFF, and the separately retained held-cursor safeguard. Generic Accessories and Anya Storage sorting remain unsupported/native. No user PC, TEST/live profile, private asset, full Unyielding pack, legacy relaunch, new latency experiment or adversarial-packet behavior was tested. No new feature, product rebuild, installation, paid runner, merge or release occurred. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats; no removal clearance.
