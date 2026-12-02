# Compatibility and acceptance scope

This is the implementation matrix. Passing tests are recorded separately in the hosted evidence artifact; an entry here does not assert a runtime pass.

| Surface | Inventory actions | Movement | Limits |
| --- | --- | --- | --- |
| Survival player inventory | Main sort; bounded drag/wheel between main and hotbar | Opt-in | Recipe book must be closed; crafting/equipment/offhand are excluded; hotbar never sorted |
| Vanilla chest/barrel/ender chest | Explicit container or player region | Opt-in | Requires nearby matching block-opening evidence; no disguised shop menus |
| Vanilla hopper, dispenser/dropper | Explicit container or player region | Opt-in | Same block-origin restriction |
| Accessories 1.1.0-beta.53 + owo 0.12.15.5-beta.1 | Left/right drag only in the 27 ordinary main-player slots | Opt-in for the exact self-owned valid original/experimental menu | Experimental slots require visible native component identity; hotbar, crafting, equipment, sidebar, shift-transfer, wheel and sort remain native; focused native controls suppress movement |
| Anya Storage 0.3.0-beta.9-camera | Native protocol and controls retained | Opt-in only for a physically opened cube view | Display proxies are not ordinary slots; search, settings drawer, remote/private/tablet and other views suppress Flow movement |
| Crafting/anvil/furnace/workstations | Vanilla handling | Disabled | Output/fuel/input restrictions and text entry are not inferred |
| Sophisticated storage/backpacks | Native handling | Disabled | Native sort and transfer controls remain intact |
| Creative, spectator, shops, currency, custom/ghost menus | No Flow automation | No unknown-screen movement | Unknown classes cannot be enabled by config; hidden server semantics cannot be certified client-side |
| EMI/JEI | Read-only hover/focus bridge | Suppressed while search focused | Unknown runtime replacement or reflection failure disables affected Flow controls |
| REI/unverified overlays | No Flow automation | Disabled | Explicit adapter not supplied |

The four old mods must be absent only in the candidate side of the disposable acceptance fixture; the separate legacy control loads all four. Keep them in the user's existing pack. Inventory Flow suppresses overlapping controllers when Mouse Tweaks or InvMove is detected; it does not uninstall them. Do not run both input controllers in one process to judge parity.

## Required evidence gates

1. Hosted Java 21 compile and meaningful planner tests, including randomized component/count conservation and interrupted click prefixes.
2. Real NeoForge 21.1.249 client connected to a separate dedicated 1.21.1 server without Inventory Flow, including latency, exact component preservation, bounded sort, wheel direction, drag and cancellation.
3. Actual screenshots of settings at small/normal GUI size, inventory before/after sort, container/drag, typing suppression and unknown-screen fallback. Each capture is tied to its scenario, commit and Actions run.
4. Actual Accessories and version-matching Anya Storage physical-input A/B for the six native parity gaps, plus protected-slot and input-release guards. Read the exact results and remaining native scope in [the beta.2 follow-up](NATIVE_PARITY_FOLLOWUP.md); a matching no-op is not a replacement feature.
5. Full current Unyielding pack acceptance against its real dedicated-server setup, using disposable test data, with the four old mods disabled and Accessories/Anya Storage retained. This gate is not replaced by a small synthetic CI fixture.

Headless unit checks have logs/results and **no screenshot**. A settings/demo capture is not evidence for a network or full-pack test. The consolidated artifact retains original captures and explicit scopes.

The subsequent [Storage dedicated case](STORAGE_DEDICATED.md), run 46933658999, passed one native physical right-click withdrawal from an ordinarily placed self-owned cube with the unchanged beta.2 JAR and exact approved packages. Source 7 became 6; the player gained exactly one item with its original components; all 57 owned items across 10 identities, other stacks and metadata remained consistent after close and physical reopen. Storage retains its own transfer/destination policy, including an available hotbar destination. This is not generic Flow proxy-slot support, a permission-denial test or full native dedicated parity. Four fresh captures and all retained evidence are in artifact 15636527369.

The [native dedicated continuation](NATIVE_DEDICATED.md), run 46868761315, passed one physical Accessories protected-slot gather with the exact external beta.2 JAR against a separate unchanged NeoForge server with the approved Accessories/Anya Storage packages and no Inventory Flow or diagnostic server mod. It proved authoritative item/component conservation after close and native reopen and matched the retained integrated observation. Its three fresh originals and the retained batch are in artifact 15597087742. This does not complete the native dedicated matrix or the full-pack gate; no Storage UI gesture, new latency test or legacy launch was added.

The historical beta.1 focused overlay fixture loaded the exact recorded EMI and JEI versions with JEI's embedded MezzConfig 0.5.6 and fresh overlay settings. The uploaded profile log also records external MezzConfig 0.6.3 and Reliable EMI 4.7.12; those broader interactions are not established by that fixture. The observed JEI ingredient overlay is EMI's JEMI bridge, so this is not a separate native-JEI-only acceptance test. These historical results do not certify beta.2 native Accessories/Storage overlay interactions.

The published Unyielding 1.0.15 archive is accessible and reconstructible in principle from its 391 pinned CurseForge entries plus overrides. It contains no complete installed mod directory or current root `options.txt`. The customized profile log includes additional candidate mods, and its complete current byte inventory and server/UI state were not exported. A reconstructed published-pack A/B run and current customized-profile parity are distinct remaining gates; neither is claimed here.

## Safe interruption behavior

An unexpected change cancels remaining clicks. The client never guesses a rollback destination or fabricates a recovery stack. A temporary stack may remain on the real server cursor; place it manually or close the menu for vanilla return. A competing mouse click cancels and is consumed once, preventing an outside click from accidentally dropping that cursor. Inspect the result before clicking again.

Sorting uses registry IDs, consolidates only exact component matches and excludes the hotbar. It is intentionally slower under latency because each click waits for an authoritative response. Mouse/scancode movement bindings and InvMove's background hiding are parity limitations.
