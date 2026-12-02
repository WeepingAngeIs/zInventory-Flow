# Inventory Flow

An original, standalone **client-only** inventory utility for **Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21**. This branch targets Cobblemon Unyielding without requiring Cobblemon or any of the four mods it eventually aims to replace.

**This is a test candidate, not approval to remove Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove or InvMove Compats.** Keep Accessories and Anya Storage. Full-pack replacement parity is a separate acceptance gate.

## Native parity follow-up — beta.2

The current candidate **directly matched all six targeted beta.1 gaps** in [run 46842852072](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072), product commit 8e12ffb370a04637dd7768b6cd64a794b5a1971f. Accessories 1.1.0-beta.53+1.21.1 with owo 0.12.15.5-beta.1+1.21 receives dragging in its 27 ordinary main-player slots and optional movement in the audited original/experimental screens. Anya Storage 0.3.0-beta.9-camera receives optional movement only in a physically opened cube view. Custom item slots and all Storage item actions remain native. Native focus, populated protected-slot crossing, drawer suppression and the two-stage Escape boundary also passed. Earlier diagnostic fixture failures remain visible in the original evidence.

The final [hosted continuation, run 46849079845](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46849079845), **passed** with the unchanged 88,610-byte JAR, SHA-256 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7. Harness/assembly commit 76c658e430ef9a35c49763b1edf7b0af8f7e0a16 tested only the unfinished native Escape boundary, reusing 26 completed candidate observations, the separate legacy launch, 47 dedicated stages and 24 headless tests. [Artifact 15587104362](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46849079845/artifacts/15587104362), **inventory-flow-native-parity-76c658e430ef9a35c49763b1edf7b0af8f7e0a16**, consolidates 80 original captures with their actual source identities. Headless checks have no screenshot. The historical workflow is excluded from this branch to avoid duplicate jobs; this report-only update triggers no new test. See [exact results, scope and remaining limits](docs/NATIVE_PARITY_FOLLOWUP.md). Keep all four old mods: full-pack replacement remains unproved.

## Controls

| Control | Supported behavior |
| --- | --- |
| Left click and drag | Pick up, then gather matching item/component stacks crossed by the pointer. With a stack already held, a tap places it; dragging gathers matching stacks. |
| Right click and drag | Place one item in each compatible slot visited. With an empty cursor, the initial right click takes half normally. |
| Shift + left drag | Transfer each touched stack to the explicitly bounded opposite inventory region using ordinary pickup/place clicks. |
| Wheel down / up | Send one item out / pull one matching item in per accumulated scroll notch. Pull search runs last to first, matching the shipped Mouse Tweaks preset. Direction can be reversed. |
| Middle mouse (remappable) | Consolidate identical components and sort the hovered main inventory or storage region by registry ID. Hotbar, crafting and equipment slots stay outside the sort. |
| Optional inventory movement | Disabled initially. Enable per supported screen; uses current Minecraft movement bindings. |

Open **Esc → Inventory Flow**, or use **Mods → Inventory Flow → Config**. The compact page provides Controls, Screens and Examples tabs, normal Minecraft key remapping, and Disable all. The Settings shortcut starts unbound to avoid guessing an unused pack key.

## Safety and supported scope

The initial explicit vanilla screen/menu pairs are player inventory, ordinary chest/barrel/ender chest, hopper and dispenser/dropper. Container automation additionally requires an observed opening of a nearby matching vanilla storage block. Minecarts, commands that open virtual menus, unknown screens, crafting workstations, creative inventory and custom/equipment slots are outside this implementation. Unknown screens cannot be enabled by adding a class name to the JSON.

Anya Storage has its own server-checked storage protocol and display-only slots. Inventory Flow leaves its scrolling, favorites, organizing and item actions to Anya Storage. The exact-version Accessories adapter limits Flow dragging to the 27 ordinary main-player slots. Hotbar, equipment, crafting, accessory slots, shift-transfer, wheel and sort remain native. Both mods remain independent installed mods; Inventory Flow does not require either one.

Every automated click is an ordinary vanilla `PICKUP` request. Inventory Flow never assigns game inventory stacks, invents components, sends creative item packets, or uses a custom server channel. It waits for actual server slot/cursor updates between clicks, verifies exact item/component counts, and stops on changed menus, layouts, focus, permissions, unexpected state or timeout. A stopped operation can leave a real server-owned stack on the cursor: inspect it and place it normally. Closing the menu lets Minecraft perform its normal cursor return.

The rate floor is three client ticks between clicks; network acknowledgement adds latency. Bundles and other items with custom inventory-click callbacks are conservatively left to vanilla handling. Sorting refuses an initially held cursor.

Movement is limited to the exact vanilla pairs and audited native versions/views above. It blocks text entry and unverified overlays, and releases owned inputs on boundaries/focus loss. A focused owo component owns its keys; Storage search/settings/remote views suppress Flow movement. Native arrow/Tab/Enter keys remain reserved after a movement remap. Close the vanilla recipe book before using Flow controls. Mouse/scancode movement bindings and background-opacity parity with InvMove are not implemented. EMI/JEI inspection is optional and read-only; unknown overlay layouts fail closed.

