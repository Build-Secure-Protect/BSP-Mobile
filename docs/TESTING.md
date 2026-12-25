# Testing

Headless checks run with `./gradlew runGameTestServer`. The sections below are the in-game checks, one per task, newest at the bottom.

## 2026-10-25: MB-0, the project

Headless: 2 GameTests (`mod_is_loaded_beside_valkyrien_skies_and_bsp_core_and_a_mock_player_can_be_made`, `eight_blocks_become_a_construct_where_they_stood_and_can_be_taken_back_out`).

In game:
1. Put `bsp-mobile-0.1.0.jar` in a client's and a server's `mods` folder beside Valkyrien Skies 2.4.11 (1.20.1 Forge), Kotlin for Forge 4.12.0 and BSP-Core 1.4.5. The game and the server start, and the mod list shows "BSP-Mobile 0.1.0". The server log says "BSP-Mobile: constructs run on Valkyrien Skies 2.4.11".
2. Remove BSP-Core from a test server: it still starts with this mod and Valkyrien Skies alone (BSP-Core is optional).
3. Remove Valkyrien Skies: Forge refuses to start with a missing-dependency screen naming it (it is required).

## 2026-10-25: MB-1, the Mobile Core

Headless: 8 GameTests pass (twice running): the gather counts every block touching the core and stops at air; it refuses bedrock, another core and BSP-Core's Anti Totem block with their reasons; it refuses more blocks than the allowance; assembling makes a parked construct whose core, now in the shipyard, knows its ship; releasing puts every block back (stone bricks, stairs unchanged, a chest with its diamonds, the core with its name and no ship); the dropped core keeps its name and tier. **Nothing of this task has run in a client.**

In game (survival unless said):
1. Craft or take a Mobile Core from the Functional Blocks tab (no recipe yet). Hold it: the tooltip says "Tier I". Place it in a small build (a 3 x 3 floor of planks with the core on it, a chest beside the core with some items). The block is an iron cage with a violet heart and a grey ring inside; it looks the same from every side.
2. Right-click the core. The screen opens: MOBILE CORE, tabs CORE BLOCKS UPGRADE (HELM and PLAN greyed), the name "Construct 1", "Not assembled", the count of blocks touching the core out of 200, "Nothing left out.", the Aboard box (0 totems, 1 chest, 0 machines, your name), ASSEMBLE and SHOW OUTLINE. In the world every counted block is boxed in teal while the screen is open; SHOW OUTLINE toggles the boxes.
3. Put a bedrock block (creative) touching the build: the count stays, "Left out: Bedrock 1" shows in red, and that block is boxed in red. The BLOCKS tab lists it first in red with "cannot move", then the kinds with counts. Remove it again.
4. Type a name in the name box: a second after you stop typing, "Renamed." shows; close and reopen the screen: the name stays.
5. ASSEMBLE. "Assembled." shows; the build does not move or fall (it is parked); the chip says "Parked"; the ring turns teal and the heart glows; the count still shows the blocks. Walk onto the build and open the chest: the items are there. Try to mine the core: it does not break.
6. Build a few more blocks onto the construct and reopen the screen: the count has grown.
7. RELEASE: the key turns red "SURE? RELEASE" for three seconds; click it again. "Released." shows; the blocks are ordinary world blocks again where they stood, the chest keeps its items, the ring is grey, and the core can be mined. Its dropped item shows the name and "Tier I"; place it again and the name is back.
8. Build a line of more than 200 blocks touching a core: the count turns red with "More than 200 blocks touch this core"; ASSEMBLE answers "Too many blocks for this tier."
9. Place a second core touching the build: the first core's screen lists it in red as "another Mobile Core" and the construct assembles without it.
10. On a server: `serverconfig/bsp_mobile-server.toml` appears with `tiers.allowance`, `gather.neverMobile` and `constructs.movingSpeed`.

## 2026-10-25: MB-2, tiers, upgrades and the parts

