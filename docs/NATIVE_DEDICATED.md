# Native protected-slot gesture on a separate dedicated server

**Passed for the selected Accessories case.** The unchanged packaged beta.2
candidate completed physical left-button gathering across populated protected
native slots on a separate, unchanged NeoForge dedicated server. The result
matches the retained integrated-server observation. This closes that specific
client/server coverage gap; it does not clear full-pack replacement or removal
of any of the four legacy mods.

The later [Storage dedicated continuation](STORAGE_DEDICATED.md), run 46933658999,
adds one physical native one-item withdrawal with exact player/cube conservation
through close and reopen. It retains this Accessories evidence without rerunning
it. The Storage exclusions below describe this earlier Accessories-only run.

## Exact candidate and hosted evidence

| Property | Value |
|---|---|
| Product JAR | inventory-flow-neoforge-1.21.1-0.1.0-beta.2.jar |
| Product bytes | 88,610 |
| Product SHA-256 | 77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7 |
| Product/build commit | 8e12ffb370a04637dd7768b6cd64a794b5a1971f |
| Original build | [Run 46842852072](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46842852072), artifact 15585439866 |
| Successful dedicated run | [Run 46868761315](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46868761315), completed successfully |
| Diagnostic harness commit | a34040012efc4906d6359341eb3bf7d99f698d1d |
| Consolidated artifact | [Artifact 15597087742](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46868761315/artifacts/15597087742) |
| Artifact name | inventory-flow-native-dedicated-a34040012efc4906d6359341eb3bf7d99f698d1d |
| Archive bytes | 8,617,983 |
| Archive SHA-256 | 85ecf18b56d2df73eb594df7ed2108a557cb9c78867dee79e0de52165defd35e |
| Archive contents | 300 files; 84 original game PNGs: 3 fresh and 81 retained |
| Environment | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21; standard GitHub-hosted ubuntu-24.04 |
| Branch | inventory-flow/client-prototype-20261130 |

The product was downloaded and hash-checked, not rebuilt. Only the separate
client diagnostic driver was compiled. The server used the official NeoForge
distribution and the five unchanged native packages below, without Inventory
Flow or any diagnostic server mod. Its binary and launch-configuration hashes
matched before and after the case. Server startup, shutdown, diagnostic client
and evidence integrity checks all passed.

## One physical gesture and authoritative conservation

The actual F12 binding opened
io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen. Physical
clicks exposed its crafting panel and placed two stone into the real crafting
input, producing a populated output preview. A held left mouse button crossed
the ordinary apple stacks and the visible output, crafting input, native helmet
wrapper, hotbar sentinel and differently named apple stack. The captured event
counts are one press, seven drags and one release; native topmost hovered-slot
identity was checked. No simulated item gesture or direct server-menu injection
was substituted for this interaction.

| Check | Observed result |
|---|---|
| Ordinary main-player gather | 8 + 5 + 7 apples became cursor 20; all three source slots emptied |
| Populated crafting input and output | Unchanged during gathering; output preview was excluded from owned-item totals |
| Native equipment wrapper | Actual AccessoriesArmorSlot / SlotAccessContainer found and left unchanged |
| Hotbar, equipment, offhand and named components | Preserved; the separate nine named apples were not gathered |
| Native client component ledger | Identical owned item/component totals before and after the gesture |
| Authoritative dedicated inventory after close | All 35 owned items and all 7 exact item/component identities conserved |
| Normal close and native reopen | Cursor and crafting returned once; reopened full player inventory exactly matched the server |
| Physical chest and Anya Storage cube | Full authoritative block-entity SNBT unchanged |
| Ground items | No dropped item entities appeared |
| Input cleanup | Physical inputs released; final menu closed |

The synthetic fixture was prepared using ordinary operator commands. After
setup, the console bridge issued read-only inventory, block-entity and ground-item
queries. The server console does not expose the open menu's cursor directly;
cursor/crafting observations therefore come from the actual native client, with
authoritative conservation checked after normal close and full native reopen.
The raw responses and snapshots are included, rather than treating a screenshot
or a client-side total as the sole server proof.

## Original captures and retained comparison

These three unedited 1280 x 720 PNGs belong to run 46868761315, harness commit
a34040012efc4906d6359341eb3bf7d99f698d1d and the exact product SHA above:

