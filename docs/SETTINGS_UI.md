# Owned settings UI: compact and translucent

**Passed: Inventory Flow's own Controls, Screens and Examples pages keep the
world visible at normal and compact GUI scales.** The previous opaque full-screen
fill was not compliant. This change replaces it with a centered, bounded,
translucent panel and preserves the controls, native scopes and safe defaults.
The Examples tab is the project's owned preview/help surface.

The previous native inventory work had completed successfully before this check
started. This is one new visual/UI check on the existing isolated branch, not a
rerun of the completed gameplay or legacy comparison matrices. Keep all four
legacy mods; removal remains uncleared.

## Exact candidate and hosted evidence

| Property | Identity |
|---|---|
| Exact test JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| JAR bytes | 89,010 |
| JAR SHA-256 | eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product and diagnostic commit | e94ac847dd42e1e2373abb2238509ad007e3007d |
| Successful build/test run | [46940166133](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46940166133) |
| Branch | inventory-flow/client-prototype-20261130 |
| Named consolidated artifact | inventory-flow-settings-ui-e94ac847dd42e1e2373abb2238509ad007e3007d |
| Artifact | [15637987463](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46940166133/artifacts/15637987463) |
| Artifact ZIP bytes | 10,429,075 |
| Artifact ZIP SHA-256 | fd1d57d4396754255f24798f136efd4eac9e9acaec0d538231346800e6e0f688 |
| Contents | 383 files; 100 original PNGs, comprising 12 fresh and 88 retained |
| Result | scoped_settings_ui_passed; no integrity issues |

The exact external packaged JAR loaded from the disposable client's mods
directory. Runtime was Minecraft 1.21.1, NeoForge 21.1.249 and Eclipse Adoptium
Java 21.0.13.1+2-LTS. Build and execution used standard free GitHub-hosted
ubuntu-24.04. There was no local build, game launch or test execution.

The separate stock NeoForge dedicated server contained the same five approved
native dependencies, with no Inventory Flow or diagnostic server mod. All 105
server binary/launch-configuration hashes matched before and after the run;
client, server and helper exited successfully. The pinned owo library used its
normal production debug setting, without a handshake override.

## What changed

Only FlowSettingsScreen.java and the product version changed in production
source. In-game rendering now draws a local panel with alpha 184/255, leaving
the rest of the world frame unobscured. Controls retain their own readable
backing. The title, tabs, page content, status and footer share bounded positions.
Long per-screen labels wrap, and the scrolling Examples content has reserved
space above its hint, save status and footer.

Vanilla and Anya Storage screens were not modified. Remapping still opens the
normal Minecraft key-bind screen. Movement remains off by default; unknown
screens and unknown native versions remain disabled. Storage item actions remain
native and their Flow button remains inactive. Existing release-on-change/close
calls and the non-pausing settings behavior are retained. The no-world background
remains opaque; the requirement and this check concern in-game menus.

The hosted comparison against the original beta.2 JAR found exactly three
changed archive entries: FlowSettingsScreen.class and version-only changes in
META-INF/MANIFEST.MF and META-INF/neoforge.mods.toml. All other **36 packaged
entries, including 33 classes, were byte-identical**. The original comparator was
88,610 bytes, SHA-256
77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7,
from commit 8e12ffb370a04637dd7768b6cd64a794b5a1971f and
[run 46842852072](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072).
The complete per-entry hashes are in jar-equivalence.json.

## Actual rendered input and preservation checks

| Scope | Normal | Compact |
|---|---|---|
| Actual window pixels | 1280 x 720 | 960 x 720 |
| GUI scale | 2 | 3 |
| Logical GUI size | 640 x 360 | 320 x 240 |
| Local panel bounds, left/top/right/bottom | 112 / 53 / 528 / 307 | 16 / 16 / 304 / 224 |
| Physical mouse presses / releases | 11 / 11 | 13 / 13 |
| Physical wheel events | 37 | 37 |
| Sampled world-margin pixels per UI frame | 1,610 | 138 |
| Exact match with unobstructed world reference | 100%; zero RGB delta | 100%; zero RGB delta |

At each size, native XTEST input pressed Escape, clicked the actual **Inventory
Flow** pause-menu button, toggled Drag off and back on, opened vanilla remapping
and returned, toggled the player inventory scope off and back on, paged and
scrolled the Screens list, clicked the disabled Native Storage control, scrolled
Examples to the bottom, and used Done/Escape to return to the world. The driver
did not construct the product screen, call product actions or fabricate widget
events. Read-only reflection observed the loaded settings and widget state.

