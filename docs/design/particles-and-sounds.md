# Particles and sounds

The shared effects every BSP-Mobile part draws on: what each particle and sound is, when it plays, and how it scales.
It is a spec for the code (particle types, sound events, the client effects pass) and for the generator that draws
the sprites. Part-by-part use is filled in as each part's design is picked (MD-2 onward).

Decisions this rests on: the tier style (DS22), the damage overlay set (DS26), the states of the design list's A2,
and the mechanics list's M6 and M13 (health bands from the server, effects client-side only, at most four loops per
construct). Mock-up of the states: `tools/preview/damage_state_concepts.html`.

Numbers here are **visual and audio targets** (sizes, lifetimes, counts, pitch). Forces, fuel use and health
belong to the physics conversation.

## 1. Rules for every effect

1. **Client-side only.** Nothing here is simulated on the server. The client reads each part's state (off, idle,
   running with its throttle, starving, health band, destroyed) from data the server already syncs on change.
2. **Spawned in world space, moving with the construct.** A particle starts at the part's world position (the ship
   transform applied) and takes the construct's velocity as its starting velocity, then its own motion on top. So
   exhaust streams behind a moving construct instead of piling up in front of it.
3. **Scaled by throttle.** Count, size, speed and brightness run from the idle value to the full value along
   `throttle` (0 to 1). Pitch for loops is `0.6 + 0.8 × throttle` (the research's rule), so 0.6 at idle and 1.4 at full.
4. **Respect the player's particle setting.** All: the counts below. Decreased: half, and no heat shimmer.
   Minimal: damage smoke and debris only, a quarter of the count.
5. **Budget per construct.** At most 400 live BSP particles per construct and 1,500 in all (client config,
   `effects.maxParticles`). When over budget, drop the farthest parts' effects first, then exhaust before damage
   smoke (damage is information; exhaust is atmosphere).
6. **Distance.** Exhaust and running effects stop beyond 64 blocks (the block-entity render distance, so they stop
   with the fans). Damage smoke and fire carry to 128 blocks: a burning ship should be seen from afar.
7. **Sprites at 8 × 8 px**, as vanilla's are, in the tier palettes of DS22. Animated sprites use 4 to 8 frames.
   Drawn by the generator, never by hand; no sprite is copied from another game or mod.
8. **Sounds are original.** Made for BSP-Mobile (recorded or synthesised) or taken from CC0 libraries with the
   source recorded beside the file. Never lifted from another game or mod.

## 2. Particles

Ids are `bsp_mobile:<name>`. "Render" is the particle render type: **opaque**, **translucent** (alpha-blended) or
**lit** (full-bright, ignores light, for anything glowing).

### 2.1 Exhaust and engines

| Name | Looks like | Size and life | Motion | Spawn (full throttle) | Render | Used by |
|---|---|---|---|---|---|---|
| `exhaust_smoke` | A soft puff, 6 frames from dense to wispy. Two tints: **light** (grey `#9a9ea6` fading to `#c9cdd3`) for clean running, **dark** (`#2a2a2e` to `#55575c`) for heavy load and diesel | 0.25 → 0.9 blocks as it ages; 1.5–2.5 s | Rises 0.4 b/s, spreads, slows by drag 0.92 per tick | 4/s idle, 14/s full, from the stack or exhaust | translucent | Engines, combustors, fireboxes, radial and jet exhausts |
| `flame_core` | A short tongue of flame, 4 frames, white-yellow core `#fff2c0` to orange `#ff8a2a` at the edge | 0.15–0.4 blocks; 0.15–0.3 s | Shoots out of the nozzle at 3–6 b/s, shrinks | 0 idle, 30/s full, inside the nozzle | lit | Jets (tinted per tier glow: amber T3, teal-white T4, orange T5), burners |
| `heat_shimmer` | A barely visible distortion stand-in: a pale ripple sprite at 15 % opacity | 0.4–0.8 blocks; 0.8 s | Rises 0.6 b/s | 6/s full only, behind nozzles and exhaust stubs | translucent | Jets, radial engine stubs, combustor stacks |
| `steam_puff` | A white billow, 6 frames, `#f2f4f7` to transparent | 0.2 → 1.0 blocks; 1.2 s | Rises fast (1.2 b/s), spreads wide | Chuffs in time with the piston stroke: 2 per revolution | translucent | T1 Mobile Engine, firebox safety valve |
| `sputter_puff` | A dense black ball, 4 frames, `#141416` | 0.3 → 0.6 blocks; 0.9 s | Pops out at 1.5 b/s, then rises slowly | Irregular: random gaps of 0.1–0.6 s while starving | translucent | Every fuelled part while starving |
| `rcs_puff` | A short white gas jet, 3 frames, `#e8f0f5` | 0.2 → 0.5 blocks; 0.25 s | Straight out of the nozzle at 8 b/s | A burst of 6 per firing | translucent | RCS thrusters (P2) |

### 2.2 Damage and destruction

| Name | Looks like | Size and life | Motion | Spawn | Render | Used by |
|---|---|---|---|---|---|---|
| `spark` | A bright streak 1 px wide, white-yellow `#fff2c0` | 2–4 px long; 0.3–0.6 s | Flies out at 2–4 b/s, falls under gravity, bounces once | Band 1: a burst of 3–5 every 2–6 s. Band 3: also on every impact | lit | Any damaged block |
| `damage_smoke` | A thick column puff, 8 frames. **Grey** `#7d828a` at band 2, **black** `#18181a` at band 3 | 0.35 → 1.2 blocks; 2.5–3.5 s | Rises 0.5 b/s and trails with the construct's velocity, so a damaged ship draws a smoke line | Band 2: 6/s grey. Band 3: 9/s black | translucent | Any damaged block, ours or another mod's |
| `fire_flicker` | Small licking flames, 6 frames, orange `#ff7a1a` and yellow `#ffc04a` | 0.15–0.3 blocks; 0.35 s | Rises 0.9 b/s | Band 3: 14/s from 1–2 points on the block's surface | lit | Any block at band 3 |
| `debris` | **The block's own texture**, a 4 × 4 px chip from it (as vanilla's breaking particles are), so it is tinted by the block automatically | 0.06–0.12 blocks; 1.2–1.8 s | Falls under gravity; bounces with 30 % energy | Band 3: 2–3 bits every second. Destroyed: a burst of 24–32 flung out at 1–3 b/s | opaque | Any damaged or destroyed block |
| `ember` | A single glowing pixel, orange `#ff8a2a` cooling to dark red | 1 px; 1–2 s | Drifts up, then falls | Band 3 jets and fireboxes: 3/s; with every explosion on a construct | lit | Fuelled parts at band 3 |
| `fabric_shred` | Torn strips of the balloon's own fabric (its texture, 2 × 6 px) | 0.08–0.2 blocks; 3 s | Flutters down slowly, turning | A burst of 20 when a balloon tile pops | opaque | Balloons |

