# Cutover and rollback — instructions only

No pack, installation, save, live server or TEST profile has been changed by this work.

Do not remove the four old JARs until the relevant hosted evidence and the complete pack acceptance gate pass. Accessories and Anya Storage must remain installed.

The [historical packaged comparison](PARITY_RESULTS.md) identified six missing
beta.1 behaviors. The [beta.2 native follow-up](NATIVE_PARITY_FOLLOWUP.md) records
the bounded fixes and their exact new evidence separately. Its scope does not
clear the remaining full-pack, native overlay, supported-entry-point and
current-profile dependency-identity gates. The original legacy wheel failure
remains recorded: it changed a protected crafting input, a behavior Flow must
not reproduce. These documents do not authorize changes to a live or TEST profile.

The [native dedicated check](NATIVE_DEDICATED.md) now proves one physical
Accessories protected-slot gesture and authoritative conservation with the
unchanged packaged candidate. The broader native dedicated and full-pack gates
remain incomplete. This scoped pass does not authorize removing the old mods.

## Isolated acceptance procedure

1. Duplicate the intended pack into an independently named disposable test profile and preserve its current mod list, `options.txt` and configs. Record the actual client/server versions and JAR hashes. This document does not authorize or perform that installation.
2. In that disposable profile only, disable Mouse Tweaks 2.26.1, Mouse Tweaks x Accessories Fix 1.4.0, InvMove 0.9.3 and InvMove Compats 0.5.0 together. Retain Accessories, its compatibility layer, Anya Storage, recipe overlays and all ordinary pack dependencies. Install only the exact checksum-identified Inventory Flow test JAR.
3. Verify normal/manual clicks first. Check existing mouse directions, shift-drag, held-cursor handling, sort remapping, per-screen disable and GUI scales. Test component-rich items: named/enchant/damaged tools, containers with contents and modded data. Keep interactive bundle-like items on the vanilla fallback path.
4. Use nonvaluable fixture items in main inventory, chest, hopper and dispenser regions. Verify totals before/after, hotbar/equipment protection, no outside drops during automation, menu-close return, lag, resync, inventory updates from another source and cancellation.
5. Test typing and movement using actual current key mappings, including Left Control sneak/Left Shift sprint if unchanged. Check EMI/JEI search, chat, rename, custom fields, window focus changes and closing the inventory while holding keys.
6. Open the actual Accessories, Anya Storage and Sophisticated screens. Their specialized controls must retain their native behavior. Flow drag is limited to the exact supported Accessories main-player region; its native movement support is version/view bounded. Verify every required legacy behavior outside that scope separately. Disabled Flow actions are not replacement parity.
7. Connect the disposable client to an approved isolated copy of the intended server without Inventory Flow installed. Never use valuable player inventories to stress-test an unaccepted candidate.

Record each result with the exact JAR hash, client/server versions, scenario and screenshot/log evidence. Stop if the server changes slot semantics or if the client cannot verify focus/overlay state.

## Rollback

Close the open menu and disconnect normally. Remove Inventory Flow from the disposable profile, restore the same four prior JARs and the preserved configs/options, then restart the client. Inventory Flow adds no saved-world item format or server data to migrate. Its own preferences are in `config/inventoryflow-client.json`; retain or remove that file as desired. No server installation is needed for rollback.