Headless: 12 GameTests pass (twice running), the four new ones: buying a tier takes the price with change (a buyer carrying one copper unit more than Tier II's price, as the largest coins, ends with Tier II and one copper unit); a short buyer is refused with "short" and keeps their coins; the top tier is refused with "top"; the four recipes exist, each fills nine slots and makes one item from the ingredients of D24. **Nothing of this task has run in a client.**

In game (survival unless said; BSP-Core must be installed now):
1. Remove BSP-Core from a test server: Forge refuses to start with a missing-dependency screen naming it (it is required since this task).
2. In the crafting table: 4 Tetrium Ingots at the corners, 4 Redstone at the edges and a Diamond in the middle make a Mobile Core Processor; a Compass in the middle, 4 Tetrium Ingots at the edges and 4 Glass Panes at the corners make a Mobile Core GPS; 4 Magnatite Ingots at the edges, 4 Iron Bars at the corners and a Gold Ingot in the middle make a Mobile Core Gyroscope. Each shows its icon (a pinned violet chip, a handheld unit with an antenna and a teal screen, a blue gimbal on an iron base) and the tooltip line "A part of the Mobile Core."
3. Iron Bars at the four corners, the GPS top-middle, the Processor left-middle, the Gyroscope right-middle, a Tetrium Ingot bottom-middle and an Amethyst Block in the middle make a Mobile Core ("Tier I"). The three parts and the core sit together in the Functional Blocks creative tab; the parts also appear in the recipe book.
4. Place the core and open UPGRADE: the ladder shows Tier I "this core" and the prices on the rows above (6 Gold Shatter Coins, 3 Diamond, 2 Netherite, 1 Illyrium), the line "Coins carried: none" and the hint that not enough is carried; BUY TIER II is greyed.
5. Take 1 Diamond Shatter Coin and 1 Gold Shatter Coin from BSP-Core's tab (worth 6 copper units; Tier II costs 12): still greyed. Add another Diamond coin (worth 10): still greyed. Add one more Gold coin (worth 12): the carried line turns teal and BUY TIER II lights up.
6. Click BUY TIER II: it turns red "SURE? BUY TIER II" for three seconds; click again. "Upgraded. The allowance has grown." shows, the row moves to Tier II "this core", the CORE tab says "Allowance · Tier II" with 500 blocks, and the coins are gone (change in copper when you overpaid: give 1 Netherite and 1 Diamond coin, worth 12 for a 12 price, then 1 Netherite, 1 Diamond and 1 Copper, worth 13: 1 Copper stays).
7. A second player standing at the same core with coins may buy Tier III (anyone at the core may buy).
8. At Tier V the key reads "Top tier" and the hint says the core carries as much as a core can.
9. Break the Tier II core: the dropped item says "Tier II"; placed again it keeps the tier and 500 blocks.
10. On a server: `serverconfig/bsp_mobile-server.toml` gains `tiers.prices`; set an entry to `gold:1`, restart, and that step costs 1 Gold Shatter Coin; remove the list's last entry and Tier V's row shows no price and cannot be bought ("No price is set for this tier." when forced).

## 2026-10-25: MB-3, the Mobile Core Lock and the rules aboard

Headless: 19 GameTests pass (twice running), the seven new ones: the lock binds the core to the player and is used up (a second lock is refused and kept); a locked core refuses a stranger's assemble, rename and upgrade as "locked", admits the owner, and a stranger cannot mine it; the owner unlocks and gets the lock back, a stranger cannot, an unlocked core cannot be unlocked; the steal refuses an unlocked core, a thief ten blocks away, the owner and a second thief, and the owner cannot unlock mid-steal; a steal shortened to two seconds ends with the thief owning the core, admitted by the lock, the old owner refused; a thief 30 blocks away with one second of grace fails the steal and the owner keeps the core; a construct is capped exactly when a placed Shatter Totem is aboard, with the config's figures. Teams are not covered headlessly (BSP-Core's api makes no teams). **Nothing of this task has run in a client.**

In game (two accounts needed for the steal; survival unless said):
1. Craft a Mobile Core Lock: 4 Tetrium Ingots at the edges, 4 Iron Ingots at the corners, a Magnatite Ingot in the middle. The icon is a padlock with a violet body; the tooltip explains it. It sits beside the core and the parts in Functional Blocks.
2. Right-click a placed core with the lock: the lock is used up, chat says the construct is locked to you, and the CORE tab shows a violet "Locked · <you>" chip beside the state chip and UNLOCK at the right end of the key row. In creative the lock is not used up.
3. As the second account (not on your team), open the core: the chip shows the owner, ASSEMBLE is greyed with "locked", the name box cannot be typed in, BUY on UPGRADE is greyed with the locked hint, and STEAL stands at the right end of the key row. Try to mine the core: no cracks appear.
4. Stand more than 3 blocks away and click STEAL twice: "Stand closer to the core." Stand within 3 blocks and click STEAL, then "SURE? STEAL": chat tells you the steal has begun (the construct, its owner, 3 blocks, 5 minutes); the owner (and their team) get a red warning. Both screens show the red bar and "<thief> is stealing this core · 4:59 left"; the chip turns red; the owner's UNLOCK is refused with "A steal is running."
5. Walk 5 blocks away: the line says "paused, thief away" and the time stops. Come back within 30 seconds: it resumes. Stay away longer: chat says the steal failed; the owner is told it failed; the bar is gone, the lock stays.
6. Start again and stay: after 5 minutes chat says the construct is yours, the owner is told it was taken, the chip shows your name, and you may assemble, rename and unlock; the old owner is now refused.
7. As the owner, UNLOCK twice: the lock is back in your inventory, the chip is gone, anyone may use the core again. As a BSP-Core admin who is not the owner, UNLOCK: the lock drops at the core.
8. Mine a locked core as its owner: the core item and a lock drop.
9. Assemble a construct with a placed Shatter Totem touching it: the Aboard box shows "1 Shatter Totems" and the gold line "Totem aboard: slowed and height-capped" (the caps act once constructs drive).
10. On a server: `serverconfig/bsp_mobile-server.toml` gains `lock.stealSeconds`, `lock.stealRadius`, `lock.graceSeconds`, `totem.maxSpeed` and `totem.maxHeight`; set `stealSeconds` to 20 and a steal takes 20 seconds. Teammates (BSP-Core Teams) may use a locked core: check with a team of two.

## 2026-10-25: MB-4, the Mobile Helm, driving and floating

Headless: 22 GameTests; every required one passes (twice running) and the one optional test fails as expected. New: the drive maths (full thrust north on 100 mass is 400 along the facing, sprint doubles it, at the top speed only drag remains, coasting drags on both axes, a left turn is a positive torque that vanishes once yawing at the turn rate); the helm says "assemble first" on an unassembled structure, refuses a stranger on a locked core, seats the owner (the helm knows its driver, the player rides the seat, the construct is no longer parked) and refuses a second taker; the helm's recipe. **The optional test** (a driven construct moving north, then parking itself when left) cannot pass headlessly: the engine's physics tick reaches the mod (hundreds of ticks are counted), but its physics level never holds a body for the construct, so no force is ever applied. **Driving, floating and self-parking have therefore not run anywhere yet.**

In game (survival unless said; a flat area and some water):
1. Craft a Mobile Helm (Iron Ingots round a Compass, a Tetrium Ingot on top). Its icon shows the pedestal and wheel; the tooltip explains the keys. It sits beside the core in Functional Blocks.
2. Place it on a small build with a core: the wheel faces the way you looked when placing, and you stand behind the pedestal to use it. Right-click it before assembling: "Assemble the construct first." above the hotbar.
3. Assemble, then right-click the helm: you are held at the helm facing the wheel; the core's HELM tab shows you as the driver and "Anchor: weighed". Press W: the construct moves off the way the helm faces; S slows and backs it; A and D turn it; sprint with W is faster; let go and it coasts to a halt within a few seconds; sneak and you step off. The core's ring turns gold while it moves, teal when it has stopped.
4. Leave it standing: about 3 seconds after it stops the HELM tab says "Anchor: down" and the construct is parked (RELEASE works again). WEIGH ANCHOR frees it; DROP ANCHOR parks it at once.
5. Drive it onto water: it floats (the hull sits in the water like a boat) and drives on; adjust `drive.buoyancy` in the server config if it sits too high or sinks. Drive it into a wall: it stops (damage comes with the next task).
6. Top speed: with `drive.maxSpeed` 8 the speed readout settles near 8; set it to 3 and restart: it settles near 3. With a placed Shatter Totem aboard the speed settles near 5 (`totem.maxSpeed`) and the HELM tab says so.
7. Lock the core as its owner; a second account cannot take the helm ("This construct is locked by its owner.") and sees the anchor key greyed with "locked"; the owner can. A teammate (BSP-Core Teams) can.
8. Two helms aboard: either drives; the HELM tab counts "2 helms aboard" and names whoever is driving.
9. Break the helm while someone drives: they are set down and the construct coasts to a halt and parks. Release the construct with a driver at the helm: the driver is set down.
10. On a server: `serverconfig/bsp_mobile-server.toml` gains `drive.acceleration`, `drive.maxSpeed`, `drive.turnRate`, `drive.drag`, `drive.buoyancy` and `drive.parkSeconds`.

## 2026-10-25: MB-5, damage

Headless: 25 required GameTests pass (twice running), the three new ones: the impact rule (nothing at or under 6 blocks a second, one block per 2 over it rounded up, the cap, a cap of 0 switches impacts off); an impact at a corner of an assembled construct knocks off the two nearest blocks and never the core, and a huge impact takes every block but the core; a construct whose core is destroyed in the shipyard breaks up on the next tick, its blocks back in the world where it stood and the core gone. **Impacts from real collisions need the engine's physics and have not run anywhere**; the collision hook is in place.

In game:
1. Drive a construct into a stone wall at speed (sprint, a long run-up): blocks at the bow break off and drop; the core and the helm never do. At a crawl nothing breaks. Hit the wall again within a second: no second loss.
2. Drive one construct into another: both lose blocks at the contact.
3. Light TNT aboard: the blast breaks blocks aboard and pushes the construct; the gather's count on the CORE tab falls.
4. Fire a Create Big Cannons shot (or any weapon on the owner's list) at a construct: the hit breaks blocks aboard as on land.
5. Mine blocks aboard with a pickaxe: they drop, the count falls, the construct goes on working.
6. Destroy the core of an assembled construct with TNT (survival cannot mine it): chat says the construct broke up, its blocks stand in the world where it was, snapped to 90 degrees, the core is gone. Do the same with the construct hanging over a pit so there is no room: chat says it lies where it is as a derelict; it cannot be driven; place a new core in it and assemble again.
7. On a server: `serverconfig/bsp_mobile-server.toml` gains `damage.impactSpeed`, `damage.blocksPerSpeed`, `damage.maxBlocksPerImpact` and `damage.cooldownTicks`; set `maxBlocksPerImpact` to 0 and crashes break nothing.

## 2026-10-25: MB-6, where constructs may go

Headless: 28 required GameTests pass (twice running), the three new ones: a closed server (`regions.closed`, set and restored within the tick) refuses assembly with "closed_server"; the back-out rule refuses forward thrust inside a closed region and nothing else; with Region Guard on the test server, `/rg flag __global__ mobile-constructs deny` makes the position refuse constructs and assembly fail with "closed_region", and `allow` lets it through. **Driving into a closed region (the clamp on the helm) needs physics and has not run anywhere.**

In game (with Region Guard):
1. `/rg flag <spawn region> mobile-constructs deny` (Region Guard's admin screen lists the flag without a description). Place a core inside spawn and ASSEMBLE: "Constructs may not be assembled here." Outside spawn it assembles.
2. Drive a construct into spawn: the HELM tab shows "Closed region: the construct can only back out."; W does nothing, S backs it out; outside again W works.
3. RELEASE inside a denying region: allowed.
4. On a no-totem server (BSP-Core's `restrictions.noTotemServers`): ASSEMBLE says "This server allows no constructs."; set `regions.closedOnNoTotemServers = false` in that server's config and it assembles. On any server `regions.closed = true` refuses every assembly.
5. Without Region Guard installed the mod starts and only the server switches apply.

## 2026-10-25: MB-7, parts and flight

Headless: 31 required GameTests pass (twice running), the three new ones: the flight maths (no lift without parts; half the lift carries half the weight; balloons cancel the weight exactly and damp a rise; space climbs and sprint with space descends at the climb rate; at the ceiling climbing only holds the weight; jets alone sink slowly; the forces carry the lift upward only); two engines, a floater, two balloons, a wing and a jet beside a core are counted from the gather with the wing's position, add up to the config's figures, and the helm's command carries them with the totem's cap and the back-out clamp; the five parts and the helm have recipes with the right results (the wing makes two). **Flight, buoyancy from floaters and the engine's wing aerodynamics need physics and have not run anywhere.**

In game:
1. Craft the five parts (D57). Each shows its block and tooltip; they sit beside the core in Functional Blocks.
2. Two Mobile Engines aboard: the HELM tab's parts line counts them and the top speed reads 12; the construct accelerates and runs faster than without.
3. A stone hull that sinks: add Mobile Floaters until it floats; the parts line counts them.
4. Balloons: add Mobile Balloons until the HELM tab's lift line carries the whole mass; the construct lifts off the ground and hovers level; space climbs; sprint with space descends; let go and it holds its height. With half the balloons the lift line shows a part of the mass and the construct only falls slowly.
5. A placed Shatter Totem aboard a balloon construct: the height line shows the ceiling (the ground beneath plus 64); climbing stops there.
6. Mobile Wings on a construct with jet engines: drive it fast and level and it lifts (the engine's aerodynamics); fly it into a wall at speed and blocks break off.
7. Jet engines alone: space climbs; let go and it sinks slowly to the ground.
8. On a server: `serverconfig/bsp_mobile-server.toml` gains the `parts` section; halve `balloonLift` and twice the balloons are needed.

## 2026-10-25: MB-8, admin tools

Headless: 34 required GameTests pass (twice running), the three new ones: with the per-player cap set to 1 (set and restored within the tick) a second construct for the same owner is refused with "limit_player"; a construct saved as a structure file and pasted elsewhere comes back as a working, parked copy with its name, tier and the admin as owner (the file is removed after); `mobile list` counts the construct and `mobile remove <id>` sets it down with its core unassembled, both run as server commands.

In game (as an operator or BSP-Core admin):
1. `/mobile list`: every construct with its number, name, owner, block count, tier, place, dimension and state. Without any: "No constructs on this server."
2. `/mobile tp <id>`: you stand on the construct's core.
3. `/mobile remove <id>`: the construct is set down where it stands, like a release; `/mobile remove <id> delete` removes it and its blocks (nothing drops). Both appear in the server log with your name.
4. `/mobile save <id> harbour` then `/mobile files`: the file `config/bsp_mobile/constructs/harbour.nbt` exists and is listed. `/mobile paste harbour` while looking at open ground four blocks away: the construct appears there, assembled and parked, owned by you, with its chests' contents; the command tab-completes saved names. Pasting into blocks already there overwrites them.
5. `/mobile limits`: the count against the caps, the tier ladder, the impact speed and whether this server is open.
6. With `limits.perPlayer = 1`: your second ASSEMBLE says "You own as many constructs as a player may."; with `limits.perServer = 1` anyone's second says the server carries as many as it allows.
7. A player who is neither operator nor admin: `/mobile` is unknown to them.

## 2026-10-25: MB-9, the autopilot

Headless: 37 required GameTests pass (twice running), the three new ones: the steering (north 0, east 90, south 180, west 270; dead ahead full thrust and no turn; to the right a right turn and no thrust; a little left within the cone thrust and a gentle turn; half thrust within 12 blocks; climb below the cruise height, sprint and up above it, nothing within the band or without lift; a waypoint counts within 4 blocks); the plan on an unassembled core (GO refused, ADD HERE adds the player's block, the cap of 16, REMOVE, the cruise height, save and load, a stranger refused on a locked core); on an assembled construct with a helm one step of the plan sets thrust toward the waypoint and frees the construct, and a driver taking the helm stops it and clears the inputs. **The core's ticker that steps the plan does not run in the shipyard on the headless server, so the plan running on its own, the arrival, the pulse and the parking have not run anywhere.**

In game:
1. Open PLAN on an unassembled core: "No waypoints…" and GO greyed. Walk a route and press ADD HERE at each turn: the rows fill with your positions; REMOVE drops the last; type a cruise height (30).
2. Assemble a construct with a helm and some engines (balloons for a flying one), open PLAN and press GO: "Under way."; the construct frees itself, turns toward waypoint 1, drives there, turns to the next; the HELM tab shows the autopilot's speed and heading; the PLAN tab highlights the next waypoint with its distance and dims the passed ones; STOP halts it.
3. With balloons and a cruise height: it climbs to the height above the ground and holds it between waypoints; with a totem aboard it stays under the ceiling.
4. At the last waypoint it stops, parks itself, and a redstone lamp touching the core lights for two seconds.
5. Take a helm while it flies: the plan stops and you drive. Drive it into a closed region under the plan: it stops.
6. A construct without a helm: GO greyed ("No helm aboard." when forced). Break the core's construct apart and re-assemble: the plan is still there.

## 2026-10-26: MB-12, Canary's point-of-interest module turned off from the jar

Replaces MB-11 (the BSP build of Valkyrien Skies, parked). Headless: 40 required GameTests pass, the dev run carrying Canary 0.3.3 with no user config and upstream Valkyrien Skies 2.4.11. The three in `gametest/CompatGameTests`: Canary's point-of-interest patch is absent from `PoiManager` and Valkyrien Skies' present, so the `canary.overrides.properties` at the root of this jar was read and honoured; a bed's point of interest is found by the ordinary search; a bed assembled into a construct is found from a world position beside it (the shipyard record projects to within 2.5 blocks of where the bed stood). **Nothing of this has run in a client.**

In game (the pack instance with upstream `valkyrienskies-120-2.4.11.jar` and this jar in `mods/`):
1. Delete `config/canary.properties`. Launch, load a world: no crash, and the log has no `Mixin apply for mod (unknown) failed ... MixinPOIManager` line. Canary's log lines at startup name `bsp_mobile` as the mod overriding `mixin.ai.poi`, and the `config/canary.properties` it writes back shows that key as overridden.
2. Put `mixin.ai.poi=true` into `config/canary.properties` and launch again: the override still wins (no crash, the same log lines). Delete the line afterwards.
3. In a village, villagers still claim beds and workstations and path to them at dusk (the vanilla search, Canary's other optimisations on).
4. Build a small platform with a bed and a composter on it, put a Mobile Core in it and assemble it; lead a villager aboard (or let one wander on). At dusk the villager claims the bed aboard and sleeps in it; a farmer claims the composter. This is the Valkyrien Skies feature the override keeps.
5. Fly or drive the construct a few hundred blocks and park it: the villager keeps the bed and sleeps aboard where the construct stands.
6. On a dedicated server with Canary: the same as 1 and 4.
7. Walk through a nether portal with the construct nearby: nothing crashes.

## 2026-10-27: MB-13, the first in-game pass's fixes (B3, B4, B6, B7)

Headless: 41 required GameTests pass, the new one: a live construct with three balloons and no helm gets the standing lift from the core's own ticker, and the core stops sending once a helm stands aboard; the helm test now also checks that the driver is turned to face the helm's way; the flight maths now expect jets to hold a construct's height with no input. The outline and the HELM tab's keys and words are client-side and untested headlessly. **Nothing of this has run in a client.**

In game:
1. Open a core's screen: the outline is drawn as before. Press KEEP OUTLINE (it turns teal) and close the screen: the boxes stay in the world. Walk more than 64 blocks away: they go. Open the screen again, press KEEP OUTLINE again (grey), close: no boxes.
2. HELM tab on a parked construct: the chip on the CORE tab reads "Parked"; the tab's lines read "Parked · nothing moves the construct…" and, in gold, that MAKE LIVE, taking a helm or GO hands it to the physics; the key reads MAKE LIVE. Click it: "Sure? Make live" for three seconds; click again: the construct is live, the chip reads "Live" in gold, the key reads PARK. PARK parks it at once.
3. A construct with balloons whose lift is short of the mass: the lift line reads "Lift carries X of Y blocks of mass · it will fall when live" in gold, and the SURE? key reads "Sure? It will fall". Add balloons until the line turns teal ("holds its height when live"): MAKE LIVE and it hovers with nobody aboard.
4. A platform with two jet engines, no helm, and no balloons, built on pillars: enough jets that the line is teal; MAKE LIVE; break the pillars: it hangs in the air and does not sink.
5. Place a helm looking north (F3 open). Assemble, take the helm: your view turns north at once; the HELM tab's heading reads 0 (north) and the line says W drives toward the heading. Press W: your Z coordinate falls (the construct goes north). S backs it (Z rises); A turns left, D right; sprint with W is faster.
6. `/mobile list`: a free, standing construct reads "live" in its state column.

## 2026-10-28: B8, the lift counted in blocks; the test vehicles

Headless: 41 required GameTests pass; the flight-maths test now also checks that a hull of mass 50,000 with 100 blocks aboard is carried exactly like a hull of mass 100 when the lift aboard covers 200 blocks. The cause of B8: the engine weighs blocks in its own units (an oak plank 500, stone 2,500, iron 7,850, our parts the engine's default), and a balloon's "40 blocks" was compared with that total, so a 38-block raft of about 20,000 units could never be lifted. **Nothing of this has run in a client.**

### Test vehicles

Fifteen vehicles, generated by `tools/gen_test_vehicles.py` into `docs/vehicles/`, each in two forms: a saved construct for `/mobile paste` and a WorldEdit schematic, both with fuel or coal aboard. The test numbers are those of the full in-game tests note.

| Name | Aboard | Blocks | Tests |
|---|---|---|---|
| `test_raft` | 2 engines, 4 pontoons | 45 | B, C |
| `test_airship` | 2 engines, 4 balloons on fence masts | 43 | D1 to D3, D12, D13 |
| `test_jet` | 2 small jets, 2 more as lift jets, 4 wings | 35 | D4 to D6, F2 |
| `test_car` | 4 wheels | 31 | C5 to C7 |
| `test_winged_jet` | 2 small jets, 18 wing tiles, rudder, elevators, ailerons, flaps on an orange throttle beside the helm, 6 wheels; no other lift, so it takes off from flat ground | 80 | D6 to D10 |
| `test_propellers` | from the west: Light T2, Heavy T1, Contra-rotating, Heavy T2, Light T1, each on an engine of its size; hovers on balloons | 124 | E1 to E3, E13 |
| `test_jet_rig` | from the west: small T3, Built Jet T3 1 wide, Built Jet T3 2 × 2 × 3 with T3 nozzles on one fuel line, Built Jet T4 with a T3 nozzle, small T4; hovers on a T3 and a T4 Lift Fan panel | 115 | E4 to E7 |
| `test_lifters` | Lift Rotor (west), Coaxial (east), Ducted Fan (stern), each on an engine of its size; lifts only | 173 | E8 |
| `test_boat` | paddlewheel 1 wide (west) and 3 wide (east), Marine Propeller, Ducted Marine Propeller, Ship's Rudder; the stern's underside free for a pod. Paste it over water | 108 | E9, E11, E14 (E10's pod by hand) |
| `test_lopsided` | 4 Rigid Cells, iron on the east side, a Gyro 2 × 2 × 2 and a lever that turns it off | 83 | D11, E12 |
| `test_fuel` | a tank of each tier in a row, fuel lines T1 to T4, a valve and a gauge with a comparator and lamp to one engine; a Pressure Sphere to the other | 160 | F1, F3 (tiers stay apart), F5 |
| `test_firebox` | 1 Firebox with 64 coal, 2 engines without tanks | 70 | F6 to F8 |
| `test_boiler` | a four-block Boiler fed by a hopper of 128 coal, 4 single Fireboxes left empty, 4 engines | 112 | F9 |
| `test_combustor` | a Combustor T2 on a full tank, 1 engine without a tank, a Power Coupling with room all round | 103 | F10, F11 |
| `test_create` | a Creative Motor at 256 RPM into a Drive Coupling; one on OUT turning an Encased Fan; a Gearbox Coupling on OUT turning 4 shafts; 2 engines without tanks. Needs Create | 119 | F13 to F15 |

Without charge in the bus the OUT couplings wait for a quarter of it: `test_create` starts turning its fan and shafts after half a minute or so.

Every vehicle has its Mobile Core and a Mobile Helm facing north; the deck square south of the helm is where the driver stands, so W drives north (your Z coordinate falls).

Two ways to place one:
1. The mod's own paste, as an operator, looking at open ground: `/mobile paste test_airship`. It appears assembled and parked, owned by you. Open the core, check the HELM tab, MAKE LIVE.
2. WorldEdit: `//schem load test_airship`, stand where the lowest south-west corner should go, `//paste`. Then open the core and ASSEMBLE as a player would. (Use this one to test the gather, the outline and assembly; the first to go straight to driving.)

In game:
1. `test_raft` on flat ground: assemble, take the helm, W drives it north, A and D turn, S backs; the speed readout rises to the top speed with two engines (12). Drive it onto water: it floats on its four floaters.
2. `test_airship`: the HELM tab's lift line reads "Lift carries all 38 blocks aboard · it holds its height when live" in teal. MAKE LIVE: it hovers where it stands. Take the helm: space climbs, sprint with space descends, W drives it forward in the air; let go of every key and it holds its height.
3. `test_jet`: the lift line reads all 29 blocks carried. MAKE LIVE: it holds. Take the helm, space climbs, W at full sprint: the wings add lift at speed; fly it into a wall at speed and blocks break off (MB-5).
4. Remove one balloon from the airship (break it) so the lift line reads 80 of 37: still carried. Break two more: "Lift carries 40 of 36 blocks aboard" still carries; the figures are in blocks now, so the fourth test is to swap the planks for stone (`//replace oak_planks stone`): the same count of balloons still lifts it.

## 2026-11-06: B9 the tumbling, B10 the S key

Headless: 42 required GameTests pass, the new one: a level, still construct gets no righting torque; one rolled 30 degrees is turned back about -z and one pitched about -x, by the levelling gain times the sine of the tilt times the inertia; one spinning about x is damped against the spin; the plain call counts as level. The owner's second pass found the airship and the jet tipping over and spinning in the air (B9: nothing righted a construct), and S doing nothing while W, A and D worked (B10: not found in the code, so the HELM tab now shows the keys the server receives). **Nothing of this has run in a client.**

In game (`/mobile paste test_airship`, then MAKE LIVE):
1. It hovers level. Take the helm and drive it about with W, A and D, climb with space: it stays level through the turns and settles level within a second or two when you let go.
2. Tip it on purpose: fly it into a cliff edge, or place a block under one corner while it is parked and then MAKE LIVE. It rolls back level instead of tumbling.
3. Set `drive.levelling` to 0 in the server config and restart: it tumbles again as before. Put it back to 4.
4. `test_jet` the same: level in flight, righted after a bump.
5. The S key: set `drive.keyReadout = true` in the server config (a diagnostic switch, off by default) and restart. At the helm the hotbar line reads "Keys reaching the server: W" while you hold W. Hold S for three seconds: the line must read "S", and your Z coordinate in F3 must rise (the construct backs south). If the line reads S but nothing moves, the fault is in the thrust; if it reads "none", the engine is not passing S on. The core's HELM tab shows the same line to anyone with the screen open while a driver is seated.
6. Descending: at the airship's helm, space climbs; sprint with space descends; V (Valkyrien Skies' ship-down key) descends the same way; with the readout on the line reads "down (V)" while V is held.

## 2026-11-06: MB-14a, the jet engine family (Look A)

Headless: 45 required GameTests pass, the three new ones: a Medium set down facing east fills its twelve cells away from the placer with each filler pointing at its controller, and a second engine over it or across it is refused while one beside it fits; mining a filler of a Medium leaves nothing of it and drops one Medium, mining the controller of a Large the same; a Small and a Medium touching a core are counted by size with their own acceleration, top speed and lift, the Medium's twelve blocks among the blocks aboard. **The models, the textures, the fan renderer and placing from the item have not run in a client**: only the figures and the block logic are tested.

In game:
1. Creative, the Functional Blocks tab: the three jets sit after the Mobile Wing with their names and tooltips; each icon shows the whole engine from the intake side with a still fan.
2. Place a Mobile Jet Engine on the ground: an octagonal light nacelle with a dark lip, the fan and white spinner inside the intake (facing you), a dark nozzle at the back, a pylon plate under it. Place it from each side: the intake always faces you. The fan stands still (not aboard a live construct).
3. Place a Medium on open ground: it builds 2 wide, 2 tall, 3 long away from you, your block the bottom corner of the intake end (looking along it, the engine to your right). The shell reads as one engine across the blocks: no seams or gaps between the cells, no missing slices, the teal band a third of the way back, the nozzle in two steps at the back. Walk round it: no faces vanish from any side and the inside of the intake is dark with the fan in it.
4. Place a Large the same: 3 by 3 by 5 from the bottom middle block; the open nozzle at the back shows a dark turbine wheel inside. Try to place a Medium so that it would cross the Large: nothing happens (the footprint is not free). Place one touching it: it goes down.
5. Mine any filler of the Medium (survival): the whole engine vanishes and one Medium drops. Mine the controller of the Large: the same with one Large. In creative, breaking any block of one removes it with no drop. Middle-click any block of a multiblock: the engine's item.
6. `/mobile paste test_jet`: the two small jets at the stern face south (their intakes north, the way it flies). MAKE LIVE: both fans spin slowly and the nozzles glow faintly. Take the helm and fly: the fans speed up with the speed, with a short spool, and the glow brightens; PARK: they wind down and stop.
7. Build a deck with a Medium and a Large on it and a core; assemble; the HELM tab's parts line counts 2 jets and the lift line carries 2,600 blocks' worth; make it live and fly it: the Large's turbine wheel turns against the fan. Fly it into a wall at speed: if a jet's block is knocked off, the whole jet goes and drops as one item (D78).
8. Save it with `/mobile save <id> jets` and paste it back: the multiblocks come back whole and facing the right way.

## 2026-11-06: MB-15a, forces where the parts stand

Headless: 52 required GameTests pass twice, the new ones: the flight maths (thrust from a part's place and facing, falling short of lift at the shortfall's rate and the world's gravity, holding, climbing, descending, more weight more throttle, lifters balancing about the centre of mass and a one-sided lift tipping, top speed, terminal speed, the cap, thin air, the gyroscope and the turn), the world's gravity read from Valkyrien Skies' data, engines and vertical jets pushing from the right place the right way, a vertical Large's cells after a quarter turn, and the cache gathering only after a change. **Nothing of this has run in a client: the forces are tested as numbers, not as motion.** Paste the vehicles again (`/mobile paste <name>`): the old files have engines facing north, which now push backward.

In game:
1. Creative: place a Mobile Engine looking north: the slatted grille faces you, the gold-ringed nozzle away. Place one looking straight down: the nozzle faces down. Place a small jet looking down from above a deck's edge: it hangs nozzle-down. Place a Medium jet looking down: it builds downward from your block.
2. `test_raft` on water: the HELM tab reads about 27 t, thrust 80 kN, top speed about 7 to 8. Take the helm: W (cruise) and sprint drive it north; S backs it slowly; A and D turn. It coasts to a stop and parks.
3. `test_airship`: the HELM tab says the lift holds up to 80 t against about 21 t, the balance under 0.5 blocks. MAKE LIVE: it hovers level; "The lift is working at" about 26 per cent. Space climbs at about 6 blocks a second, V descends, letting go holds the height. Fly it up to 250 or more: the working figure rises as the air thins.
4. Break two balloons on one side while it hovers: it leans toward the broken side and sinks a little while the flight computer opens the other two; break a third: it can no longer hold its weight level and leans hard and falls. Break the last: it falls at full gravity until it lands.
5. `test_jet`: MAKE LIVE: it hovers on its two lift jets (their fans spin); sprint with W runs it toward 35 to 40 blocks a second and no faster than 50. Set `drive.levelling` to 0 and fly it: it should stay level on the balanced lift jets alone.
6. Build a base on two downward Medium jets and keep adding stone while it hovers: the "working at" figure climbs; past 100 per cent it settles to the ground.
7. Put an engine on one side of a raft only: W turns it away from that side as it goes.
8. Fly anything off a cliff with its lift broken: it falls faster and faster up to a terminal speed (about 35 to 40 blocks a second for the airship's size), never instantly.

## 2026-11-06: MB-15b, channels, the Throttle and the Channel Receiver

Headless: 56 required GameTests pass twice, the new ones: a dye puts an engine on a channel and the same dye gives it back, a dye on a jet's filler sets the whole jet; the bus reads two sources on one channel (the stronger wins), an unpowered receiver, and a HOLD throttle's height; the throttle's handle steps from the front and back of its top, sneaking switches HOLD and touching the handle ends it; a channelled jet runs at its channel's power and a held channel climbs toward its height and holds there. **The models, the tints and the lamp have not run in a client.**

In game:
1. Creative, Functional Blocks: the Mobile Throttle and the Mobile Channel Receiver after the parts. Place a throttle: a half-height iron quadrant, its white plate and dark lamp toward you, the teal-knobbed handle at the back. Right-click the front of its top three times: the handle slides forward three steps; the hotbar line reads "White channel at 30%". Right-click with orange dye: the plate turns orange.
2. Place a receiver with a lever beside it: its plates are dim; pull the lever: they light in the channel's colour.
3. Right-click an engine with orange dye: its band turns orange; again with orange: back to gold. A balloon turns orange the same way; a Medium jet's band turns orange from any of its blocks.
4. On `test_jet`, dye both lift jets light blue and place a light blue throttle on the deck. Take the helm and fly up a little, then sneak and right-click the throttle: the lamp turns gold and the construct holds that height; the handle moves to show how hard the jets work. Add stone to the deck: the handle creeps forward. Fill the deck until the lift cannot hold: the lamp turns red and it settles down.
5. Dye the two stern jets orange and place an orange receiver with a lever: pull the lever and the construct drives forward with nobody at the helm (the core's ticker carries the channels too); push it and it coasts.
6. Two throttles on one channel: the higher one wins.

## 2026-11-06: MB-15c, water and wings

Headless: 59 required GameTests pass twice, the new ones: a floater a block below the centre is wholly under at 62 and half under at 61 and lifts nothing dry, and one off the centre lifts its side; the surface over two blocks of still water and none over dry ground; a floater is listed but not counted as lift; with wings and no lifter space pitches the nose up and V down, the gyroscope giving way while space is held and levelling the nose when it is let go, and a lifter for the helm takes space back. **Nothing of this has run in a client.**

In game:
1. `test_raft` on water: it floats on its planks and floaters, a little lower than before (the hull's buoyancy is Archimedes now). Break the two floaters on one side: it lists toward that side but stays up.
2. Build a small stone boat (a 5 x 3 stone deck, a core, a helm, an engine) with no floaters: MAKE LIVE on water and it sinks. Add four floaters under the corners: it floats.
3. `test_jet` with its lift jets broken: take off from the ground with sprint and W; at speed, hold space: the nose rises and it climbs; let go: the nose comes back level and it flies on; V dives.
4. Fly the winged jet slowly with the nose up: it loses height (no speed, no lift).

## 2026-11-06: MB-15d, the ground sensor and the autopilot's height

Headless: 61 required GameTests pass twice, the new ones: the ground over still water is its top and over the bare floor the floor's; flying 4 blocks a second toward a pillar 10 blocks away, the three-second look-ahead finds the pillar's top while standing still it does not; from above, a parked construct's top is the ground, but a construct is never its own ground. **Nothing of this has run in a client.** The sensor reads one column at the construct's middle and along its course; a wide construct can still clip terrain with its edge at a low cruise height.

In game:
1. `test_airship` live over land: the HELM tab reads "N blocks above the ground beneath"; climb and it rises; fly over a lake: it counts from the water; fly over another construct: from that construct's top.
2. Fly under a stone arch: the ground line still reads the ground below, not the arch.
3. PLAN tab: set the cruise height to 20, add two waypoints across a hill and GO: the airship climbs before it reaches the hill and keeps about 20 above the ground ahead, then settles back down past it, smoothly (no up-and-down hunting).

## 2026-11-06: MB-15e, rough air and the lag survey

Headless: 62 required GameTests pass twice, the new one: the roughness is calm at 30 ms, half at 50, roughest from 60; at full roughness a construct 20 blocks a second over the rough speed is held back by half its mass times 20, one faster harder, one below the rough speed not at all, and a fast one is pushed across by a gust. The core and helms are now found through the cache (the existing helm and autopilot tests pass with it). **Nothing of this has run in a client.**

In game:
1. Set `drive.turbulenceTest` to 1 in the server config and restart. Fly `test_jet` flat out: its top speed drops well below the calm figure and it wanders sideways in gusts; the HELM tab reads "Strong headwinds". Fly at 15 blocks a second: nothing changes. Set it to -1 again.
2. With the plan running on a large construct (a few hundred blocks), watch the server's tick time with `/forge tps` against the same construct before this task: no rise while the autopilot runs.

## 2026-11-06: MB-15f, block health, weapons, smoke and the wrench

Headless: 65 required GameTests pass twice, the new ones: planks 40, an iron block 70, bedrock without end; the bands at three quarters, a half and a quarter; a part at half health gives half and below a quarter sputters on and off; a radius-4 blast deals 48 at its centre, 24 halfway, none at the edge; two hits on a plank add up on the core, are saved with it and are not in the clients' update; the plank breaks at none; the core takes damage but never breaks; mending gives health back; an engine at half health gives half its thrust; queued wreckage comes down four blocks a tick; a blast of power 2 beside an assembled deck takes health from its end blocks. **Not run in a client: the smoke, the chips, the dust cloud, the wrench's icon and sound.** Engine wear needs the physics (the throttles come from it) and is untested headless.

In game:
1. `/mobile paste test_raft`, MAKE LIVE on water. Shoot a plank of the deck with arrows: chips fly at each hit; after three or four arrows it smokes grey; keep shooting: heavier smoke, then black with sparks, then it breaks.
2. Sneak and right-click a damaged plank with the Mobile Repair Wrench: "Health 12 of 40"; right-click it: "Mended: 32 of 40", the wrench loses one use, the smoke stops once it is back above three quarters.
3. Light a TNT beside the raft: the blocks it would break do not vanish at once but come down over a second or two under dust and smoke; the blocks around the blast smoke; most of the wreck drops nothing. The core never breaks from damage (a TNT on top of it leaves it standing; mining it still breaks the construct up, D45).
4. Damage an engine to below a quarter (arrows): at the helm, W makes the raft surge and stall as the engine sputters. Below a half, the raft is slower.
5. Run the jet at full throttle for a few minutes: sneak-click a jet with the wrench: its health has fallen a little (0.02 a second at full).
6. Two players: the second, standing 30 blocks off, sees the smoke too; one 80 blocks off does not.

## 2026-11-06: MB-15g, speed and strain, the Frame and Plating

Headless: 67 required GameTests pass twice, the new ones: a plank 1.5 and a frame 10; the safe speed 30 at 50 blocks of strength 1, lower for 1,000 blocks, twice that at four times the strength, higher in thin air; the strain's two halves; the leading face picked weakest first; a plate fitted from the item (used up), the plank at 80 health, the construct's strength counting it three times, a removed block taking its plate and its damage with it. **Not run in a client: the plating overlay, the frame's texture, the creak, the strain on a real flight.**

In game:
1. `test_jet`: the HELM tab reads "Built to take about 40 blocks a second here". Sprint flat out: at about 32 it creaks and the line turns gold; hold it past 40 (or dive): the nose blocks smoke and break off one after another.
2. Build a 300-block stone construct with jets: its safe speed is lower (about 20). Swap a tenth of its blocks for Structural Frames: higher. Fly it at 300 blocks up: higher again.
3. Plate the nose of the jet with Hull Plating: each plate shows a riveted iron rim with the plank showing through, turning with the jet in flight; the safe speed rises; arrows take twice as many hits to break a plated plank.
4. Break a plated block and place a new one there: it is not plated.
5. A hard stop (fly into a hill at speed) strains it from the turning and stopping as well as the impact.

## 2026-11-06: MB-15h, fuel

Headless: 69 required GameTests pass twice, the new ones: a tank refuses water, takes eight buckets of lava and reads full, burning 100 worth takes 100 millibuckets, empty it reads empty and burns nothing; on an assembled deck an engine behind two lines draws from the tank (10 a second at full) while one touching nothing starves, and with a line broken the first starves too. **Not run in a client: the models, the gauge, leaking, bursting, the HELM lines.** Paste the vehicles again: their tanks come full.

In game:
1. `/mobile paste test_raft`: each engine touches a full tank; the HELM tab reads "Fuel aboard: 16000 · burning nothing now". Drive at full: "about 13 minutes at this throttle".
2. Empty a tank with buckets: that engine stops pushing (the raft turns toward it as it goes); the HELM tab reads "1 engines have no fuel". Fill it with a lava bucket: it runs again.
3. `test_jet`: the lift jets under the deck draw through the two lines from the tank between them. Break one line in flight: that lift jet starves and the jet tips toward it and sinks; replace the line: it recovers.
4. Shoot a tank with arrows until it smokes heavily: lava drips from it and its gauge falls. Keep shooting: it bursts into a fiery blast.
5. A Create or Immersive Engineering pipe into a tank fills it with diesel or biodiesel where those mods are installed.
6. Set `fuel.required` to false: every engine runs with no tank.

## 2026-11-06: MB-15i, Damage Control

Headless: 71 required GameTests pass twice, the new ones: two hull blocks at 100 and 50 average 75 with one needing mending, the colour bands; a five-block construct's view lists an engine at half health, a tank, the core and the console as controls and a plank as hull, and reads back whole from its packet. **The screen and the desk have not run in a client** (the model's depth drawing in a GUI is the part most likely to need a fix).

In game:
1. Place a Mobile Damage Control on `test_airship`'s deck: a slanted iron desk with a dark screen and a teal wire model on it, facing you.
2. Right-click it: the screen shows the airship turning slowly in teal, the kinds on the right (Hull, Engines, Fuel, Controls, Lift) with counts and bars. Drag the model: it turns with the mouse and stops turning by itself while held.
3. Shoot a balloon a few times: within two seconds it turns gold, then orange, on the model; Lift's bar drops; the footer reads "1 blocks need mending".
4. Click Engines: everything else greys; click it again: all colours back.
5. The smallest window (GUI scale 4 on 1366 x 768): the panel fits, nothing overlaps.
6. A 3,000-block construct: the screen opens within a second and turns smoothly.

## 2026-11-06: MB-15j, wheels and tracks

Headless: 73 required GameTests pass twice, the new ones: a wheel whose bottom stands 0.1 over the ground bears 400 kN a block times the 0.23 it is pressed, drives 20 kN north on full W, grips back against a slide east no harder than its load, and bears nothing out of reach or with no ground; a front wheel steers left as it rolls and a track does not; the ground under a wheel is the stone's top and the slab's half; a wheel rolling east and a track are listed as parts, the wheel without a collision box. **Not run in a client: the models, how the springs feel, steering at speed.**

In game:
1. `/mobile paste test_car` on flat ground, MAKE LIVE: it settles onto its four wheels with the deck a little over a block up and does not bounce for long.
2. Take the helm: W rolls it north and sprint faster; A and D steer it round in an arc (the front wheels steer), not on the spot; S backs it.
3. Drive it off a step: it drops onto its springs and settles. Drive up a one-block step slowly: the front wheels climb it (the spring reaches a third of a block; a full block may stop it).
4. Swap the four wheels for tracks: more grip, and A and D turn it more on the spot (a skid).
5. Push it sideways with another construct: it resists (grip across), then slides when pushed hard.

## 2026-11-07: MB-16e, the audit's behaviour fixes

Headless: 81 required GameTests pass twice. The new ones:
- an unmarked core's old engine turns to push with an east-facing helm, a Small jet stands blowing down, a Medium with room stands whole and drops nothing, and a Medium over stone stays lying; a construct with an engine facing south is only marked, and the mark is saved;
- an assembled construct's first gather turns its old engine;
- a cliff taller than the construct reads as its top, the floor under a roof as the floor, and the look-ahead toward the cliff sees its top;
- four wheels pressed half their reach bear a quarter of the weight each at 2, 10 and 200 tonnes, and a 200-tonne car at rest is held up by its whole weight; the heading on a construct pitched and rolled at once lies square to up;
- a Medium jet mined by hand drops nothing, with a pickaxe one, in a plain blast one, and in a radius-1000 decaying blast none.

**Not run in a client:** a world saved before the physics pass loading; wheels on real ground; the screen closing.

In game:
1. Load a world with a construct built before the physics pass, with engines and a Small jet. Its engines now push the way its helm faces and its jets blow down; the server log names the construct and what was turned. Save, reload: nothing turns again.
2. A construct built after the pass (`/mobile paste test_jet`): nothing turns.
3. The autopilot toward a hill taller than its cruise height: it climbs before the hill, not into it. Under a bridge or an overhang it keeps its height.
4. `test_car` with a heavy load (a deck of iron blocks): it stands on its wheels at about the same height as empty, and settles without a long bounce.
5. Mine a block of a Medium jet by hand: the whole jet goes and nothing drops. With a pickaxe: one jet item. Blow one up with TNT: usually one item; with a big blast, often none.
6. Open Damage Control and walk ten blocks away, or break the console: the screen closes within five seconds.

## 2026-11-07: MB-17a, the state sync

Headless: 83 required GameTests pass twice. The new ones:
- a part is off on a parked construct, starving without fuel, running at any throttle (backward too) and idle at none;
- a packet goes out when it changes or every 100 ticks;
- an assembled construct with an engine, a tank half full of lava and a line lists exactly those three. Live at full throttle, the engine runs at 100 on the helm's keys, the tank is idle at 50 with lava, and the line flows. Parked, the engine and line are off. The packet reads back the same.

**Not run in a client:** the fans following the packet, and how often the packet goes out with many constructs.

In game:
1. `/mobile paste test_jet`: parked, the jet fans stand still. MAKE LIVE: they windmill slowly. Take the helm and press W: the stern jets spool up; let go: they ease back to a windmill.
2. Empty the stern tank with buckets while flying: those jets spool down and stop (starving), the lift jets keep turning.
3. Walk away to 100 blocks and come back: within five seconds the fans are right again.
4. With F3 network graph or a packet logger: a parked construct sends about one small packet every five seconds; a flying one up to four a second.

## 2026-11-07: MB-17b, grow-to-fit with the fuel tank

Headless: 86 required GameTests pass twice (the second on a reloaded test world). The new ones:
- a 2 x 2 x 2 drum facing north: the north-west bottom tile is first on every axis, the south-east top tile last, and the glass column is the front-left. A third layer grows it to 2 x 2 x 3. A fourth splits it into a 2 x 2 x 3 drum under a 2 x 2 x 1. Two tanks side by side stay apart (no square base).
- 20 buckets of lava go into the bottom layer, water is refused, the drum holds eight tanks' worth, and 5 drain through a top tile. Breaking a top corner leaves the bottom layer as a drum and three single tanks above, with all 15 buckets kept.
- the old id reads as the stand-in block and an old stack as the new item; a stand-in holding 5 buckets becomes the T1 tank with them within a tick and joins the tank above.

**Not run in a client.** In particular: placing and breaking by hand, a WorldEdit paste of an old schematic, and an older world with tanks in it.

In game:
1. Place four tanks in a 2 x 2 square, then four more on top. Fill any one with eight lava buckets, then empty it with buckets: the whole drum takes and gives them.
2. Place a ninth tank beside the drum: it stays a tank of its own. Make the drum 3 x 3 x 3, then add a fourth layer: a new drum starts on top.
3. Break one tank of a full drum: only that tank's share is lost with it, and the rest still work.
4. Load a world saved with the old jar that has tanks in it: they are still there and full, and tanks side by side join. `/mobile paste test_raft` works as before.
5. The tanks' sides no longer show the level; the HELM tab still shows the fuel aboard.

## 2026-11-07: MB-17c, the grown balloon

Headless: 88 required GameTests pass twice. The new ones:
- eight balloons make one envelope. An orange dye on one tile puts all eight on orange, and the drive maths lists eight orange balloons. Breaking a tile leaves the rest re-formed and still orange. A tile goes slack at 0.4 health and fills again at 0.9.
- an old balloon stack loads as the T1 balloon. A stand-in set beside a balloon is the T1 balloon on orange within a tick, and the pair joins on orange. A stand-in found by a chunk's scan is renewed at once, keeping lime.

**Not run in a client:** the fabric's colour following the channel, slack tiles, and an older world loading. The chunk-load trigger itself (as opposed to the scan it starts) is untested headless.

In game:
1. Place a 3 x 1 x 2 block of balloons and dye one tile red: every tile turns red. Dye it red again: all go back to violet (the helm's).
2. `/mobile paste test_airship`: four separate balloons as before, each its own envelope; it lifts as before.
3. Shoot one balloon tile until it smokes heavily: below half its health it goes slack (the look comes with the design's envelope; for now check the F3 block state, `slack=true`). Mend it with the Repair Wrench: `slack=false`.
4. Load a world saved before this jar with balloons on a channel: they are still there and still on that channel.

## 2026-11-07: MB-17d, the grown wing and fins

Headless: 90 required GameTests pass twice. The new ones:
- a 3-span, 2-chord wing facing north: its north-west tile is first on span and chord, its south-east tile last. A fin beside it stays its own. A wing lifts up; a fin facing north lifts east-west. Three fins stacked make one, with the bottom first.
- an old wing stack loads as the T1 wing, and a stand-in set beside a wing becomes the T1 wing and joins it.

**Not run in a client:** the fins' lift in flight (the engine's aerodynamics need a live ship), the fin's look, and an older world loading.

In game:
1. `/mobile paste test_jet`: its wings (two pairs, each two deep) fly as before.
2. Sneak and place a wing on the tail: it stands up as a fin. Fly fast and press A or D: with a fin aboard the construct slides sideways less and settles its yaw sooner than without.
3. Place a flat wing beside a fin: they stay apart (F3: each `along=single`).
4. Load a world saved before this jar with wings on a construct: they are still there and still lift.

## 2026-11-07: MB-17e, the grown pontoon

Headless: 92 required GameTests pass twice. The new ones:
- three sponson pontoons and a cask one make one 2 x 2 hull, all sponson, and the gather lists four floating parts;
- an old floater stack loads as the T1 pontoon, and a stand-in set beside a pontoon becomes the T1 pontoon and joins it.

**Not run in a client:** a hull floating, and an older world loading.

In game:
1. `/mobile paste test_raft`: its four corner pontoons float it as before (each its own hull).
2. Build a 3 x 1 x 3 hull of pontoons under a deck and launch it on water: it floats level; take the pontoons off one side and it lists.
3. F3 on a pontoon: `style=cask`. (The wrench will switch it to sponson.)
4. Load a world saved before this jar with floaters on a construct: they are pontoons now, still floating it.

## 2026-11-07: MB-17f, the grown engine

Headless: 94 required GameTests pass twice. The new ones:
- facing north, the top goes up, east and down by turns; facing up it starts north. All 24 ways are different, each with its front, top and left square.
- a V of six facing north: the north-west tile is first/first, the south-east last/last, and the bays alternate hatch and louvre. A third bank, a fourth cylinder and a second layer each stay apart. Engines facing or turned differently stay apart. Three facing up make one, its top tile first.
- one red dye on a tile puts all six on red, and the gather lists six engines on red.

**Not run in a client:** placing facing up or down, the colour on a dyed engine, and an older world loading. Engines saved on a channel lose it (on the helm's again).

In game:
1. Place three engines in a row facing the same way, then three more beside them: F3 shows `along` and `across` running first to last, and `bay` alternating.
2. Dye one: all six show the colour. Put a Throttle on that colour aboard and open it: the whole V answers.
3. Place an engine looking straight down while facing east: F3 shows `facing=down` and a `turn` whose top points west, back toward you.
4. `/mobile paste test_raft`: its two engines (apart) push as before.

## 2026-11-07: MB-18a, the damage overlay

Headless: 94 required GameTests pass (no server rule changed: the bands come by the health packet of MB-15f, already tested). **The overlay is client-only and has not run in a client.**

In game:
1. `/mobile paste test_airship`, MAKE LIVE. Shoot a deck plank a few times: below three quarters of its health it shows light cracks; below a half heavier; below a quarter the heaviest (the game's crack stages 3, 6 and 9 for now). The smoke bands match.
2. Fly the construct and turn it: the cracks stay on their blocks and turn with the construct, with no flicker or offset.
3. Damage a block from another mod aboard (a chest, a Create casing): it cracks the same way.
4. Mend a block with the Repair Wrench: its cracks lighten band by band and vanish above three quarters.
5. 30 damaged blocks in view: no drop in frame rate (F3).

## 2026-11-07: MB-19a, the Engineer's Wrench

Headless: 95 required GameTests pass twice. The new one: without a wrench nothing happens. A T1 wrench puts a two-tile engine on channel 5 and remembers 5, but cannot point it. A T2 wrench points the engine up (both tiles) and turns a tile a quarter, its channel kept. A Medium jet's filler sets the controller's channel. A pontoon refuses a channel, and its two-tile hull turns sponson. Twenty blocks off, nothing changes.

**The pop-up has not run in a client.**

In game:
1. Craft a T1 wrench and use it on an engine: a small panel opens to the right of the crosshair with a teal line to it, the world still drawn. Moving the mouse does not turn the camera.
2. Click the red chip: the engine (all of a joined engine) turns red and the chip is ringed. Click it again: back to the helm's colour.
3. Use it on a pontoon: the chips are dim and it reads PASSIVE: NO CHANNEL; click LOOK: the hull's `style` turns sponson (F3). Sneak-use another pontoon: it cycles without the panel.
4. With a T1 wrench the FACE and TURN keys are dim and read T2+. With a T2 wrench, FACE steps the engine's front through the six directions and TURN its quarter turn.
5. Esc, a click outside the panel, or sneak + right-click closes it. Breaking the part closes it.
6. At the smallest window (GUI scale 4 on 1366 x 768) the panel stays on screen.

## 2026-11-07: MB-19b, the Throttle screen

Headless: 96 required GameTests pass twice. The new one runs the screen's asks on the server: channel 4, handle 7, a target ask ignored without HOLD; HOLD on, the target +3 then +50 (moving 10); the handle at 2 taking it off HOLD; a block that is not a throttle refused.

**The screen has not run in a client.**

In game:
1. Right-click the front face of a throttle aboard `test_airship`: the THROTTLE screen opens (the world dimmed behind it). Right-clicking the top still steps the handle.
2. Click the red chip: the throttle's badge turns red (the chip ringed, RED under the grid).
3. Drag the bar to the top: 100%, and the channel's balloons pull. Press -: 90%.
4. HOLD ON: the bar turns gold and TARGET shows the height; + raises it a block (Shift + ten) and the construct climbs to it.
5. DONE or Esc closes it. Walk away while it is open and press +: nothing happens beyond 8 blocks.

## 2026-11-07: MB-19c, the HELM tab's parts table

Headless: 97 required GameTests pass twice. The new one builds an engine, a two-tile wing, two balloons (one dyed orange, one with a tile at a fifth of its health) and a pontoon: five rows in the order engines, wings, balloons, pontoons, numbered by kind; nothing out while parked; while live, the engine and the orange balloon by throttle, the wing by its speed share, the rest full; the hurt balloon at 20%; a tank a quarter full reads 0.25.

**The table has not run in a client.**

In game:
1. Open the core of `test_airship` and the HELM tab: the info box shows FUEL, the column heads PART CH OUTPUT HEALTH, a row per part, and WEATHER at the foot. A grown balloon is one row.
2. MAKE LIVE and lift: the balloons' bars are full, the jets' follow the throttle. A dyed part shows its dye in CH; a part on the helm's keys shows a dash.
3. Hit a balloon with an arrow until its overlay shows: its HEALTH turns gold under 50% and red under 25%.
4. More rows than fit: the mouse wheel scrolls them and a bar shows at the right.
5. DETAILS shows the old notes; PARTS shows the table again.
6. With `drive.turbulenceTest = 1` in the server config: WEATHER reads TURBULENT: more drag over 20 b/s, in gold.
7. Burn the tanks low: the FUEL line turns gold below a quarter.

## 2026-11-07: MB-19d, the pre-flight check

Headless: 98 required GameTests pass twice. The new one builds two engines facing opposite ways: lift for 82% of the weight fails with 82, and no lift or enough passes; on the helm's keys they don't cancel, both on orange they do (2 parts, orange); with no tank both are dry and there is no fuel; with a tank on one engine and a lone tank, one tank is alone and one engine dry; lava in the joined tank gives fuel aboard.

**The panel has not run in a client.** The SURE? second click on MAKE LIVE is gone (steps 2 and 3 of the MB-4 section above now open the check instead).

In game:
1. Open the core of a parked `test_airship`, HELM tab, MAKE LIVE: the PRE-FLIGHT CHECK panel opens in the middle, the screen dimmed behind it, with four rows. All ticks: the key reads MAKE LIVE in teal; press it and the construct goes live.
2. PARK, take balloons off until the lift is short, MAKE LIVE: "Lift for the weight" has a red cross and "Lift holds N% of the weight…" under it; the key reads MAKE LIVE ANYWAY in gold.
3. Dye two jets facing opposite ways the same colour: "Thrusters pull together" fails gold, naming the colour.
4. Break the fuel line between a tank and its engine: "Tanks joined to engines" fails gold. Empty the tanks: "Fuel aboard" fails red.
5. BACK and Esc close the panel and leave the screen open; a second Esc closes the screen. While live, CHECK on the key row opens the panel with BACK only.
6. A viewer who is locked out sees the panel with BACK only.

## 2026-11-07: MB-19e, the Helm HUD

Headless: 99 required GameTests pass twice. The new one checks the warning rules: none when all is well; low fuel under a quarter or two minutes; out of fuel (not low as well) when a part starves or the tanks are dry under a burn; no fuel warning when none is needed; too heavy when the lift is short, but not with no lift aboard; lift 2 blocks to the left rolls right, 2 to the right rolls left, 1 block is fine; overstress at the strain's warning; rough air; the stress bar puts harm at three quarters. **The figures are read from a live ship, which the headless server cannot drive, and the HUD has not run in a client.**

In game:
1. Sit at the helm of `test_airship`: the HUD shows in the bottom-left above the chat line: FUEL with its bar, % and minutes; BURN; LIFT with two thin bars and a %; speed, climb; GND; STRESS. Stand up: it goes within a second. F1 hides it.
2. Lift off: LIFT reads over 100% in teal; climb reads + while rising, - while sinking; GND counts the blocks below.
3. Take balloons off until it sinks: LIFT turns gold under 100% and TOO HEAVY TO LIFT shows in red above the panel.
4. Put all the balloons on one side: UNBALANCED · ROLLS LEFT or RIGHT, toward the side without them.
5. Burn the tanks low: LOW FUEL · N MIN in gold; at empty, OUT OF FUEL · N STARVED in red.
6. Fly fast: the stress bar goes gold, then red, and OVERSTRESS shows before the hull is hurt.
7. With `drive.turbulenceTest = 1` in the server config: ROUGH AIR in gold.

## 2026-11-07: MB-19f, the build overlay

Headless: 100 required GameTests pass twice. The new one builds two opposed engines, a balloon and a pontoon: lift at the balloon, buoyancy at the pontoon; parked, a vector per engine at full force and no net arrow; lift 3 and 2 blocks off the mass is unbalanced; live at half throttle, vectors at half and a net of nothing; mass under the lift is balanced; the overlay switches on, off and over to another construct. **Nothing of it has been drawn in a client; the centre of mass comes from Valkyrien Skies and is untested headless.**

In game:
1. Hold the Engineer's Wrench near `test_airship` and use it on the air: "Build overlay on…" in the action bar; a gold ring at the centre of mass, a teal ring at the balloons' centre, rings facing you as you walk round, seen through the hull.
2. Each jet shows a dashed teal arrow the way it pushes, full length while parked; no gold arrow while parked.
3. MAKE LIVE and lift off: the arrows grow and shrink with the throttle; a dashed gold arrow from the centre of mass shows the net thrust.
4. Move the balloons to one side: a red bar from mass to lift and an UNBALANCED tag over the lift.
5. Use the wrench on the air again: "Build overlay off." and the drawing goes. On the core's HELM tab, OVERLAY switches it too and is lit teal while it shows.
6. Walk 100 blocks away: the overlay goes by itself. On a boat with pontoons: a blue ring at the pontoons.

## 2026-11-07: MB-19g, the Fuel Tank's screen

Headless: 101 required GameTests pass twice. The new one stacks two tanks: one tank of two tiles, both rooms, empty; 3000 mB of lava through a pipe on the top tile reads from the bottom one, counted in (a pipe only asking counts nothing); burning takes fuel out and counts it. **The screen has not run in a client.**

In game:
1. Right-click a tank with an empty hand: the FUEL TANK screen opens (in the T1 bronze), with the flow line PIPES → TANK → ENGINES and the rows. A bucket of lava in hand still fills it; a tank block in hand still places against it.
2. An empty tank: FUEL reads Empty; LEVEL 0 / 8,000 mB; the arrows still and dim.
3. Pour a lava bucket in with the screen closed, then open it: FUEL Lava, RATING its worth a mB, LEVEL 1,000 / 8,000 mB. A drum of several tiles shows "N tiles" at the top right and the whole drum's level.
4. Aboard `test_airship`, make it live with the screen open on one of its tanks: DRAIN and the second arrow's figure count up, its dashes move; the tank's box darkens as it empties.
5. Pipe fuel in (another mod's pump): FILL and the first arrow move.
6. DONE or Esc closes it; walk away beyond 8 blocks and it closes by itself.

## 2026-11-07: MB-19h, the part tooltip cards

Headless: 102 required GameTests pass twice. The new one checks that every part has a T1 card and planks and the core don't; that each figure is the config's and no better than its best; that a small jet's thrust bar is set against the large jet's, with its three sizes under Shift; a tank holding the config's mB a tile at 1, 8 and 27 tiles; a flat wing at most 3 × 1 × 3; the engine to three cylinders by two banks. **The card has not been drawn in a client.**

In game:
1. Hover a Mobile Balloon in the inventory: a dark card 150 wide with a bronze top edge, the name, a T1 badge, "Lifts by itself, or by its dye channel" in grey, LIFT with its kN a tile and a full bar; "Shift: sizes and use" at the foot.
2. Hold Shift: SIZE / LIFT with 1×1×1 (1), 2×2×2 (8), 3×3×3 (27) and their kN, then the balloon's own lines, then "Live config values".
3. Hover a small jet: its THRUST bar is short against the large jet's; with Shift, Small, Medium, Large and their thrust.
4. Change `parts.balloonLift` in the server config and reload the world: the card shows the new figure.
5. Near the right edge of the screen the card flips to the cursor's left; near the bottom it moves up.

## 2026-11-07: MB-20a, the fuel valve and the flow gauge

Headless: 103 required GameTests pass twice. The new one lays tank, line, valve, line, engine:
- open, the engine's network holds the tank;
- an empty hand's right-click shuts the valve and the engine's side holds no tank;
- opened again with a redstone block on it, it stays shut (open by hand, held by the signal);
- the signal gone, it passes;
- the gauge reads 8 at half flow, 1 for a trickle, 15 at full and 0 for none.

The recipe test now checks both recipes. **Neither has run in a client, and the gauge's comparator update and live flow need a live construct, which the headless server can't drive.**

In game:
1. Craft both (a fuel line under a lever; a fuel line under a comparator). They join lines, tanks and engines as a line does; the valve's hub is gold, the gauge's hub the throttle's plate.
2. Aboard `test_airship`, put a valve in the line between its tank and a jet. MAKE LIVE and fly; right-click the valve with an empty hand: "Valve shut: the engines past it starve.", the hub turns red, and the jet past it starves within a second or two (the HUD's OUT OF FUEL).
3. Open it again and put a lever beside it: the lever on holds it shut ("held shut by a redstone signal" when you open it by hand), off lets fuel through.
4. Put a gauge in the line with a comparator and a redstone lamp beside it: the lamp lights while the jets burn; the comparator's strength rises with the throttle. Right-click the gauge: "Flow: N mB a second (P% of full throttle)."
5. With a block in hand, right-clicking a valve or gauge places the block against it.

## 2026-11-07: MB-20b, the Air Propellers

Headless: 104 required GameTests pass twice. The new one mounts a Light on a one-tile engine:
- one part, the propeller, at full thrust pulling the way it faces; the engine adds no push of its own;
- it burns a one-tile engine's fuel, and the disc check passes;
- a plank in the disc stops it, and the check counts it;
- a plank outside a Light's disc leaves it turning, but stops a Heavy, whose disc is wider;
- a Heavy on a one-tile engine gives half its thrust;
- a tank on the engine feeds the propeller;
- with no engine it doesn't turn, and the check says so.

The recipe test lists both. **Not flown in a client.**

In game:
1. Craft a Light Air Propeller (iron round a gold ingot) and place it on the front of an engine aboard a test boat or airship: a hub with the turbine face pointing away from the engine.
2. MAKE LIVE and press W: it pulls the way its face points (the build overlay shows a teal arrow out of it, not out of its engine). Put it on the back of an engine facing backward: S pushes forward.
3. Put a block beside the hub, inside the 3×3 disc: the arrow goes and the pre-flight check's "Propellers free to turn" fails, "1 propellers are blocked by the hull".
4. A Heavy (four Lights round a Tetrium ingot) on a one-tile engine pulls at half; on a two-cylinder engine at full. Its 5-wide disc must be clear too.
5. Climb high: the propeller's pull thins with the air, as a balloon's lift does.
6. Dye it, or use the wrench: its channel takes a throttle's value. The HELM tab lists "Propeller 1"; its tooltip card shows THRUST, DISC and ENGINE FOR FULL THRUST.

## 2026-11-16: MB-20c, the Paddlewheels

Headless: 105 required GameTests pass twice. The new one sets two Small tiles side by side along the axle with a one-tile engine at the end:
- one wheel of two tiles; a part per tile at the bottom of its disc pushing north at half, each burning half the engine; the engine adds no push of its own;
- a plank in one tile's disc stops that tile, and the check counts the wheel once;
- a dye on one tile puts the whole wheel on orange;
- the wrench shows "Open wheel", and fitting the paddle box changes every tile;
- water at the bottom paddles is sampled, and doesn't block the disc;
- with no engine it doesn't turn, and the check says so.

The recipe test lists both. **The bite itself (how deep the paddles lie, worked out on the physics thread) and the looks are untested headless; nothing has been sailed in a client.**

In game:
1. Craft a Small Paddlewheel (spruce planks and sticks round an iron block). On a boat, hang one or more tiles off the stern, side by side along the axle, with an engine touching the end tile, the wheel's bottom in the water.
2. MAKE LIVE and press W: the boat moves the way you faced placing the wheel. Lift it out of the water (or sail into shallows where its bottom is dry): it stops pushing.
3. Put a block of the hull in the wheel's disc (above, below or beside a tile across the axle): the pre-flight check shows "1 propellers or paddlewheels are blocked by the hull".
4. A Large wheel (four Smalls round Tetrium) needs two engine tiles a tile for full thrust; with less it pushes in proportion.
5. Use the wrench on it: LOOK reads "Open wheel"; click it for "Paddle box", and every tile changes.

## 2026-11-16: MB-20d, the Marine Propellers

Headless: 106 required GameTests pass twice. The new one mounts a screw on a one-tile engine:
- one part of the water's kind at full thrust pulling north, a plank beside it no matter;
- it burns for its engine and doesn't thin with the air;
- the water under its hub is sampled;
- a Large's disc reaches the plank and stops it; clear, the Large gives half on a one-tile engine;
- Cast Bronze when placed, and the wrench's LOOK makes it Scimitar, kept in its block entity.

The recipe test lists both. **The bite on the physics thread and the looks are untested headless; not sailed in a client.**

In game:
1. Craft a Marine Propeller (four copper ingots round an iron ingot) and place it on the back of an engine on a test boat, below the waterline, facing backward: S pushes the boat forward (or face it forward for W).
2. Lift the stern out of the water: it stops pushing.
3. A Large (four screws round Tetrium) needs its 3-wide disc clear of the hull and a two-tile engine for full thrust.
4. Use the wrench on it: LOOK reads "Cast Bronze"; click it for "Scimitar" (only the look changes, no figures).

## 2026-11-16: MB-20e, the Lift Rotor

Headless: 107 required GameTests pass twice. The new one sets a rotor down whole:
- every filler of the 2×2 base finds its controller;
- a one-tile engine touching the base turns it at a quarter, lifting from the base's middle; the engine adds no push of its own;
- it burns for its engine, its disc is clear, and it thins with the air;
- a block over the base (the mast) stops it and the check counts it;
- a block in the 5-wide disc stops it; one beyond the disc's round edge doesn't;
- mining a filler breaks the whole rotor.

The recipe test lists it. **Not flown in a client.**

In game:
1. Craft a Lift Rotor (three Heavy Air Propellers over iron, gold, iron blocks) and place it on the deck of a test airship: a 2×2 base with the turbine face on top of the controller. Put an engine of four tiles (two cylinders by two banks) against the base.
2. Make sure nothing stands in the two layers above the base within 2½ blocks of its middle. MAKE LIVE and climb: the rotor lifts (the build overlay draws its arrow up from the base's middle); the HELM tab lists "Rotor 1".
3. Put a block in the disc: the pre-flight check's "Propellers and wheels free to turn" fails, and the rotor stops lifting.
4. Mine a block of the base: the whole rotor drops as one item.
5. Place one on a wall: it lifts sideways (a thruster); its base turns with where you looked.

## 2026-11-16: MB-20f, the gyros

Headless: 108 required GameTests pass twice. The new one sets a Gyro 2×2×2 down whole:
- every filler finds its controller, and a Large Gyro's far corner too;
- one part carries its steadying and pushes nowhere;
- a redstone block on a filler takes it to nothing, and removing it restores it (a signal of 5 leaves two thirds);
- in the force maths a construct tilted a tenth gets the gyro's steadying times the tilt as a righting torque, against the tilt, with no push;
- mining a filler breaks the whole gyro.

The recipe test lists all four. **Not flown in a client.**

In game:
1. Craft a Gyro (four gold ingots round the core's Gyroscope part), then a 2×2×2 (four Gyros), a Large (four 2×2×2s round Tetrium) and a Control Moment Gyro (four Larges round Magnatite). Each bigger one grows the way you look, to your right and up.
2. On a test airship, put all its balloons to one side: it leans. Add a Large Gyro: it leans less.
3. Put a lever on a gyro and switch it on: the lean comes back; off, it steadies again.
4. Mine any block of a 2×2×2: the whole gyro drops as one item.

## 2026-11-16: MB-20g, STEER and REV

Headless: 109 required GameTests pass twice. The new one:
- sets REV on a two-tile engine with the wrench: both tiles take it and it pushes the other way;
- sets STEER: both tiles steer;
- a fuel tank refuses both;
- in the force maths, with A held and no W, two steering engines two blocks either side of the centre of mass run half forward (the right one) and half back (the left one), and without STEER neither moves.

**Not flown in a client.**

In game:
1. On a test boat with an engine either side of the stern, use the wrench on each: the pop-up's STEER and REV keys are lit up (no longer dim). Click STEER on both: the key turns teal.
2. MAKE LIVE, hold A with no W: the boat turns left faster than the helm's turn alone, the right engine pushing ahead and the left one astern.
3. Put both engines on one dye (the same channel) and REV on one of them: a throttle on that dye turns the boat on the spot.
4. REV a single engine on the helm's keys: W now drives it backward, as if it were placed the other way.
5. Use the wrench on a tank or a balloon and click STEER: "Only engines, jets, propellers and paddlewheels steer or reverse."

## 2026-11-16: MB-20h, the Built Jet and the Combustion Chamber

Headless: 110 required GameTests pass twice. The new one:
- three tiles in a line facing north are one jet: turbine at the exhaust, combustion, intake at the back;
- each tile pushes south at the config's thrust and burns its share, and it counts as one jet;
- a 3-long jet refuses a chamber;
- cut to 2 long it is an intake and a turbine and pushes nothing; the chamber fitted, both tiles hold it, the item is used, and it pushes;
- broken, it gives the chamber back once and the tile left holds none;
- four long reads nozzle, turbine, combustion, intake.

The recipe test lists both. **Not flown in a client.**

In game:
1. Craft Built Jet tiles (iron and Tetrium round a small jet makes four) and place three in a line at the back of a test boat, looking backward (the exhaust's way): a nacelle with the turbine on the exhaust tile's sides and the lip on the intake's back.
2. MAKE LIVE and press W: the boat moves ahead. Its tooltip card shows THRUST and BURNS a tile, and Shift lists the sizes.
3. Mine the intake tile so it's 2 long: it stops pushing. Craft a Combustion Chamber (blaze powder and iron round a blast furnace) and use it on the jet: "Combustion Chamber fitted: the jet burns." It pushes again.
4. Mine the jet: the chamber drops once with the tiles.
5. Grow it 2 wide and 2 tall: one jet of eight tiles (HELM tab: "Jet 1").

## 2026-11-16: MB-20i, the Vectoring Nozzle

Headless: 111 required GameTests pass twice. The new one:
- a nozzle behind a 1-wide Built Jet's exhaust vectors every tile, and taken away, none;
- a 2-wide jet with one nozzle isn't vectored, and with two it is;
- in the force maths, with W and A held, a vectored jet three blocks behind the centre of mass pushes sideways by sin 20° of its push and turns the construct left harder by exactly that times three.

The recipe test lists it. **Not flown in a client.**

In game:
1. Craft a Vectoring Nozzle (a Built Jet tile with Tetrium and a piston) and place it on the exhaust face of a Built Jet at the back of a test airship.
2. MAKE LIVE, hold W and A: it turns left faster than without the nozzle.
3. Widen the jet to 2 tiles: with one nozzle it no longer swings; add a second on the other exhaust tile and it does.

## 2026-11-16: MB-20j, the Lift Fan

Headless: 112 required GameTests pass twice. The new one:
- checks the fan layout: every tile of a 1×1, 2×2 or 3×3 square a fan; a 4×4's corners plates; a 3×5 one fan and two spare rows; a 2×5 two fans and a spare row;
- a 2×2 panel blowing down lifts with four fan tiles at the config's thrust;
- made 2 thick, it pushes from the blowing layer only, half as much again a tile, and burns half as much again.

The recipe test lists it. **Not flown in a client.**

In game:
1. Craft Lift Fan tiles (Tetrium and iron round a Heavy Air Propeller makes four) and lay a 3×3 panel in the deck of a test airship, looking down as you place them: the fan tiles show the turbine underneath.
2. MAKE LIVE and climb with space: the panel lifts (the HELM tab lists it as one jet).
3. Lay a 4×4: its corner tiles are plain housing plates. Add a second layer under a panel: it lifts harder.

## 2026-11-16: MB-20k, the old jets onto their new ids

Headless: 113 required GameTests pass twice. The new one:
- the chunk scan finds the old small jet's stand-in and not the new jet;
- the stand-in becomes `mobile_small_jet_t3` with its facing (up), roll (east) and orange channel, and the old item id gives the new item;
- an old Medium set down whole is found by the scan and becomes one Built Jet of twelve tiles in its box, facing north, on orange.

The re-facing test now expects a stood old Medium to end as a Built Jet still blowing down. **Not tried on an old world in a client.**

In game:
1. Before updating, keep a copy of a world with a small jet, a Medium and a Large on a construct and in the open. After updating, load it: the small jet is still there, facing as before; the Medium and Large are Built Jets of 2×2×3 and 3×3×5 (their tooltips and the HELM tab say "Built Jet"), and push as before (the Large a little more: 45 tiles × 250 kN).
2. An old Medium item from a chest places as a Medium and becomes a Built Jet at once.
3. The recipe book has no Medium or Large; the small jet's recipe makes "Mobile Jet Engine" under the new id.
4. `/mobile paste test_jet` and `//schem load test_airship` paste with working jets.

## 2026-11-16: MB-21a, the parts' sounds (stand-ins)

Headless: 114 required GameTests pass twice. The new one:
- every id is a registered sound event with an entry in `sounds.json` (and none extra);
- each part sounds as its family (a Marine Propeller a screw, planks nothing; the engine's loop `engine.steam_loop`);
- the pitch runs 0.6 to 1.4 by the throttle's size; a jet is heard to 64 blocks and a gyro to 12;
- of seven loops the construct plays the four loudest, never one out of hearing.

**Nothing has been heard in a client.** The sounds are the game's own, so expect furnace crackles for engines, elytra wind for jets, a bee buzz for propellers.

In game:
1. On a test airship, MAKE LIVE: the jets' loop starts quietly (a piston sound first as they run), rising in pitch as you open the throttle; release W and it falls with a piston sound.
2. Walk away: past 64 blocks the jets fall silent.
3. Fit five kinds of part on one construct: only four loops play; walking round changes which.
4. Empty the tanks while flying: sputters (fire-extinguish hisses) now and then, the loop's pitch dropping.
5. The Blocks volume slider controls them.

## 2026-11-17: MB-21b, the particles and the remaining sounds (stand-ins)

Headless: 118 required GameTests pass twice. The four new ones:
- every particle id of the design's section 2 is a registered type of its kind (tinted, block or plain), the sprite ones with their `particles/<name>.json` and the block ones without;
- the player's setting (all; decreased half and no shimmer; minimal only damage smoke and debris, a quarter), 64 and 128 blocks, rates by throttle, the bands' effects, the budget of 400 a construct and 1,500 in all, which counts each particle until it dies;
- blocks a construct loses reach its players with their block and kind (part, balloon, tank, plain block, air never), at most 64 a tick, the alarm only when a part was lost; the packet arrives whole;
- the hull is quiet below 0.8 strain, then creaks, then groans from 0.95; a rattle at band 1, a strain at 2, fire at 3; a part breaks, a balloon pops, a tank bursts; the screw is heard to 40 under water; stacked loops play slightly louder; the throttle's lever clacks for the handle, not for a channel.

**Nothing has been seen or heard in a client.** The particles use the game's sprites (smoke, campfire smoke, flame, firework sparks, lava, drips, splash, bubbles) and the sounds the game's own, so expect furnace-like smoke and a fire crackle.

In game:
1. On a test airship, MAKE LIVE and open the throttle. Light grey smoke comes from each engine's nozzle face, and steam puffs rise from its top faster as it turns. Jets throw an amber flame from their exhaust tiles, with a faint shimmer at full throttle.
2. Fly forward: the smoke trails behind rather than piling up in front.
3. Hover a lift rotor or lift fan within 12 blocks of the ground: dust blows out in a ring, less as you climb. Over water it throws spray.
4. Run a screw or paddlewheel on water: bubbles behind the screw, foam on the surface, splashes from the paddles.
5. Damage a hull (TNT, `/mobile` damage tools, or ramming). Blocks below three quarters spark now and then and rattle; below a half they smoke grey and strain; below a quarter they smoke black, burn with a fire loop, drop chips, and fuelled parts throw embers. A parked construct still smokes.
6. Hole a balloon: it hisses. Hole a full tank: it drips its fuel's colour and trickles. Cut a running fuel line to band 3: it sprays.
7. Blow a part off: a burst of its chips, smoke, the break sound, and an alarm if you stand aboard (none if you stand on the ground). Blow a balloon tile off: fabric shreds and a pop. A tank: the burst.
8. Fly fast enough for the HUD's overstress warning: the hull creaks, and groans near its limit.
9. Move the throttle's handle and open or shut a valve: each clacks.
10. Set Particles to Decreased (no shimmer, fewer) and Minimal (only damage smoke and chips). Lower `effects.maxPerConstruct` in `config/bsp_mobile-client.toml` to 50: the far parts' exhaust thins first, while damage smoke keeps going.
11. Dive under water beside a running screw: its loop carries farther.

## 2026-11-18: MB-22a, the audit's crashes and duplication

Headless: 121 required GameTests pass twice. The three new ones:
- a chambered 2-long Built Jet grown to 5 long, its middle broken with no drops, leaves two 2-long jets holding no chamber, and mining both halves gives no chamber back;
- powered pistons beside a Gyro 2×2×2 and a lift rotor move neither (a control piston pushing stone shows the pistons ran);
- a player beside a core reaches it, the same player 40 blocks off does not, and a core position a million blocks away is refused without its chunk being loaded.

In game:
- [ ] Fit a Combustion Chamber to a 2-long Built Jet, grow it to 5 long, break the middle tile by hand without a pickaxe. Neither half pushes when live (each is 2 long with no chamber), and mining both with a pickaxe drops tiles only.
- [ ] The same jet, the middle mined with a pickaxe instead: one chamber drops with the tile, and neither half holds one.
- [ ] Put a sticky piston and a lever beside a Gyro 2×2×2 and beside a lift rotor's base: the piston does not extend.

## 2026-11-18: MB-22b, the lock, reach and rate limits (D159 to D161)

Headless: 124 required GameTests pass twice. The three new ones, and one added check:
- aboard a locked construct, a stranger's step on the throttle's top, dye on the engine, turn of the valve and Engineer's Wrench are each refused and change nothing, while the owner's throttle step and wrench go through; the helm's rule stands up the stranger and keeps the owner; assembling the locked core leaves no lock behind;
- the same TNT blast breaks an unlocked loose core but not a locked one; the locked core set to air without drops leaves its lock once;
- the rate limits: one ask every 10 ticks a player, others unaffected, a clock gone back starting afresh; six asks a tick and no seventh;
- `/mobile remove` forgets the construct (added to the admin test). Health moving with a turned construct needs one that has turned, which the headless server cannot do.

Not tested headlessly: a seated driver actually being stood up (no seat entity without a client), the throttle screen's packet path (the same check as the throttle's top), a Create drill on a locked core.

In game:
- [ ] Lock a core, assemble it, and have a second player (not on the owner's team) try the throttle's top and its screen, a dye on an engine, a valve by hand and the Engineer's Wrench: each says the construct is locked and nothing changes. The owner can do all of them.
- [ ] The second player can still open the tank's screen and the core's screen.
- [ ] The second player sits at an unlocked construct's helm; the owner locks the core: within two seconds the driver is stood up with the locked line.
- [ ] Release the construct with the core still locked; set TNT beside the core: the core stands. Break it as its owner: the core and its lock drop.
- [ ] `/mobile remove <id>` on a construct that has turned 90°: the damaged blocks are still damaged where they stand (the damage overlay shows on the same blocks).

## 2026-11-18: MB-22c, the propulsor rules (D162 to D164)

Headless: 130 required GameTests pass twice. The six new ones, and one added check:
- one engine with a Light propeller behind-mounted on two faces turns only the one at the lower position; the other pushes nothing, burns nothing, and the pre-flight check counts it unturned; a propeller turned by an engine beside its hub has a clear disc and full thrust;
- a lone Lift Fan tile counts as a part;
- a lone Built Jet tile pushes and burns nothing;
- three paddlewheels in a row front to back stay three wheels facing north; two fins side by side stay two fins facing north;
- a fuelled tank knocked off by an impact queues its burst;
- the wrench setting a part's channel marks the construct to be gathered again (added to the lock test).

Not tested headlessly: the closed-region rule for channel parts (it needs Region Guard's region and a live construct), a Lift Fan-only construct actually hovering with no helm.

In game:
- [ ] Put a Light Air Propeller on two faces of one Mobile Engine, each facing away from it, and go live: only one spins and pulls; the pre-flight check says one propeller has no engine. Give the second its own engine: both pull.
- [ ] Put an engine beside a Light propeller's hub instead of behind it: it turns, and the pre-flight check passes.
- [ ] A 2-long Built Jet without a chamber on the helm's W: the HELM tab's fuel burn stays at zero, and its parts row shows it idle.
- [ ] A construct with only Lift Fans and no helm, a throttle on HOLD: it hovers.
- [ ] Dye a running engine's channel while live: it follows its new channel at once.
- [ ] Place three Small Paddlewheels one behind another, all facing the same way: each keeps its facing.
- [ ] Ram a construct with a full tank at the bow: the tank bursts with fire.
- [ ] In a Region Guard region with `mobile-constructs deny`, open a throttle driving a forward engine: the construct does not move forward; a throttle on a lifting jet still lifts.

## 2026-11-18: MB-22d, performance and stale state (D166)

Headless: 134 required GameTests pass twice. The four new ones:
- the Built Jet has 24,576 block states and the engine 1,536; REV set on a 2-long Built Jet reaches both tiles and stays when a third joins, and the jet pushes the other way;
- a 1,024-tile diagonal of fuel tank tiles stays loose and is sorted in well under half a second; a 3×3×3 still forms one tank;
- blasts settle two of radius 16 a tick, one even if larger, small ones all;
- an old Medium whose cells lie in an unloaded chunk is not re-formed and its chunk is not loaded.

The re-facing test counts only jet items now (a neighbouring test's blast scattered planks into its area once the new tests moved the layout).

Not tested headlessly: the physics thread putting stats back (a race), the queues cleared when the server stops, other mods' ships forgotten in the sweep.

In game:
- [ ] Set REV on an engine with the Engineer's Wrench, close and reopen the pop-up: REV shows on. Leave and come back (chunk reload): still on.
- [ ] Set STEER on a Built Jet, add a tile to it: STEER stays on for the whole jet.
- [ ] Note the time the game takes to load a world with the mod against the MB-22c jar (fewer block states).
- [ ] Set off ten TNT at once against a large construct: the server does not stall; the damage spreads over a few ticks.

## 2026-11-18: MB-22e, the client fixes

Headless: 135 required GameTests pass twice. The new one: every family's loop starts loud enough to carry its range (a screw under water 40 blocks), and plays within 0 to 1, idling quieter than running and two slightly louder than one. The Lift Fan test also checks a panel counts as one jet. **Everything else in this task is client-side and has not run in a client.**

In game:
- [ ] Stand 40 blocks from a running jet: its loop is heard (it stopped at 16 before). Walk to 70: it fades out.
- [ ] A construct idling, then on full throttle: the loop gets louder. Two jets play slightly louder than one.
- [ ] Park a running construct (leave it still): each family's stop sound plays where it stood, and the loops fade rather than cut.
- [ ] Open a core's screen with a second player; rename the core from the first: the second player's screen shows the name, and no red "locked" note appears for them.
- [ ] Type 250 over 100 in the PLAN tab's cruise box during a running autopilot: nothing changes until Enter or a click elsewhere, then it climbs to 250.
- [ ] Open a core's screen and have someone break the core: the screen closes within about five seconds.
- [ ] Assemble a construct, turn it about 45°, KEEP OUTLINE: the boxes sit square on its blocks.
- [ ] A badly damaged large construct: frame rate as before or better; damage rattles and strains still sound now and then.
- [ ] Plate more than 512 blocks: the nearest are drawn plated; no frame drop.
- [ ] Hole a full tank and park the construct: it drips and hisses.
- [ ] Place a gyro: the heart shows through the cage.
- [ ] A construct with a Lift Fan panel: the HELM tab's parts line counts it as a jet.

## 2026-11-18: MB-22f, the screens rule

Headless: 136 required GameTests pass twice. The new one: the wrench's pop-up lies inside the window and off the crosshair at 320 × 240, 455 × 256, 480 × 270, 640 × 360, 960 × 540 and 1920 × 1080, with and without the engine's row. **The rest is client-side and has not run in a client.**

In game (set the GUI scale so the window is 320 × 240 scaled, then on Auto):
- [ ] The core's screen, every tab: no text runs over a key, a box's edge or another label; long names end in "…".
- [ ] Switch the game's language to one with longer words (Deutsch): the same holds.
- [ ] Use the Engineer's Wrench on a part at 320 × 240: the pop-up sits below the crosshair, and the part stays visible. At a larger size it sits to the right.
- [ ] The Throttle and Fuel Tank screens, the Helm HUD and a part card with Shift held: nothing overruns.
- [ ] The Blocks tab of a core with many kinds aboard scrolls smoothly.
- [ ] Hover an old Medium jet item: its tooltip begins "Not crafted any more".

## 2026-11-18: MB-22g, tests and docs

Headless: 141 required GameTests pass twice. The five new ones (`GateGameTests`): the throttle, tank and console packets' reach from the player (a block in a chunk not loaded is out of reach and stays unloaded); `/mobile` refused to a player who is not an operator; the anchor refused without a core, before assembly and to a stranger at a locked core; a stand-in found as its chunk loads renewed through the queue; an old small jet set down becoming `mobile_small_jet_t3`. Eight tests that asserted a fixed few ticks after setting blocks now wait for the area to tick first; failing tests clean up their construct and blueprint file; the region test clears the flag it set.

`CHANGELOG.md`'s Unreleased block has one Added, Changed and Fixed section each.

Nothing to check in game for this task.

## 2026-11-18: MB-22h, the helm, throttle and fuel line onto their T1 ids (D165)

Headless: 142 required GameTests pass twice. The new one: old stacks of the helm, throttle and fuel line load as the T1 items; each old block set down becomes the T1 block on its first tick with its facing (helm), facing, handle, HOLD, channel and hold height (throttle) and joined sides (line). The recipe list names the T1 ids. The test vehicles are regenerated with `mobile_helm_t1` and `mobile_fuel_line_t1` and copied to the instance (the old files under `_bsp_backups/2026-11-18-mb22h/`).

In game:
- [ ] Load a world from before with a helm, a throttle on HOLD on a dye channel, and fuel lines: each looks and works as before; F3 on each shows `bsp_mobile:mobile_helm_t1`, `mobile_throttle_t1`, `mobile_fuel_line_t1`.
- [ ] Old helm, throttle and fuel line items in a chest are the T1 items, and place as such.
- [ ] `/mobile paste test_airship` and `test_jet`: their helms and lines are the T1 blocks.

## 2026-11-22: MB-23a, built against the pack's BSP-Core and Region Guard (D168)

Headless: 142 required GameTests pass twice, with BSP-Core 1.21.1 and BSP Region Guard 0.7.2 in the dev run (the same jars as the pack; before this, 1.4.6 and 0.6.0). No code changed: the build compiles with only the 22 known `ResourceLocation` warnings, and every test that reaches BSP-Core's coins, totems, teams and admin list, or Region Guard's `mobile-constructs` flag, passes as before.

In game:
- [ ] In the test instance `Build Secure Protect (BSP-Mobile)` (the pack's BSP-Core 1.21.1 and Region Guard 0.7.2, with this jar, Valkyrien Skies 2.4.11 and Kotlin for Forge 4.12.0): the game starts and a world loads. Then follow the checklist in the vault, `BSP-Mobile/User Notes/Mobile - In-Game Pass 2026-11-22 (Checklist).md`.

## 2026-12-05: MB-23b, built against the pack's BSP-Core 1.28.0 and Region Guard 0.9.0

Headless: 142 required GameTests pass twice, with BSP-Core 1.28.0 and BSP Region Guard 0.9.0 in the dev run, the same jars as the test instance. No code changed; the build shows only the 22 known `ResourceLocation` warnings.

In game:
- [ ] In the test instance `Build Secure Protect (BSP-Mobile)` (the pack's current mods, with `bsp-mobile-0.1.1.jar`, Valkyrien Skies 2.4.11 and Kotlin for Forge 4.12.0): the game starts and a world loads. Then follow the checklist in the vault, `BSP-Mobile/User Notes/Mobile - In-Game Pass 2026-11-22 (Checklist).md`.

## 2026-12-05: MB-50a, the Throttle Bank on the T1 throttle (D280 to D286)

Headless: 147 required GameTests pass twice. The five new ones (`ThrottleBankGameTests`): three levers side by side facing the same way read first, middle and last from the left looking along their facing, a fourth stands alone, and a south-facing row reads the other way; a lever facing another way, in front or above joins nothing; breaking the middle lever leaves the ends alone and a lever put back joins again; each lever in a bank drives its own channel, level and HOLD, and working one leaves the others and the bank as they were; an old save's throttle with no `across` loads as a lone lever, and the old-id stand-in beside two levers renews into the bank's last lever with its channel, HOLD and hold height. The throttle has 11,264 states (from 2,816; `across` only, no `formed`, D284).

In game:
- [ ] Place three T1 throttles side by side facing the same way: the walls between them go, the two ends show a raised cap with a white name plate, and the levers read as one desk. A fourth beside them stands as a lone lever.
- [ ] Each lever in a bank: a dye sets only its own channel; its top steps only its own handle; sneak and right-click puts only it on HOLD; right-clicking its side opens its own Throttle screen.
- [ ] Break the middle lever: the two left show their own walls again, with no caps.
- [ ] Throttles facing different ways, one in front of another, or stacked, stay lone levers.
- [ ] A bank aboard a live construct drives its channels as single throttles did; the lever item in the hand and in the inventory looks as before.
- [ ] A world from before with throttles side by side: they look as before until one of them is placed or broken, then they join.

## 2026-12-05: MB-50b, the Throttle Bank screen (D287 C Faders, D288)

Headless: 149 required GameTests pass twice. The two new ones (`ThrottleBankGameTests`): a bank lists its levers left to right looking along their facing (west to east facing north, east to west facing south), a fourth lever is a bank of one and a block that is not a throttle has none; the faders' layout (`client/FaderLayout`) fits a bank of 1 to 9 levers in a 320 × 240 window (160 to 214 wide, 146 tall), finds each lever's column, its chip, lamp and fader, reads every knob back as its own level, and keeps the bottom keys apart on the right of the line. No packet changed: every change goes to its lever through the Throttle screen's own packet, with its reach, rate and lock checks.

In game:
- [ ] Right-click a side of the middle lever of a bank of three: THROTTLE BANK opens with three faders, the middle one chosen (teal knob, ringed chip). Right-click a side of a lone lever: its own Throttle screen opens as before.
- [ ] Drag each fader: only that lever's handle moves in the world, and its value under the fader follows (0 to 10). Let go mid-drag and the fader stays where it was dropped.
- [ ] Click a chip: that lever's channel steps to the next colour; right-click steps back. The chip on the lever's block changes colour too.
- [ ] Click a lamp: that lever goes on HOLD (gold knob and lamp, gold lamp on the block), and the bottom line shows its target; − and + move it by one, Shift by ten. A lever not on HOLD shows "TGT -" and dim keys.
- [ ] The bottom line names the chosen lever's number and channel; long names are cut with "...".
- [ ] Break a lever while the screen is open: the screen shows what is left of the bank; break them all and it closes.
- [ ] A locked construct: a player the lock does not admit sees the screen but nothing they click changes (the line "locked" shows).
- [ ] At GUI scale 4 in a small window, the panel fits.

## 2026-12-06: MB-50c, the T2 to T4 throttles (D289 to D293)

Headless: 152 required GameTests pass twice. The three new ones (`ThrottleTierGameTests`): a T2, T3 and T4 bank fills to 5, 7 and 9 levers (first, middles, last) and one lever more stands alone; T1 to T4 levers side by side never join; every tier carries the throttle's block entity, holds its height and drives its channel as the T1 does; hardness 2, 2.5, 3, 3.5, blast resistance 6, 7.5, 9, 10.5 and health 40, 45, 50, 55 from T1 to T4; each T2 to T4 recipe takes one throttle of the tier below and four ingots and makes one.

In game:
- [ ] Craft a T2 throttle from a T1 with two iron ingots (left and right) and two copper ingots (above and below); a T3 from a T2 with four Tetrium ingots; a T4 from a T3 with four Magnatite ingots. Each shows as "Mobile Throttle (T2)" and so on, with its tooltip naming its bank's length.
- [ ] The looks: T2 olive with iron notches, T3 yellow and T4 white with a teal scale along the slot; the knob, channel plate and lamp as T1; in the hand and in the inventory too.
- [ ] Five T2 levers side by side make one bank with caps at both ends; a sixth stands alone. Seven for T3, nine for T4. The bank screen shows every lever.
- [ ] A T1 lever beside a T2 lever: both stay lone levers.
- [ ] Each tier works as T1 aboard: the dye, the top's steps, HOLD, its own screen.
- [ ] A T4 lever takes a little longer to break than a T1.

## 2026-12-06: MB-50d, the Dual Throttle T1 to T4 (D294 to D299)

Headless: 156 required GameTests pass twice. The four new ones (`DualThrottleGameTests`): facing north the west half of the top is the left lever (and the right facing south); steps, a dye and sneak work only the lever under the hand; each lever drives its own channel on the bus, HOLD holds its own height and the target moves at most ten; it counts as a control aboard; both levers are saved and read back; throttles either side never join it into a bank; the screen's packet carries the lever (0 for a single throttle) and each kind's action refuses the other's block; T1 to T4 are as tough as the throttle of their tier, keep their levers in the block entity, and are crafted as D297 says. **Packet change:** `ThrottleActionPacket` gains a lever byte.

In game:
- [ ] Craft a Dual Throttle from two T1 throttles side by side over an iron ingot; T2 to T4 from the tier below with four ingots on its sides. Names "Dual Throttle", "Dual Throttle (T2)" and so on; the item shows two levers half open.
- [ ] Place one: two slots in its top, two white plates on its front. Standing behind it (looking the way it faces), the left half of the top works the left lever: the front steps it up, the back down; the lever moves in the world.
- [ ] A dye on the right half colours only the right plate; sneak and right-click the left half: only the left lamp turns gold.
- [ ] Right-click a side: DUAL THROTTLE opens with two faders, L and R; dragging, the chips, the lamps and the target work as on the bank screen and move the right lever in the world.
- [ ] Aboard a live construct, each lever drives its own channel (two engines on two dyes go at two speeds).
- [ ] Beside single throttles facing the same way, it stays its own block; the throttles beside it stay lone levers.
- [ ] T2 olive, T3 yellow with teal scales, T4 white with teal scales.
- [ ] Another player watching sees the levers move and the plates' colours change without the chunk flickering.

## 2026-12-06: MB-50e, the helms T2 to T4 and the live gauge (D300, D301)

Headless: 159 required GameTests pass twice. The three new ones (`HelmTierGameTests`): T1 to T4 helms have hardness 3, 3.75, 4.5, 5.25 and blast resistance 6, 7.5, 9, 10.5, the helm's block entity, and are not live when set down; each T2 to T4 recipe is the helm below ringed by eight, making one; an old save's helm without `live` reads as off with its facing; a helm on no construct goes dark; a T2 helm aboard an assembled construct is dark while parked, lit when let go and dark when parked again (the test steps the helm's tick itself: blocks aboard do not tick on the headless server).

In game:
- [ ] Craft a T2 helm from a T1 ringed by four iron and four copper ingots (iron on the sides, copper on the corners); T3 with eight Tetrium, T4 with eight Magnatite. Names "Mobile Helm (T2)" and so on; olive, yellow and white pedestals and wheel rims.
- [ ] Each tier drives exactly like a T1: W, S, A and D, sprint, the HUD, a locked-out driver stood up.
- [ ] The small gauge on the driver's side of the pedestal is dark on an unassembled build and on a parked construct, and turns teal within a second of MAKE LIVE; it goes dark when the construct parks itself.
- [ ] An old world's helms load with the gauge dark and light when their construct is made live.

## 2026-12-06: MB-50f, the Bridge Console T3 and T4 (D302 to D305)

Headless: 163 required GameTests pass twice. The four new ones (`BridgeConsoleGameTests`): one item places the helm with the left desk (slice 1) and right desk (slice 2), and nothing when a side is taken; breaking a desk breaks the console and drops its item once; the desks go dark with the helm on no construct; T3 and T4 are as tough as their helms and crafted by D304; aboard an assembled construct with the core thirteen blocks away, the core screen is out of reach until opened from the left desk, then within reach from that desk, out of reach twelve blocks from it, never from the right desk; damage aimed at the desks knocks off neither. No packet change.

In game:
- [ ] Craft a T3 Bridge Console from a T3 helm ringed by eight Tetrium ingots; a T4 from it ringed by eight Magnatite. The item looks like the tier's helm.
- [ ] Place it with a free block either side: a yellow (T3) or white (T4) desk appears left and right, the helm in the middle facing where you looked. With a side blocked, nothing is placed and the line "No room" shows.
- [ ] Drive from the middle as from a helm.
- [ ] Right-click the left desk: the core's screen opens, whatever the distance to the core, and its keys work (assemble, release, MAKE LIVE, the anchor). Walk away from the desk: the screen closes as it does at the core.
- [ ] Right-click the right desk: Damage Control for this construct opens.
- [ ] A player the lock does not admit can read both screens but act on neither; STEAL is still refused away from the core.
- [ ] The desks' gauges (T3, amber) and screen (T4) light with the helm's gauge while live and go dark when parked.
- [ ] Break a desk or the middle: the whole console goes and drops one item. A blast or a crash never knocks off a desk.

## 2026-12-06: MB-50g, the Mobile Core's tier and lock looks (DR19, DS45)

Headless: 165 required GameTests pass twice. The two new ones (`CoreLookGameTests`): a new core shows tier 1, unlocked; after buying tier 3 and locking, the blockstate shows tier 3 and locked within a second while the core's own data is untouched, then tier 5 and unlocked; an old save's core with no properties reads as tier 1, unlocked; a tier past five shows as five. The states are set as a redraw only (flag 2), by the core's own ticker once a second, so whatever changes the tier or the lock (a purchase, the lock, UNLOCK, a steal, an admin, a paste, an old save) shows without a hook of its own.

In game:
- [ ] Place a core: the grey cage as before. Buy tier II on UPGRADE: within a second the cage turns olive; tier III yellow, IV white, V orange.
- [ ] Lock it with a Mobile Core Lock: an iron band and four violet padlocks with teal keyholes appear; UNLOCK takes them off; a finished steal keeps them (the thief's lock).
- [ ] Aboard a live construct, the same, with no stutter or regather when the look changes.
- [ ] An old world's cores show their real tier and lock within a second of loading.

## 2026-12-06: Stream C audit (B280 to B283)

Headless: 166 required GameTests pass twice (one optional, the headless drive test, fails as before); a clean compile shows the 22 known warnings. The new one (`BridgeConsoleGameTests.the_console_turns_and_mirrors_as_one`): a helm and a console's middle turn with a structure, and under either mirror each desk still points at its middle and sits on its own side.

Fixed:
- B280: a Bridge Console's desk kept its slice when mirrored, so a mirrored console's desks pointed away from their middle and broke it. A mirror now swaps left and right.
- B281: the helm (and so the console's middle) did not turn or mirror with a structure (from before the stream: `HelmBlock` had no `rotate` or `mirror`).
- B282: the Throttle Bank screen kept its chosen lever by number, so when a lever was added or broken to its left, the fader, the − and + keys and the bottom line moved to another lever. It now follows the chosen lever itself; if that lever goes, the one now in its place is chosen.
- B283: a stray comment in `HelmService` (no change in behaviour).

Known, not fixed: a Dual Throttle in a mirrored structure keeps its levers' settings on their old sides (a block cannot reach its block entity's data when mirrored).

In game:
- [ ] Open a bank of three from its right lever; break the left lever: the screen shows two faders, the right lever still chosen.
- [ ] Save a Bridge Console in a structure block and load it mirrored and turned: whole, its left desk opening the core screen.

## 2026-12-05: MB-30a, the T2 Air Propellers and the propellers' roll (D200 to D204)

Headless: 146 required GameTests pass twice (`AirPropellerTierGameTests`, four tests). A Light T2 on a one-tile engine pulls with 180 kN and its engine burns 1.5 times a tile's rate, so the push per fuel matches the T1. A Heavy T2 gives half its thrust on a one-tile engine and all 600 kN on a two-tile engine, and its 5-wide disc is blocked two above the hub. The T2s are a quarter harder, their cards say T2, and each recipe is its T1 ringed by iron and copper. Every propeller placed on a top face takes the placer's facing as its roll and on a side keeps north. Rotation and mirroring turn the roll. Roll changes nothing it pushes.

In game:
- [ ] The creative tab lists the Light Air Propeller T2 and Heavy Air Propeller T2 after the T1s; their sides are in the jet nacelle's texture, the T1s' in the engine's.
- [ ] Craft each T2 from its T1 in the middle, iron ingots on the four sides and copper ingots on the four corners; it makes one.
- [ ] Hover each T2: the card shows T2, 180 or 600 kN, the disc and the engine tiles.
- [ ] On a construct, a Light T2 on a one-tile engine pulls harder than a T1 on the same engine (HELM tab parts table), and the fuel burns faster (the HUD's BURN line).
- [ ] A Heavy T2 on a one-tile engine reads half its thrust; on a two-tile engine, full.
- [ ] Place a Light T2 and a Marine Propeller on top of a block while looking each of the four ways: F3 shows `facing=up` and `roll` matching the way you looked; the stand-in's turbine face turns with it. Placed on a side, `roll=north`.
- [ ] A world from before with Air and Marine Propellers placed: they load with `roll=north` and work as before.

## 2026-12-05: MB-30b, the Contra-rotating Air Propeller T2 (D205 to D210)

Headless: 149 required GameTests pass twice (`ContraPropellerGameTests`, three tests). On a 2-tile engine it pulls with two thirds of 900 kN and on a 3-tile engine with all of it. Its tiles burn 1.5 times their rate, so its push per fuel is the Heavy T1's. A plank in the hub's disc, in front of the hub, or anywhere in the front disc stops it, and the pre-flight check counts it. A plank two in front does not stop it. It is a quarter harder than a T1, its card says T2 with a disc 5 across and a 3-tile engine, and its recipe is two Heavy T2s round a gold block.

In game:
- [ ] The creative tab lists the Contra-rotating Air Propeller T2 after the Heavy T2; its stand-in shows the turbine face on its front and its back.
- [ ] Craft it: Heavy Air Propeller T2 top middle and bottom middle, a gold block in the centre, iron ingots either side of it, copper ingots in the corners; it makes one.
- [ ] Hover it: the card shows T2, 900 kN, a disc 5 across and a 3-tile engine.
- [ ] On a construct, on a 3-tile engine it pulls harder than a Heavy T2 on a 2-tile engine (HELM tab parts table); on a 2-tile engine it reads two thirds.
- [ ] A block a step in front of its hub, or anywhere in the 5-wide ring a block in front, stops it and the pre-flight check says a disc is blocked; a block two in front does not.

## 2026-12-05: MB-30c, the Small Jet T4 (D211 to D215, B201)

Headless: 151 required GameTests pass twice (`SmallJetT4GameTests`, two tests; `PartCardGameTests` now expects T3 on the jets' cards). The T4 pushes 750 kN against its facing and burns 30 a second, so its push per fuel is the T3's. It carries the jets' block entity and is a quarter harder than the T3. The T3's card says T3 and the T4's says T4 with its figures. It is crafted from the T3 ringed by eight Magnatite ingots.

In game:
- [ ] The creative tab lists the Mobile Jet Engine T4 after the Mobile Jet Engine. Its nacelle is light grey and its nozzle teal; its band shows the channel's colour as the T3's does, and a dye changes it.
- [ ] Craft it from a Mobile Jet Engine ringed by eight Magnatite ingots.
- [ ] Hover the Mobile Jet Engine: its card says T3. Hover the T4: T4, 750 kN, 30 a second.
- [ ] Aboard a construct it pushes as the T3 does but harder (HELM tab parts table), and burns faster (the HUD's BURN line); its fan spins, it sounds and it smokes as the T3.
- [ ] Placed looking down, it blows downward and lifts.

## 2026-12-05: MB-30d, the Built Jet T4 (D216 to D221)

Headless: 155 required GameTests pass twice (`BuiltJetT4GameTests`, four tests).
- Three T4 tiles are one jet, each pushing 375 kN and burning 15 a second, the T3's push per fuel.
- Seven in a row form one jet; eight split into a jet of 7 and a lone tile. Four side by side form one jet 4 across.
- A T3 tile behind a T4 tile stays a separate lone tile, and neither pushes.
- A 2-long T4 pushes nothing until the Combustion Chamber is fitted, then pushes the T4's thrust.
- A T3 Vectoring Nozzle on a T3 jet's exhaust vectors it; on a T4 jet's it does not.
- It is a quarter harder than the T3, its card says T4 and grows to 4 × 4 × 7, and four tiles come from iron and Magnatite round a Mobile Jet Engine T4.

In game:
- [ ] The creative tab lists the Built Jet T4 after the Built Jet; its tiles are light grey with the T3's lip, turbine and nozzle faces.
- [ ] Craft four from a Mobile Jet Engine T4 with iron ingots in the corners and Magnatite ingots on the sides.
- [ ] Hover it: the card says T4, 375 kN and 15 a second a tile; Shift lists the sizes up to 4 × 4 × 7.
- [ ] Build a 3-long T4 jet beside a 3-long Built Jet: each forms on its own, the T4's tiles light grey, and a T4 tile placed against the T3 jet's intake stays apart.
- [ ] A 2-long T4 jet with a Combustion Chamber used on it pushes; broken, the chamber comes back once.
- [ ] A Vectoring Nozzle on a T4 jet's exhaust does not swing its push with A and D (the T4 nozzle comes with MB-30e); on a Built Jet it does.
- [ ] Aboard a construct, a T4 jet pushes harder than a T3 jet of the same size (HELM tab parts table) and burns faster.

## 2026-12-06: MB-30e, the Vectoring Nozzle T4 (D222 to D226)

Headless: 157 required GameTests pass twice (`VectoringNozzleT4GameTests`, two tests). T4 nozzles on both exhaust tiles of a 2-wide T4 jet make every tile's push vector. With a T3 nozzle on one of the two it does not vector, and a T4 nozzle on a T3 jet does not vector it. It is a quarter harder than the T3, its card says T4 and 20 degrees, and its recipe is a Built Jet T4 tile, Magnatite and a piston. Pitch vectoring waits (D222).

In game:
- [ ] The creative tab lists the Vectoring Nozzle T4 after the Vectoring Nozzle; light grey sides, the nozzle face behind.
- [ ] Craft it: Magnatite, piston, Magnatite on top; Magnatite, a Built Jet T4 tile, Magnatite below. It makes one.
- [ ] Hover it: the card says T4 and 20 degrees.
- [ ] Fit one on each exhaust tile of a Built Jet T4 aboard a construct: A and D swing the push and turn the construct, as the T3 nozzle does on a Built Jet. Swap one for a T3 nozzle: the swing stops.
- [ ] Space and V do what they did before (climb, descend, or the elevator with wings); the nozzles do not tilt up or down.

## 2026-12-06: MB-30f, the Lift Fan T4 (D227 to D230)

Headless: 160 required GameTests pass twice (`LiftFanT4GameTests`, three tests).
- A 2×2 T4 panel blowing down lifts with four fan tiles at 450 kN, each burning 15 a second (the T3's push per fuel). At 2 thick, the four columns push and burn half as much again.
- A 6×6 T4 panel forms whole. A seventh row splits off, and a third layer does not join the panel.
- A T3 tile beside a T4 tile stays apart.
- It is a quarter harder than the T3, its card says T4 and grows to 6 × 6 × 2, and four tiles come from Magnatite and iron round a Heavy Air Propeller T2.

In game:
- [ ] The creative tab lists the Lift Fan T4 after the Lift Fan; light grey housing, the turbine face on fan tiles.
- [ ] Craft four from a Heavy Air Propeller T2 with Magnatite ingots in the corners and iron ingots on the sides.
- [ ] Hover it: the card says T4, 450 kN a fan tile and 675 at 2 thick; Shift lists sizes up to 6 × 6 × 2.
- [ ] Lay a 6×6 panel facing down: one big fan's circle of fan tiles, the corners plates. Lay a Lift Fan tile against it: it stays apart.
- [ ] Aboard a construct, a T4 panel lifts more than a Lift Fan panel of the same size (HELM tab parts table) and burns faster.

## 2026-12-06: MB-30g, the Coaxial Lift Rotor (D231 to D237)

Headless: 163 required GameTests pass twice (`CoaxialLiftRotorGameTests`, three tests; `LiftRotorGameTests` and the gyro test that sets a Lift Rotor down pass unchanged).
- Set down whole, its three fillers are its own and find their controller.
- On a 4-tile engine it lifts up from the base's middle at two thirds of 3,000 kN, burning four tiles' rate; on a 6-tile engine (3 by 2) at full, burning six. Its lift per fuel is the Lift Rotor's, its discs check clear, and it thins with the air.
- A plank in the mast, the lower disc (two above), the upper disc (three above) or the upper head's middle stops it and the pre-flight check counts one; a plank beyond the upper disc's round edge or four above does not.
- A Lift Rotor is whole with its own fillers, and a plank three above its base leaves it turning.
- A filler mined breaks the whole Coaxial.
- It is as hard as the Lift Rotor; its card says T3, 3,000 kN, a disc 5 across and a 6-tile engine (the Lift Rotor's card still says 2,000 kN and 4 tiles); one comes from two Lift Rotors, a gold block, iron and copper.

In game:
- [ ] The creative tab lists the Coaxial Lift Rotor after the Lift Rotor; the base shows the jet's nacelle on its sides, the turbine face on its lifting side.
- [ ] Craft one from two Lift Rotors above and below a gold block, iron ingots either side, copper ingots in the corners.
- [ ] Place it on a deck: the whole 2×2 base goes down; middle-click a filler picks the Coaxial; mining a filler drops one Coaxial.
- [ ] Hover it: the card says T3, 3,000 kN, a disc 5 across, a 6-tile engine.
- [ ] Aboard a construct with a 3-by-2 engine touching the base, it lifts more than a Lift Rotor (HELM tab parts table) and its engine burns six tiles' rate; a block three above the base stops it and the pre-flight check names it.
- [ ] It sounds, smokes and raises downwash as the Lift Rotor does; a dye or the wrench sets its channel.

## 2026-12-06: MB-30h, the Ducted Marine Propeller (D238, D239, D400 to D404)

Headless: 166 required GameTests pass twice (`DuctedMarinePropellerGameTests`, three tests; `MarinePropellerGameTests` passes unchanged).
- On a 2-tile engine behind it: one part, the water's kind, pulling north from its hub at two thirds of 525 kN, burning two tiles' rate; on 3 tiles at full, the Large's push per fuel.
- Planks flush round its ring in its plane and right in front of its hub leave it turning and the disc check passing.
- Water two above the hub gives a full bite, water two below none.
- A one-tile engine beside a ring block turns it at a third; so does one touching a ring block from the front (D400; B204 fixed this in the review).
- Facing up, the ring lies level with the hub and every ring block finds the hub; it is not set down where a ring cell is taken.
- The wrench's LOOK on a ring block shows Cast Bronze and makes the hub Scimitar.
- A ring block mined breaks the whole and drops one.
- Every block is a quarter harder than the Large; its card says T3, 525 kN, 3 across and a 3-tile engine (the Large's still T2); one comes from a Large ringed by eight Tetrium ingots.

In game:
- [ ] The creative tab lists it after the Large Marine Propeller; the hub is the Large's hub, the ring blocks the jet's duct texture.
- [ ] Craft one from a Large Marine Propeller ringed by eight Tetrium ingots.
- [ ] Place it on an engine's back face with room round it: the whole 3×3 goes down; with a block in the way it does not place. Middle-click a ring block picks it.
- [ ] Hover it: the card says T3, 525 kN, 3 across, a 3-tile engine.
- [ ] Set flush into a boat's stern under water with a 3-tile engine: it drives the boat (HELM tab parts table); raised out of the water it stops pushing.
- [ ] The wrench on a ring block shows the hub's channel and look; LOOK switches Cast Bronze and Scimitar; a dye on a ring block sets the channel.
- [ ] Mining a ring block breaks the whole and drops one Ducted Marine Propeller.

## 2026-12-06: MB-30i, the Azimuth Pod (D405 to D412)

Headless: 169 required GameTests pass twice (`AzimuthPodGameTests`, three tests; the Vectoring Nozzle and Marine Propeller tests pass unchanged).
- On a 2-tile engine behind the pod: one part, the water's kind, swinging, pushing north from the pod at half of 787.5 kN, burning two tiles; on a 2×2 engine at full, each tile burning more than the plain rate, the Large's push per fuel.
- A plank right in front of the pod leaves it turning and the disc check passing.
- Water above the mount gives a full bite, water below the pod none.
- A one-tile engine beside the mount turns it at a quarter; one in front of the pod does not.
- The force maths, A held, the pod 3 behind the centre of mass: its push swings 45 degrees and turns the construct left harder, ahead and astern.
- Its item aimed at a plank's underside puts the mount there and the pod below, facing the placer; with the cell below taken it is not placed and the item is kept.
- The wrench's LOOK on the mount shows Cast Bronze and makes the pod Scimitar; a dye on the mount sets the pod's channel.
- The mount mined breaks the whole and drops one.
- Both blocks a quarter harder than the Ducted; its card says T4, 787.5 kN, 1 across, a 4-tile engine and 45 degrees (the Ducted's still T3, no swing); one comes from a Large, a piston and seven Magnatite ingots.

In game:
- [ ] The creative tab lists it after the Ducted Marine Propeller; the pod is the Large's hub, the mount a block with the jet nacelle's sides.
- [ ] Craft one from a Large Marine Propeller, a piston and seven Magnatite ingots.
- [ ] Aim at a hull's underside: the mount goes there and the pod below, its blades toward you; with a block below it does not place. Middle-click the mount picks it. (Placing goes through Valkyrien Skies' own placing on a ship: check it on a moving construct too.)
- [ ] Hover it: the card says T4, 787.5 kN, a 4-tile engine, 45 degrees.
- [ ] Under a boat's stern in water with a 4-tile engine on the mount: it drives the boat; holding A or D turns the boat harder than without it, ahead and astern; raised out of the water it stops pushing.
- [ ] The wrench on the mount shows the pod's channel and look; LOOK switches Cast Bronze and Scimitar; a dye on the mount sets the channel.
- [ ] Mining the mount, or the pod, breaks the whole and drops one Azimuth Pod.

## 2026-12-06: MB-30j, the Ducted Fan (D413 to D420)

Headless: 172 required GameTests pass three times in a row (`DuctedFanGameTests`, three tests; the Lift Rotor and Coaxial tests pass unchanged). The drop checks of the Ducted Marine Propeller, the Azimuth Pod and the Ducted Fan clear items an earlier run left (B202).
- On a 3-tile engine below the hub: one rotor part lifting from the hub at half of 3,000 kN, burning three tiles; on 6 tiles at full, the Lift Rotor's lift per fuel.
- Planks flush above the hub and a corner, beside an edge and below a filler leave it turning and the disc check passing.
- A one-tile engine beside an edge filler turns it at a sixth; one on its lifting side does not.
- Facing north, every filler stands in the hub's plane and finds the hub, and its part pushes north; it is not set down where a cell is taken.
- The wrench on a filler shows the hub; a dye on a filler sets the hub's channel.
- A filler mined breaks the whole and drops one.
- Every block a quarter harder than the Lift Rotor; its card says T4, 3,000 kN, 5 across and a 6-tile engine (the Lift Rotor's still T3); one comes from a Lift Rotor ringed by eight Magnatite ingots.

In game:
- [ ] The creative tab lists it after the Coaxial Lift Rotor; the hub shows the jet turbine, the fillers the jet's duct texture.
- [ ] Craft one from a Lift Rotor ringed by eight Magnatite ingots.
- [ ] Place it on a deck with room round it: the whole 5×5 goes down; with a block in the way it does not place. Middle-click a filler picks it.
- [ ] Hover it: the card says T4, 3,000 kN, a 6-tile engine.
- [ ] Set flush in a deck with a 6-tile engine below: it lifts the construct (HELM tab parts table, the flight computer sharing it); placed on a side face it pushes that way.
- [ ] The wrench on a filler shows the hub's channel; a dye on a filler sets it.
- [ ] Mining a filler breaks the whole and drops one Ducted Fan.

## 2026-12-20: Stream P's review (B203 to B206)

Headless: 174 required GameTests pass twice, built against BSP-Core 1.33.0 and BSP Region Guard 0.11.2 by command-line override (`-Pbsp_core_version=1.33.0 -Pbsp_region_guard_version=0.11.2`): the 0.9.0 Region Guard jar named in `gradle.properties` is no longer in its `build/libs`.
- B203: the Small Jet T4's card lists its own Small row at 750 kN, and no T3 sizes; the T3 jet's card still lists its three sizes.
- B204: an engine touching a Ducted Marine Propeller's ring block from the front turns it (D400).
- B205: an Azimuth Pod aimed where the pod's cell holds deep snow is not placed, and nothing lands a cell further off.
- B206: every filler of a Ducted Marine Propeller and a Ducted Fan, mirrored both ways in several facings, still finds its hub.

In game:
- [ ] Shift over the Small Jet T4's card: one Small row at 750 kN.
- [ ] Save a Ducted Fan and a Ducted Marine Propeller with a structure block and load them mirrored: a dye and the wrench on every filler reach the hub; mining a filler breaks the whole.

## 2026-12-05: MB-60b, the energy bus (D320 to D322, D327; Stream F)

Headless: 147 required GameTests pass twice. The five new ones (`EnergyBusGameTests`): the bus is 200,000 FE at T1, 300,000 at T2 and 600,000 at T5 and past it, takes no more than its room and gives no more than its charge, is saved with the core, stays out of the core's update tag, and is not on the core it drops (which keeps its tier); an engine counts as one engine's draw, a propeller turned by two as two, a jet and an idle part as none; on an assembled construct, an empty bus leaves the tanks feeding as before and the lone engine starved, 2,000 FE in the bus feeds both engines for a second (1,600 FE, 80 FE a tick out) while the tank rests, the next second the bus empties and the tank gives the other three quarters while the lone engine starves, and idle engines draw nothing; the HUD warns of low fuel only when the bus and its tanks are both low, and starved parts still read OUT OF FUEL; the pre-flight check passes a lone engine with a charged bus, fails it with the bus's hint when the bus is empty, and still wants fuel in a tank for a jet.

No block feeds the bus yet (the Firebox is MB-60c), so a construct in game always has an empty bus and shows FUEL and BURN as before.

In game:
- [ ] A construct with engines and fuelled tanks: the HUD and the HELM tab read FUEL and BURN exactly as before, and the engines burn their tanks as before.
- [ ] A construct saved before this task loads with an empty bus and nothing else changed.
- [ ] The BUS and FE lines, and the BUS line on the HELM tab: checked with MB-60c, the first machine that feeds the bus.

## 2026-12-06: MB-60c, the Firebox (D323, D329 to D333; Stream F)

Headless: 151 required GameTests pass twice. The four new ones (`FireboxGameTests`): 40 FE a tick alone, 50 a tile as a Boiler (200 for 4, 600 for 12); furnace fuel counts, dirt and an empty bucket do not; the recipe is there. Off a construct a Firebox with coal stays cold and keeps its coal. Eight tiles on a 2 x 2 base form one box with one controller, a one-tile column of two stays two lone Fireboxes; on joining, the other tiles' coal goes into the controller's slot and charcoal it cannot stack drops; a hopper's view from a side puts coal in (into the controller's slot), refuses dirt and takes nothing out, and there is none through the doors; breaking the controller drops its 35 coal. On an assembled construct (the test ticks the Fireboxes itself: a ship's block entities do not tick on the headless server) a lone Firebox with a lava bucket and a 2 x 2 Boiler with coal light, the bucket is left, the Boiler takes one coal; in a second the lone one counts down 20 and the Boiler 80 while the bus takes 240 FE a tick; with the bus full both hold, nothing burns and the heat is low; with room again they burn and are hot after 5 seconds. Five Firebox tiles aboard make the bus shown.

Not built yet: the doors swinging open when fed (a renderer, with the design's look), the stove's smoke and sparks, and its sounds.

In game:
- [ ] Craft a Firebox (iron ingots across the top and down the sides, a Furnace in the middle, bricks along the bottom). Its tooltip card shows 40 FE a tick, 50 as a Boiler, and the sizes 1 x 1 x 1 and 2 x 2 x 1 to 2 x 2 x 3.
- [ ] Place one off a construct, right-click it: the screen (256 x 132 panel, the inventory under it) reads FIREBOX, FUEL → FIREBOX → NO BUS, "No bus: not aboard an assembled construct". Put coal in: it stays cold, the coal stays.
- [ ] On a construct with a core, assemble it with a Firebox aboard and coal in it: the doors' face turns lit, the screen's dashes move, OUTPUT +40 FE/t, BURN counts down, HEAT Low then Hot after 5 seconds; the BUS box fills. Sit at the helm: the HUD reads BUS (fill, minutes) and FE (+40 in), and the HELM tab reads BUS.
- [ ] Run an engine with no fuel line: it runs on the bus; the FE line shows the draw out. Empty the bus (let it run): the engine stops unless it has a tank.
- [ ] Fill the bus (leave the engines off a while): the Firebox holds (status "Holding: the bus is full", heat Low) and its BURN stops counting.
- [ ] Build four on a 2 x 2 base (then a second layer): the title reads BOILER FIREBOX with its size, OUTPUT +200 (+400) FE/t, one slot for the whole box; coal in a tile placed later moves into the box's slot.
- [ ] A hopper on a side feeds coal; one against the doors does not; a hopper under it takes nothing out but the empty bucket a lava bucket leaves.
- [ ] Shift-click coal from the inventory into the slot and back. At 320 x 240 the whole screen fits unscaled; walking away closes it.

## 2026-12-06: MB-60d, the Combustors (D324, D334 to D341; Stream F)

Headless: 154 required GameTests pass twice. The three new ones (`CombustorGameTests`): a T2 cell gives 100 FE a tick at its most and a T3 150, banks of 5 and 7, the T2 recipe is there; six T2 cells in a row make a bank of 5 and a lone cell, a T3 cell beside a T2 bank and a cell stacked on one stay lone, and off a construct a Combustor is off; on an assembled construct (ticked by the test) a bank of two joined to a tank of lava by a line burns 40 a second into 4,000 FE at its most, burns 10 when the bus has 1,000 FE of room, holds at its pilot (nothing burnt) when the bus is full, and is off when the tank is dry, while a cell touching no line or tank stays off. Three Combustor cells aboard make three machines.

Not built yet: the flame's flicker and the stack (the design's look), and its sounds (D341: with the Firebox's, later).

In game:
- [ ] Craft a T2 Combustor (a Blast Furnace in the middle, Fuel Lines above and below, iron ingots on the corners, copper ingots on the sides) and a T3 (a T2 ringed by Tetrium ingots). Their cards show 100 and 150 FE a tick a cell, the burn a second, and bank sizes to 5 and 7.
- [ ] On a construct, join a Combustor to a tank of diesel or lava by a Fuel Line and assemble: its porthole face turns lit, its screen (the Tank's 256 x 168 layout) reads TANKS → COMBUSTOR → BUS with the dashes moving, FUEL and RATING (diesel: 4 a mB · 400 FE), BURN 20 / 20 a s, OUTPUT +100 FE/t; the HUD's FE line shows +100 in.
- [ ] Let the bus fill: the burn falls as the room shrinks (status "Burning: the bus is nearly full"), then the pilot ("Pilot: the bus is full", porthole dark, faint light); run an engine and it burns again.
- [ ] Three T2 cells side by side: COMBUSTION BANK, T2 · 3 cells, 60 a second for +300 FE/t; a T3 cell beside them stays its own.
- [ ] Empty the tank: "Off: no fuel reaches it". Off a construct: "Off: not aboard an assembled construct".

## 2026-12-06: MB-60e, the Power Couplings (D325, D342 to D348; Stream F)

Headless: 156 required GameTests pass twice. The two new ones (`CouplingGameTests`): 1,000 and 4,000 FE a tick and both recipes; a Heavy does not fit with a block where its top right would go, fits and is placed as four blocks with fillers 1 to 3 that find their controller, and a broken filler breaks the whole plate with one item back; off a construct a coupling takes nothing and a filler answers for its controller. On an assembled construct (the test calls the couplings itself): the sides take 1,000 a tick and no more, the front never takes and the sides never give, the front gives 1,000 a tick and no more, the Heavy's four blocks share 4,000, the front gives nothing below a quarter of the bus (50,000 of 200,000); the next tick the budget is renewed, the front pushes 1,000 into a battery and nothing into another coupling, after a second of trade the state reads flowing, and a redstone block beside the Heavy switches it off while the other coupling still takes. Five coupling blocks aboard are five machines.

A bug found and fixed before the task was done: the core lookup's first time started at `Long.MIN_VALUE`, so the time since it overflowed and the coupling never found its core.

In game:
- [ ] Craft a Power Coupling (a Redstone Block in the middle, copper ingots on the sides, iron ingots on the corners) and a Heavy (four Power Couplings on the corners, iron blocks on the sides, a Redstone Block in the middle). Their cards read 1,000 and 4,000 FE a tick each way.
- [ ] Place a Heavy against a wall with no room to its right or above: it does not place; with room it stands as a 2 x 2 plate facing you. Break one block: the whole plate goes and one Heavy drops.
- [ ] On a construct, put a generator from another mod (a Mekanism or Powah generator, or a Thermal dynamo) against a coupling's side and assemble: its front shows flowing (the turbine face), its screen reads IN +n FE/t with the dashes moving on the top line, the HUD's FE line shows the FE in.
- [ ] Put a battery (Mekanism Energy Cube, Powah Energy Cell) against its front: OUT fills it while the bus is above a quarter, and stops at a quarter.
- [ ] A lever beside it, on: the screen reads "Off: switched off by redstone" and nothing moves.
- [ ] Fill the bus with nothing drawing: the front shows full (the gold lamp) and the screen "Full: the bus takes no more".
- [ ] A Flux Point aboard against a coupling's side, linked to a Flux Plug on the ground: FE reaches the construct at a dock.

## 2026-12-06: MB-60f, the Drive Couplings (D326, D349 to D355; Stream F)

Built against Create 6.0.8 (build 291, the pack's) from Create's maven, with the Flywheel and Ponder it ships, `compileOnly`: Create is not in the dev runs and not in the jar.

Headless: 159 required GameTests pass twice. The three new ones (`DriveCouplingGameTests`), all without Create (as the dev runs have it): D326's figures (16 FE a tick at 32 RPM, 128 at 256, none at 31, 32 at -64; 1,024 SU at 256 RPM; slow under 32); no kinetic block-entity type without Create; the card says "Needs Create" with 128 FE a tick at 256 RPM (a Gearbox 512); no recipes without Create; a Drive Coupling places IN, is no bus machine without Create, and the wrench's look reads IN and turns it OUT; a Gearbox does not fit with a block where its back top right would go, stands as eight blocks whose fillers find their controller, carries ports on its front four only, flips all eight from a back filler, and breaks as one with one item back.

**Not tested at all headlessly: everything with Create**: the kinetic blocks, the shaft joining the port, IN feeding the bus, OUT turning a shaft, the stress and capacity, the mode flip reaching Create's network, the screen.

In game (Create is in the pack):
- [ ] Craft a Drive Coupling (a Power Coupling in the middle, Create Shafts above and below, Andesite Alloy on the sides, Brass Ingots on the corners) and a Gearbox Coupling (four Drive Couplings on the corners, a Create Gearbox in the middle, Brass Ingots on the sides). Their cards read IN at 256 RPM 128 (512) FE a tick, OUT draws 40 (160).
- [ ] On a construct, a Create shaft from a Water Wheel or a Steam Engine into a Drive Coupling's port; assemble. IN: Create's goggles show it using 16 SU a RPM (B325; 4 until the review); the screen reads SHAFT → COUPLING → BUS, the speed, "uses n SU", +n FE/t; the HUD's FE line shows it in. Slow the shaft under 32 RPM: "Slow", nothing in.
- [ ] Overstress the network: nothing in.
- [ ] Use the Engineer's Wrench on it, LOOK: OUT. With the bus above a quarter, it turns a shaft into a Create machine (a Mechanical Press, a Fan) at 64 RPM with 1,024 SU (goggles), drawing 40 FE a tick (the screen reads -40 FE/t; the HUD's FE line shows it out); at a quarter it lets the shaft go ("Still: the bus is at its reserve").
- [ ] A Gearbox Coupling placed with room: four ports on its front, each joining its own shaft; IN from four shafts at 256 RPM gives +512 FE/t; the wrench on any block flips all four. Break any block: the whole goes, one item back.
- [ ] The port face: dark when still, red when slow, lit when turning. The construct turning and flying with a Create contraption aboard joined to a coupling (Valkyrien Skies and Create together).
- [ ] A world without Create: the couplings place, say "This coupling needs Create to turn" when used, and have no recipe.


## 2026-12-06: MB-60g, the Fuel Tank T2 to T4 (D356, D359; Stream F)

Headless: 162 required GameTests pass twice. The three new ones (`TankTierGameTests`): each tier's buckets a tile (8, 12, 16, 24), longest side (3, 4, 5, 6) and health (50, 65, 80, 100); each card's tier, buckets a tile and drums up to its side; each recipe rings the tier below; sixteen T2 tiles are one 4 × 1 × 4 drum holding 16 × 12 buckets through any tile, while a T1 beside it stays a tank of its own with none of the fuel; a T4, a line, a T2 and a T3 touching it are one fuel network.

**Not tested headlessly:** a higher tier leaking and bursting aboard (the T1's code, with the tier's health), the screen's title and colour, the stand-in looks.

In game:
- [ ] Craft a T2 (a T1 tank ringed by copper and iron ingots, copper on the corners), a T3 (a T2 in eight Tetrium Ingots) and a T4 (a T3 in eight Magnatite Ingots). Their cards read 12,000, 16,000 and 24,000 mB a tile, drums up to 4, 5 and 6 each way.
- [ ] Place a 4 × 4 × 4 T2 drum: one drum; a fifth layer starts a drum of its own. A T1 beside it stays apart.
- [ ] Fill a T3 with lava buckets: 16 a tile. Its screen reads FUEL TANK T3 in yellow (T2 olive, T4 white; T1 still FUEL TANK in copper).
- [ ] The hoops of the stand-in look: olive (T2), yellow (T3), white (T4).
- [ ] Aboard, a T4 tank joined by lines to an engine feeds it; dent it below half its health: it leaks; break it full: it bursts.

## 2026-12-06: MB-60h, the Fuel Line T2 to T4 (D357, D359; Stream F)

Headless: 164 required GameTests pass twice. The two new ones (`LineTierGameTests`): each tier's health (35, 45, 55, 70); each recipe makes eight from eight of the tier below round an ingot; a tank, a T1, a T2, the Valve, a T3, the Flow Gauge, a T4 and a T3 tank in a row all join their neighbours and make one network of the two tanks.

**Not tested headlessly:** the stand-in looks; a higher-tier line surviving damage longer aboard (the T1's code, with the tier's health).

In game:
- [ ] Craft T2, T3 and T4 lines (eight of the tier below round a copper, Tetrium, Magnatite Ingot): eight each.
- [ ] Lay a run mixing every tier with a Valve and a Flow Gauge from a tank to an engine: every joint connects, the engine runs, the Valve shuts it off.
- [ ] The stripe along the pipe: iron (T1), olive (T2), yellow (T3), white (T4).

## 2026-12-06: MB-60i, the Pressure Sphere (D358, D359; Stream F)

Headless: 167 required GameTests pass twice. The three new ones (`PressureSphereGameTests`): 1,000,000 mB and 200 health a block; a T4 card of one 3 × 3 × 3 size; four T4 tanks round a Netherite Ingot; a full sphere's blast 6, a tank's at most 4. It does not fit with a block where its top corner would go; it stands as 27 formed blocks whose fillers find the controller; a million mB go in through a top corner's capability (and no more); a line on its east face joins it, and it and a T1 tank beyond are one network of two stores; a broken middle block takes the whole, one item back. Aboard an assembled construct with 1,000 buckets of lava: one block at 40 % puts the whole at 40 % (it leaks) while the controller is untouched; that block breaking queues one burst and empties it; a second block breaking with it queues none.

**Not tested headlessly:** the leak's drip and the burst's blast going off (the burst is seen queued, then cleared), the screen's title, the stand-in look, placing it by hand (the tests form it as `setPlacedBy` does), another mod's pipe on a filler.

In game:
- [ ] Craft it (four T4 tanks round a Netherite Ingot, Magnatite at the corners). Its card reads T4, 1,000,000 mB, 3 × 3 × 3.
- [ ] Place it with room: 27 blocks rise round the block you aimed at (the middle of its bottom). Without room it does not place.
- [ ] Fill it with lava buckets from any side and from the top; a mod's pipe on any face fills it too. Its screen (empty hand, any block) reads PRESSURE SPHERE in white.
- [ ] A Fuel Line from any face to an engine: the engine runs from it. A T4 tank beside it stays a tank of its own.
- [ ] Mine any block: the whole sphere goes, one item back (its fuel is lost).
- [ ] Aboard, dent one block below half: it drips; break it full: one blast, bigger than a tank's.

## 2026-12-20: Stream F's review, B320 to B328 (Stream F)

Two fresh reads of MB-60b to 60i. Nine faults, each fixed. Headless: 171 required GameTests pass twice (four new tests; five existing tests gained steps).
- **B320:** an engine the bus fed in full read as starved whenever the bill left the bus at exactly 0 (machines feeding engines one for one), so it flickered dry every other second. Now an engine starves only when the bus fell short and is empty. Test: a step in `EnergyBusGameTests` with the bus holding exactly the ask.
- **B321:** pre-flight's TANK check called a tank that feeds only a Combustor lonely. Test: a step in `EnergyBusGameTests` (the tank passes with the Combustor beside it, fails without it).
- **B322:** a Combustor asked a tank for part of a millibucket, burnt the whole of it, and the FE past the bus's room (or the cells' most) was lost. It now burns whole millibuckets within what it wants; with less room than a millibucket's worth it waits on the pilot. Test: steps in `CombustorGameTests` (750 FE of room: 7 mB, nothing lost; 50 FE of room: the pilot).
- **B323:** shift-clicking fuel onto a part-filled Firebox slot, or partly out of it, did not mark the block to be saved, so the change could be lost (or duplicated) over a restart. Test: `FireboxGameTests.a_shift_click_onto_its_fuel_marks_it_to_be_saved`.
- **B324:** the HUD's and HELM tab's FE-in figure divided whatever came in since the last bill by one second, so after a pause it spiked. Test: `EnergyBusGameTests.fe_in_is_shared_over_the_ticks_since_the_last_bill`.
- **B325:** an OUT Drive Coupling turning IN couplings made FE from nothing: IN cost 4 SU a RPM (8 SU an FE) while OUT gives 25.6 SU an FE. IN now costs 16 SU a RPM (32 SU an FE), and the config comment says how to keep it so. Test: a step in `DriveCouplingGameTests` comparing the two at every speed from 32 to 256 RPM.
- **B326:** a Pressure Sphere, Heavy Power Coupling or Gearbox Coupling broken by damage through a filler always gave its item back. It now drops by the damage's own roll. Test: `PressureSphereGameTests.broken_through_a_filler_by_damage_a_whole_drops_by_damages_roll`.
- **B327:** a tank saved fuller than a since-lowered capacity loaded over-full, and filling it lost fuel. It now loads at its capacity and a tile never adds a negative fill. Test: `TankTierGameTests.a_tank_saved_fuller_than_its_capacity_loads_full_and_fills_no_further`.
- **B328:** an OUT Drive Coupling let its shaft go and took it again on every load, detaching the train it drives. It now keeps whether it runs, and its first tick is no flip. **No GameTest:** Create is not in the dev runs.

In game:
- [ ] One Firebox feeding one engine at full throttle with no tank: the engine runs steadily, with no OUT flicker on the HUD.
- [ ] With Create: an OUT coupling turning a shaft into an IN coupling on the same construct: the bus falls.
- [ ] With Create: an OUT coupling turning a machine; save, quit and reload: the machine keeps turning without a stutter.

## 2026-12-05: MB-40a, the Rudder T1 (D240 to D248)

Headless: 147 required GameTests pass twice (the second run on a fresh test world), as the test server counts them. The optional driving test fails as always, because the physics does not run on the test server. The new tests, in `RudderGameTests`:
- In the maths: a tail rudder at full swing flying at 20 blocks a second turns the construct by 16 kN on its arm, the way A or D asks. One ahead of the centre of mass turns the same way, and flying backward the other way. It does nothing at standstill, at the centre of mass or beside it, or under water. Its push scales with the swing, the square of the speed, the air's density and its health. It fades as the construct turns its way, stops at its limit, and never pushes against the turn. Its throttle is its swing.
- The swing: side to side in five ticks, back to the centre on release, at once with no swing time. It is sent on a change of a tenth or on coming to rest, never sooner than five ticks apart. The helm's command carries it.
- The grown rules: three up by two deep is one rudder, numbered from the bottom of the trailing edge. A flat rudder, or one facing the other way, never joins. The hinge line caps at three and the depth at two, and a flat rudder's hinge line runs from the left.
- A box of two is one part, at its middle, held by its bottom tile, lifting nothing. Its table row shows its swing while live, and its card and recipe exist.
- An entity test: the swing reaches the controller's block entity and its update tag.

Also B240: the two renamed-block tests (wing and pontoon) wait for the block to change, as the fresh-world run showed they must.

**Not run in a client:** the look, the placement, the force in flight, the table row and the card.

In game (a construct with a helm, some lift and thrust: `/mobile paste test_jet` or `test_airship`):
- [ ] Place a rudder: it stands upright, its hinge bar on the side nearest you. Place one sneaking: it lies flat. Three stacked and two deep join into one (F3 shows `along` and `across` changing).
- [ ] Hover the item: the card shows Side force 16 kN a tile at 20 blocks/s and Swing 25 degrees, and the sizes up to 3 × 2.
- [ ] Build two or three rudders well behind the centre of mass, make the construct live and fly forward fast. Hold A: it turns noticeably faster than the same construct without the rudders. The faster it flies, the bigger the difference.
- [ ] Standing still, A and D turn the construct exactly as before (the rudder adds nothing).
- [ ] Fly backward (S) and hold A: the rudders now turn it the other way, so the turn is slower than going forward.
- [ ] On water with the rudders under the surface, they add nothing.
- [ ] The HELM tab's parts table lists "Rudder 1", its output moving with A and D while live, 0 when parked.
- [ ] Craft one: a Mobile Wing between two iron ingots with a piston under it makes one Rudder.

## 2026-12-05: MB-40b, the Elevator T1 (D249 to D256)

Headless: 151 required GameTests pass twice; the optional driving test fails as always. The rudder's tests still pass after the rudder became one job of a shared surface block (`SurfaceBlock`, with one block-entity type, `mobile_control_surface`, for every surface). The new tests, in `ElevatorGameTests`:
- In the maths: a tail elevator at full swing flying at 20 blocks a second pitches the nose by 16 kN on its arm, pushing the tail down for nose-up and turning nothing about up. A canard pitches the same way, and flying backward the other way. It does nothing at standstill, at or beside the centre of mass, or under water. It fades as the nose pitches its way and never holds it back. Its throttle is its swing.
- The keys: with wings and no lifter for the helm, space nose-up and V (or sprint and space) nose-down, centre with nothing held. Without wings, or with a balloon for the helm, the elevators stay at the centre. A balloon on a dye channel, or a burst one, does not count as a lifter.
- The world: it lies flat by default. Three across by two deep is one elevator; an upright one, or a rudder, never joins it. A box of two is one part at its middle, held by its left tile, with its row, its card (pitching force) and its recipe.
- Each surface gets its own swing: the rudder the yaw, the elevator the pitch.

**Not run in a client:** the look, placing it, the pitch in flight, the row and the card.

In game (a winged construct with no balloon or lift jet for the helm, such as `test_jet` if it has none; check the HELM tab):
- [ ] Place an elevator: it lies flat, its hinge bar (lighter than the rudder's) on the side nearest you. Sneak to stand one upright. Three side by side and two deep join.
- [ ] Hover the item: the card shows Pitching force 16 kN a tile at 20 blocks/s and Swing 25 degrees.
- [ ] Put elevators well behind the centre of mass, fly fast and hold space: the nose comes up faster than without them; V brings it down faster. Standing still, space and V pitch exactly as before.
- [ ] Let go: the nose levels as before.
- [ ] On a construct with a balloon for the helm, space still climbs, and the parts table shows the elevators at 0.
- [ ] The parts table lists "Elevator 1" with its swing while live.
- [ ] Craft one: a Mobile Wing between two iron ingots with a piston above it makes one Elevator.

## 2026-12-05: MB-40c, the Aileron T1 (D257 to D263)

Headless: 155 required GameTests pass twice; the optional driving test fails as always. The new tests, in `AileronGameTests`:
- In the maths: for A, either side's aileron banks the construct left; the left one pushes down. A pair rolls twice as hard with no net lift and no turn. It does nothing on the centre line or at standstill, turns the other way flying backward, and does nothing under water. It fades as the construct rolls its way, stops at its limit, and never holds the roll back. Its throttle is its swing.
- The gyroscope: with A or D held and a working aileron aboard, it gives way about the roll axis within the 30-degree limit, and holds a 40-degree bank back to 30. Released, without ailerons, or with them broken, it levels as before. The command carries the swing and the config's limit.
- The world: it lies flat; three side by side are one part, held by the west tile; its row, its card (rolling force) and a recipe making two.
- The sync: facing north, the west aileron's swing is sent negative for A and the east one's positive.

**Not run in a client:** the look, placing it, the bank in flight, the row and the card.

In game (a winged construct; `test_jet` with an aileron at each wing tip):
- [ ] Place an aileron: it lies flat, with a banded hinge bar. Sneak to stand one upright. Three side by side join.
- [ ] Hover the item: the card shows Rolling force 16 kN a tile at 20 blocks/s and Swing 25 degrees. Craft one: you get two.
- [ ] Fly fast and hold A: the left wing dips and the construct banks left, no further than about 30 degrees, and turns more tightly than without ailerons. D does the same to the right.
- [ ] Let go: the construct levels as before.
- [ ] Standing still, A and D only turn the construct as before; it does not bank.
- [ ] With a single aileron on the centre line, nothing banks.
- [ ] The parts table lists "Aileron 1" and "Aileron 2" with their swing while live.

## 2026-12-06: MB-40d, the Flap T1 (D264 to D270)

Headless: 158 required GameTests pass twice; the optional driving test fails as always. The new tests, in `FlapGameTests`:
- In the maths: fully lowered at 20 blocks a second, five blocks behind, a flap gives 16 kN up and 8 kN back against the facing, and tips the nose down. Half lowered, thin air or half its health gives half the lift. It answers only its own channel, and on the helm's it stays up. It does nothing at standstill, flying backward or under water. Its throttle is how far it is lowered.
- The lowering: from up to full in five ticks, one step a tick however often asked; it follows the channel back down, and other channels stay up. The command carries each channel's lowering and the drag share.
- The world: it lies flat. A dye puts it on orange, a tile joining it takes orange, and the channel is saved. A rudder takes no dye. Two tiles are one part on orange, held by the west tile, and not a lifter for the helm. It has its row (lowering and channel), its card (lift, drag, 40 degrees) and its recipe, and its lowering reaches its block entity.

**Not run in a client:** the look (the hinge's colour), placing and dyeing it, the wrench's channel row on a flap, and the lift and drag in flight.

In game:
- [ ] Place a flap: it lies flat, its hinge bar white. Use an orange dye on it: the hinge turns orange, and a flap tile placed beside it turns orange too. Use the wrench on it: the CHANNEL row shows orange and can change it.
- [ ] Hover the item: the card shows Lift 16 and Drag 8 kN a tile at 20 blocks/s, and Swing 40 degrees.
- [ ] On a winged construct with flaps on orange and an orange throttle: with the throttle at 0, flight is as before. Raise the throttle while flying: the construct gets lift (it climbs, or holds height at a lower speed) and slows. Lower the throttle: back to normal.
- [ ] The parts table lists "Flap 1" on orange, its output following the throttle while live.
- [ ] A flap left on no channel does nothing.
- [ ] Craft one: a Mobile Wing between two iron ingots, a piston above and redstone below, makes one Flap.

## 2026-12-06: MB-40e, the Ship's Rudder (D271 to D277)

Headless: 160 required GameTests pass twice; the optional driving test fails as always. The new tests, in `ShipsRudderGameTests`:
- In the maths: wholly under at 5 blocks a second, a tile five blocks aft turns the construct by 25 kN on its arm, the way A or D asks. Half under gives half; out of the water, nothing. The water does not thin with height. It does nothing standing still and turns the other way astern. It fades as the construct turns and stops at its limit. Its throttle is its swing.
- The world: three tiles stack into one from the bottom up, and a fourth starts another; tiles facing different ways never stack. Each tile is its own part, with its own force, following the helm. The rudder has one table row, its card (25 kN a tile, one to three tall) and its recipe, and each tile gets the swing.

**Not run in a client:** the look (board, post and tiller), placing it, and the steering on water.

In game (a boat: a hull on pontoons with a Marine Propeller and a helm):
- [ ] Place a Ship's Rudder at the stern, its trailing edge aft: it stands as a board on a post; stack two more under or over it. The top tile shows the tiller.
- [ ] Hover the item: the card shows Side force in water, 25 kN a tile at 5 blocks/s, and Swing 25 degrees. Craft one from three spruce planks beside an iron, a copper and an iron ingot.
- [ ] Under way with the rudder in the water, hold A: the boat turns noticeably faster than without it, more the faster it goes. Standing still, the turn is as before.
- [ ] With the rudder lifted out of the water (on a dry dock, or a rudder placed too high), it adds nothing.
- [ ] Going astern (S), A turns the boat the other way through the rudder.
- [ ] The parts table lists "Ship's rudder 1" with its swing while live.


## 2026-12-06: MB-40f, the Balloon T2 (D360 to D363; Stream L's tier rules D278 and D279)

Headless: 162 required GameTests pass twice; the optional driving test fails as always. The new tests, in `BalloonT2GameTests`:
- The world: five T2 tiles in a row make an envelope of four and one of one, and a T1 beside them stays alone; a 4 by 4 layer is one envelope. A dye on one T2 tile puts its whole envelope on orange, but not the T1 next to it. A holed T2 tile goes slack and fills again when mended.
- The maths and screens: each T2 tile lifts 300 kN and the T1 200 kN, all counted as balloons; a T2 tile has a balloon block entity; its full health is 35 against the T1's 28; its card says T2, 300 kN a tile, up to 4 by 4 by 4; one T1 balloon ringed by four iron and four copper ingots makes one T2.

**Not run in a client:** the look (silver with coloured bands), placing it, and flight with it.

In game:
- [ ] Place a few Mobile Balloon T2 tiles side by side: they show silver with two bands round the sides, violet (the helm's colour). Use a dye on one: the bands of the whole envelope turn that colour.
- [ ] Place a T1 balloon against a T2: they stay separate envelopes (the T1 keeps its own colour).
- [ ] Hover the item: the card says T2, Lift 300 kN a tile, sizes up to 4 by 4 by 4. Craft one from a Mobile Balloon ringed by four iron ingots (sides) and four copper ingots (corners).
- [ ] On a construct, swap T1 balloons for the same number of T2s: it lifts more (the HELM tab's lift figure rises by half).
- [ ] Hole a T2 tile (damage it below half): it goes slack and hisses like the T1.

## 2026-12-06: MB-40g, the Rigid Cell T2 and T3 (D364 to D368)

Headless: 164 required GameTests pass twice; the optional driving test fails as always. The new tests, in `RigidCellGameTests`:
- The world: a T2 envelope stops at four long and a T3 at five; a T2 cell never joins a T3 cell or a Balloon T2. A dye on one cell puts its whole envelope on orange and nothing else. Above half its health a cell stays whole; below half it pops, once, with the balloon's pop for its players, and the block stays; mended above half it fills again, still in its envelope. It has no slack state.
- The maths and screens: a T2 cell lifts 300 kN and a T3 450 kN, counted with the balloons; full health 50 and 62.5. With health taken, a scraped cell (60 % left) still gives full lift, a holed one (44 %) none, while a balloon at half gives half. Each envelope of cells has its own Rigid cell row; a card per tier (300 kN up to 4, 450 kN up to 5); both recipes.

**Not run in a client:** the look (the lattice cut-out, the cell inside, the bands' colour, the popped frame), placing it, the pop's sound and shreds, flight.

In game:
- [ ] Place a few Mobile Rigid Cells side by side: an iron lattice with a silver cell inside and violet bands; the gaps see through to the cell. Use a dye on one: the whole envelope's bands change colour. A Rigid Cell T3's lattice is darker.
- [ ] A T2 next to a T3 or a balloon stays a separate envelope.
- [ ] Hover each item: the card says T2 (or T3), Lift 300 (or 450) kN a tile, sizes up to 4 (or 5). Craft a Rigid Cell from a Balloon T2, iron bars and iron ingots; a T3 from a Rigid Cell and eight Tetrium ingots.
- [ ] On a construct, scrape a cell (damage it a little): its lift stays full (the HELM tab's lift figure does not drop). Damage it below half: it pops with the balloon's sound and shreds, only the frame shows, the lift figure drops by its share. Mend it with the Repair Wrench above half: the cell shows again and the lift returns.
- [ ] Keep damaging a popped cell: the frame breaks at no health.
- [ ] The HELM tab's parts table lists "Rigid cell 1" apart from the balloons.

## 2026-12-07: MB-40h, the Pontoon T2 and T3 (D369 to D372)

Headless: 166 required GameTests pass twice; the optional driving test fails as always. The new tests, in `PontoonTierGameTests`:
- The world: a T2 hull stops at four long and a T3 at five, and a T1 between them stays alone. A T2 hull takes the look most of its tiles had, the wrench switches the whole hull, and every tier is a cask when placed.
- The maths and screens: wholly under, a T2 tile floats 90 kN, a T3 120 kN, the T1 60 kN, all counted as pontoons; full health 50, 62.5 and 75; each hull has a Pontoon row; a card per tier (90 kN up to 4, 120 kN up to 5); both recipes.

**Not run in a client:** the looks, placing them, floating on water.

In game:
- [ ] Place Mobile Pontoon T2 and T3 tiles: light steel with red-oxide bands, dark steel with black bands. A T2 against a T3 or a T1 stays a separate hull.
- [ ] Hover each item: the card says T2 (or T3), Buoyancy 90 (or 120) kN a tile, sizes up to 4 (or 5). Craft a T2 from a Mobile Pontoon, iron and copper ingots; a T3 from a T2 and eight Tetrium ingots.
- [ ] Use the wrench's LOOK on a hull: the whole hull switches between Cask and Sponson (the stand-in looks the same for both until the design's models).
- [ ] Float a hull on T2 pontoons and the same hull on as many T1s: it rides higher on the T2s.

## 2026-12-07: MB-40i, the Wing T2 to T4 (D373 to D378)

Headless: 168 required GameTests pass twice; the optional driving test fails as always. The new tests, in `WingTierGameTests`:
- The world: a T2 wing stops at four long, a T3 at five, a T4 at six, and a T1 between them stays alone; a flat T2 wing is 4 by 4 and one thick; a T3 fin stands up to five tall and lifts across its plane.
- What the engine is given: a T1 tile 100 lift and 20 drag, a T2 150 and 30, a T4 250 and 50, all with the 6 degree camber; a T3 fin 200 and 40 across its plane with no camber. Every tier counts as a wing aboard and has a Wing row; health 62.5, 75, 87.5; a card per tier; the three recipes.

**Not run in a client or on a real construct:** the hand-over to Valkyrien Skies now goes tile by tile with each tile's figures, for the T1 wings too (same figures as before). It runs only on an assembled construct, so headless it is not exercised: check that a T1-winged construct still flies as before. Also the looks, placing, and flight with higher tiers.

In game:
- [ ] A construct with T1 wings flies as it did before this change (same take-off speed and climb).
- [ ] Place Mobile Wing T2, T3 and T4 tiles: aluminium with a rivet row, yellow, white with a teal stripe; each with an amber (T4 teal) leading edge. Sneak-place one: it stands as a fin. A T2 beside a T3 or a T1 stays a separate wing.
- [ ] Hover each item: the card says the tier, lift 150 / 200 / 250 and drag 30 / 40 / 50 a tile, sizes up to 4 / 5 / 6.
- [ ] Swap a construct's T1 wings for the same number of T2s: it takes off at a lower speed and climbs harder.
- [ ] Craft each: a T1 with iron and copper makes a T2; a T2 with eight Tetrium a T3; a T3 with eight Magnatite a T4.

## 2026-12-07: MB-40j, the control surfaces T2 to T4 (D379 to D382)

Headless: 170 required GameTests pass twice; the optional driving test fails as always. The new tests, in `SurfaceTierGameTests`:
- The world: a Rudder T2 stands up to four tall, an Elevator T3 lies up to five long, an Aileron T4 up to six and a Flap T2 up to four; a T4 is still at most two deep; a T1 beside a T2 or T3 of its job stays alone; every tier keeps its job and its T1's stance.
- The maths and screens: a single tile pushes 60 (Rudder T2), 80 (Elevator T3), 100 (Flap T4) and 60 (Aileron T2) at full swing per (block a second) squared; each has its job's row; health 62.5, 75, 87.5 for all twelve; a card per tier (24, 32, 40 kN at 20 blocks a second, a flap's drag half its lift, sizes up to 4, 5, 6 by two); the twelve recipes.

**Not run in a client:** the looks, placing, and flying with higher-tier surfaces.

In game:
- [ ] Place a Rudder, Elevator, Aileron and Flap of each tier: each job's hinge bar on an aluminium (T2), yellow (T3) or white with teal stripe (T4) plate. A rudder stands; the others lie flat; sneaking gives the other stance.
- [ ] A row of six Aileron T4 tiles joins as one; a seventh starts a new one. A T2 beside a T1 or T3 stays separate.
- [ ] Dye a Flap T3: its hinge takes the dye's colour, and the throttle on that channel lowers it.
- [ ] Hover each item: the card says the tier, 24 / 32 / 40 kN a tile (a flap's drag 12 / 16 / 20), the 25 degree swing (a flap's 40), sizes up to 4 / 5 / 6.
- [ ] Swap a winged construct's T1 rudder for the same size of Rudder T4: it turns harder at the same speed. Same for the elevator (pitch) and ailerons (bank rate; the bank limit stays 30 degrees).
- [ ] Craft each: a T1 surface with iron and copper makes a T2; a T2 with eight Tetrium a T3; a T3 with eight Magnatite a T4.

## 2026-12-20: the four streams merged into main (protocol 19)

Headless: 255 required GameTests pass twice on `main` after merging Streams C, P, F and L in that order, with BSP-Core 1.33.0 and BSP Region Guard 0.11.2 in the dev run (142 before the streams; each merge was built and tested twice on its own: 166, 198, 227, 255). Every GameTest of the four branches is in the merge. The network protocol is 19 (the Dual Throttle's lever on the throttle screens' packet; the energy bus on the HUD and HELM tab packets; four machine menus).

In game (the test instance, with the merged jar):
- [ ] The game starts and a world loads with this jar, Valkyrien Skies 2.4.11, BSP-Core 1.33.0 and Region Guard 0.11.2, and Create in the pack.
- [ ] A client on the old jar is refused by a server on this one (protocol 19), and the other way round.
- [ ] One construct with a part from each stream (a Throttle Bank, a T2 Air Propeller, a Firebox feeding the bus, a Rudder): it assembles, the HELM tab lists every part, MAKE LIVE works, and each part does what its own section above says.
- [ ] Then each stream's own sections above (MB-30a onward, MB-40a onward, MB-50a onward, MB-60b onward).

## 2026-12-23: MB-50h, a mirrored Dual Throttle swaps its levers' settings (D306)

Headless: 258 required GameTests pass on two runs in a row (255 before, three new in `DualThrottleMirrorGameTests`); the optional headless drive test fails as before. One earlier run failed once in `GrowGameTests.a_tank_saved_under_its_old_id_becomes_the_t1_tank_with_its_fuel` (B284, outside this change). The clean compile shows the same 71 warnings as `main`.

The new tests, each through a vanilla structure template as a structure block, `/mobile paste` and a Create schematic place one:
- Facing north and east, under each mirror: the left lever's level, HOLD, channel and target show on the right and the right's on the left; the facing follows the mirror and `mirrored` is set; the screen's left lever then moves the lever now on the left; copied again unmirrored, it keeps its sides.
- Turned a quarter, a half and three quarters: each lever keeps its side and `mirrored` stays false; two mirrors cancel; no mirror and a turn change nothing.
- An old save's Dual Throttle (no `mirrored`) reads unmirrored with its saved levers on their sides.

By route:
- Structure blocks, `StructureTemplate` and Create schematics: fixed (they mirror through `Block.mirror`).
- `/mobile paste`: places with no mirror and no turn, so nothing changes; the fix is there if it ever gains a mirror.
- WorldEdit: not fixed. A WorldEdit flip changes only the properties it knows (facings, axes) and copies block-entity data as it is; it never asks the block, so nothing in the mod runs during the flip and `mirrored` is not changed. A Dual Throttle facing across the flip does not change at all, so a flip cannot even be detected afterwards. (From how WorldEdit transforms blocks; not tried, WorldEdit is not in the dev runs.)

In game:
- [ ] Set a Dual Throttle's left lever to 7 on orange and its right to 2 on lime; save it with a structure block and load it mirrored (left-right and front-back): the orange plate and the lever at 7 are on the right, lime and 2 on the left; the right-hand half of the top and the screen's R fader work the lever at 7.
- [ ] Load it turned: each plate and lever on its own side.

## 2026-12-23: Stream P's loose ends (MB-30k to MB-30m)

Headless: 261 required GameTests pass twice (255 at the start; `LiftRotorMirrorGameTests` 3, `FillerCellsGameTests` 3).
- MB-30k: a Lift Rotor and a Coaxial, each in five facings, saved with a structure template and pasted mirrored either way, turned, and both: the controller's base is exactly the pasted blocks and whole, every filler finds the controller, the rotor lifts from the pasted base's middle, and removing the controller removes every filler. A placed rotor is unflipped, a second mirror undoes the first, a turn keeps it. The tests fail with the flip toggle taken out.
- MB-30l: for thirteen families, the multiblock fits on open ground, not with a pig in a filler cell, and again once the pig is gone; a dropped item does not stop a filler; the Lift Rotor's item, aimed with a pig in a filler cell, places nothing and keeps the item, and places whole once the pig is gone.
- B207: an old save's lying Medium jet, with a pig in one of the cells it takes standing up, still stands on its nozzle when the save is converted (262 required twice after this fix; the test fails with the people check put back).
- MB-30m: the seven Stream P recipe tests fail plainly when BSP-Core's ingot is not registered (an unknown id gives air), instead of a guard that never fired.

In game:
- [ ] Save a Lift Rotor and a Coaxial with a structure block and load them mirrored: dye and wrench on every filler reach the controller; it lifts; mining a filler breaks the whole and drops one.
- [ ] Try to place a Lift Rotor, a Medium jet and a Pressure Sphere where a friend or a mob stands in one of the other cells: it is refused, as a single block is.
- [ ] Aboard a construct, the same with someone standing where a filler would go (the cell is checked at its place in the world, unturned: on a tilted construct the check is close, not exact).


## 2026-12-23: MB-60j, the machines' sounds (D341, D440 to D442; Stream F)

The Firebox's and Combustor's controllers join the state sync as the `combustor` family, so the client plays them as it plays the parts. They run while they burnt within 60 ticks, are banked (idle, quieter) with fuel and a full bus, sputter for 160 ticks after their fuel runs out, then go quiet. They are heard on a parked construct too. No packet format changed.

Headless: 257 required GameTests pass, three times (255 at the baseline). The two new tests are in `MachineSoundGameTests`:
- the family, the loop id, the 24-block range, the four registered sounds, and the state rule at its edges;
- on a parked construct, a Firebox and a Combustor go from running, to still running at once on a full bus, to banked, to sputtering when out of fuel, to off.

**Not tested headlessly:** anything heard. In game:
- [ ] A lit Firebox aboard: the blast-furnace crackle at the box, louder at heat 3, quieter when a full bus banks it; the piston start as it lights and the stop as it goes out; a fizz now and then as its fuel runs out.
- [ ] A Combustor bank: the same, by how hard it burns; a dry tank sputters, then silence.
- [ ] A parked construct with a burning Firebox is heard; walk 24 blocks away and it fades out.
- [ ] A full bus with an engine drawing: no start and stop every second.

## 2026-12-23: MB-60k, the GameTest run with Create (Stream F)

`./gradlew runGameTestServer -PwithCreate` puts Create 6.0.8 and what its jar carries (Registrate MC1.20-1.3.3, Ponder 1.0.91, Flywheel 1.0.5, MixinExtras 0.4.1) on the dev runs and works in `run-create/`. The Create GameTests come from `gametest/CreateGameTests`, a generator that makes none without Create, with the tests themselves in `compat/create/CreateCouplingTests`. Without the option, the build, the plain runs (in `run/`) and the jar are unchanged, and the jar holds no Create class.

- **Plain runs:** 257 required GameTests pass, twice.
- **With Create:** 258 pass, twice (the same 257 plus one, with the two no-Create tests now checking whichever side is loaded).

The new test, aboard an assembled construct with Create's block entities ticked by hand:
- A Creative Motor at 256 RPM turns an IN coupling at 256 without overstress, giving 128 FE a tick.
- An OUT coupling turns its shaft at 64 RPM with 1,024 SU, and the IN it drives uses exactly that (Create's network counts both).
- Over a second, OUT into IN loses 160 FE (B325 holds).
- An OUT coupling saved and loaded still turns its shaft (B328).
- The wrench's flip of OUT to IN lets the pair stop, so only the motor's IN feeds the bus.

**Not tested even with Create:** the Gearbox Coupling's four ports turning (its placing and breaking are tested), the screen, and a shaft from the world into a construct (VS and Create together, in game).

In game:
- [ ] The Drive Coupling's items in Create's creative tab and JEI, and their recipes.
- [ ] A Gearbox Coupling with four shafts.
- [ ] Create's goggles over an IN and an OUT coupling (16 SU a RPM; 1,024 SU at 64 RPM).

## 2026-12-23: MB-24a, the second merge (Streams C, P and F's loose ends) and B284

Headless, on `main` after each step, each run twice: B284 alone 255 (the first run on a freshly generated test world, where it had failed in the streams); with Stream C 258; with Stream P 265; with Stream F 267. With Create loaded (`./gradlew runGameTestServer -PwithCreate`) 268, twice; the plain run once more afterwards, 267. The built jar holds no Create class. The protocol stays 19 (no packet changed).

B284: the old-id tank and balloon tests checked three ticks after the area ticked; on a fresh world the stand-in's renewal can come later, as with B240. They now poll for up to 600 ticks and still check the block, the fuel, the joined drum and the channels.

Nothing new to check in game for the merge itself: each stream's own section above stands.

## 2026-12-23: MB-24c, the audit's fixes (B11 to B32)

Headless: 277 required GameTests pass twice; 278 twice with Create (`-PwithCreate`). The ten new ones (`AuditGameTests`): a driver's keys kept within -1 to 1 and never NaN; in a closed region a forward jet loses STEER while a reversible engine and a lifter keep it, and a flap keeps its force with no helm; the Bridge Console's right desk answers a console refresh; the wrench's and the tank screen's rate limits; a tank's four bills of 0.4 take two millibuckets, not four; the propeller with its engine behind it claims it before one beside it; a chambered 2-long Built Jet grown into a 3×3 and broken apart gives back one chamber; every slice of a Pressure Sphere turned and mirrored every way points at its controller; a Lift Rotor broken through a filler with a failed drop roll drops nothing; a 3-long Built Jet fed through its middle tile joins the tank's network with all three tiles, and with `fuel.required` false burns nothing.

In game:
- [ ] At a helm in a region with `mobile-constructs deny`, hold A, then D, on a construct with jets: it does not creep forward.
- [ ] A Bridge Console's right desk: Damage Control stays open for a minute while you stand at the desk.
- [ ] A 2×2×3 Built Jet with one fuel line touching one tile: it pushes at full thrust.
- [ ] Hover on lift jets at a low throttle for a few minutes: the tank's level falls slowly, not a millibucket a second per tank.
- [ ] Fit a Combustion Chamber to a 2-long Built Jet, add tiles beside it until it splits, then mine every tile: one chamber comes back.
- [ ] Release a construct with a Pressure Sphere after turning it a quarter: mine one of the sphere's corner blocks: the whole sphere breaks as one.
- [ ] Open `serverconfig/bsp_mobile-server.toml`: the helm's settings are under `[drive]`, the couplings' under `[driveCoupling]`.

## 2026-12-23: MB-24c, the owner's answers to the audit (D174 to D176)

Headless: 279 required GameTests pass twice; 280 twice with Create. New or changed:
- `EnergyBusGameTests`: on a bus holding a quarter of what two engines ask, the engine fed by a tank gets all it asks and the lone engine its quarter, neither starved; with the bus empty and no tank, the lone engine starves (D174). B320's exact bill still feeds both.
- `AuditGameTests`: an engine at half health lets the propeller it turns give half; the propeller at 60 % as well gives half, the lower of the two, not 30 % (D175).
- `LockGameTests`: on a locked construct a stranger opens no Firebox screen, the screen is valid for the owner and not the stranger, a stranger's lava bucket neither fills a tank nor their empty bucket drains it, and the owner's fills it (D176).

Not tested headlessly: engine wear (it reads the physics hook's throttles, which the headless server never runs).

In game:
- [ ] One Firebox and two engines with no fuel lines, both at full: the construct moves at about half its thrust, the HELM tab's parts table shows the engines near 50 %, and the BUS stays near empty rather than charging and draining.
- [ ] Damage the engine behind a propeller to below half health: the propeller pulls less, by the engine's health. Run it for a few minutes: the engine's health falls, and stops at a quarter.
- [ ] As a second player on a locked construct: the Firebox does not open ("locked"), and a lava bucket does nothing to a tank; the tank's screen still opens with an empty hand. With the Firebox's screen open, have the owner lock the core: it closes.

## 2026-12-23: B37, an engine turning a wide Paddlewheel wears once

Headless: 280 required GameTests pass twice; 281 twice with Create. The new one (`AuditGameTests`): a Paddlewheel three tiles wide (a part a tile) and one a tile wide, each on a one-tile engine, wear their engines once a second at full, alike; with its tiles at 0.3, 0.8 at half power and 0.5, the wide wheel's engine wears by the hardest, 0.5. The wear's sum is now `HelmService.wearing` (parts, throttles and shares in, wear per tile out), so it is tested without the physics hook.

In game:
- [ ] A Paddlewheel three tiles wide on one engine, run for a few minutes: the engine's health falls no faster than with a one-tile wheel.

## 2026-12-23: B29, a construct partly out of the loaded area (D177)

Headless: 282 required GameTests pass twice; 283 twice with Create. The protocol is 20 (the core screen's and Damage Control's packets say when a part is not loaded). The two new ones (`UnloadedGameTests`) use chunks really loaded and unloaded, far from the other tests:
- A core on a deck, with a Medium jet standing across a chunk's edge, and the chunk past the edge unloaded: the assembly is refused as not loaded, looking does not load the chunk, and nothing on the loaded side changes. With the chunk loaded again every block of the deck and the jet still stands, and the same construct assembles with all of them. Aboard, its gather reports nothing missing.
- A core against the world's top, its bottom, or a world border with an unloaded chunk past it is not refused; the same core against that chunk with the border away is.

Not tested headlessly: the line and the + on the screens, and an assembled construct whose own chunks are only partly loaded (the engine loads them all together near a player; until then the construct is gathered again each second, its wings are kept, and an old construct's engines are not turned until the whole is there).

In game:
- [ ] Build a construct longer than the server's view distance (or lower `view-distance` to 3), stand at the core and press ASSEMBLE: the note above the keys and the red line under the count read "Part of this construct isn't loaded yet. Wait, or have someone stand near its far end.", neither cut short, and the count has a +.
- [ ] With a second player at the far end, the same core assembles the whole.
- [ ] Fly away from a large construct and come back, or log out aboard and in again: its count has no + once it is drawn, and it drives as before.

## 2026-12-23: MB-25a, `/mobile paste` says why it was refused (D182)

Headless: 284 required GameTests pass twice; 285 twice with Create. The protocol stays 20. The two new ones (`AdminGameTests`) run the command itself and compare its whole answer: a missing file, a file that is no structure, a file without a core (its blocks stand where the message says), a core alone (refused with the core screen's line, the core standing unassembled and the admin's), and a paste that assembles, whose construct forms under the number named. A paste above the world is refused as too high with nothing standing.

In game:
- [ ] `/mobile paste` a construct in a region with `mobile-constructs deny`: the answer reads "... was not assembled. Constructs may not be assembled here. Its blocks are still standing at x, y, z.", and they are there.

## 2026-12-23: MB-25b, regions spare constructs from arrows and blasts (MR-R1, D178), and B38

Headless: 287 required GameTests pass twice; 288 twice with Create. The protocol stays 20. The three new ones (`RegionDamageGameTests`) stand a construct across the edge of a real Region Guard region:
- Inside, a member's arrow wears a block, a stranger's and one nobody shot do nothing; outside, both wear it as before. A ghast's fireball wears the block inside until the region denies `ghast-fireball`; a stranger's never does.
- With `tnt` denied, TNT going off just outside breaks the glass and hurts the obsidian on the outside, and leaves both alone inside; with `tnt` allowed the same blast reaches both.
- B38: on a construct without a helm, the blast's blocks settle under dust and the core stands after a blast of 8 on top of it.

The projectiles are tested through the game's impact event, not by an arrow in flight.

In game:
- [ ] Park a construct in your claim. As a second player with no rights there, shoot it with a bow: Damage Control shows no change. Shoot your own: it does.
- [ ] Park it across the edge of a region with `tnt deny` and light TNT outside: only the part outside is hurt.
- [ ] Shoot and blow up a construct in open ground: it is hurt as before.

## 2026-12-23: MB-25c, a blast hurts a construct once (B39, D183)

Headless: 289 required GameTests pass twice; 290 twice with Create. The protocol stays 20. `BlastGameTests` compares two blocks of a deck, which must lose health apart by exactly their difference in distance:
- One TNT by one construct counts once, and the glass it takes settles once. The code before counted it twice.
- One TNT between two constructs counts once on each (it was three times). Two more in one tick, on the same spot, both count.

Only read in the code: one cloud of smoke a blast.

In game:
- [ ] Light one TNT beside a construct, then judge the damage: it is half of what it was, or less, with `damage.blastPerRadius` still 12.

## 2026-12-23: MB-25d, a paste without room sets nothing down (D184)

Headless: 291 required GameTests pass twice; 292 twice with Create. The protocol stays 20. In `AdminGameTests`:
- A chest in the way, the top and the bottom of the world, and a place that isn't loaded each refuse with their own line, change no block, and load nothing.
- A paste into water, seagrass and grass works and is whole, and a gold block in one of the file's empty cells stays.

In game:
- [ ] `/mobile paste test_raft` while looking at a wall or into the ground: "test_raft was not pasted. There isn't room: other blocks are in the way.", and nothing changes.
- [ ] Paste it over water and over long grass: it assembles as before.

## 2026-12-23: MB-25e, the test vehicles (D185)

Headless: 306 required GameTests pass twice; 307 twice with Create. The protocol stays 20. `VehicleGameTests` takes each of the fifteen vehicles from `docs/vehicles/`:
- The schematic holds the same blocks and block entities as the saved construct.
- It pastes and assembles whole under a T1 core with nothing refused, each block in the state the generator wrote.
- Every jet, propeller, wheel and rotor can push, the fuel is aboard, and the pre-flight check passes (the machines run a second first, for the bus).
- `test_create`, only with Create: the motor, the fan and every shaft turn.

Not tested: how any of them drives, floats or flies, and the schematics in WorldEdit itself. By the figures `test_winged_jet` should lift off at about 30 blocks a second.

## 2026-12-25: MB-26, totem friends and Fortify aboard (M-R2, MR-B1, D186), and the totem aboard (M-R1)

Needs a BSP-Core newer than 1.34.0 (`BspTotems.isFriend` and `blastProtection`). Headless: 309 required GameTests pass twice; 310 twice with Create, each time in a new world. The protocol stays 20.
- `LockGameTests`: a friend on the access list of the owner's placed totem works the locked core, a stranger doesn't, and taken off the list the friend is refused.
- `BlastGameTests`: with a totem aboard at Fortify 10, TNT between two decks hurts nothing on either and brings nothing down; with Fortify at 0 the same blast hurts both once and takes the glass. The same test finds the totem through `BspTotems.placedNear` where the construct is drawn, with the real `MobilePositions`.
- `BlastGameTests`: a block a protection takes off a blast's list is not hurt by distance either, and stays saved when the same blast is announced again.

The dev world in `run/` (and `run-create/`) is kept between runs, and every run puts its tests in the same places, so craters, items and blocks left by earlier runs can fail a test. When a test fails that the change doesn't touch, run again in a new world before looking further.

Not tested: Fortify at a level between, and anything in a client. In game: L1 to L8 of the full in-game tests.