### 2.3 Fuel

| Name | Looks like | Size and life | Motion | Spawn | Render | Used by |
|---|---|---|---|---|---|---|
| `fuel_drip` | A drop of the fuel's own colour (from the fluid), with a 1 px highlight | 2 px; falls until it lands, then a small sheen splat for 3 s | Gravity | Leaking tank or line: 2–4/s from the leak | translucent | Fuel Tank, Fuel Line |
| `fuel_spray` | A fan of fine droplets in the fuel's colour | 1–2 px; 0.4 s | Sprays out of the cut at 3 b/s | A cut or broken line: 25/s | translucent | Fuel Line |

### 2.4 Water

| Name | Looks like | Size and life | Motion | Spawn | Render | Used by |
|---|---|---|---|---|---|---|
| `water_splash` | White spray with blue edges, 5 frames, coloured by the biome's water tint | 0.2 → 0.6 blocks; 0.6 s | Thrown up 1–2 b/s, falls | Where each paddle hits the surface: per paddle strike | translucent | Paddlewheel, hulls at speed |
| `bubble_trail` | Vanilla-like bubbles but in a stream, 2–3 px | 0.5–1.2 s | Rises; follows the screw's wash backwards | 12/s full, behind the screw | translucent | Marine Propeller, Azimuth Pod |
| `foam_churn` | A flat white foam patch on the water surface, 4 frames | 0.5 → 1.4 blocks; 2 s | Spreads on the surface, drifts aft | 3/s full, above a running screw or behind a wheel | translucent | Marine Propeller, Paddlewheel |

### 2.5 Air and ground

