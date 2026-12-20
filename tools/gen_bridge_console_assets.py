#!/usr/bin/env python3
"""Writes the Bridge Console's stand-in assets (MB-50f, D302 to D305; DR19, DS43): T3 and T4. The middle shows that
tier's helm model (gen_core_assets.helm(), unlit and live); each desk (`_part`, slices 1 and 2) is a half-height desk
in the tier's pedestal texture with a raised panel at its far edge facing the driver: two small gauges at T3 (dark,
amber while live), a screen at T4 (dark, the Damage Control screen while live). Built facing north (the driver looks
north, as at the helm) and turned by `facing`. Blockstates, models, the item (the tier's helm) and the console's loot
table (the desks drop nothing). Edit this script, never the output.

  python3 tools/gen_bridge_console_assets.py
"""
from gen_core_assets import write, MOD, ASSETS, DATA

FACINGS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
LIT = {3: "mobile_throttle_lamp_hold", 4: "mobile_damage_control_screen"}


def tex(name):
    return f"{MOD}:block/{name}"


def desk(tier, live):
    body = {s: {"texture": "#body"} for s in ("north", "south", "east", "west", "up", "down")}
    elements = [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": dict(body)},
                {"from": [1, 8, 1], "to": [15, 12, 6], "faces": dict(body)}]   # the raised panel at the far (north) edge
    face = {"south": {"texture": "#show"}}
    if tier == 3:   # two gauges
        elements += [{"from": [3, 9, 6], "to": [6, 11, 6.25], "faces": face}, {"from": [10, 9, 6], "to": [13, 11, 6.25], "faces": face}]
    else:           # a screen
        elements += [{"from": [2, 9, 6], "to": [14, 11.5, 6.25], "faces": face}]
    return {"parent": "minecraft:block/block", "textures": {"particle": tex(f"mobile_helm_t{tier}_pedestal"), "body": tex(f"mobile_helm_t{tier}_pedestal"),
            "show": tex(LIT[tier] if live else "mobile_throttle_lamp_off")}, "elements": elements}


def turned(model, y):
    out = {"model": f"{MOD}:block/{model}"}
    if y:
        out["y"] = y
    return out


def main():
    for tier in (3, 4):
        name = f"mobile_bridge_console_t{tier}"
        helm = f"mobile_helm_t{tier}"
        for live in (False, True):
            write(ASSETS / "models/block" / f"{name}_desk{'_live' if live else ''}.json", desk(tier, live))
        middle, desks = {}, {}
        for f, y in FACINGS:
            for live in ("false", "true"):
                middle[f"facing={f},live={live}"] = turned(f"{helm}{'_live' if live == 'true' else ''}", y)
                for s in (1, 2):
                    desks[f"facing={f},live={live},slice={s}"] = turned(f"{name}_desk{'_live' if live == 'true' else ''}", y)
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": middle})
        write(ASSETS / "blockstates" / f"{name}_part.json", {"variants": desks})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{helm}"})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print("bridge console: T3 and T4 (the middle's blockstate on the tier's helm, the desks' models and blockstate, the item, a loot table each)")


if __name__ == "__main__":
    main()
