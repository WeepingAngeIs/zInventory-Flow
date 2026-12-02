# Historical beta.1 parity coverage audit

This document preserves the beta.1 audit and its original evidence identities.
The current beta.2 implementation, six-gap results, new dedicated regression,
and remaining limits are recorded in [the native follow-up](NATIVE_PARITY_FOLLOWUP.md).
Statements below about disabled native movement/dragging describe beta.1 only.

The completed exact-packaged candidate run establishes the bounded physical-input
scope described below. Dedicated-server, latency, chat/rename and active-operation
interruption evidence remains historical evidence on byte-equivalent gameplay
classes. **Published full-pack A/B is unrun. This document does not grant removal
clearance for the four legacy input mods.**

The legacy-only continuation,
[run 46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221)
at harness commit `bdf8d7902934f8516a04d2022b55216c3fc284e6`, completed all 23 legacy
observations and assembled them with the 23 retained candidate observations.
The **workflow failed** on two safety gates in one legacy experimental-Accessories
wheel case. Six legacy behaviors were observed that the candidate does not
provide. [Artifact 15575572829](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829)
contains 51 original screenshots: 26 from the original candidate run and 25 from
the fresh legacy run, with their original identities preserved. See the
[completed results and failure interpretation](PARITY_RESULTS.md).

## Exact candidate identity

| Property | Value |
| --- | --- |
| Packaged JAR | `inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar` |
| Size | 79,242 bytes |
| SHA-256 | `ba4f4457ffe9fac527bbb4af701278334546889b65bc737da31023025749dbd3` |
| Product source commit | `85d3375bb2c185adb1232de58324a74dbf7ba066` |
| Product build | [Run 46526610693](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693) |
| Completed packaged-candidate observations | [Run 46817007341](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341) |
| Candidate observation harness commit | `aab2163ac18334ac9445c565c059b75c6fac90cd` |
| Candidate observation artifact | [15572474734](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341/artifacts/15572474734) |
| Completed legacy observations and comparison assembly | [Run 46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221), harness `bdf8d7902934f8516a04d2022b55216c3fc284e6` |
| Consolidated comparison artifact | [15575572829](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829) |

The product source commit, observation harness commit, and later comparison
assembly commit serve different purposes. Reusing observations does not make them
observations from a new launch.

## Evidence held

### Historical runtime and headless evidence

[Run 46524399019](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46524399019),
commit `4c2311789c306a6e1a8dff50a1f53d99d3253681`, recorded 23 headless checks,
47 dedicated-client scenario stages, 29 optional-screen stages and five overlay
assertions. The original evidence is in
[artifact 15430185242](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46524399019/artifacts/15430185242).
These are scenario stages, not 47 independent feature-parity claims.

