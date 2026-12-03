# Exact ui.1 consecutive normal-inventory sort

Status: **passed on the first hosted attempt**. In a partially occupied ordinary player inventory, the first physical middle-click conserved every owned item/component and protected slot. A second physical middle-click after completion, in the same still-open menu, was idempotent: the enabled feature reported `Sorting main inventory: nothing to move` with zero additional operations or completed clicks. Normal close/reopen preserved all 35 items across seven exact component identities and matched the unchanged dedicated server.

No product defect or required product change was established. Keep all four legacy mods; this result is not replacement clearance.

## Reconciliation and scope

Before starting, the authorized branch was idle and had no open assignment. Exact ui.1 evidence already covered the ordinary first sort, the native OFF control and the held-cursor refusal. The consolidated artifact contained no equivalent consecutive second-sort proof.

Only one new two-click sequence ran. **The first sort was executed as necessary setup for the uncovered consecutive second-click boundary.** Its exact before/after slots, crafting state, cursor and component ledger were compared to retained [run 46962422019](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46962422019), diagnostic 55c8202c3e27741db93d703a1a66763adb17b9cf. No independent first-sort matrix was rerun.

The native OFF control from [run 47015973434](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47015973434) and held-cursor refusal from [run 46960065778](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46960065778) were retained without repetition. The cursor subcase passed before that historical workflow's later diagnostic crafting-return expectation failed; the whole historical run remains labeled as failed. Chest-wheel, Storage, Accessories, settings-size, integrated, legacy and headless matrices were not repeated.

## Exact identities

