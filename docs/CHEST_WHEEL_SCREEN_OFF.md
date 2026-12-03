# Exact ui.1 per-screen chest wheel disable

Status: **passed on the first hosted attempt**. Setting **Screens → Chests / barrels → Items: off** through actual native UI prevented a normal wheel-down transfer while **global Wheel remained on**. One measured native notch produced zero item operations and zero completed clicks. Source eight and destination five stayed unchanged, as did all 27 chest slots, all 41 player slots, the empty cursor and full item components through normal close and fresh reopen.

One exact enabled control is retained from run 46997589912: the same ui.1 JAR, original settings and pre-gesture item layout transferred one plain apple, chest 8 → 7 and player 5 → 6, with components and protected slots conserved. **The enabled control was reused, not rerun.** Keep all four legacy mods; this establishes only the documented per-screen wheel guard.

## Reconciliation and exact identities

Before the new check, this isolated branch had no active Actions job or open assignment. Existing exact ui.1 wheel OFF evidence disabled the global Wheel feature. Settings-layout evidence clicked/restored the player inventory row but did not exercise a chest wheel gesture with its per-screen permission off. No equivalent exact candidate case was present.

| Item | Value |
|---|---|
| Repository / branch | WeepingAngeIs/zInventory-Flow / inventory-flow/client-prototype-20261130 |
| New per-screen OFF case | [Run 47081828823](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47081828823), success, attempt 1 |
| Tested diagnostic commit | [da817b91d501200c543fa46aa0aade122d5572a0](https://github.com/WeepingAngeIs/zInventory-Flow/commit/da817b91d501200c543fa46aa0aade122d5572a0) |
| Job | 144167465635, standard GitHub-hosted ubuntu-24.04 |
| Consolidated artifact | [15707435641](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/47081828823/artifacts/15707435641) |
| Artifact name | inventory-flow-chest-wheel-screen-off-da817b91d501200c543fa46aa0aade122d5572a0 |
| Original ZIP size / SHA-256 | 19,005,459 bytes / f1f86fb729b961cc98265c2b6455b09471da5ed87a090da02613bfce52cd114e |
| Exact JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2-ui.1.jar |
| JAR size / SHA-256 | 89,010 bytes / eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956 |
| Product source / original build | e94ac847dd42e1e2373abb2238509ad007e3007d / run 46940166133, artifact 15637987463 |
| Actual runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS, Eclipse Adoptium |
| Retained enabled control | [Run 46997589912](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46997589912), diagnostic abc4060bddc705d4c856bca0ec6d881308a4ad39 |

The product JAR was loaded from the fixture's mods directory unchanged and was not rebuilt. Only the separate diagnostic compiled in Actions. Product sources, physical-input helpers, existing passed drivers and the dedicated-server setup remained unchanged.

## Observed native behavior

The non-operator survival fixture player used physical mouse input to arrange the existing approved items and physically right-click the standard single chest. The actual screen/menu were ContainerScreen and ChestMenu, with a valid observed physical block origin.

The player opened Pause → Inventory Flow → Screens and clicked the **Chests / barrels** row. Both the active configuration and its saved file differed only by adding the exact net.minecraft.client.gui.screens.inventory.ContainerScreen entry to disabledScreens. Global Wheel stayed on, direction stayed normal, and all other preferences stayed unchanged. The player inventory screen permission remained enabled. Movement remained globally off; the unchanged “Move: allow” row is a per-screen allowance, not global activation.

| Boundary | Native input and result | Component/protection result |
|---|---|---|
| Retained enabled control, run 46997589912 | One physical wheel-down over chest slot 0; one operation / three server-confirmed clicks | Plain source 8 → 7; player inventory index 10, 5 → 6; all other slots and components conserved |
| New per-screen OFF case, run 47081828823 | One physical wheel-down, delta Y -1.0 at tick 756, chest slot 0; event uncanceled; observed for 60 ticks | Plain source 8 → 8; player index 10, 5 → 5; zero operation/click delta |
| Active menu | Menu ID 2 throughout the measured notch; state ID 1 before and after | All 27 chest and 41 player slots identical, including empty slots and protected sentinels; cursor empty |
| Normal close and fresh reopen | New menu ID 3; per-screen OFF setting still active and global Wheel still on | Authoritative player total 18 / chest total 17, all 35 items across seven identities unchanged; raw server records and client slots agree; no drops |
| Native setting restoration | Physically restored the same chest Items row | Active and saved preferences equal the complete original configuration |

The measured gesture window contained exactly one scroll event and no mouse press, release, drag or keyboard event. The nine custom-named apples, named hotbar stick and compass, helmet and offhand shield were unchanged. The unused Storage cube and chest metadata were unchanged.

All **105 server binary/launch-manifest entries** matched before and after. The dedicated server contained neither Inventory Flow nor the diagnostic mod; server and helper both exited zero. No passing direction/global-OFF/named-stack/full-destination wheel, sorting, Accessories, Storage, settings-size, integrated or legacy matrix was rerun.

## Original evidence

The artifact contains **891 files and 162 original PNGs: five new and 157 retained**. All **851 prior files** were preserved byte-for-byte. Download verification checked the ZIP/JAR digests, retained files and **9,775 nested SHA256SUMS entries**, then compared complete client snapshots, native events, configuration changes, identical raw authoritative before/closed/reopened records, and the exact retained enabled-control baseline.

The five new unedited 1280 × 720 captures all belong to run 47081828823, tested diagnostic da817b91d501200c543fa46aa0aade122d5572a0 and the exact ui.1 JAR above:

| Original artifact path | Scenario | SHA-256 |
|---|---|---|
| candidate/screenshots/chest-wheel-screen-off-settings.png | Native Screens page: Chests / barrels Items off; other item rows remain enabled | e3b19439d98748d63857e104415c0eee3a6ca65bdd28297a9eec20cabff70176 |
| candidate/screenshots/chest-wheel-screen-off-before.png | Hovered ordinary source eight, compatible destination five, named sentinel nine | 3ba5cf699a553dfc689eadf262f828f7c5c2d45a2e73bf45ef42d52faef0f3d1 |
| candidate/screenshots/chest-wheel-screen-off-after.png | Separate original capture after the wheel notch and 60 ticks; identical inventory | 3ba5cf699a553dfc689eadf262f828f7c5c2d45a2e73bf45ef42d52faef0f3d1 |
| candidate/screenshots/chest-wheel-screen-off-after-close.png | World after normal close; raw server records confirm unchanged ownership | cee641ad70b2acf0b6912045e796b7563fea4ea2772007b0d8b0a0bbd36ba453 |
| candidate/screenshots/chest-wheel-screen-off-reopened.png | Fresh chest reopening with original counts, slots and components | 0da55363abd1096fb74dc80f348191dfe2372b65da9eb138e01a0c0d450dc330 |

All five were visually reviewed. The before/after captures have identical bytes because the rendered inventory remained unchanged; the separate original native event log establishes that the wheel notch occurred. The closed-world image matches earlier views of the unchanged fixture but was freshly captured in this run. Item counts/components come from full client and authoritative records.

The chest-wheel-screen-off-summary.json reports scoped_chest_wheel_screen_off_passed with no integrity issues. CHEST_WHEEL_SCREEN_OFF_REPORT.md, index.html, the exact JAR, native events, configuration snapshots, raw server responses, component ledgers and hash manifests accompany the PNGs. The enabled control's original captures and all other retained images keep their actual run/candidate identities. Retained headless-only checks have logs/results and no screenshot; no visual demo substitutes for them.

## Approved inputs and remaining scope

| Dependency | Exact version | SHA-256 |
|---|---|---|
| accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| accessories_compat_layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| cloth_config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| anyastorage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

Anya Storage remains approved source 5a8c11702aacf920d67b5e5e0720e229b06c42a3, run 46172436835, artifact 15274681386. Approved Accessories and Storage were loaded; their menus were not exercised again, and their native/protected custom slots and unsupported generic sorting were not changed.

This verifies the existing per-screen item-disable setting for one ordinary chest wheel transfer. Other per-screen toggles, suppression of drag/sort/movement, other item/component types, repeated notches, reverse preference, overlays, injected latency, legacy-controller coexistence and full Unyielding replacement parity remain outside this case.

No user PC, TEST/live profile, private world/input, paid runner, installation, merge or release was involved. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove Compats.
