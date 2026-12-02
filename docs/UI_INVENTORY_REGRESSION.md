# ui.1 settings-return inventory regression

Status: **passed in run 46949084348 and harvested without rerunning**. The previous missing-trigger report is superseded. Both previously unlisted pushes eventually completed; this report uses the exact c6218996 run requested for evidence. No new launch of this case was requested during harvesting.

## Exact identities

| Field | Value |
| --- | --- |
| Harness commit | c6218996e9b920d51ef1016803c30f373122638b |
| Hosted run | [46949084348](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46949084348), completed success, attempt 1 |
| Artifact | [15641409447](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46949084348/artifacts/15641409447) |
| Artifact name | inventory-flow-ui1-inventory-c6218996e9b920d51ef1016803c30f373122638b |
| Archive bytes / SHA-256 | 11,066,670 / 77a6627afa60f75534d6e1760f9f3a47d2728d770cf857b48edc881870f421c3 |
| Candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar, 89,010 bytes |
| JAR SHA-256 | eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product commit / original build run | e94ac847dd42e1e2373abb2238509ad007e3007d / 46940166133 |
| Runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS |

The exact external ui.1 JAR was reused without rebuilding. Its hash and every artifact manifest/capture hash were independently checked after download, with no mismatches. The artifact contains 421 files and 105 original PNGs: five from this run and 100 retained with original source identities. All five current captures were visually reviewed without editing.

## Observed single case

Physical Escape -> Inventory Flow -> Drag off/on -> Done -> Escape returned the actual owned settings to their starting state, with an empty cursor, unchanged inventory and released mouse buttons. Physical F12 then opened the real Accessories experimental screen.

Physical left-drag gathered plain apples 8 + 5 + 7 into cursor 20 while crossing populated crafting output/input, a native armor slot, protected hotbar and differently named apples. The measured gather has one press, seven drag events and one release. The protected slots and exact components were unchanged.

| Boundary | Owned item total | Exact component identities | Observation |
| --- | ---: | ---: | --- |
| Before native entry | 35 | 7 | Client inventory matches stock-server read |
| After gather, cursor held | 35 | 7 | Player inventory + actual crafting inputs + cursor; excludes output preview and equipment mirrors |
| After normal close | 35 | 7 | Cursor 20 and crafting stone 2 returned exactly once; no ground item |
| After native reopen | 35 | 7 | Every player slot matches the post-close server snapshot; cursor and crafting empty |

All 105 dedicated server binary/launch manifest entries were unchanged and the server stopped cleanly. It contained the approved native dependencies, no Inventory Flow and no diagnostic server mod. Its console observations after synthetic setup were read-only. The physical chest and Anya Storage cube were unchanged.

## Original captures from this run

| Artifact path | Scenario |
| --- | --- |
| candidate/screenshots/ui1-settings-before-native.png | Actual ui.1 settings after physical Drag off/on |
| candidate/screenshots/native-before.png | Native menu with original sources and populated protected crafting slots |
| candidate/screenshots/native-after.png | Cursor 20 after physical gather; protected slots unchanged |
| candidate/screenshots/native-after-close.png | Normal closed screen after authoritative return |
| candidate/screenshots/native-after-resync.png | Reopened native menu with empty cursor/crafting and reconciled inventory |

The artifact also contains ui-inventory-summary.json, UI_INVENTORY_REPORT.md, index.html, SHA256SUMS, physical event logs, exact component ledgers, read-only server responses and loaded-JAR provenance. Summary status is scoped_ui1_inventory_regression_passed with no integrity issues.

## Inputs and scope

The approved fixture pins are Accessories 1.1.0-beta.53+1.21.1, owo 0.12.15.5-beta.1+1.21, Accessories Compat Layer 0.1.12, Cloth Config 15.0.140 and Anya Storage 0.3.0-beta.9-camera, all with their retained approved hashes. Current live-installed byte identity was not supplied and is not asserted.

The beta.2 protected-gather result from run 46868761315 supplies the retained exact item/component comparator. The Storage withdrawal in run 46933658999, normal/compact UI matrix and earlier integrated, legacy and headless evidence remain unchanged. Headless checks have no screenshot; no separate demo is presented as proof of this connected test.

This is one settings-return/gather regression. It does not establish new sorting, wheel, movement, typing, latency, Storage gesture, original Accessories layout or full-pack coverage. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. No removal clearance.
