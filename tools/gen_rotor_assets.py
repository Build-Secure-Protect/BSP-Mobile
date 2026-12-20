#!/usr/bin/env python3
"""Writes the stand-in assets of the later Lift Rotors: STAND-INS until the design's looks arrive (D142), from textures
already in the mod. Edit this script, never the output.

The Coaxial Lift Rotor (MB-30g, D237; DS33's Coaxial variant): the base is a full block as the Lift Rotor's, with the
jet's nacelle on its sides to tell it apart, the controller's face (the way it lifts) the jet's turbine; the fillers plain.

The Ducted Fan (MB-30j, D420; DS33's T4 variant): the hub as the Coaxial's controller, the 24 fillers full blocks in the
jet's duct.

Block and item models, blockstates and the controllers' loot tables.

  python3 tools/gen_rotor_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA, orientation, turned

NAME = "mobile_lift_rotor_coaxial"
FAN = "mobile_ducted_fan"


def tex(name):
    return f"{MOD}:block/{name}"


def face(texture):
    return {"texture": texture}


TEXTURES = {"particle": tex("mobile_jet_nacelle"), "side": tex("mobile_jet_nacelle"), "front": tex("mobile_jet_turbine")}
FULL = {d: face("#side") for d in ("south", "east", "west", "up", "down")}


def controller(name):
    """A full block, the jet's turbine on the face it lifts from, nacelle sides, turned by facing; its item model and loot table."""
    write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": TEXTURES,
                                                     "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": FULL | {"north": face("#front")}}]})
    write(ASSETS / "blockstates" / f"{name}.json", {"multipart": [{"when": {"facing": d}, "apply": turned(f"{MOD}:block/{name}", *orientation(d))}
                                                                  for d in ("north", "east", "south", "west", "up", "down")]})
    write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def filler(name, model):
    """A filler's one model, whatever its state."""
    write(ASSETS / "models/block" / f"{name}_part.json", model)
    write(ASSETS / "blockstates" / f"{name}_part.json", {"multipart": [{"apply": {"model": f"{MOD}:block/{name}_part"}}]})


def main():
    controller(NAME)
    filler(NAME, {"parent": "minecraft:block/block", "textures": TEXTURES,
                  "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": FULL | {"north": face("#side")}}]})
    controller(FAN)
    filler(FAN, {"parent": "minecraft:block/cube_all", "textures": {"all": tex("mobile_jet_duct")}})
    print("rotors: the Coaxial Lift Rotor's and the Ducted Fan's models, 4 blockstates, 2 item models and 2 loot tables")


if __name__ == "__main__":
    main()
