# ui.1 settings-return inventory regression

## Status: prepared, not executed

As checked on 2026-12-02, GitHub accepted the two isolated-branch updates below, but no GitHub Actions run or Actions check was created for either commit. The separate app check suite is not an Actions job and supplies no test evidence. The repository Actions page still listed the completed ui.1 UI run as its latest run.

- Test implementation: [2208ccbd54ac23a3061746551758575d63d53965](https://github.com/WeepingAngeIs/zInventory-Flow/commit/2208ccbd54ac23a3061746551758575d63d53965).
- Bounded trigger retry, adding only an explicit workflow run name through the contents API: [c6218996e9b920d51ef1016803c30f373122638b](https://github.com/WeepingAngeIs/zInventory-Flow/commit/c6218996e9b920d51ef1016803c30f373122638b).
- Both commit-specific push-run listings and check-run listings were empty. A read-only Git push dry run then failed because the workspace could not obtain a GitHub username. No credentials were requested or changed.
- There is no new run ID, executable result, artifact or original capture for this case. The cause of the missing Actions trigger is not established. No approval rejection was observed.
- Do not describe this case as passed, queued in Actions, or a completed parity comparison. Recheck for an existing run before any future launch; do not repeat completed matrices.

## Exact existing candidate

| Field | Value |
| --- | --- |
| JAR | `inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar` |
| Bytes | 89,010 |
| SHA-256 | `eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956` |
| Product commit | `e94ac847dd42e1e2373abb2238509ad007e3007d` |
| Original build/UI run | [46940166133](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46940166133) |
| Original artifact | `15637987463`, `inventory-flow-settings-ui-e94ac847dd42e1e2373abb2238509ad007e3007d` |

The prepared workflow reuses those exact JAR bytes without rebuilding. It verifies and retains the 383 files / 100 original captures from that artifact, preserving each original run and scope. Those captures prove their recorded earlier scenarios, not this unexecuted regression.

## Prepared single check

Case: `ui1-settings-return-accessories-protected-gather`.

On the approved Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21 disposable connected fixture, use physical Escape, the actual Inventory Flow pause-menu entry, Drag off/on, Done, and Escape. Confirm the original settings, empty cursor and released mouse buttons, then use physical F12 to open the real Accessories experimental screen.

The planned gesture places two stone into the real crafting input, then gathers plain apple stacks 8 + 5 + 7 while crossing protected crafting, equipment, hotbar and differently named item slots. The existing native driver is retained for that gesture. The new boundary is returning from the exact ui.1 settings before performing it.

The intended gates require cursor apples 20, unchanged protected slots/components, and exactly 35 owned items across 7 component identities before the gesture, after normal close, and after native reopen. The server's read-only snapshots must agree with the client, no ground item may be created, and cursor/crafting items must return exactly once. These are pending assertions, not observed results.

The five planned original captures are settings before native entry, inventory before gather, after gather, after close, and after reopen/resync. None has been captured for ui.1 in this case yet.

The fixture pins remain Accessories 1.1.0-beta.53+1.21.1, owo 0.12.15.5-beta.1+1.21, Accessories Compat Layer 0.1.12, Cloth Config 15.0.140, and Anya Storage 0.3.0-beta.9-camera, with the existing approved hashes. The stock dedicated server contains the approved native dependencies and no Inventory Flow or diagnostic server mod.

## Retained comparison and limits

The earlier beta.2 native protected-gather evidence from [run 46868761315](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46868761315) is the planned count/protection comparator. The passing Storage withdrawal from [run 46933658999](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46933658999), the normal/compact UI matrix, and the earlier integrated, legacy and headless evidence are retained without rerunning them.

This pending check does not establish new movement, typing, scroll, sorting, latency, original Accessories layout, Storage gesture, or full-pack coverage. Installed live byte identity remains unverified. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats. No removal clearance.

Only test driver, test workflow, evidence scripts and documentation changed on `inventory-flow/client-prototype-20261130`. Production source and the exact ui.1 package are unchanged. No local build or game test, PC/TEST/live change, deployment, merge or release was performed.
