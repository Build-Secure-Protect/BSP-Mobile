#!/usr/bin/env python3
"""Writes the control surfaces' stand-in assets (MB-40a, MB-40b; D142, D244, D256): the block models, item models,
blockstates, loot tables and weights of the Rudder, Elevator, Aileron and Flap T1 to T4 and the Ship's Rudder, from textures already
in the mod. Edit this script, never the output.

Stand-ins until the design's looks arrive (DS36: a baked hinge strip with knuckles, the moving surface drawn by a
renderer on its hinge line). Here the surface is a still 2-pixel plate in the wing's texture, the hinge a 4-pixel bar
along the leading side with three knuckles: the jet duct's texture on a rudder, the control plate's on an elevator, the
jet band's on an aileron, the wing's own on a flap tinted with its channel's dye (white on no channel), so they can be
told apart. The models are built facing north (the trailing
edge north, the hinge south) and turned by `facing`; `upright` picks the standing or the flat model; the item shows
the stance the surface is placed in by default (a rudder standing, the others flat). The tile's place
(`along`, `across`, `formed`) does not change the stand-in.

The T2 to T4 of each job (MB-40j, D381) keep their T1's hinge bar (a flap's still in its channel's colour) and wear
their tier's wing skin on the plate (the Wing T2 to T4's textures, written by gen_core_assets.py): riveted aluminium,
yellow, white with the Tetrium stripe.

  python3 tools/gen_surface_assets.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = "bsp_mobile"
ASSETS = ROOT / "src/main/resources/assets" / MOD
DATA = ROOT / "src/main/resources/data"

# each job: its hinge bar's texture, the stance its item shows (its default), and whether the hinge takes the
# channel's dye colour (tint index 0, as the engine's band: the flap, MB-40d, D270)
JOBS = {
    "rudder": (f"{MOD}:block/mobile_jet_duct", "upright", False),
    "elevator": (f"{MOD}:block/mobile_control_plate", "flat", False),
    "aileron": (f"{MOD}:block/mobile_jet_band", "flat", False),
    "flap": (f"{MOD}:block/mobile_wing", "flat", True),
}
# each tier's plate: the wing's skin of that tier (D381)
SKINS = {1: f"{MOD}:block/mobile_wing", 2: f"{MOD}:block/mobile_wing_t2", 3: f"{MOD}:block/mobile_wing_t3", 4: f"{MOD}:block/mobile_wing_t4"}
# each surface: its plate's texture, then its job's hinge, stance shown and tint
SURFACES = {f"mobile_{job}_t{t}": (SKINS[t],) + JOBS[job] for job in JOBS for t in SKINS}
TURNS = {"north": 0, "east": 90, "south": 180, "west": 270}
# the weights for the engine (D100), kilograms: a tile weighs a wing tile's (D246, D254)
# (every tier the same, D379)
MASSES = {**{name: 150 for name in SURFACES}, "mobile_ships_rudder": 300}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def cube(frm, to, tex, tint=False):
    face = {"texture": tex, "tintindex": 0} if tint else {"texture": tex}
    return {"from": frm, "to": to, "faces": {d: dict(face) for d in ("north", "south", "east", "west", "up", "down")}}


def upright_model(tint):
    """Standing: the plate in the y-z plane, the hinge bar along y at the south end, knuckles along it."""
    els = [cube([7, 0, 0], [9, 16, 13], "#surface"), cube([6, 0, 13], [10, 16, 16], "#hinge", tint)]
    for y in (1, 6.5, 12):
        els.append(cube([5.5, y, 13.5], [10.5, y + 3, 15.5], "#hinge", tint))
    return els


def flat_model(tint):
    """Lying flat: the plate in the x-z plane, the hinge bar along x at the south end, knuckles along it."""
    els = [cube([0, 7, 0], [16, 9, 13], "#surface"), cube([0, 6, 13], [16, 10, 16], "#hinge", tint)]
    for x in (1, 6.5, 12):
        els.append(cube([x, 5.5, 13.5], [x + 3, 10.5, 15.5], "#hinge", tint))
    return els


def surface(name):
    skin, hinge, stance_shown, tint = SURFACES[name]
    textures = {"particle": skin, "surface": skin, "hinge": hinge}
    for stance, elements in (("upright", upright_model(tint)), ("flat", flat_model(tint))):
        write(ASSETS / "models/block" / f"{name}_{stance}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": elements})
    write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}_{stance_shown}"})
    variants = {}
    for facing, y in TURNS.items():
        for upright in (True, False):
            v = {"model": f"{MOD}:block/{name}_{'upright' if upright else 'flat'}"}
            if y:
                v["y"] = y
            variants[f"facing={facing},upright={'true' if upright else 'false'}"] = v
    write(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


SHIPS_RUDDER = "mobile_ships_rudder"


def ships_rudder():
    """The Ship's Rudder (MB-40e, D277): built facing north (the trailing edge north), a 4-pixel board in the track
    plates' texture on a post in the jet duct's texture at its south (leading) end; the top tile (`up` last or single)
    carries the tiller, a bar reaching forward over the deck. `facing` turns it; nothing else changes the stand-in."""
    textures = {"particle": f"{MOD}:block/mobile_track_plates", "board": f"{MOD}:block/mobile_track_plates", "post": f"{MOD}:block/mobile_jet_duct"}
    plain = [cube([6, 0, 1], [10, 16, 13], "#board"), cube([5, 0, 13], [11, 16, 16], "#post")]
    tiller = plain + [cube([7, 13, 14], [9, 15, 28], "#post")]
    for piece, elements in (("", plain), ("_top", tiller)):
        write(ASSETS / "models/block" / f"{SHIPS_RUDDER}{piece}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": elements})
    write(ASSETS / "models/item" / f"{SHIPS_RUDDER}.json", {"parent": f"{MOD}:block/{SHIPS_RUDDER}_top"})
    variants = {}
    for facing, y in TURNS.items():
        for up in ("single", "first", "middle", "last"):
            v = {"model": f"{MOD}:block/{SHIPS_RUDDER}{'_top' if up in ('single', 'last') else ''}"}
            if y:
                v["y"] = y
            variants[f"facing={facing},up={up}"] = v
    write(ASSETS / "blockstates" / f"{SHIPS_RUDDER}.json", {"variants": variants})
    write(DATA / MOD / "loot_tables/blocks" / f"{SHIPS_RUDDER}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{SHIPS_RUDDER}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def main():
    for name in SURFACES:
        surface(name)
    ships_rudder()
    # the engine reads every file in vs_mass: the surfaces keep their own beside gen_core_assets.py's
    write(DATA / MOD / "vs_mass" / "bsp_mobile_surfaces.json", [{"block": f"{MOD}:{b}", "mass": m} for b, m in MASSES.items()])
    print(f"control surfaces: {len(SURFACES)} (4 jobs, T1 to T4) and the ship's rudder, 2 block models, an item model, a blockstate and a loot table each; weights")


if __name__ == "__main__":
    main()
