# Exact ui.1 connected right-drag distribution

Status: **passed in run 46954914488, attempt 1**. This was the single additional uncovered gesture after harvesting the requested c6218996 settings-return gather. The branch was idle before this launch. Neither the gather nor an earlier passing matrix was rerun.

## Exact identities

| Field | Value |
| --- | --- |
| Authorized branch | inventory-flow/client-prototype-20261130 |
| Harness commit | 6d1db5c08b509fe548810616aa6f6590239e5abf |
| Hosted run | [46954914488](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46954914488), completed success, attempt 1 |
| Artifact | [15646577136](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46954914488/artifacts/15646577136) |
| Artifact name | inventory-flow-native-distribution-6d1db5c08b509fe548810616aa6f6590239e5abf |
| Archive bytes / SHA-256 | 11,664,746 / 0208a956f8ef76ba95a9a10e61824780a52e6b49d4570d947ec8dfd6ea3ffcd9 |
| Candidate | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar, 89,010 bytes |
| JAR SHA-256 | eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product commit / original build run | e94ac847dd42e1e2373abb2238509ad007e3007d / 46940166133 |
| Runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |
| Hosted environment | Standard GitHub-hosted ubuntu-24.04, approved disposable fixture |

The product was loaded from the exact external JAR, not rebuilt. Only the diagnostic driver and workflow were changed for this check. The production sources, approved native dependency bytes, settings, shared dedicated-server helper and physical-input helper were unchanged. There was no local build or game/test launch.

After download, the archive identity, all file-manifest entries and all 110 original capture hashes were checked without mismatches. The artifact contains 458 files: the complete 421-file harvested bundle is retained byte-for-byte under prior/, with the new records alongside it. All five new PNGs were visually reviewed without editing. Summary status is scoped_native_distribution_passed with no integrity issues.

## Observed gesture and conservation

Case: ui1-accessories-dedicated-right-distribution. Physical F12 opened the real io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen. Physical clicks placed two stones in the native crafting grid to populate its output preview. A physical left pickup took the existing eight plain apples from player slot 9. The measured right-button hold crossed ordinary destination slots 14 and 15, populated crafting output/input, the native helmet wrapper, protected hotbar, differently named apples, then destination slot 16 before release.

The measured distribution produced one press, seven drag events and one release. Each destination received exactly one apple; the source emptied and five remained on the cursor. The actual AccessoriesArmorSlot/SlotAccessContainer equipment wrapper, occupied protected hotbar, named apples and crafting input/output were unchanged during the gesture. Untouched stacks retained their exact components.

| Boundary | Owned items | Exact component identities | Destination counts | Observation |
| --- | ---: | ---: | --- | --- |
| Before native entry | 35 | 7 | 0, 0, 0 | Client matches authoritative server inventory |
| After right drag | 35 | 7 | 1, 1, 1 | Cursor 5; source 0; protected slots/components unchanged |
| After normal close | 35 | 7 | 1, 1, 1 | Cursor 5 and crafting stone 2 returned exactly once; no ground item |
| After native reopen | 35 | 7 | 1, 1, 1 | Every player slot matches the post-close server read; cursor/crafting empty |

The ownership tally includes real inventory, crafting inputs and cursor; it excludes output previews and equipment mirrors. Plain apples remain 20, differently named apples 9, stone 2, and the four named helmet/compass/stick/shield sentinels one each. On normal close, cursor 5 merged into the existing five-apple stack at player slot 10, producing 10; slot 11 retained seven and slots 14/15/16 retained one each. The two crafting stones returned to an initially empty hotbar slot. These normal close returns are distinguished from forbidden mutation during the gesture; the occupied protected sentinels remained unchanged.

The physical chest and Anya Storage cube were unchanged. All 105 entries in the dedicated server binary/launch manifest matched before and after, and the server stopped cleanly. It contained the approved native packages, no Inventory Flow and no diagnostic mod. After synthetic fixture setup, server-console observations were read-only. All measured pickup, drag, close and reopen actions used native physical XTEST input; this is rendered connected-client evidence, not a headless simulation or separate visual demonstration.

## Original captures

All five paths below are relative to the artifact root and identify run 46954914488, harness commit 6d1db5c08b509fe548810616aa6f6590239e5abf and the ui.1 JAR hash above.

| Original path | Scenario | SHA-256 |
| --- | --- | --- |
| candidate/screenshots/native-before.png | Source stacks and populated protected crafting slots before pickup | 7a3c0b74343a66a25722ce105ba83373f37b30d665eb66621492501eb3ff78cc |
| candidate/screenshots/distribution-held-before.png | Eight apples held after native pickup | 49ae720de14736aed42cae80e61b04ef7a7842b7751cffed636444afa9d7fe28 |
| candidate/screenshots/native-after.png | Three one-item placements, cursor five and protected slots | 7b8d99562554260f02074a8487abb37879dc2c5a5f727b4b10a96ccae672006c |
| candidate/screenshots/native-after-close.png | Closed native screen; two crafting stones returned | 4441b2b4e06542d7dee51eb55d5dd8df9b3fa9b0a9a0adcdbc0310954c352923 |
| candidate/screenshots/native-after-resync.png | Reopened native screen, three single apples, reconciled inventory and empty crafting/cursor | 1173d94ad7448090bb0b66f2f1de2a569445dedfeb0142724149dd5e2b9d0c78 |

The artifact includes native-distribution-summary.json, NATIVE_DISTRIBUTION_REPORT.md, index.html, SHA256SUMS, physical event logs, client snapshots, exact component ledgers, read-only server responses and loaded-JAR provenance. Screenshots establish the visible scenario; exact counts and components are established by the accompanying client/server records.

## Approved inputs

| Dependency | Exact version | SHA-256 |
| --- | --- | --- |
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compat Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

These are the existing approved fixture inputs. Current live-installed byte identity was not supplied and is not asserted.

## Retained comparison and limits

The integrated beta.2 comparator is accessories-experimental-right-drag-distribute in [run 46842852072](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072), source 8e12ffb370a04637dd7768b6cd64a794b5a1971f. It began with 12 apples, placed three single items and left nine on the cursor. The new dedicated ui.1 case began with eight, made three single placements and left five. The common observation is one item per ordinary destination. Starting count, product identity and connection scope differ; this is a retained comparison, not a new A/B or legacy-parity run.

The complete [c6218996 settings-return gather](UI_INVENTORY_REGRESSION.md) from run 46949084348 / artifact 15641409447 remains under prior/ with its five original captures and raw 35-item/seven-identity proof. Its archive hash is 77a6627afa60f75534d6e1760f9f3a47d2728d770cf857b48edc881870f421c3. The 12 ui.1 normal/compact settings captures from run 46940166133, Storage withdrawal from run 46933658999 and earlier integrated/legacy/headless evidence retain their actual identities. Headless results have no screenshot. None were repeated here.

No new sorting, wheel, movement, typing, latency, original Accessories layout, Storage gesture or full-pack check is claimed. Sorting in these native screens remains unsupported; Anya Storage owns its native item actions. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. This single result gives no removal clearance or full-pack parity promise.

This result update changes Markdown only and triggers no test. No TEST/live/PC changes, deployment, paid runner, default-branch merge or release occurred.