The diagnostic driver selected window dimensions and GUI scale directly; this
was not a physical Video Settings workflow. Physical F1 temporarily hid the HUD
for stable world-reference comparisons and restored it afterward. Synthetic
vanilla concrete walls and a quartz floor supplied recognizable game geometry;
no private world, account, recording or imported asset was used.

All visible controls fit their panel, button text fit, and controls did not
overlap. Actual frames show readable Examples text separated from the footer at
both sizes, visible world margins and world colors through the translucent
backing. All twelve new PNGs were visually reviewed after downloading the
unchanged artifact. Full artifact, retained-file and screenshot hashes also
matched on inspection.

Read-only authoritative dedicated-server snapshots before and after UI
navigation matched every player inventory slot and its exact saved item
components: **35 items across 7 component identities**. The untouched chest and
native cube were equal, no ground item appeared, the cursor was empty, the
original Flow settings were restored, and physical inputs were released. These
are preservation checks across UI navigation, not a new inventory gesture.

## Original screenshots and their actual scope

All twelve fresh originals are in candidate/screenshots/ and belong to the
exact UI candidate, commit and run above. The artifact's index.html,
settings-ui-summary.json and SETTINGS_UI_REPORT.md identify each image and hash.

| File suffix, for both normal- and compact- | Actual scenario |
|---|---|
| world-reference.png | Unobstructed rendered world at that window size and GUI scale |
| controls.png | Controls after physical toggle/restore and vanilla remap round trip |
| screens.png | Per-screen page after the player-scope setting was physically restored |
| screens-native.png | Native Storage policy remains disabled after paging, wheel and attempted click |
| examples-top.png | Top of the actual owned Examples page |
| examples-bottom.png | Bottom reached by physical wheel; footer remains visible and usable |

The before images were reused without rerunning their jobs. Within this
artifact, the original normal Controls image is
prior/prior/prior/prior/prior/prior/candidate/screenshots/settings-movement-opt-in.png
(1280 x 720, SHA-256
5796864f159cdd16c169a2bcd5e46912240969afcf3bbbef2688007704ef79f9).
It records actual physical settings opt-in, not a paired inventory function.
The original compact Examples image is
prior/prior/prior/prior/prior/prior/dedicated/settings-examples-320x240.png
(640 x 480 pixels, logical GUI 320 x 240, SHA-256
95b37514615004b946e27d044090edfbb234c2f58826d48cac978715e22db459).
It came from a rendered development-client regression against the mod-free
vanilla dedicated fixture: inventory gestures in that historical fixture were
programmatic, with physical movement/focus input. Neither image is a headless
screenshot. Both belong to original run 46842852072, commit
8e12ffb370a04637dd7768b6cd64a794b5a1971f and the beta.2 product hash above.
They visibly document the old opaque full-screen background; they are not new
captures of this UI candidate.

## Exact approved dependencies

| Dependency | Version | SHA-256 |
|---|---|---|
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compat Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

These are the same authorized artifact bytes used for the retained native
checks. Installed live byte identity was not supplied and is not asserted.

## Retained results and remaining limits

All **342 files / 88 original PNGs** from the latest successful
[Storage dedicated run 46933658999](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46933658999)
remain byte-for-byte under prior/, including its complete earlier evidence
chain. Its exact one-item native withdrawal, conservation through close/reopen,
protected slots and ownership results remain documented in
[STORAGE_DEDICATED.md](STORAGE_DEDICATED.md). The earlier Accessories dedicated and
integrated comparison remains in [NATIVE_DEDICATED.md](NATIVE_DEDICATED.md).

Those gameplay results keep their original candidate, commit and run; byte
comparison does not relabel them as newly executed tests of beta.2-ui.1. No
passing inventory matrix, legacy client, latency exercise, headless suite or
full-pack run was repeated for this visual change. Retained headless checks
have logs/results and no screenshot. No claim is made for arbitrary resource
packs, other GUI sizes, full customized Unyielding or recipe-overlay parity.

Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats.
Keep Accessories and Anya Storage. This remains testing only: no pack edits,
TEST/live/PC changes, installed deployment, merge, release or new publication.
The documentation update following the tested commit contains only Markdown and
does not trigger another test job.