| Artifact path | Scenario |
|---|---|
| candidate/screenshots/native-before.png | Actual dedicated native menu, populated protected slots, before gathering |
| candidate/screenshots/native-after.png | Actual menu after physical gathering; cursor contains 20 apples |
| candidate/screenshots/native-after-resync.png | Actual reopened native menu; cursor/crafting empty and inventory reconciled |

The retained integrated counterpart is the completed
accessories-experimental-protected-slot-crossing case from
[run 46846640100](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46846640100),
harness e3c915fa208f6a5704c8cd566a77a7c5a0069135. It used the same product JAR,
screen, physical gesture and protected-slot criteria, and also observed cursor
20 with unchanged protected slots and component totals. Its raw result is at
prior/prior/prior/candidate/result.json in this bundle. That workflow remains
failed for its later, unrelated cleanup assumption; its completed guard is not
relabeled as an overall workflow pass.

No integrated matrix or separate legacy launch was repeated. All 266 files from
the immediately preceding artifact were retained byte-for-byte, including its
failed initial join. After downloading the final archive, all 266 retained file
hashes and all 84 original-image hashes were independently verified. The three
fresh images were visually reviewed. The bundle contains native-dedicated-summary.json,
NATIVE_DEDICATED_REPORT.md, index.html, raw snapshots, server responses, provenance,
logs and SHA256SUMS. The summary reports scoped_native_dedicated_passed with no
integrity issues. Retained headless checks have results/logs and **no screenshot**.

## Resolved diagnostic launch mismatch

The first attempt, [run 46867223492](https://github.com/WeepingAngeIs/zInventory-Flow/actions/runs/46867223492),
failed before joining; no measured gesture ran. The real client showed a missing
owo:handshake_off channel. The pinned owo source makes its development debug
default differ from the stock production server. Its supported owo.debug=false
setting was applied only to the dedicated diagnostic client, making this launch
use the production debug setting. The server and dependency JARs were unchanged.
Runtime assertions verified debug false and no handshake override properties.
This launch setting differs from the retained integrated development launch and
is recorded in the evidence; the first failed join and its original screenshot
remain under prior/. No networking or slot validation was bypassed.

Primary source: the exact pinned
[Owo.java](https://github.com/wisp-forest/owo-lib/blob/0030a5775450c7acf83c300c358f57783e124318/src/main/java/io/wispforest/owo/Owo.java)
and [OwoHandshake.java](https://github.com/wisp-forest/owo-lib/blob/0030a5775450c7acf83c300c358f57783e124318/src/main/java/io/wispforest/owo/network/OwoHandshake.java).

## Exact native packages and remaining limits

| Package | Version | SHA-256 |
|---|---|---|
| Accessories | 1.1.0-beta.53+1.21.1 | 10017a3da78ea63e9ece27a1ca32f8cf490362f348778cf8cb759e7282f3beb0 |
| owo | 0.12.15.5-beta.1+1.21 | de6ed336bd80154b7241a7b3276694befc1c94550add8bcdfe7f82e5172fd13d |
| Accessories Compatibility Layer | 0.1.12 | d9b673ebc4766a59663e4cc73d50e0ff3a371334e599c7890941e6e0bdd286ae |
| Cloth Config | 15.0.140 | 65e722e0d98431a07c45f8bdd8d529a217cc8c175fde1740248bd5c1b4f3c0d4 |
| Anya Storage | 0.3.0-beta.9-camera | 7c4efed5b7cc3f93db029ba235d153366848fb33a3cf6b018dd7343281562912 |

Storage is the authorized artifact from zSortange run 46172436835 / artifact
15274681386. Its recorded version and artifact bytes are verified; the installed
live JAR's byte identity was not supplied. No installed private profile was read
or copied. Uploaded evidence contains only synthetic fixture data, original
game captures and test outputs; server credentials, worlds, native JARs and
unauthorized assets are excluded.

Anya Storage was loaded and its physical cube contents remained unchanged, but
this run tested no Storage UI gesture. It also adds no native movement, wheel,
sort, artificial latency, legacy A/B, headless or full-pack test. Those retained
results keep their original run and scope. Native dedicated parity beyond this
one Accessories case, full Unyielding and recipe overlays, remote/tablet Storage,
other native versions and unsupported custom slots remain unverified. Flow
still leaves native protected/custom slots and Storage item actions to their
own menus. Keep Mouse Tweaks, Mouse Tweaks x Accessories Fix, InvMove and InvMove
Compats. No removal clearance, installation, pack edit, TEST/live change, merge
or release was performed or authorized by this report.
