# Packaged candidate and legacy input parity fixture

This fixture addresses the remaining direct comparison between the **existing
packaged Inventory Flow candidate** and **four separately loaded legacy input
mods**. It does not rebuild the candidate. It is a focused disposable test, not
staging, a live installation, Windows TEST, or full-pack removal clearance.

The only authorized repository is `WeepingAngeIs/zInventory-Flow`, on branch
`inventory-flow/client-prototype-20261130`. Preparation is restricted to that
branch on GitHub-hosted Actions; the workflow uses the standard free hosted
runner. Minecraft is **1.21.1**, NeoForge is **21.1.249**, and Java is **21**.

## Candidate identity

| Property | Exact value |
| --- | --- |
| File | `inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar` |
| Size | 79,242 bytes |
| SHA-256 | `ba4f4457ffe9fac527bbb4af701278334546889b65bc737da31023025749dbd3` |
| Candidate source commit | `85d3375bb2c185adb1232de58324a74dbf7ba066` |
| Existing build run | [46526610693](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46526610693) |
| Existing evidence artifact | `15430147188` |
| Artifact ZIP SHA-256 | `ee32090324b8af40719ae2d98e744942d200f8371fd14a31a9870a9abdf94622` |
| Exact ZIP member | `build/libs/inventory-flow-neoforge-1.21.1-0.1.0-beta.1.jar` |

The new test harness has its own tested commit and Actions run. These identify
the harness and captures; they must not replace the candidate's original source
commit. `fixture-provenance.json` records both identities. The deliverable under
`parity-evidence/jar/` is a byte-for-byte copy of that candidate, never a new
build or a repackaged dependency bundle.

## Completed comparison outcome

[Run 46819532221](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221)
at diagnostic commit `bdf8d7902934f8516a04d2022b55216c3fc284e6` completed the
legacy client's 23 observations and reused the completed candidate's 23
observations without changing their original files or provenance.
[Artifact 15575572829](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46819532221/artifacts/15575572829),
named `inventory-flow-packaged-parity-bdf8d7902934f8516a04d2022b55216c3fc284e6`,
contains 51 original PNGs: 26 candidate captures from run `46817007341` and
25 fresh legacy captures. Its ZIP SHA-256 is
`bff0a47189b3299c0cb64b5770f220c5dbee2b97aeac70287909b245faf2aaf9`.

**The workflow remains failed and removal is not cleared.** Six measured
legacy behaviors were absent in the candidate. One legacy experimental
Accessories wheel case also changed a protected crafting input. The original
conservation tally excluded that custom input, so its reported one-stone
deficit is an accounting limitation, not evidence of deletion or duplication.
The protected crafting-region change is real. Original raw results, assertions,
screenshots and artifact bytes remain unchanged.

See [the completed outcome interpretation](PARITY_RESULTS.md) for the direct
comparison and wheel details, and [the coverage matrix](PARITY_COVERAGE.md) for
what remains historical, simulated, missing or unrun. The following section
preserves the earlier partial attempt and the reason its candidate evidence was
reused.

## Completed candidate evidence and legacy continuation

The second hosted attempt completed the candidate's **23 observations** and
captured **26 original in-game PNGs**. Its legacy launch completed **zero
scenarios** because the diagnostic driver began before the world loading screen
had closed. **That attempt alone did not complete direct legacy parity or
clear removal of the four old JARs.** The continuation above supplies the
previously missing legacy observations.

