# Inventory Flow: completed packaged comparison

**Do not remove the four legacy input mods on the strength of this candidate.**
The exact packaged Inventory Flow candidate and the four-mod legacy control each
completed 23 physical-input observations. The candidate supplies the tested
ordinary inventory/chest gestures and adds middle-click sorting, but six legacy
behaviors are absent on the native Accessories and Anya Storage screens.
The comparison workflow **failed**, with two safety gates triggered by one legacy
experimental-Accessories wheel observation. This document interprets the
retained evidence; it does not change the raw results or turn that failure green.

## Exact deliverable and evidence identities

| Item | Identity |
| --- | --- |
| Test JAR | `inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar`, 79,242 bytes |
| JAR SHA-256 | `ba4f4457ffe9fac527bbb4af701278334546889b65bc737da31023025749dbd3` |
| Product source | [`85d3375bb2c185adb1232de58324a74dbf7ba066`](https://github.com/WeepingAngeIs/zInventory-Flow/tree/85d3375bb2c185adb1232de58324a74dbf7ba066) |
| Product build | [Run 46526610693](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693), [artifact 15430147188](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693/artifacts/15430147188) |
| Candidate observation run | [46817007341](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341), harness `aab2163ac18334ac9445c565c059b75c6fac90cd` |
| Candidate source artifact | [15572474734](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341/artifacts/15572474734), ZIP SHA-256 `174353d0f12a5a423bcdca92f1ee8b7b73dfd088516cc011df51e94134906fa7` |
| Fresh legacy run and comparison assembly | [46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221), harness `bdf8d7902934f8516a04d2022b55216c3fc284e6` |
| Consolidated artifact | [15575572829](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829), named `inventory-flow-packaged-parity-bdf8d7902934f8516a04d2022b55216c3fc284e6` |
| Consolidated ZIP SHA-256 | `bff0a47189b3299c0cb64b5770f220c5dbee2b97aeac70287909b245faf2aaf9` |
| Observed runtime in both variants | Minecraft 1.21.1; NeoForge 21.1.249; Eclipse Adoptium Java 21, runtime `21.0.13.1+2-LTS` |

The consolidated artifact includes the exact JAR under `jar/`, original
`candidate/` and `legacy/` observations, authoritative before/after snapshots,
launch logs, original screenshots, `fixture-provenance.json`,
`candidate-reuse.json`, `parity-summary.json`, `PARITY_REPORT.md`,
`SHA256SUMS.txt`, and an offline `index.html` evidence gallery.

The passing candidate work was **reused, not rerun**. Its 76 files, including all
26 PNGs, retain their original contents and run/commit metadata. The
[reuse verifier](https://github.com/WeepingAngeIs/zInventory-Flow/blob/bdf8d7902934f8516a04d2022b55216c3fc284e6/scripts/reuse_parity_candidate.py)
pins the source artifact, compares the relevant source and fixture identities,
and permits only the startup readiness correction needed by the legacy launch.
The final assembly run contains 25 fresh legacy PNGs. Its harness commit is not
the product commit and is not the candidate capture commit.

## What was actually launched

Both launches used a disposable fixture on free GitHub-hosted infrastructure.
The isolated ModDevGradle project supplies only a diagnostic driver; product and
native mods are external packaged JARs in the respective mods directories.
Loaded mod versions, physical-file SHA-256 values, module ownership and class
CodeSource establish the candidate's packaged origin. This is a development
launch of external packaged mods, not production-launcher certification. See the
[provenance helper](https://github.com/WeepingAngeIs/zInventory-Flow/blob/bdf8d7902934f8516a04d2022b55216c3fc284e6/parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityProvenance.java).

| Package | Candidate launch | Legacy launch |
| --- | --- | --- |
| Inventory Flow | Exact `0.1.0-beta.1` JAR above | Absent |
| Mouse Tweaks | Absent | `2.26.1` |
| Mouse Tweaks x Accessories Fix | Absent | `1.4.0` |
| InvMove | Absent | `0.9.3` |
| InvMove Compats | Absent | `0.5.0`, the authorized `+1.21.8` filename |
| Accessories | `1.1.0-beta.53+1.21.1` | Identical packaged bytes |
| Accessories Compatibility Layer | `0.1.12` | Identical packaged bytes |
| Anya Storage | `0.3.0-beta.9-camera` | Identical packaged bytes |
| owo | `0.12.15.5-beta.1+1.21` | Identical packaged bytes |
| Cloth Config | `15.0.140` | Identical packaged bytes |

The exact native and legacy hashes are in the consolidated artifact's
`fixture-provenance.json` and each variant's loaded-package records. Accessories
SHA-256 is `10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0`;
Anya Storage SHA-256 is
`7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912`.

The clients rendered real Minecraft screens and received automated X11 mouse and
keyboard input. Ordinary inventory opened with the audited E binding;
experimental Accessories opened with the audited F12 binding; chest and Storage
opened by physical right-click on owned fixture blocks. Original Accessories
was selected through its native server opening API, so its opening-key path is
not proven; the measured gestures inside it were physical. Server helpers
created/reset owned fixture inventories and recorded authoritative state. They
did not stand in for the measured drag, wheel, sort, movement or typing actions.
The runtime scope is defined in the
[driver](https://github.com/WeepingAngeIs/zInventory-Flow/blob/bdf8d7902934f8516a04d2022b55216c3fc284e6/parity-harness/src/main/java/dev/anya/inventoryflow/parity/ParityDriver.java).

## Results of all 23 paired observations

Counts and distances below come from each variant's `result.json` and server
snapshots in [the consolidated artifact][comparison-artifact]. A shared observed
function establishes the named bounded behavior, not identical behavior under
every item, timing or screen configuration. Distances are rounded authoritative
horizontal displacement in blocks for the recorded input interval.

| Scenario ID | Candidate observation | Legacy observation | Interpretation |
| --- | --- | --- | --- |
| `inventory-movement-default` | 0 blocks | 3.018 blocks | Intentional default difference; candidate movement starts off. |
| `inventory-movement-enabled` | 3.018 blocks after physical settings opt-in | 3.018 blocks | Movement demonstrated in both. |
| `inventory-left-drag-gather` | Cursor 20 apples; three sources empty | Same | Gather demonstrated in both. |
| `inventory-right-drag-distribute` | Destinations `[1,1,1]`; cursor 9 | Same | Distribution demonstrated in both. |
| `inventory-middle-click-sort` | Bounded region changed, merged and ordered; empty cursor | No sort | Candidate-only function in this four-mod comparison. |
| `inventory-search-typing` | Search receives `www`; 0 blocks | Same | Typing guard demonstrated in both. |
| `chest-wheel-down` | Hovered stone 8→7; chest 15→16 | Same | One-item transfer demonstrated in both. |
| `chest-wheel-up` | Hovered stone 8→9; chest 15→14 | Same | Reverse one-item transfer demonstrated in both. |
| `chest-shift-left-drag` | Chest receives 8 apples and 5 stone | Same | Quick-move drag demonstrated in both. |
| `chest-middle-click-sort` | Bounded region changed, merged and ordered; empty cursor | No sort | Candidate-only function in this four-mod comparison. |
| `chest-movement-enabled` | 2.262 blocks | 2.262 blocks | Movement demonstrated in both. |
| `accessories-experimental-left-drag-gather` | Cursor 8; source counts `[0,5,7]` | Cursor 20; `[0,0,0]` | Missing candidate behavior 1: legacy gather. |
| `accessories-experimental-right-drag-distribute` | Destinations `[0,1,1]`; cursor 10 | `[1,1,1]`; cursor 9 | Missing candidate behavior 2: legacy distribution. |
| `accessories-experimental-wheel-down` | Hovered stone stays 8; protected region unchanged | Hovered stone 8→7; protected crafting region changes | **Safety failure.** Raw function flags are both false; this is not a matching no-op. |
| `accessories-experimental-middle-click` | No sort | No sort | Sort demonstrated in neither. |
| `accessories-experimental-movement-enabled` | 0 blocks | 3.018 blocks | Missing candidate behavior 3: movement. |
| `accessories-original-left-drag-gather` | Cursor 8; `[0,5,7]` | Cursor 20; `[0,0,0]` | Missing candidate behavior 4: legacy gather. |
| `accessories-original-wheel-down` | Hovered stone stays 8 | Same | Item-transfer function demonstrated in neither; not a positive feature pass. |
| `accessories-original-movement-enabled` | 0 blocks | 3.018 blocks | Missing candidate behavior 5: movement. |
| `storage-middle-click-favorite` | Diamond becomes a favorite | Same | Native Storage function preserved in both. This is not sorting. |
| `storage-wheel-navigation` | First grid slot 0→12 | Same | Native Storage navigation preserved in both. This is not item transfer. |
| `storage-search-typing` | Search receives `ww`; 0 blocks | Search receives `www`; 0 blocks | Both receive actual text and suppress movement; text repeat counts differ. |
| `storage-movement-enabled` | 0 blocks | 2.200 blocks | Missing candidate behavior 6: movement. |

The raw classifier totals are nine shared functions, two shared typing guards,
two candidate-only sorts, one default-configuration difference, six legacy
functions absent in the candidate, and three `neither_observed` rows. One of
those three rows is the failed experimental wheel case; its false function flag
does not erase the observed protected-slot mutation.

The two candidate-only sorts establish a function beyond these four input mods.
They do not establish that the full pack has no other sorting provider; the
pack's SophisticatedCore sorting was outside this fixture.

Inventory Flow intentionally leaves Accessories and Anya Storage custom menus
to their native handlers, including the displayed player-inventory portions of
those custom menus. That conservative policy preserves native Storage favorites
and wheel navigation, but it does not preserve all legacy automation. The six
rows above are directly observed losses if this candidate replaces the four
legacy mods. Calling these menus "native" does not make those losses parity.

## Why the workflow remains failed

Both variant drivers reached `completed_observations`. All 23 candidate scenarios
satisfied their recorded item/component-conservation and protected-slot checks.
The legacy control satisfied those checks in 22 of 23 scenarios. The
[comparison gate](https://github.com/WeepingAngeIs/zInventory-Flow/blob/bdf8d7902934f8516a04d2022b55216c3fc284e6/scripts/summarize_parity.py)
reported exactly these two issues for `legacy/accessories-experimental-wheel-down`:

- Item/component conservation was not proven by the recorded ownership tally.
- Protected-slot preservation was not proven; the protected crafting region
  actually changed.

The authoritative snapshots explain what happened more precisely than either
the top-level count or the image alone:

| Owned location or computed result | Before the legacy wheel | After the legacy wheel |
| --- | --- | --- |
| Player stone stack | 8 | 7 |
| Physical chest stone, unchanged elsewhere in fixture | 15 | 15 |
| Accessories crafting input, menu index 1 | Empty | 1 stone |
| Accessories crafting result, menu index 0 | Empty | 1 stone-button preview |
| Owned stone total including crafting input | 23 | 23 |
| Harness ownership tally, which omitted crafting input | 23 | 22 |

These values are retained in
`legacy/snapshots/accessories-experimental-wheel-down-before.json` and
`legacy/snapshots/accessories-experimental-wheel-down-after.json`. Inspection of
the exact pinned Accessories JAR identifies index 0 as `ResultSlot` and indices
1–4 as `TransientCraftingContainer` inputs. The result-slot button is a computed
recipe preview; it is not an additional owned item to add to the stone ledger.
The known stone inventory therefore remains 23 when the actual crafting input
is included. The raw tally's 23→22 change is **incomplete accounting, not proof of
an item being deleted or duplicated**.

The protected-region failure remains concrete: a wheel action moved a stone
into a crafting input the harness required to remain unchanged. No result was
taken. The screenshot's crafting sidebar was closed; the destination is proved
by the authoritative snapshot and native slot layout, not by a visible slot in
that frame alone. The raw result's scope note says the Accessories fix disables
wheel behavior. The fix declares cancellation, but the experimental-screen
action was not suppressed in this observation. Its cause was not captured;
that scope note cannot override the measured state.

The original `conservation_passed: false`, `protected_unchanged: false`, raw
`neither_observed` classification and failed workflow status remain unchanged.
This interpretation neither certifies that legacy action as safe nor asserts
that Inventory Flow caused it; Inventory Flow was absent from the legacy JVM.

## Movement release and typing details

Both variants received physical W input, suppressed movement while the tested
search field received text, and released movement state when the window lost
focus. Both cleaned up after physical key release. The held-key screen-close
probe distinguishes them: Inventory Flow cleared gameplay movement state when
the inventory closed while W remained physically held; the legacy control kept
that state active until the physical key was released. These are supplemental
`input_cleanup` observations with their own captures, not extra paired feature
rows or an unreported infrastructure failure.

Inventory Flow's movement default was enabled through the real Pause → Inventory
Flow settings page before the positive movement cases. Its initial off state is
a deliberate opt-in choice. In Storage, movement is disabled for the whole
custom screen in this candidate, so successful search suppression there does
not isolate a text-only guard in an otherwise movement-enabled menu.

## Original screenshots and prior evidence

[The named consolidated artifact][comparison-artifact] contains **51 original
in-game PNG captures**. Its gallery and capture index identify each scenario,
actual run, harness commit, exact candidate JAR where applicable, and image hash.
There are no generated substitute images:

- `candidate/screenshots/`: 23 scenario frames plus settings opt-in, focus loss
  and held-key close, all captured in run 46817007341 and reused unchanged.
- `legacy/screenshots/`: 23 scenario frames plus focus loss and held-key close,
  freshly captured in run 46819532221.

Frames show rendered state. Authoritative item totals, input receipt and key
release come from the paired logs/snapshots, not from pixels alone. The imagery
uses disposable fixture data and contains no real player data or credentials.

The earlier [run 46524399019](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46524399019)
and [artifact 15430185242](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46524399019/artifacts/15430185242)
remain the original dedicated-server, latency, interruption and focused-overlay
evidence. The final candidate
[build artifact 15430147188](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693/artifacts/15430147188)
retains that evidence and adds four settings-only visual captures. Those visual
settings checks did not open a world or test gameplay. The historical 23
headless checks have results/logs and **no screenshots**. Historical gameplay
ran development classes whose non-settings product bytes were verified against
the final JAR; it is not relabeled as a fresh packaged-entry-point test.

Two failed setup attempts remain visible in the history. Run
[46812104777](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46812104777),
commit `30610df40501b3a66443cbc034af1f2449e926f5`,
[artifact 15573112574](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46812104777/artifacts/15573112574),
loaded the exact mod sets but reached zero scenarios and produced no screenshot
because fixture options lacked the version field. Run 46817007341 subsequently
completed the candidate but its first legacy launch stopped at a loading/pause
readiness race, with zero legacy scenarios and one diagnostic failure PNG.
That legacy failure image is not part of the final 25 captures from the completed
legacy observation run, and the candidate was not rerun to repair it.

## Remaining acceptance boundary

The [coverage matrix](PARITY_COVERAGE.md) records the exact scope of every
requirement. This batch uses an integrated NeoForge fixture and native packaged
mods. Separate dedicated-server operation without Inventory Flow, injected
latency/resync, chat/rename and interruption during an active inventory
operation rely on the earlier byte-equivalent gameplay evidence, with that
earlier launch and input scope preserved. They were not freshly repeated using
the packaged A/B entry point.

No recipe overlay was loaded in this packaged comparison. Currency, locked and
ghost implementations, proprietary text widgets, actual Cobblemon item
components, Storage withdrawal/tablet views, and every otherwise-supported
container type were not covered here. The exact unknown-screen denial remains
the candidate's conservative fallback.

**Published full-pack A/B remains unrun, not established to be inaccessible.**
The available published archive is reconstructible in principle. Identity of
the current customized live profile and dedicated-server/UI state is separately
unavailable. Neither scope can be inferred from this focused fixture. Together
with the six directly observed missing behaviors, those limits prevent removal
clearance. [Cutover and rollback](CUTOVER.md) remain documentation only; no
installation, profile/server change, merge, release or deployment was performed
by this comparison.

[comparison-artifact]: https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829
