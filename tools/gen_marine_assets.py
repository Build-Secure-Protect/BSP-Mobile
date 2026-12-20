#!/usr/bin/env python3
"""Writes the stand-in assets of the later Marine Propellers: STAND-INS until the design's looks and their hubs and blades
by style arrive (D142), from textures already in the mod. Edit this script, never the output.

The Ducted Marine Propeller (MB-30h, D404; DS30's T3 variant): the hub is the Large Marine Propeller's 12 px hub
(`mobile_engine` sides, `mobile_jet_blade` on its front), turned six ways with its roll; the eight ring blocks are full
blocks in `mobile_jet_duct`.

The Azimuth Pod (MB-30i, D412; DS30's T4 variant): the pod is the same 12 px hub, turned with its facing; the mount
above it a full block, `mobile_jet_nacelle` sides, `mobile_engine` top and bottom.

Block and item models, blockstates and the controllers' loot tables.

  python3 tools/gen_marine_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA
from gen_control_assets import rolled

NAME = "mobile_marine_propeller_ducted"
POD = "mobile_azimuth_pod"


def tex(name):
    return f"{MOD}:block/{name}"


def face(texture):
    return {"texture": texture}


def hub(name):
    """The Large's 12 px hub, its blades on the north face, turned with its facing and roll; its item model and loot table."""
    textures = {"particle": tex("mobile_engine"), "side": tex("mobile_engine"), "front": tex("mobile_jet_blade")}
    faces = {d: face("#side") for d in ("south", "east", "west", "up", "down")} | {"north": face("#front")}
    write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures,
                                                     "elements": [{"from": [2, 2, 2], "to": [14, 14, 14], "faces": faces}]})
    write(ASSETS / "blockstates" / f"{name}.json", rolled(f"{MOD}:block/{name}"))
    write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def filler(name, model):
    """A filler's one model, whatever its state."""
    write(ASSETS / "models/block" / f"{name}_part.json", model)
    write(ASSETS / "blockstates" / f"{name}_part.json", {"multipart": [{"apply": {"model": f"{MOD}:block/{name}_part"}}]})


def main():
    hub(NAME)
    filler(NAME, {"parent": "minecraft:block/cube_all", "textures": {"all": tex("mobile_jet_duct")}})
    hub(POD)
    filler(POD, {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "side": tex("mobile_jet_nacelle"), "top": tex("mobile_engine"), "bottom": tex("mobile_engine")}})
    print("marine: the Ducted Marine Propeller's and the Azimuth Pod's models, 4 blockstates, 2 item models and 2 loot tables")


if __name__ == "__main__":
    main()
