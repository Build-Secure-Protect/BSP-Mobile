#!/usr/bin/env python3
"""Writes the Combustors' stand-in assets (MB-60d, D142, D340): until the design's Finned Column (DS41) arrives, a full
block per tier, the T2 body in the Mobile Engine's dark iron and the T3 body in the jet nacelle's light grey, with its
porthole face (the block's front, `facing`) the engine's exhaust ring while off or at its pilot (`burn` 0 and 1) and the
jet nozzle's warm glow while burning (`burn` 2 and 3). A bank's cells look alike. Textures already in the mod only; no
new images. Also the blockstates, the item models and the loot tables. Edit this script, never the output.

  python3 tools/gen_combustor_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA

BODY = {2: f"{MOD}:block/mobile_engine", 3: f"{MOD}:block/mobile_jet_nacelle"}
OFF = f"{MOD}:block/mobile_engine_exhaust"
LIT = f"{MOD}:block/mobile_jet_nozzle"
Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def model(body, port):
    # built facing north: the porthole on the north face
    return {"parent": "minecraft:block/cube", "textures": {
        "particle": body, "north": port, "south": body, "east": body, "west": body, "up": body, "down": body}}


def main():
    variants_total = 0
    for tier, body in BODY.items():
        name = f"mobile_combustor_t{tier}"
        write(ASSETS / "models/block" / f"{name}.json", model(body, OFF))
        write(ASSETS / "models/block" / f"{name}_lit.json", model(body, LIT))
        variants = {}
        for facing, y in Y.items():
            for burn in range(4):
                v = {"model": f"{MOD}:block/{name}" + ("_lit" if burn >= 2 else "")}
                if y:
                    v["y"] = y
                variants[f"facing={facing},burn={burn}"] = v
        variants_total += len(variants)
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print(f"combustors: 4 block models, 2 item models, 2 blockstates ({variants_total} variants), 2 loot tables")


if __name__ == "__main__":
    main()