| Evidence identity | Recorded value |
| --- | --- |
| Hosted attempt | [46817007341](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341) |
| Tested diagnostic commit | [aab2163ac18334ac9445c565c059b75c6fac90cd](https://github.com/WeepingAngeIs/zInventory-Flow/commit/aab2163ac18334ac9445c565c059b75c6fac90cd) |
| Named artifact | `inventory-flow-packaged-parity-aab2163ac18334ac9445c565c059b75c6fac90cd` |
| Artifact | [15572474734](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46817007341/artifacts/15572474734) |
| Artifact ZIP SHA-256 | `174353d0f12a5a423bcdca92f1ee8b7b73dfd088516cc011df51e94134906fa7` |
| Tested product | Exact candidate JAR, SHA-256 and original source commit from the identity table above; no rebuild |
| Candidate captures | 23 scenario frames, one actual settings opt-in frame, and two supplementary input-boundary frames |
| Legacy captures | One original Pause-screen failure frame; no completed behavior comparison |

The artifact's `candidate/result.json`, authoritative `candidate/snapshots/`,
physical-input `candidate/events.jsonl`, and original `candidate/screenshots/`
record the following outcomes. These are **23 completed observations**, not
23 supported functions or 23 matched legacy behaviors.

| Candidate outcome | Count | Observed scope |
| --- | --- | --- |
| Positive function observed | 11 | Inventory gather, right-drag distribution and sort; chest wheel down/up, Shift-left-drag and sort; enabled inventory/chest movement; native Storage favorite and grid-wheel navigation |
| Typing guard observed | 2 | Actual vanilla recipe-book search and actual Storage search received W text with no gameplay input or authoritative movement |
| Inactive or default outcome | 10 | Inventory movement starts off; eight Accessories observations cede control to native menus; Storage movement remains off |
| Component totals conserved and protected slots unchanged | 23 of 23 | Authoritative before/after snapshots for the measured synthetic fixtures |

Supplementary checks separately observed release on physical window focus loss
and on inventory close while W was held. Their two frames and `input_cleanup`
records are boundary evidence; they are outside the 23 scenario counts.
A screenshot records the displayed state, while the input records and server
snapshots establish release, movement and item conservation.

The custom-screen outcomes are material limits. Accessories left-drag picked
up the initial eight apples while the crossed five- and seven-apple stacks
remained. Experimental Accessories right-drag produced destination counts
`[0, 1, 1]` with ten apples still on the cursor, rather than the three-slot
distribution exercised on the ordinary inventory. Accessories wheel transfers,
middle-click sorting and movement remained inactive. Storage retained its
native favorite, grid navigation and text search; Inventory Flow did not enable
movement there. Those candidate-only observations did not establish which
legacy functions would be lost; the completed continuation now establishes
the six differences listed in the results report.

The legacy result records all four expected controllers loaded, followed by
`inventory-movement-default-close-previous` timing out on `PauseScreen`. The
driver had treated player/server availability as world readiness while
`ReceivingLevelScreen` was still present; the subsequent Escape opened the
pause menu. Its `legacy/screenshots/failure-observed-frame.png` remains an
infrastructure-failure capture, not a legacy function result.

The hosted continuation **reused the completed candidate evidence unchanged
and ran only the legacy launch**. The sole scenario-driver correction
added `mc.screen == null` and `mc.getOverlay() == null` to the world-readiness
condition before planning starts. It changes no gesture, fixture content,
assertion or outcome criterion. Reuse verified the source artifact identity
and ZIP checksum, the exact candidate bytes, and the permitted one-line
readiness difference. Imported candidate JSON, logs and original captures keep
their actual run `46817007341` and diagnostic commit `aab2163ac18334ac9445c565c059b75c6fac90cd`;
they are not relabeled as captures or tests from the continuation. The legacy
evidence identifies run `46819532221` and diagnostic commit `bdf8d7902934f8516a04d2022b55216c3fc284e6`.

This completed candidate fixture still uses a disposable **integrated server**,
not the full Unyielding pack or the separately tested dedicated server. Original
Accessories variant selection uses the native server-opening API, while the
gestures inside it are physical. Storage withdrawal/deposit drag and tablet
views, proprietary currency/locked/ghost menus, complete equipment integration,
and absent recipe-overlay integrations are unverified here. Earlier dedicated,
latency, overlay and headless evidence retains its original scope and identity.

## Two isolated launches

Preparation creates fresh `parity-harness/run-candidate` and
`parity-harness/run-legacy` directories. It refuses to reuse a nonempty runtime.
Both use the synthetic fixture username `FlowParityCI`, fresh worlds, the same
sanitized input defaults, and the same native-mod JAR hashes.
When completed candidate evidence is reused, only the legacy client is launched
again; the candidate's original separate runtime remains identified by its
recorded source run.

| Fixture | Input controllers loaded | Input controllers excluded |
| --- | --- | --- |
| Candidate | Inventory Flow 0.1.0-beta.1, exact existing JAR above | All four legacy input mods |
| Legacy | Mouse Tweaks 2.26.1; MouseTweaks x Accessories Fix 1.4.0; InvMove 0.9.3; InvMoveCompats 0.5.0 | Inventory Flow |

The test-only harness must remain separate from the production candidate. Its
observations and disposable-world setup do not add functionality to the
candidate. An assertion that a mod is absent must inspect the launched runtime,
not just assume absence from a download list.

### Legacy artifacts

All four versions and filenames match the supplied November 28 client log.
Their CurseForge coordinates also match the supplied 1.0.15 pack manifest.
For the three legacy JARs obtained from Modrinth, the corresponding exact
CurseForge manifest downloads were independently downloaded and hashed during
the read-only audit; their bytes match. No filename or metadata was altered.

| Legacy mod / declared mod ID | Exact filename | Pack CurseForge project:file | SHA-256 |
| --- | --- | --- | --- |
| Mouse Tweaks / `mousetweaks` | `MouseTweaks-neoforge-mc1.21-2.26.1.jar` | `60089:5637846` | `68e6f4201c5de97b77929a7215c9552495696ca6a3bf3ae4eacc34e135f6cc8b` |
| MouseTweaks x Accessories Fix / `mousetweaks_x_accessories_fix` | `mousetweaks-x-accessories-fix-1.4.0.jar` | `1462896:8291252` | `070f96386db7356dd202511fdbc94ab80771f8b7d221ea8a22fa2cd470314bcb` |
| InvMove / `invmove` | `InvMove-0.9.3+1.21.1-NeoForge.jar` | `581854:7418949` | `e84329e06d40346a88b3eda5985500ded34efad2ad30c43f1dd3a486eff58d1b` |
| InvMoveCompats / `invmove_compat` | `InvMoveCompats-0.5.0+1.21.8-NeoForge.jar` | `581875:7219799` | `4ceb5103eb9f266427d0b8f6dfc4f8454d04b540c5e9107c0bc7942f5cfbd2e0` |

The `+1.21.8` suffix is intentional. The author's [exact InvMoveCompats
version](https://modrinth.com/mod/invmovecompats/version/GjTuFGdp) explicitly
lists Minecraft 1.21 through 1.21.8 and NeoForge. Its JAR declares Minecraft
`[1.21,)`, NeoForge `[21.0.143,)`, Cloth Config `[15,)`, and InvMove `[0.9.1,)`.
The exact InvMove 0.9.3 JAR declares the same Minecraft/NeoForge minimums and
requires Cloth Config 15 or later. All four audited JARs contain Java class
versions no higher than 65, compatible with Java 21. These are metadata and
bytecode eligibility checks; successful runtime loading still needs the hosted
launch results.

Primary download records:

- [Mouse Tweaks 2.26.1 NeoForge](https://modrinth.com/mod/mouse-tweaks/version/9I21YYxf).
- [MouseTweaks x Accessories Fix 1.4.0](https://www.curseforge.com/minecraft/mc-mods/mousetweaks-x-accessories-fix/files/8291252).
- [InvMove 0.9.3 for NeoForge 1.21.1](https://modrinth.com/mod/invmove/version/C7ePwvWW).
- [InvMoveCompats 0.5.0 for NeoForge 1.21.0–8](https://modrinth.com/mod/invmovecompats/version/GjTuFGdp).

### Identical native and supporting mods

| Mod | Exact version | SHA-256 |
| --- | --- | --- |
| Accessories | `1.1.0-beta.53+1.21.1` | `10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0` |
| owo-lib | `0.12.15.5-beta.1+1.21` | `de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d` |
| Accessories Compatibility Layer | `0.1.12` | `d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae` |
| Cloth Config | `15.0.140` | `65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4` |
| Anya Storage | `0.3.0-beta.9-camera` | `7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912` |

Cloth Config is required by the two legacy movement mods. Keeping its exact
bytes in both clients controls this dependency difference; Inventory Flow does
not depend on it. The recovered source log confirms `15.0.140`; the source pack
pins CurseForge `348521:5729127`, byte-identical to the [pinned Modrinth
file](https://modrinth.com/mod/cloth-config/version/izKINKFg).

Accessories Compatibility Layer is the actual pack version from [CurseForge
1315611:7585673](https://www.curseforge.com/minecraft/mc-mods/accessories-compat-layer/files/7585673).
Its metadata requires NeoForge 21.1.191 or later, Accessories beta.53 or later,
and owo 0.12.15.1-beta.6+1.21 or later. This fixture uses the exact audited newer
pins above. The layer also declares the mod IDs `tclayer` and `cclayer`, both
0.1.12. Its inclusion means this A/B fixture's native-mod set is wider than the
earlier three-native-mod safe-fallback fixture; earlier screenshots must retain
their original scope and run labels.

Anya Storage comes from its existing authorized [run
46172436835](https://github.com/WeepingAngeIs/zSortange/actions/runs/46172436835),
source commit `5a8c11702aacf920d67b5e5e0720e229b06c42a3`, artifact
`15274681386`. Its artifact ZIP SHA-256 is
`a1e33b6e23da6df9596c55e2e913882c05e6f79eb0ab80d879effdca8d4a3895`.
Preparation checks the run, artifact identity, expiry, ZIP checksum, packaged
source commit, packaged checksum, and exact JAR hash. It never substitutes a
newer Storage build if the artifact is unavailable.

The supplied log establishes versions and filenames, not byte identity with
the current installed profile. The fixture verifies its downloaded bytes and
pack manifest coordinates; it does not claim to have hashed Anya's live files.

## Audited configuration, without private inputs

The supplied **Cobblemon Unyielding 1.0.15 ZIP** was recovered for read-only
inspection. Its SHA-256 was reverified as
`a8675046c89baef05428269218160e121f1452e7bf6c7ce07f1cb1b171dcc27e`.
Its manifest SHA-256 is
`86df698dfa4367147b4149df00c97c3e892495209bee967023863b14a1341271`.
The manifest confirms Minecraft 1.21.1 and NeoForge 21.1.249. The previously
audited November 28 log was also recovered and its SHA-256 reverified as
`c2dc32dcb549c868de5bab01eb3a93ad5ba535c5cce733964b3e9db1e68e3816`.
Neither private input is uploaded, committed, included in an evidence artifact,
or used as a hosted runtime profile.

Only necessary nonpersonal setting values are transcribed into the fixture
helper. `fixture-provenance.json` records source-member hashes and the hashes
of the generated sanitized settings. Source facts and generated fixture files
are identified separately.

| Input or option | Verified pack value used by this fixture |
| --- | --- |
| Movement / jump | W, A, S, D / Space |
| Sneak / sprint | Left Control / Left Shift |
| Inventory / Accessories | E / F12 |
| InvMove toggle | Unbound |
| Mouse Tweaks drag | RMB, LMB with item and LMB without item enabled |
| Mouse Tweaks wheel | Enabled; last-to-first pull search; down pushes and up pulls; proportional fractional scroll |
| InvMove movement | Enabled; jump enabled; sneak `Maintain`; flight sneak `Pressed`; dismount disabled |
| InvMove typing protection | `textFieldDisables=true` |
| InvMove unknown screens | Default enabled; the actual Accessories experimental-screen entry is also enabled |
| InvMove background hiding | Enabled under the shipped pause-screen policy |
| Accessories screen | `EXPERIMENTAL_V1`; slot scrolling and sidebar crafting enabled |
| Inventory Flow movement | Fresh packaged default **off**, then enabled through the actual in-game settings page for the movement scenario |

The helper preserves the source pack's vanilla InvMove screen settings and the
relevant Accessories entries. It omits unknown-screen entries for absent mods.
The source map has no Anya Storage entry, so the legacy fixture follows its
shipped enabled unknown-screen default there. Unrelated pack assets and the
compatibility mapping for a spell-book mod absent from this fixture are omitted.

This is evidence of **shipped defaults**, not the current personal `options.txt`.
Low render distance, muted audio, fixed GUI scale and onboarding suppression
are disclosed disposable-run presentation settings, not claimed pack defaults.

The generated options file declares Minecraft data version **3955**, matching
the supplied `defaultoptions/options.txt` (SHA-256
`6550a6688efaa8ce342ab389cb57d1dfef0f65a39225655daee68db60e5d81f4`).
The first packaged attempt, [run 46812104777](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46812104777),
omitted that format field. Both launches loaded their exact pinned mods, then
Minecraft's old numeric-key migration rejected modern `key.keyboard.*` bindings.
Neither launch reached a scenario or produced an in-game screenshot; both hit
the external timeout. That failed startup attempt remains failure evidence and
does not count toward parity. The subsequent fixture correction changes no
candidate or dependency JAR bytes.

The diagnostic driver now records startup/world readiness and active-stage
heartbeats, with deadlines below the external launcher limit. The external
launcher preserves the full log and may capture a verified visible Minecraft
window on failure. Such a capture is labeled as an external failure diagnostic,
never as proof of a passed scenario. If no game window can be verified, it
records that there is no screenshot.

## Interpret each comparison at its actual scope

| Scenario | What direct comparison can establish | Deliberate boundary or potential legacy loss |
| --- | --- | --- |
| Ordinary player inventory and chest drag/wheel | Actual input behavior, resulting server-observed stacks, cursor state and totals with each controller set | Protection and cancellation still depend on the exact tested slot region and event sequence |
| Middle click on an ordinary bounded region | Candidate sorting and legacy response to the same physical input | The four removed legacy mods do **not** supply the pack's generic middle-click sort; the pack maps it to SophisticatedCore, absent from this fixture |
| Accessories experimental/original menus | Native menu behavior and each controller's interference or fallback on actual supported mod screens | Fix 1.4.0 intends to suppress wheel transfers, but the observed experimental wheel moved a stone into a protected crafting input; original-variant wheel was unchanged. Flow denies its own item automation here and lacks the demonstrated legacy drag behaviors |
| Accessories or Storage movement | Whether the legacy controller moves and whether candidate safe fallback denies movement | The candidate's denial can be a deliberate loss of a legacy-enabled behavior; a safety pass is not parity for movement |
| Anya Storage wheel and middle click | The native view's scrolling and favorite behavior with each controller set | These are Storage's own inputs and protocol; Flow does not add generic drag, transfers or sorting to its proxy slots |
| Typing and focus changes | Actual vanilla recipe-book search, Storage search and physical focus/close transitions | Chat, rename and other controls retain their separately scoped historical evidence; unexercised proprietary fields and absent integrations remain unverified |

The [Fix author's
description](https://www.curseforge.com/minecraft/mc-mods/mousetweaks-x-accessories-fix)
states that it disables Wheel Tweak in the Accessories GUI. This describes the
intended behavior; the exact fix JAR also declares both screen mixins. The
completed experimental-screen observation nevertheless moved one stone into
native crafting input, while the original variant was unchanged. The runtime
cause of that discrepancy was not captured. Do not treat the experimental
result as an intentional no-op or successful ordinary-region transfer. The
candidate also denies drag and movement that demonstrably work under the
legacy stack; those six differences remain removal blockers even though the
candidate's conservative fallback passed its own protection checks.

InvMove's background hiding is not reproduced by Inventory Flow. InvMoveCompats
has integrations for recipe-overlay search and other mod screens; loading its
JAR without the relevant overlays does not exercise those integrations. This
focused A/B fixture omits EMI, JEI, Reliable EMI and SophisticatedCore. Existing
overlay results retain their original candidate/classpath and run scope; they
must not be relabeled as a new exact packaged A/B test.

No general server support claim follows from the integrated native-screen
fixtures. The separately recorded dedicated-server test must show its own mod
set and Inventory Flow's absence from that server. Storage's native server mod
and protocol remain necessary for its own functionality. Inventory Flow itself
must not bypass those restrictions or manufacture item data.

## Evidence and result rules

`scripts/prepare_parity_fixtures.py --root parity-harness --evidence parity-evidence`
is called only by the authorized hosted workflow. It first downloads all pins
to bounded memory and verifies every hash and exact NeoForge mod version. It
then writes both fresh runtimes and `fixture-provenance.json`. The JSON contains
per-variant `expected_mods`, per-file hashes, source and test commits, exact
source runs, sanitized settings hashes, and explicit limitations.

The downloader authenticates only its fixed GitHub API request. It disables
automatic redirects, strips credentials before following any redirect, accepts
HTTPS only, bounds downloads and ZIP members, rejects unsafe ZIP paths and
symlinks, and never logs signed URLs or network exception text. An expired,
changed or unavailable artifact blocks the fixture rather than selecting an
alternative build.

Original in-game screenshots belong in the single named evidence artifact for
the hosted batch. Each scenario should identify its variant, exact candidate
JAR or legacy hashes, harness commit and Actions run. The result JSON and logs
must distinguish actual physical entry points and input, direct harness calls,
headless checks, skipped steps and failures. A screenshot records the displayed
game state; server snapshots and assertions establish item totals or movement.
A separate visual demonstration cannot substitute for evidence from a
headless-only test, which must explicitly say it has no screenshot.

Only the exact authorized Inventory Flow candidate JAR may be included as a
binary deliverable. No legacy or native dependency JAR, source-pack ZIP, private
log, recording, player data, saved world, credentials or unauthorized assets
belong in the artifact. Original captures are not edited or fabricated.

Preparation success means **the fixture is ready**, not that any parity test
has passed. Hosted test results are authoritative for completed scenarios.
Reuse existing passing runs for unchanged scope. Never clear removal of the
four legacy JARs until direct comparisons cover the required behavior and all
material differences are accepted. Full-pack parity and unknown proprietary
screens remain incomplete until directly verified. Cutover and rollback are
documentation only; this workflow makes no changes to a live or TEST pack,
default branch, release, or installation.
