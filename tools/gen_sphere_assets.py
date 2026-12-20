#!/usr/bin/env python3
"""Writes the Pressure Sphere's stand-in assets (MB-60i, D142, D358): until the design's sphere (DS38: stepped rings, a
girdle, four legs, portholes, a valve and lamp on top) arrives, each of its 27 blocks is the T4 Fuel Tank's stand-in
(white hoops) with the tank's top, whatever its facing, formed or slice. Textures already in the mod only (the T4 side
comes from gen_control_assets.py: run that first). Also the blockstates (one model for every state), the item model and
the controller's loot table (the fillers drop nothing). Edit this script, never the output.

  python3 tools/gen_sphere_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA

NAME = "mobile_pressure_sphere"


def main():
    write(ASSETS / "models/block" / f"{NAME}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "side": f"{MOD}:block/mobile_fuel_tank_t4_side", "top": f"{MOD}:block/mobile_fuel_tank_top", "bottom": f"{MOD}:block/mobile_fuel_tank_top"}})
    for block in (NAME, f"{NAME}_part"):
        write(ASSETS / "blockstates" / f"{block}.json", {"multipart": [{"apply": {"model": f"{MOD}:block/{NAME}"}}]})
    write(ASSETS / "models/item" / f"{NAME}.json", {"parent": f"{MOD}:block/{NAME}"})
    write(DATA / MOD / "loot_tables/blocks" / f"{NAME}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{NAME}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print("pressure sphere: 1 block model, 1 item model, 2 blockstates, 1 loot table")


if __name__ == "__main__":
    main()
