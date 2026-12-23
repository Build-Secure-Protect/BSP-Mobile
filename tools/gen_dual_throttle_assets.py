#!/usr/bin/env python3
"""Writes the Dual Throttle's stand-in assets (MB-50d, D294 to D299; DR19, DS44): T1 to T4, each the single throttle's
half-height body in its tier's colours (D293) with two slots in its top, two channel plates on its front (tint 0 the
left lever's channel, tint 2 the right's, read from the block entity) and no levers or lamps: those are drawn by
DualThrottleRenderer from the single throttle's handle and lamp models, the left lever 4 pixels toward the facing's
counter-clockwise side (west in the model, built facing north) and the right 4 toward its clockwise side. Textures,
block and item models, blockstates and loot tables. Edit this script, never the output.

  python3 tools/gen_dual_throttle_assets.py
"""
import copy

from gen_core_assets import png, write, MOD, ASSETS, DATA, orientation, turned, _plate, IRON, IRON_D, IRON_L, DARK
from gen_control_assets import THROTTLE_TIERS, TEAL, FACINGS, face, tex

TIERS = {1: (IRON, IRON_D, IRON_L, False)} | THROTTLE_TIERS
SLOTS = ((3, 4), (11, 12))          # the two slots' columns in the top, under each lever's handle
MARKS = ((1, 6), (9, 14))           # each slot's scale columns


def top(base, dark, light, lit):
    rows = _plate(base, dark, light)
    for slot, marks in zip(SLOTS, MARKS):
        for y in range(2, 14):
            for x in slot:
                rows[y][x] = DARK
        if lit:                     # the lit scale (T3, T4): a tick a row
            for y in range(2, 14):
                for x in marks:
                    rows[y][x] = TEAL
        else:                       # notches at off, half and full
            for y in (2, 7, 13):
                for x in marks:
                    rows[y][x] = IRON_L
    return rows


def shifted(elements, dx):
    out = copy.deepcopy(elements)
    for e in out:
        e["from"][0] += dx
        e["to"][0] += dx
    return out


def handle(level):
    """The single throttle's handle at a level (gen_control_assets.throttle_models), for the item's picture."""
    z = 12 - level
    return [{"from": [7, 8, z], "to": [9, 12, z + 2], "faces": {d: face("#handle") for d in ("north", "south", "east", "west")}},
            {"from": [6, 12, z - 0.5], "to": [10, 14, z + 2.5], "faces": {d: face("#knob") for d in ("north", "south", "east", "west", "up", "down")}}]


def main():
    lamp = [{"from": [11, 2, -0.25], "to": [14, 6, 0], "faces": {"north": face("#off")}}]
    for t, (b, d, l, lit) in TIERS.items():
        name = f"mobile_dual_throttle_t{t}"
        png(ASSETS / "textures/block" / f"{name}_top.png", top(b, d, l, lit))
        side = "mobile_throttle_side" if t == 1 else f"mobile_throttle_t{t}_side"
        textures = {"particle": tex(side), "top": tex(f"{name}_top"), "side": tex(side), "plate": tex("mobile_control_plate"),
                    "handle": tex("mobile_throttle_handle"), "knob": tex("mobile_throttle_knob"), "off": tex("mobile_throttle_lamp_off")}
        body = [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": {
                    "up": face("#top"), "down": face("#side", cull="down"), "north": face("#side", [0, 8, 16, 16], cull="north"),
                    "south": face("#side", [0, 8, 16, 16], cull="south"), "east": face("#side", [0, 8, 16, 16], cull="east"),
                    "west": face("#side", [0, 8, 16, 16], cull="west")}}]
        for x0, tint in ((1, 0), (9, 2)):   # the left plate (tint 0) and the right (tint 2) on the front (north in the model)
            plate = {"texture": "#plate", "tintindex": tint}
            body.append({"from": [x0, 2, -0.25], "to": [x0 + 4, 6, 0], "faces": {
                "north": plate | {"uv": [x0, 2, x0 + 4, 6]}, "up": plate | {"uv": [x0, 0, x0 + 4, 1]},
                "east": plate | {"uv": [0, 2, 1, 6]}, "west": plate | {"uv": [0, 2, 1, 6]}}})
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": body})
        # the item: both levers half open, both lamps off
        write(ASSETS / "models/block" / f"{name}_inventory.json", {"parent": "minecraft:block/block", "textures": textures,
              "elements": body + shifted(handle(5), -4) + shifted(handle(5), 4) + shifted(lamp, -6) + shifted(lamp, 2)})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}_inventory"})
        variants = {}
        for f in FACINGS:
            x, y = orientation(f)
            for mirrored in ("false", "true"):   # MB-50h, D306: only which slot each lever reads; the same look
                variants[f"facing={f},mirrored={mirrored}"] = turned(f"{MOD}:block/{name}", x, y)
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print(f"dual throttle: {len(TIERS)} tiers (top texture, body and item models, blockstate, loot table each)")


if __name__ == "__main__":
    main()
