#!/usr/bin/env python3
"""Writes the Power Couplings' stand-in assets (MB-60e, D142, D348): until the design's Switchgear (DS42) arrives, a
full block in the control plate with its front (`facing`) showing its `state`: the throttle's red lamp at `none`, its
gold lamp at `full` and the jet turbine's face while `flowing`. The Heavy Power Coupling and its fillers use the same
look on each of their four blocks. Textures already in the mod only; no new images. Also the blockstates, the item
models and the loot tables (the fillers have none). Edit this script, never the output.

  python3 tools/gen_coupling_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA

BODY = f"{MOD}:block/mobile_control_plate"
FRONT = {"none": f"{MOD}:block/mobile_throttle_lamp_short", "full": f"{MOD}:block/mobile_throttle_lamp_hold",
         "flowing": f"{MOD}:block/mobile_jet_turbine"}
Y = {"north": 0, "east": 90, "south": 180, "west": 270}
MODEL = "mobile_power_coupling"


def main():
    for state, front in FRONT.items():
        write(ASSETS / "models/block" / f"{MODEL}_{state}.json", {"parent": "minecraft:block/cube", "textures": {
            "particle": BODY, "north": front, "south": BODY, "east": BODY, "west": BODY, "up": BODY, "down": BODY}})
    count = 0
    for name, slices in (("mobile_power_coupling", None), ("mobile_heavy_power_coupling", None), ("mobile_heavy_power_coupling_part", (1, 2, 3))):
        variants = {}
        for facing, y in Y.items():
            for state in FRONT:
                v = {"model": f"{MOD}:block/{MODEL}_{state}"}
                if y:
                    v["y"] = y
                if slices:
                    for s in slices:
                        variants[f"facing={facing},slice={s},state={state}"] = v
                else:
                    variants[f"facing={facing},state={state}"] = v
        count += len(variants)
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    for name in ("mobile_power_coupling", "mobile_heavy_power_coupling"):
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{MODEL}_none"})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print(f"couplings: 3 block models, 2 item models, 3 blockstates ({count} variants), 2 loot tables")


if __name__ == "__main__":
    main()