Server plugins can disguise shops/currency actions as ordinary vanilla chests. Such substitutions are unsupported even if attached to a real chest block; disable container actions on those servers. A client-only utility cannot certify hidden server-side menu semantics.

## Historical beta.1 verification and build policy

The following completed evidence belongs to beta.1 and its historical workflows. It is retained with its original identity; the beta.2 follow-up above uses fresh candidate checks and the saved legacy control.

Builds and tests run **only on standard free GitHub-hosted Ubuntu runners for this public repository**. No local Gradle/Javac/test/game execution is part of this work. The workflow builds the JAR, runs planner/conservation tests, and launches a real NeoForge client against a separate unmodified vanilla 1.21.1 dedicated server through a delayed loopback connection. The server has no Inventory Flow installed.

The excluded CI driver creates synthetic fixture items through authorized test-server commands. Original in-game framebuffer screenshots and logs are collected into **`inventory-flow-evidence-<commit>`**. `build-provenance.json` records exact JAR SHA-256, commit and run. Headless unit checks have results/logs and no screenshot; visual captures have their own explicit scenario scope. The hosted development client uses the same production class bytes included in the packaged JAR, plus the excluded driver.

The workflow and compatibility matrix determine what has actually passed; this README does not turn authored tests into passed tests. See [compatibility and limitations](docs/COMPATIBILITY.md), [inspected pack defaults](docs/UNYIELDING_AUDIT.md) and [cutover/rollback instructions](docs/CUTOVER.md).

When a follow-up changes only the reviewed settings rendering, the hosted workflow may reuse the completed runtime artifact after comparing every JAR entry outside `FlowSettingsScreen*.class` byte-for-byte. Reused captures and assertions keep their original run, commit and JAR identity. A new settings-only launch is explicitly labeled as having no world, server or gameplay tests. `evidence/index.html` and `evidence/evidence-index.json` consolidate the batch without relabeling earlier evidence.

The historical [packaged parity workflow](https://github.com/WeepingAngeIs/zInventory-Flow/blob/bdf8d7902934f8516a04d2022b55216c3fc284e6/.github/workflows/parity.yml) downloaded the exact beta.1 candidate from run `46526610693`; it never rebuilds that product JAR. A standalone diagnostic project launches that external JAR and the four legacy input mods in separate Minecraft processes and fresh runtime directories. Both fixtures use the same hash-pinned Accessories, Anya Storage and required native dependencies. The diagnostic driver uses physical X11 input for measured gestures, records authoritative before/after inventory state, and captures original game frames. Its artifact is **`inventory-flow-packaged-parity-<harness-commit>`**. The candidate source commit and JAR hash remain distinct from the diagnostic harness commit. See [fixture scope and exact dependency provenance](docs/PARITY_FIXTURE.md).

The completed physical-input comparison is [run 46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221), diagnostic commit `bdf8d7902934f8516a04d2022b55216c3fc284e6`. Both variants completed **23 observations**. [Artifact 15575572829](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829) consolidates **51 original in-game PNGs**, authoritative snapshots, launch logs, exact JAR identities and the unchanged candidate JAR. The candidate's 26 captures and results were reused byte-for-byte from [run 46817007341](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341), retaining their original diagnostic commit `aab2163ac18334ac9445c565c059b75c6fac90cd`; the new legacy launch supplied 25 captures. No completed candidate scenarios were rerun.

**The workflow failed and does not clear removal.** It directly demonstrated six legacy behaviors absent from the candidate: Accessories gather in both layouts, experimental Accessories right-drag distribution, and movement in both Accessories layouts and Storage. Ordinary inventory/chest drag, wheel and enabled movement matched their measured criteria; native Storage favorite/navigation and both search guards worked in both clients. Candidate middle-click sorting worked in its bounded inventory/chest regions; the four legacy mods do not supply generic sorting.

All 23 candidate conservation/protection checks passed. The legacy experimental Accessories wheel changed a protected crafting input. Its original ownership tally omitted that input, so the recorded conservation failure is not proof of deletion or duplication; the protected-region change remains real and the failed result is retained. See the [completed results and exact wheel interpretation](docs/PARITY_RESULTS.md), [requirement-by-requirement coverage limits](docs/PARITY_COVERAGE.md), and [fixture history and pins](docs/PARITY_FIXTURE.md). That historical beta.1 product remains the exact JAR from source commit `85d3375bb2c185adb1232de58324a74dbf7ba066`.

That comparison distinguishes observed functions, intentional defaults, native-menu behavior, missing legacy functions, and incomplete checks. A matching no-op does not establish a replacement function. These are development launches of external packaged mods in a disposable fixture; they do not certify a production launcher, the complete Unyielding pack or the current customized profile. Earlier dedicated-server, latency, overlay and headless results remain linked to their original runs and are not repeated by this workflow.

No live or TEST installation, pack edit, default-branch merge, release or publication is performed by this branch.