| Item | Value |
|---|---|
| Repository / isolated branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| New sequence | [Run 47031826290](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47031826290), success, attempt 1 |
| Tested diagnostic commit | [5cde2d3971cd9c7bd53db6ad9de2768c2a8824e2](https://github.com/WeepingAngeIs/zInventory-Flow/commit/5cde2d3971cd9c7bd53db6ad9de2768c2a8824e2) |
| Job | 143998291450, standard GitHub-hosted ubuntu-24.04 |
| Artifact | [15684650138](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47031826290/artifacts/15684650138) |
| Artifact name | inventory-flow-normal-sort-repeat-5cde2d3971cd9c7bd53db6ad9de2768c2a8824e2 |
| Original ZIP size | 17,655,950 bytes |
| Original ZIP SHA-256 | 07277bb72cfb0a1b0bf5b906d66ed1e8f367678838867e7692b51f2d12fa629f |
| Exact JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| JAR size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source | [e94ac847dd42e1e2373abb2238509ad007e3007d](https://github.com/WeepingAngeIs/zInventory-Flow/commit/e94ac847dd42e1e2373abb2238509ad007e3007d) |
| Original package build | [46940166133](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46940166133), artifact 15637987463 |
| Actual runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |

The product JAR was loaded from the fixture's mods directory and retained byte-for-byte. Only the separate diagnostic compiled in GitHub Actions. Product sources, physical-input helpers, server setup and existing passed diagnostic drivers remained unchanged.

## Observed ordinary gameplay

A non-operator survival player opened the real `InventoryScreen` with physical E. The unchanged approved seed was arranged through native mouse clicks into the same layout as the retained first-sort proof. Five of the 27 sortable main slots were occupied: one stone, plain-apple stacks of five, seven and eight, and nine apples with a distinct custom-name component. Hotbar sentinels, helmet, offhand shield and a crafting stone were populated. The stone-button output was a preview, excluded from owned-item totals. The cursor was empty.

| Boundary | Native observation | Item and protection result |
|---|---|---|
| Before first click | Five occupied and 22 empty main slots; exact retained baseline | 35 owned items / seven component identities; protected items and crafting populated |
| First click | Button 2 at tick 501, hovered ordinary menu slot 9, consumed by enabled Sort; one operation / 12 server-confirmed clicks | Main slots become 20 plain apples, nine separately named apples and one stone; 24 empty slots; protected hotbar, armor, offhand, crafting input/output and cursor unchanged |
| Second click | Button 2 at tick 607, same screen/menu and hovered slot; consumed by enabled Sort; observed for 60 ticks | `Sorting main inventory: nothing to move`; zero new operations / zero completed-click delta; all 41 player slots, four crafting inputs, output preview, cursor and exact components identical to the first result |
| Menu identity | Same inventory menu ID 0 through both clicks | Active menu state ID remains 44 before/after the second click |
| Physical close and reopen | Read-only dedicated-server inventory queries after normal close and native reopen | All 35 items / seven identities survive; the one crafting stone returns once into main slot 11, changing stone 1 to 2; exact reopened client and authoritative inventories agree; no dropped items |

Both measured clicks had exactly one native press and release, with no measured drag, scroll or keyboard event. Sort stayed enabled and the complete configuration was identical before and after. The second click occurred after first-sort server confirmation; this does not test rapid clicks or cancellation of an in-flight operation.

The post-close authoritative inventory also matched the retained single-sort closed result exactly. The unused physical chest and Storage cube were unchanged. All **105 server binary/launch-manifest entries** matched before and after; the server and helper exited zero. The dedicated server had neither Inventory Flow nor the diagnostic mod.

## Original evidence

The artifact contains **813 files and 153 original PNGs: four new and 149 retained**. All **774 prior files** from the Sort OFF artifact were preserved byte-for-byte. Download verification checked the archive digest, exact JAR, every retained file and **8,035 nested SHA256SUMS entries**, then independently reconciled raw authoritative SNBT with the client slot/component snapshots. No gameplay was rerun during this evidence audit.

The four new originals are 1280 × 720 rendered-client captures:

| Original artifact path | Scenario | SHA-256 |
|---|---|---|
| candidate/screenshots/sort-repeat-before.png | Partially occupied unsorted main inventory, with protected crafting and equipment | 3b0a85882d518f7f268e61ef497fdf887d1a68a6c733821ebfde877286e9f3be |
| candidate/screenshots/sort-repeat-first.png | First confirmed sort: plain apples 20, named apples 9, main stone 1 | d314078fafc7962dadd694ccda4cca8c1c2bba464b2814a223748ef296abc200 |
| candidate/screenshots/sort-repeat-second.png | Second enabled native click visibly reports nothing to move, with identical inventory | 744db6e4d68c6d93c3131fa35ef3d7b97918f33499ece07e13b244ff32f04ae4 |
| candidate/screenshots/sort-repeat-reopened.png | Reopened inventory: apples 20 and 9, stone 2 after the normal crafting return | 18a1feb1459b353249377480369202f1861256470be0569bcc52d3b3d28ad61d |

All four belong to run 47031826290, diagnostic commit 5cde2d3971cd9c7bd53db6ad9de2768c2a8824e2, and the exact ui.1 hash above. They were visually reviewed and preserved without editing. The before frame retains the completion badge from physical setup; the recorded first-sort boundary and counters distinguish that earlier setup from the measured sequence.

`normal-sort-repeat-summary.json` reports `scoped_normal_sort_repeat_passed` with no integrity issues. `NORMAL_SORT_REPEAT_REPORT.md`, `index.html`, native input events, full snapshots, configuration snapshots, server responses, manifests and hashes accompany the originals. Retained screenshots keep their own run and candidate identities. Retained headless checks have logs/results and no screenshot; no separate visual demo is used as their proof.

## Approved inputs and limitations

| Dependency | Exact version | SHA-256 |
|---|---|---|
| accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| accessories_compat_layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| cloth_config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| anyastorage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

Anya Storage remains the approved source 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. Approved Accessories and Storage were loaded, but their menus were not exercised again. Generic sorting in their native custom slots remains unsupported.

This proves a completed-first-sort followed by an idempotent second sort for this partially occupied ordinary-inventory layout. Other layouts, rapid/in-flight clicks, recipe overlays, custom slots, injected latency, adversarial traffic and full Unyielding parity are outside this one check. The empty-cursor sequence does not expand the separately retained held-cursor claim.

No user PC, TEST/live profile, private world, new private asset, paid runner, installation, merge or release was involved. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. No legacy replacement clearance.

