#!/usr/bin/env python3
"""Writes the Firebox's stand-in assets (MB-60c, D142, D333): until the design's Cast-Iron Stove (DS40) arrives, a full
block in the Mobile Engine's dark iron with its door face (the block's front, `facing`) the engine's intake grille while
cold or low and the jet nozzle's warm glow while hot or roaring (`heat` 2 and 3). Loose tiles and Boiler tiles look the
same. Textures already in the mod only; no new images. Also the blockstate, the item model and the loot table (the
block drops itself; the fuel in its slot drops from the block). Edit this script, never the output.

  python3 tools/gen_firebox_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA

NAME = "mobile_firebox"
BODY = f"{MOD}:block/mobile_engine"
COLD = f"{MOD}:block/mobile_engine_intake"
LIT = f"{MOD}:block/mobile_jet_nozzle"
Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def model(door):
    # built facing north: the door on the north face
    return {"parent": "minecraft:block/cube", "textures": {
        "particle": BODY, "north": door, "south": BODY, "east": BODY, "west": BODY, "up": BODY, "down": BODY}}


def main():
    write(ASSETS / "models/block" / f"{NAME}.json", model(COLD))
    write(ASSETS / "models/block" / f"{NAME}_lit.json", model(LIT))
    variants = {}
    for facing, y in Y.items():
        for heat in range(4):
            v = {"model": f"{MOD}:block/{NAME}" + ("_lit" if heat >= 2 else "")}
            if y:
                v["y"] = y
            variants[f"facing={facing},heat={heat}"] = v
    write(ASSETS / "blockstates" / f"{NAME}.json", {"variants": variants})
    write(ASSETS / "models/item" / f"{NAME}.json", {"parent": f"{MOD}:block/{NAME}"})
    write(DATA / MOD / "loot_tables/blocks" / f"{NAME}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{NAME}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print(f"firebox: 2 block models, 1 item model, 1 blockstate ({len(variants)} variants), 1 loot table")


if __name__ == "__main__":
    main()
