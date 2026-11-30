# Unyielding configuration evidence

Read-only inspection, 2026-11-30. These are shipped defaults and uploaded log evidence, not a claim about the current active `options.txt` or live profile.

| Source | SHA-256 |
| --- | --- |
| Cobblemon Unyielding 1.0.15 ZIP | `a8675046c89baef05428269218160e121f1452e7bf6c7ce07f1cb1b171dcc27e` |
| Cobblemon Unyielding 1.0.14 ZIP | `e8ca8063be848a7e7658eb7bc8cd0dc08da06cf5b8e33f7fe7e3ddac23f5e0a0` |
| Uploaded November 28 client log | `c2dc32dcb549c868de5bab01eb3a93ad5ba535c5cce733964b3e9db1e68e3816` |
| `overrides/config/MouseTweaks.cfg` (identical in both packs) | `4069ce1a439d8c37453c1b1e9f2037e0942674c7e48723a39b37eab245792ad4` |
| `overrides/config/invmove.json` | `b4306cfc19619ad78fad885566aabd12e642956c1bd8a11b533b5f37cd451621` |
| `overrides/config/defaultoptions/keybindings.txt` | `62b2631cf3c30dcf82c7896d28e42e304398f70d0f548f2f40973a9a6480cfbe` |

The pack manifest targets Minecraft 1.21.1 and NeoForge 21.1.249. It references 391 CurseForge files; the ZIP is not a complete installed, launchable copy of the full pack.

## Mouse and movement defaults

Mouse Tweaks enables RMB drag, LMB drag with and without an item, and wheel transfers. `WheelSearchOrder=1` means last-to-first pull search; `WheelScrollDirection=0` means down pushes/up pulls; `ScrollItemScaling=0` accumulates proportional fractional scroll. Inventory Flow preserves these directions and matching preferences with its own click planner.

InvMove enables movement and jump, uses `Maintain` sneak and `Pressed` flight sneak, disallows dismount, and enables text-field protection. Its unknown-screen default and many per-mod entries are enabled. Inventory Flow deliberately starts movement off and keeps unknown screens denied, as required by the new safety brief. Background hiding is not reproduced.

| Action | Shipped key |
| --- | --- |
| Movement / jump | W A S D / Space |
| Sneak / sprint | **Left Control / Left Shift** |
| Inventory | E |
| Accessories | F12 |
| SophisticatedCore sort | Middle mouse |
| SophisticatedCore transfers | `[` / `]` |
| InvMove toggle | Unbound |
| JEI search / overlay | Control+F / Control+O |

Inventory Flow reads active Minecraft bindings. Shift as a GUI transfer modifier is separate from the current sneak binding. Middle click over specialized or recipe-overlay controls is not treated as a sort request.

## Versions reported by the supplied log

| Mod | Version |
| --- | --- |
| Mouse Tweaks | 2.26.1 |
| Mouse Tweaks x Accessories Fix | 1.4.0 |
| InvMove | 0.9.3 |
| InvMove Compats | 0.5.0 (the filename contains `+1.21.8-NeoForge`) |
| Accessories | 1.1.0-beta.53+1.21.1 |
| Accessories Compatibility Layer | 0.1.12 |
| Anya Storage | 0.3.0-beta.9-camera |
| EMI / JEI / Reliable EMI | 1.1.24+1.21.1+neoforge / 19.56.0.441 / 4.7.12 |

## Accessories and Anya Storage

The exact Accessories beta.53 JAR inspected has SHA-256 `10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0`. The pack selects `EXPERIMENTAL_V1`, permits slot scrolling and sidebar crafting. Its menu has crafting at 0–4, ordinary player slots at 5–40, offhand at 41 and dynamic equipment afterward. Its quick-move routing can equip items. Those offsets are evidence, not a permission to automate arbitrary mod slots. This candidate does not enable that adapter.

A version-matching Anya Storage beta.9 source and test artifact were found at commit [`5a8c11702aacf920d67b5e5e0720e229b06c42a3`](https://github.com/WeepingAngeIs/zSortange/tree/5a8c11702aacf920d67b5e5e0720e229b06c42a3), [existing hosted run 46172436835](https://github.com/WeepingAngeIs/zSortange/actions/runs/46172436835), artifact `15274681386`. The artifact ZIP digest is `a1e33b6e23da6df9596c55e2e913882c05e6f79eb0ab80d879effdca8d4a3895`; this is not the inner JAR hash. A version match alone does not prove byte-for-byte identity with the current installed JAR.

Storage's slots are display proxies, including its displayed player rows and hidden extended slots. Vanilla pickup/place is rejected; its own protocol applies session, revision and permission checks. Its screen reserves wheel scrolling and middle-click favorites. Inventory Flow hard-denies item actions there. The beta.9 input is registered with `addWidget` and ordinary focus; older beta.7 source did not register it. Tablet-specific blocking remains another reason to keep movement disabled until a complete adapter is verified.

## Optional overlay source references

EMI source is pinned to [`322171ee1d85cb1809bb7afd23d432b685756247`](https://github.com/emilyploszaj/emi/tree/322171ee1d85cb1809bb7afd23d432b685756247); JEI to [`v19.56.0`](https://github.com/mezz/JustEnoughItems/tree/v19.56.0). The bridge reads focus/hover only and never calls an overlay input handler as a hit test. Actual runtime integration still needs the corresponding hosted fixture results.

No original mod implementation, full pack, player data or third-party JAR is bundled with Inventory Flow.