The client used development classes plus diagnostic helpers excluded from the
product JAR. Its build provenance compared the compiled production class bytes
with the packaged JAR. The final settings follow-up compared every non-settings
JAR entry with the earlier runtime JAR before reusing that evidence. This supports
the unchanged gameplay implementation; it does not change the earlier launch
into an external packaged-JAR test. See the
[historical build setup](https://github.com/WeepingAngeIs/zInventory-Flow/blob/4c2311789c306a6e1a8dff50a1f53d99d3253681/build.gradle)
and the [pinned reuse verifier](https://github.com/WeepingAngeIs/zInventory-Flow/blob/85d3375bb2c185adb1232de58324a74dbf7ba066/scripts/reuse_verified_runtime.py).

### Final candidate build and settings follow-up

[Run 46526610693](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693),
commit `85d3375bb2c185adb1232de58324a74dbf7ba066`, produced the exact candidate above.
[Artifact 15430147188](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693/artifacts/15430147188)
retains the earlier runtime evidence and adds four settings-only captures. That
visual follow-up opened no world or server session and did not repeat gameplay
tests. The bundle retains 26 original PNGs; four earlier blurred settings images
are explicitly superseded.

### Completed exact-packaged candidate observations

[Run 46817007341](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341),
harness `aab2163ac18334ac9445c565c059b75c6fac90cd`, loaded the exact candidate from
its external mods directory. Physical-file hashes, module ownership and class
CodeSource were recorded by the
[package-provenance helper](https://github.com/WeepingAngeIs/zInventory-Flow/blob/aab2163ac18334ac9445c565c059b75c6fac90cd/parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java).
The [diagnostic driver](https://github.com/WeepingAngeIs/zInventory-Flow/blob/aab2163ac18334ac9445c565c059b75c6fac90cd/parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java)
completed 23 candidate observations and produced 26 original candidate PNGs.

This was a focused disposable fixture with an integrated NeoForge server, real
native screens and automated X11 keyboard/mouse input. It was a development
launch of external packaged mods, not a production-launcher certification.
That attempt's legacy side completed zero scenarios and produced **one failure
PNG** after a loading-to-pause readiness race. The candidate observations can be
retained independently; the legacy failure image is not passing comparator
evidence.

### Completed legacy comparison

[Run 46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221)
launched only the legacy control after the startup readiness guard was corrected.
The completed candidate observations were copied unchanged using the
[pinned reuse verifier](https://github.com/WeepingAngeIs/zInventory-Flow/blob/bdf8d7902934f8516a04d2022b55216c3fc284e6/scripts/reuse_parity_candidate.py).
They remain observations from run 46817007341, not a second candidate execution.
All 23 candidate scenarios satisfied the recorded conservation and protection
checks; 22 of 23 legacy scenarios did. This is a safety-check count, not a count
of 23 successful candidate features. The completed comparison identifies six
missing candidate behaviors, two candidate-only ordinary sorts, shared native
Storage operations, and the failed legacy wheel case described in
[PARITY_RESULTS.md](PARITY_RESULTS.md).

## Requirement-by-requirement coverage

| Requirement | Evidence actually held | Precise remaining limit |
| --- | --- | --- |
| Dedicated server without Inventory Flow | The historical run used a separate, official vanilla 1.21.1 dedicated-server process. Its evidence gate required an empty server mod list, Inventory Flow absent, and independent server-console snapshots. | The completed exact-packaged candidate run used an integrated server. There is no fresh external-JAR dedicated-server A/B and no native-mod NeoForge dedicated-server comparison. Historical gameplay classes are byte-equivalent; the earlier launch scope remains historical. |
| Latency, resynchronization and divergence | Historical dedicated-server traffic passed through a real TCP proxy adding at least 100 ms per direction per stream chunk. A deliberate server inventory mutation stopped automation; conservation and authoritative snapshots were checked. | This is artificial delay applied to real client/server traffic, not a simulated server. The packaged run has no injected latency. No packet-loss, reconnect, jitter or timeout-recovery sweep is evidenced. |
| Chat, search and rename typing | Historical chat coverage opened a real `ChatScreen` programmatically while W remained held and checked suppressed movement. Historical anvil coverage used the real rename field, asserted physical W receipt, and checked no movement or committed rename. The packaged run physically focuses and types into vanilla recipe-book search and actual Storage search, with authoritative server displacement checked. | The packaged run has no chat or anvil scenario. Historical chat did not assert newly received characters. Anvil and Storage movement are disabled for the entire unsupported screen, so those cases do not isolate text-only suppression in an otherwise enabled menu. |
| Other text controls | Historical runtime exercised a synthetic custom screen with a focused text control. Headless policy tests deny unknown screen names. | This is test-defined UI, not verification of proprietary text widgets. Exact-screen denial remains the fallback. |
| Protected slots, components and totals | Historical server fixtures included custom names, enchantment/damage data, equipped armor and offhand items. The packaged comparison records complete server `ItemStack` data and component-keyed totals, including the cursor. Nonempty hotbar, helmet and shield sentinels remain unchanged. All candidate protection checks passed. The legacy experimental-Accessories wheel changed a protected crafting input and its result preview; that failure remains recorded. | No currency/shop/locked/ghost inventory implementation was instantiated. No populated crafting-output extraction challenge is evidenced. The ownership tally excludes native crafting input, so its 23-to-22 stone change in the failed legacy case is incomplete accounting, not proof of item deletion; the raw protected-slot snapshot accounts for the missing stone. Storage proxy mirrors are excluded from ownership totals. The fixture uses synthetic vanilla items, not actual Cobblemon component variants. |
| Unknown screens and actual native menus | Historical runtime rejects a synthetic inventory subclass and attempts Flow operations against every slot in actual Accessories and Storage menus. The packaged run uses actual Accessories variants and Storage with physical input, making their conservative fallback observable. | This does not certify every unknown menu. Original Accessories was opened through its native server API; subsequent measured gestures were physical, but its opening-key path was not tested. Storage withdrawal drag and tablet views are untested. |
| Recipe overlays | Historical focused coverage loaded the recorded EMI/JEI versions. It tested actual search focus/W input, unfocused movement, and physical middle-click sort through the overlay pair. Pointer guards were checked against actual overlay widgets and panels. | No overlays are loaded in the packaged A/B fixture. Historical pointer hit-testing deliberately did not dispatch clicks to overlay controls. JEI was represented through EMI's JEMI bridge. External MezzConfig 0.6.3, Reliable EMI 4.7.12 and separate native-JEI-only behavior are unverified. |
| Held cursor and cancellation | Headless model tests cover held-cursor refusal and conservation at every interrupted click prefix. Historical runtime covers held-cursor sort refusal, outside-click interruption, server divergence and screen change during an active operation. Packaged drag cases include real held cursor stacks and authoritative totals. | The packaged run does not repeat middle-click refusal while already holding a stack, outside-click interruption, or a menu/server change during an active sort. Its held-key close test concerns movement input, not an in-flight inventory transaction. |
| Movement and input release | Packaged ordinary-inventory/chest W movement is confirmed by authoritative server displacement. Both variants pass focus loss and cleanup after physical release. Candidate gameplay keys clear on screen close while W remains held; legacy keys remain active until physical release. | Physical W is the movement/text conflict exercised. Jump, sneak, sprint, alternate movement bindings and deliberate attack/use/drop presses while typing are not separately exercised. Accessories and Storage movement is observed only in the legacy control, establishing a concrete candidate gap. |
| Supported screens, settings and remapping | Packaged physical actions cover ordinary player inventory and chest. Physical Pause → Inventory Flow → movement opt-in is demonstrated. Historical settings captures cover compact/normal layouts, screen controls and examples. Historical sort remapping changed and checked the binding programmatically. | Hopper, dispenser/dropper, barrel and ender-chest entry-point acceptance is not demonstrated by this batch. The packaged run does not walk through Minecraft's key-remapping UI or exercise every per-screen toggle. |
| Full Unyielding pack | The source archive and shipped defaults were audited. Exact selected dependencies were reconstructed for the focused fixture. | Published-pack A/B is unrun, not established to be inaccessible. The available 391-entry archive is reconstructible in principle. Current customized-profile byte identity and live dedicated-server/UI state are separately unavailable. Neither scope is replaced by a focused fixture. |

The historical server and interruption assertions are defined in the
[dedicated-client driver](https://github.com/WeepingAngeIs/zInventory-Flow/blob/4c2311789c306a6e1a8dff50a1f53d99d3253681/src/main/java/dev/anya/inventoryflow/client/CiHarness.java),
[server/proxy helper](https://github.com/WeepingAngeIs/zInventory-Flow/blob/4c2311789c306a6e1a8dff50a1f53d99d3253681/scripts/hosted_server.py)
and [evidence gate](https://github.com/WeepingAngeIs/zInventory-Flow/blob/4c2311789c306a6e1a8dff50a1f53d99d3253681/scripts/check_evidence.py).
Native-menu fallback and overlay assertions are separately defined in the
[optional-screen driver](https://github.com/WeepingAngeIs/zInventory-Flow/blob/4c2311789c306a6e1a8dff50a1f53d99d3253681/src/main/java/dev/anya/inventoryflow/client/CompatCiHarness.java)
and [overlay probe](https://github.com/WeepingAngeIs/zInventory-Flow/blob/4c2311789c306a6e1a8dff50a1f53d99d3253681/src/main/java/dev/anya/inventoryflow/client/OverlayCiProbe.java).

## Labels that must be preserved

- **Headless model checks:** The 23 tests comprise planner and policy checks,
  including 300 randomized model sorts. They have logs/results and **no
  screenshots**. See the [planner tests](https://github.com/WeepingAngeIs/zInventory-Flow/blob/85d3375bb2c185adb1232de58324a74dbf7ba066/src/test/java/dev/anya/inventoryflow/core/ClickPlannerTest.java)
  and [screen-policy tests](https://github.com/WeepingAngeIs/zInventory-Flow/blob/85d3375bb2c185adb1232de58324a74dbf7ba066/src/test/java/dev/anya/inventoryflow/config/FlowConfigTest.java).
- **Synthetic fixture data in real runtime tests:** Test worlds, accounts and
  inventories are disposable fixtures. The Minecraft clients, native screens,
  server interactions and captured frames are real.
- **Programmatic historical gestures:** Earlier item gestures often use direct
  production-runtime calls or programmatic events. The completed packaged
  candidate closes that user-entry-point gap for its named scenarios; it does
  not retroactively make every historical scenario a physical-input test.
- **Bounded conservation findings:** No duplicate/ghost-item claim extends beyond
  the tested sequences and authoritative component totals. Untested custom
  menus and server integrations are not certified by those results.
- **Native ownership of custom menus:** Native Storage favorites and grid
  navigation are not generic Flow sorting or transfers. Accessories automation
  and movement, and Storage movement, remain deliberately inactive in this
  candidate. Any legacy function observed in those scopes must be reported as
  a concrete difference rather than counted as replacement parity.
- **Source and assembly identities:** Reused candidate images and results retain
  their original run and harness commit. A later assembly run may compare them
  with fresh legacy results, but must not claim to have captured or executed
  the reused candidate scenarios again.

## Final-report boundary

The exact packaged candidate has completed the named physical-input scenarios
with authoritative inventory checks and original screenshots. Dedicated-server,
injected-latency, chat/rename and active-operation interruption evidence is
retained from the earlier run on byte-equivalent gameplay classes, with its
original scope and provenance. Published full-pack A/B remains unrun; current
customized-profile/server identity is separately unavailable. The completed
legacy comparator establishes six missing candidate behaviors in native-menu
scopes, and its experimental-Accessories wheel triggers a protected-crafting
failure. Those findings are preserved in the [results](PARITY_RESULTS.md).
The four legacy input mods do not have removal clearance.

This audit changes no installation, profile, server, product source, tests,
workflow, default branch, release or deployment.
