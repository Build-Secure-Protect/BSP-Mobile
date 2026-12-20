#!/usr/bin/env python3
"""Writes the Drive and Gearbox Couplings' stand-in assets (MB-60f, D142, D355): until the design's andesite-and-brass
casing (DS42) arrives, a full block in the structural frame with its shaft port face (`facing`) showing its `state`: the
throttle's dark lamp while still, its red lamp while slow, the jet turbine's face while turning. No turning shaft is drawn
in the port. The Gearbox's four front blocks carry the port face; its back four are plain. Textures already in the mod
only. Also the blockstates, item models, loot tables (fillers none) and the two recipes, which need Create (D354: a
`forge:mod_loaded` condition, so without Create they are not there). Edit this script, never the output.

  python3 tools/gen_drive_coupling_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA

BODY = f"{MOD}:block/mobile_structural_frame"
PORT = {"none": f"{MOD}:block/mobile_throttle_lamp_off", "slow": f"{MOD}:block/mobile_throttle_lamp_short",
        "turning": f"{MOD}:block/mobile_jet_turbine"}
SIX = {"north": (0, 0), "east": (0, 90), "south": (0, 180), "west": (0, 270), "up": (270, 0), "down": (90, 0)}
FOUR = {k: v for k, v in SIX.items() if k not in ("up", "down")}
MODES = ("in", "out")
MODEL = "mobile_drive_coupling"
CREATE = [{"type": "forge:mod_loaded", "modid": "create"}]


def cube(front):
    return {"parent": "minecraft:block/cube", "textures": {
        "particle": BODY, "north": front, "south": BODY, "east": BODY, "west": BODY, "up": BODY, "down": BODY}}


def variant(model, xy):
    v = {"model": f"{MOD}:block/{model}"}
    if xy[0]:
        v["x"] = xy[0]
    if xy[1]:
        v["y"] = xy[1]
    return v


def main():
    for state, port in PORT.items():
        write(ASSETS / "models/block" / f"{MODEL}_{state}.json", cube(port))
    write(ASSETS / "models/block" / f"{MODEL}_back.json", cube(BODY))
    count = 0
    drive = {}
    for facing, xy in SIX.items():
        for mode in MODES:
            for state in PORT:
                drive[f"facing={facing},mode={mode},state={state}"] = variant(f"{MODEL}_{state}", xy)
    gearbox, part = {}, {}
    for facing, xy in FOUR.items():
        for mode in MODES:
            for state in PORT:
                gearbox[f"facing={facing},mode={mode},state={state}"] = variant(f"{MODEL}_{state}", xy)
                for s in range(1, 8):
                    part[f"facing={facing},mode={mode},slice={s},state={state}"] = variant(f"{MODEL}_{state}" if s < 4 else f"{MODEL}_back", xy)
    for name, v in (("mobile_drive_coupling", drive), ("mobile_gearbox_coupling", gearbox), ("mobile_gearbox_coupling_part", part)):
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": v})
        count += len(v)
    for name in ("mobile_drive_coupling", "mobile_gearbox_coupling"):
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{MODEL}_none"})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    # the recipes, with Create only (D354)
    write(DATA / MOD / "recipes" / "mobile_drive_coupling.json", {
        "type": "minecraft:crafting_shaped", "conditions": CREATE, "category": "misc",
        "pattern": ["BSB", "APA", "BSB"],
        "key": {"B": {"item": "create:brass_ingot"}, "S": {"item": "create:shaft"}, "A": {"item": "create:andesite_alloy"},
                "P": {"item": f"{MOD}:mobile_power_coupling"}},
        "result": {"item": f"{MOD}:mobile_drive_coupling", "count": 1}})
    write(DATA / MOD / "recipes" / "mobile_gearbox_coupling.json", {
        "type": "minecraft:crafting_shaped", "conditions": CREATE, "category": "misc",
        "pattern": ["DBD", "BGB", "DBD"],
        "key": {"D": {"item": f"{MOD}:mobile_drive_coupling"}, "B": {"item": "create:brass_ingot"}, "G": {"item": "create:gearbox"}},
        "result": {"item": f"{MOD}:mobile_gearbox_coupling", "count": 1}})
    print(f"drive couplings: 4 block models, 2 item models, 3 blockstates ({count} variants), 2 loot tables, 2 recipes (with Create)")


if __name__ == "__main__":
    main()