| Name | Looks like | Size and life | Motion | Spawn | Render | Used by |
|---|---|---|---|---|---|---|
| `air_wash` | Faint streaks, 10 % opacity | 1 × 6 px; 0.4 s | Straight back along the shaft at 6 b/s | Full throttle only, 6/s behind the disc | translucent | Air Propellers, Lift Fans |
| `downwash_dust` | Dust from the ground block below (its texture's colours), with a leaf from leaves and spray from water | 0.2 → 0.7 blocks; 1.2 s | Blasts out sideways along the ground in a ring | Up to 40/s when the ground is within 12 blocks, falling off with height | translucent | Lift Rotors, Lift Fans, Built Jets facing down |
| `wheel_dust` | Dust or mud by the ground block (mud and grass darker and clumpy, sand pale and fine) | 0.1 → 0.4 blocks; 0.8 s | Kicked up and back | By speed, from each driven wheel touching ground | translucent | Wheels, Tracks (P2) |

## 3. Sounds

Ids are `bsp_mobile:<family>.<name>` (for example `bsp_mobile:jet.loop`). Category: **blocks**, so the player's
Blocks volume slider controls them. Loops are seamless (crossfaded at the loop point) and 2–4 s long, so they do not
drone. Every loop has a start one-shot that leads into it and a stop one-shot it fades into.

### 3.1 Loops (pitch follows throttle: 0.6 at idle to 1.4 at full)

| Id | Character | Sits in (so stacks stay clear) | Heard to | Used by |
|---|---|---|---|---|
| `engine.steam_loop` | A rhythmic chuff-chuff, its tempo tied to the crank speed (not only pitch), with a soft hiss under it | Low mids | 32 blocks | Mobile Engine (T1), Inline and V engines |
| `engine.radial_loop` | A deep uneven throb with a rasp at high revs | Low | 48 | Radial Engine (P2) |
| `jet.loop` | A broadband roar with a high turbine whine on top; the whine rises with throttle faster than the roar | Highs and broadband | 64 | Small and Built Jets |
| `liftfan.loop` | A heavy whoosh and a fan hum, lower than the jets | Low mids | 48 | Lift Fans |
| `rotor.loop` | A blade-slap thump, its rate tied to rotor speed | Low | 64 | Lift Rotors |
| `prop.loop` | A buzz from the blades, rising to a drone | Mids | 40 | Air Propellers |
| `paddle.loop` | Slap and slosh in time with the paddles | Mids | 24 | Paddlewheel |
| `screw.loop` | A muffled thrum, louder heard from under water | Low | 24 (in air), 40 (in water) | Marine Propeller |
| `burner.loop` | A gas roar, on while firing | Broadband | 32 | Balloon Burner (P2) |
| `gyro.loop` | A soft high whir | High | 12 | Gyro Stabiliser |
| `combustor.loop` | A low burning rumble with a valve tick | Low mids | 24 | Combustor, Firebox (crackling instead) |
| `fire.loop` | Crackling fire | Mids | 32 | Any block at band 3 |

**Four loops per construct.** The client plays only the four loudest loops for each construct (loudness = volume
at the listener). The rest stay silent but keep their state, so they come back seamlessly when they rank again. Two
loops of the same id on one construct play as one, slightly louder, instead of phasing.

### 3.2 One-shots

| Id | Character | When |
|---|---|---|
| `<family>.start` | Each family's own: a hiss and first chuff (steam), a cough and catch (radial), a rising whine (jet), a slow spin-up hum (fans, rotors) | Off or idle to running |
| `<family>.stop` | The reverse: a falling whine, a last chuff and a clank, blades winding down | Running to idle or off |
| `<family>.sputter` | Pops, coughs and misses, pitch falling | Each sputter puff while starving |
| `damage.rattle` | A loose metallic rattle | Band 1, now and then |
| `damage.strain` | A strained mechanical note under the loop | Band 2, now and then |
| `damage.break` | A heavy break: metal by default, wood for T1 parts, glass for sight glasses | A part destroyed |
| `balloon.hiss` | A steady leak hiss (a short loop while holed) | A balloon below full health |
| `balloon.pop` | A loud flat bang and a flap of fabric | A balloon tile popped |
| `tank.leak` | A drip and trickle | A tank or line leaking |
| `tank.burst` | A whump of igniting fuel | A tank destroyed |
| `hull.creak` / `hull.groan` | Timber or metal under stress, by the construct's main material | Stress warnings (M7): creak first, groan near the limit |
| `alarm.part_lost` | A short two-tone horn | A part destroyed (heard by the crew aboard) |
| `alarm.reactor` | A rising siren | Reactor hot (P3) |
| `control.lever` | A notched clack | Throttle, valve and helm levers moving |

## 4. Each state, in effects (from A2)

| State | Particles | Sound |
|---|---|---|
| Off, or not formed | none | none |
| Idle | `exhaust_smoke` light at the idle rate; nothing else | the family loop at 0.6 pitch, low volume |
| Running | exhaust, `flame_core`, `heat_shimmer`, `air_wash` and ground effects, all by throttle | the family loop by throttle; `start` on the way in |
| Starving | `sputter_puff` in irregular bursts, exhaust thinning; moving parts wind down over 3 s | `sputter` with each puff, the loop's pitch falling to 0.6 as it winds down, then `stop` |
| Band 1 (below 75 %) | as its running state, plus `spark` bursts | `damage.rattle` now and then |
| Band 2 (below 50 %) | plus `damage_smoke` grey | `damage.strain` now and then |
| Band 3 (below 25 %) | plus `damage_smoke` black, `fire_flicker`, `debris` falling, `ember` on fuelled parts | `fire.loop`, the family loop roughened |
| Destroyed | a `debris` burst and a smoke puff, `fabric_shred` for balloons | `damage.break` (or `balloon.pop`, `tank.burst`); `alarm.part_lost` aboard |

The damage particles and sounds apply to **any** damaged block aboard, ours or another mod's, since the health map
covers every block. A part that is off still smokes when damaged.

## 5. What the code needs (requests DR6, DR7 in the vault)

- **Particle types** registered under the ids above, each with its sprite set and render type, and a client effects
  pass that spawns them per part and per damaged block by the rules in section 1 (budget, distance, the player's
  setting, the construct's velocity). These replace the vanilla stand-ins in `client/ClientHealth` (smoke, large
  smoke and lava).
- **Sound events** in `sounds.json` under the ids above, a looping `TickableSoundInstance` per running part with
  pitch from throttle and the four-loudest rule per construct, and the one-shots on state changes.
