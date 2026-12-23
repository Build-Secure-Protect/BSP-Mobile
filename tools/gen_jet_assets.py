#!/usr/bin/env python3
"""Writes the jet engine family's assets (D74 to D82, Look A Turbofan of tools/preview/jet_concepts.html): the textures,
the shell models (the Small's block model; a slice per filler cell for the Medium and the Large), the item models (the
whole engine with a still fan, scaled to the hand), the blockstates and the loot tables. Edit this script, never the
output.

The geometry is drawn in pixels of the engine's local frame, facing north: the controller's cell is 0..16 on every
axis, x runs across, y up and z toward the exhaust, so the intake face is at z 16 (south) and the exhaust at z 16 minus
16 times the length. Round parts are octagons: a filled drum is four slabs (0, 90 and plus and minus 45 degrees), an open
tube eight plates. Each element is hosted by the cell at the engine's middle column and row of its own z slice, where it
stays within the -16..32 a block model allows; the controller and the renderer use the same figures (JetSize.Geometry).

  python3 tools/gen_jet_assets.py
"""
import json
import math
from pathlib import Path

from gen_core_assets import png, write, MOD, ASSETS, DATA, orientation, turned

TAN = math.tan(math.pi / 8)
TEX = {
    "nacelle": f"{MOD}:block/mobile_jet_nacelle", "lip": f"{MOD}:block/mobile_jet_lip", "duct": f"{MOD}:block/mobile_jet_duct",
    "turbine": f"{MOD}:block/mobile_jet_turbine", "nozzle": f"{MOD}:block/mobile_jet_nozzle", "pylon": f"{MOD}:block/mobile_jet_pylon",
    "band": f"{MOD}:block/mobile_jet_band", "blade": f"{MOD}:block/mobile_jet_blade",
}


# ---- textures (16 x 16 each) -------------------------------------------------------------------------------------

def fill(c):
    return [[c for _ in range(16)] for _ in range(16)]


def nacelle_tex():
    base, seam, rivet = (0xCF, 0xD5, 0xDE), (0xAF, 0xB7, 0xC4), (0x8A, 0x93, 0xA3)
    rows = fill(base)
    for x in range(16):
        rows[8][x] = seam
        if x % 4 == 1:
            rows[8][x] = rivet
    for y in range(16):
        rows[y][11] = seam
    for y in (2, 5, 11, 14):
        rows[y][11] = rivet
    for y in range(16):
        rows[y][0] = seam
    return rows


def lip_tex():
    rows = fill((0x2B, 0x30, 0x38))
    for x in range(16):
        rows[0][x] = (0x3E, 0x44, 0x4E)
        rows[15][x] = (0x1B, 0x1F, 0x27)
    return rows


def duct_tex():
    rows = fill((0x2A, 0x2D, 0x33))
    for y in range(16):
        for x in range(16):
            if (x * 7 + y * 13) % 5 == 0:
                rows[y][x] = (0x22, 0x25, 0x2A)
    return rows


def turbine_tex():
    rows = fill((0x30, 0x35, 0x3E))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            if d <= 2.2:
                rows[y][x] = (0x20, 0x23, 0x29)
            elif abs(math.sin(a * 8)) < 0.22 and d < 8.5:
                rows[y][x] = (0x4A, 0x51, 0x5C)
    return rows


def nozzle_tex():
    rows = fill((0x3B, 0x42, 0x50))
    heat = [(0x46, 0x3F, 0x55), (0x55, 0x44, 0x52), (0x66, 0x4A, 0x4B), (0x74, 0x52, 0x44)]
    for i, c in enumerate(heat):
        for x in range(16):
            rows[12 + i][x] = c
    for x in range(16):
        rows[4][x] = (0x2B, 0x30, 0x38)
    return rows


def pylon_tex():
    rows = fill((0x6B, 0x72, 0x80))
    for i in range(16):
        rows[0][i] = rows[15][i] = rows[i][0] = rows[i][15] = (0x59, 0x60, 0x6E)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        rows[y][x] = (0x4A, 0x51, 0x5C)
    return rows


def band_tex():
    """Light grey, tinted with the channel's colour (teal while the engine answers the helm: MB-15b)."""
    rows = fill((0xF0, 0xF0, 0xF0))
    for x in range(16):
        rows[0][x] = rows[15][x] = (0x9A, 0x9A, 0x9A)
    return rows


def blade_tex():
    rows = []
    for y in range(16):
        t = y / 15
        c = (int(0x9A + (0x6B - 0x9A) * t), int(0xA3 + (0x72 - 0xA3) * t), int(0xB1 + (0x80 - 0xB1) * t))
        rows.append([c] * 16)
    return rows


TEXTURES = {"nacelle": nacelle_tex, "lip": lip_tex, "duct": duct_tex, "turbine": turbine_tex, "nozzle": nozzle_tex,
            "pylon": pylon_tex, "band": band_tex, "blade": blade_tex}


# ---- geometry -----------------------------------------------------------------------------------------------------

def box(frm, to, faces, rot=None):
    """faces: one texture key for all six, or a dict side -> key. rot: (angle, origin) about the z axis."""
    if isinstance(faces, str):
        faces = {d: faces for d in ("down", "up", "north", "south", "east", "west")}
    return {"from": list(frm), "to": list(to), "faces": dict(faces), "rot": rot}


def ring(cx, cy, r, t, z0, z1, outer, inner, end):
    """An open octagonal tube of eight plates: four flat, four the flat ones turned 45 degrees."""
    s = 2 * r * TAN
    out = []
    bottom = (lambda dz: box([cx - s / 2, cy - r, z0 + dz], [cx + s / 2, cy - r + t, z1 - dz],
                             {"down": outer, "up": inner, "north": end, "south": end, "east": inner, "west": inner}))
    top = (lambda dz: box([cx - s / 2, cy + r - t, z0 + dz], [cx + s / 2, cy + r, z1 - dz],
                          {"up": outer, "down": inner, "north": end, "south": end, "east": inner, "west": inner}))
    out.append(bottom(0))
    out.append(top(0))
    out.append(box([cx - r, cy - s / 2, z0 + 0.01], [cx - r + t, cy + s / 2, z1 - 0.01],
                   {"west": outer, "east": inner, "north": end, "south": end, "up": inner, "down": inner}))
    out.append(box([cx + r - t, cy - s / 2, z0 + 0.01], [cx + r, cy + s / 2, z1 - 0.01],
                   {"east": outer, "west": inner, "north": end, "south": end, "up": inner, "down": inner}))
    for angle, dz in ((45, 0.02), (-45, 0.03)):
        for plate in (bottom(dz), top(dz)):
            plate["rot"] = (angle, [cx, cy, z0])
            out.append(plate)
    return out


def disc(cx, cy, r, z0, z1, side, end):
    """A filled octagonal drum of four slabs; the end faces are nudged apart so they never fight."""
    s = 2 * r * TAN
    faces = {"north": end, "south": end, "east": side, "west": side, "up": side, "down": side}
    out = [box([cx - r, cy - s / 2, z0], [cx + r, cy + s / 2, z1], faces),
           box([cx - s / 2, cy - r, z0 + 0.01], [cx + s / 2, cy + r, z1 - 0.01], faces)]
    for angle, dz in ((45, 0.02), (-45, 0.03)):
        out.append(box([cx - r, cy - s / 2, z0 + dz], [cx + r, cy + s / 2, z1 - dz], faces, (angle, [cx, cy, z0])))
    return out


def still_fan(cx, cy, r, z, n):
    """A still fan for the item models: eight or sixteen flat blades through the axis, 0.75 px thick."""
    out = []
    angles = (0, 45) if n == 8 else (0, 22.5, 45, -22.5)
    for a in angles:
        out.append(box([cx - r, cy - 0.75, z - 0.4], [cx + r, cy + 0.75, z + 0.4], "blade", (a, [cx, cy, z]) if a else None))
        out.append(box([cx - 0.75, cy - r, z - 0.4 - 0.02], [cx + 0.75, cy + r, z + 0.4 + 0.02], "blade", (a, [cx, cy, z]) if a else None))
    return out


def small():
    cx, cy = 8, 8.5
    shell = (ring(cx, cy, 7.5, 1.5, 13, 16, "lip", "duct", "lip") + ring(cx, cy, 7, 1, 4, 13, "nacelle", "duct", "lip")
             + ring(cx, cy, 7.3, 0.5, 7, 9, "band", "band", "band")
             + disc(cx, cy, 6, 9, 10, "duct", "turbine") + disc(cx, cy, 6.5, 4, 5, "duct", "turbine")
             + disc(cx, cy, 3.5, 0, 4.5, "nozzle", "nozzle")
             + [box([2, 0, 3], [14, 1, 13], "pylon"), box([5, 1, 4], [11, 1.6, 12], "pylon")])
    fan = still_fan(cx, cy, 6, 11.5, 8) + disc(cx, cy, 1.7, 11.5, 14.5, "nacelle", "nacelle")
    return shell, fan


def medium():
    cx, cy = 16, 17
    shell = (ring(cx, cy, 15, 1.5, 11, 16, "lip", "duct", "lip") + ring(cx, cy, 14.5, 1.5, -22, 11, "nacelle", "duct", "lip")
             + ring(cx, cy, 14.8, 1.0, -9, -7, "band", "band", "band")
             + disc(cx, cy, 13, 2, 3, "duct", "turbine") + disc(cx, cy, 13.5, -22, -20, "duct", "turbine")
             + disc(cx, cy, 7.5, -27, -22, "nozzle", "nozzle") + disc(cx, cy, 6, -32, -27, "nozzle", "nozzle")
             + [box([3, 0, -24], [29, 1.5, 8], "pylon"), box([10, 1.5, -20], [22, 2.6, 4], "pylon")])
    fan = still_fan(cx, cy, 12.5, 6, 16) + disc(cx, cy, 2.9, 6, 12, "nacelle", "nacelle")
    return shell, fan


def large():
    cx, cy = 8, 24
    shell = (ring(cx, cy, 23, 2, 10, 16, "lip", "duct", "lip") + ring(cx, cy, 22, 2, -46, 10, "nacelle", "duct", "lip")
             + ring(cx, cy, 22.5, 1.0, -18, -15, "band", "band", "band")
             + disc(cx, cy, 20, 0, 1.5, "duct", "turbine") + disc(cx, cy, 20.5, -46, -44, "duct", "turbine")
             + ring(cx, cy, 11, 1.5, -64, -46, "nozzle", "duct", "nozzle")
             + [box([-12, 0, -50], [28, 2, 8], "pylon"), box([-12, 2, -48], [-10, 3, 6], "pylon"), box([26, 2, -48], [28, 3, 6], "pylon")])
    fan = (still_fan(cx, cy, 19.5, 5, 16) + disc(cx, cy, 4.6, 5, 14, "nacelle", "nacelle")
           + still_fan(cx, cy, 9.5, -58, 8) + disc(cx, cy, 9, -52.5, -51.5, "nozzle", "nozzle"))
    return shell, fan


# name, width, height, length, xMin, the host column and row, the gui scale of the item; the same order as JetSize
SIZES = [
    ("mobile_jet_engine", 1, 1, 1, 0, (0, 0), 0.625, small),
    ("mobile_jet_engine_medium", 2, 2, 3, 0, (0, 0), 0.5, medium),
    ("mobile_jet_engine_large", 3, 3, 5, -1, (0, 1), 0.4, large),
]


def offsets(w, h, l, x_min):
    """The cells in JetSize's order: the controller first."""
    out = [(0, 0, 0)]
    for zi in range(0, -l, -1):
        for yi in range(h):
            for xi in range(x_min, x_min + w):
                if (xi, yi, zi) != (0, 0, 0):
                    out.append((xi, yi, zi))
    return out


# ---- emitting -----------------------------------------------------------------------------------------------------

def r3(v):
    return round(v + 0.0, 3)


def uv_of(side, frm, to):
    (x0, y0, z0), (x1, y1, z1) = frm, to
    if side in ("down", "up"):
        w, h = x1 - x0, z1 - z0
    elif side in ("north", "south"):
        w, h = x1 - x0, y1 - y0
    else:
        w, h = z1 - z0, y1 - y0
    return [0, 0, r3(min(16, max(0.01, w))), r3(min(16, max(0.01, h)))]


def emit(el, shift=(0, 0, 0), scale=1.0):
    frm = [r3(v * scale + s) for v, s in zip(el["from"], shift)]
    to = [r3(v * scale + s) for v, s in zip(el["to"], shift)]
    for a, b in zip(frm, to):
        assert -16 <= a <= 32 and -16 <= b <= 32, (el, frm, to)
    out = {"from": frm, "to": to,
           "faces": {side: {"texture": "#" + key, "uv": uv_of(side, frm, to)} | ({"tintindex": 0} if key == "band" else {})
                     for side, key in el["faces"].items()}}
    if el["rot"]:
        angle, origin = el["rot"]
        out["rotation"] = {"origin": [r3(v * scale + s) for v, s in zip(origin, shift)], "axis": "z", "angle": angle}
    return out


def split_z(el):
    """Pieces of an element cut at the cell boundaries along z, each with its z cell."""
    z0, z1 = el["from"][2], el["to"][2]
    pieces = []
    zi = math.floor(z0 / 16 + 1e-9)
    while True:
        lo, hi = max(z0, 16 * zi), min(z1, 16 * zi + 16)
        if hi > lo:
            piece = dict(el, **{"from": [el["from"][0], el["from"][1], lo], "to": [el["to"][0], el["to"][1], hi]})
            pieces.append((zi, piece))
        if 16 * zi + 16 >= z1:
            break
        zi += 1
    return pieces


def model(elements, extra=None):
    textures = {"particle": TEX["nacelle"]}
    textures.update({k: v for k, v in TEX.items()})
    out = {"ambientocclusion": False, "textures": textures, "elements": elements}
    if extra:
        out.update(extra)
    return out


def main():
    tex_dir = ASSETS / "textures/block"
    for name, painter in TEXTURES.items():
        png(tex_dir / f"mobile_jet_{name}.png", painter())

    # six facings (D97); a vertical engine also has a roll, the way its top points (JetSize.orientation)
    facings = ("north", "east", "south", "west", "up", "down")
    rolls = ("north", "east", "south", "west")
    total_models = 0
    for name, w, h, l, x_min, (hx, hy), gui_scale, build in SIZES:
        shell, fan = build()
        cells = offsets(w, h, l, x_min)
        index = {c: i for i, c in enumerate(cells)}
        per_cell = {c: [] for c in cells}
        for el in shell:
            for zi, piece in split_z(el):
                host = (hx, hy, zi)
                per_cell[host].append(emit(piece, (-16 * hx, -16 * hy, -16 * zi)))
        # the block models: the controller's and one per filler slice
        for cell, elements in per_cell.items():
            i = index[cell]
            file = name if i == 0 else f"{name}_part_{i}"
            write(ASSETS / "models/block" / f"{file}.json", model(elements))
            total_models += 1
        # the item model: the whole engine with a still fan, scaled into the hand, the intake toward the viewer
        xs = [v for el in shell for v in (el["from"][0], el["to"][0])]
        ys = [v for el in shell for v in (el["from"][1], el["to"][1])]
        zs = [v for el in shell for v in (el["from"][2], el["to"][2])]
        k = 16 / max(max(xs) - min(xs), max(ys) - min(ys))
        shift = (-min(xs) * k, -min(ys) * k, 8 - (min(zs) + max(zs)) / 2 * k)
        item = model([emit(el, shift, k) for el in shell + fan],
                     {"parent": "minecraft:block/block",
                      "display": {"gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [gui_scale] * 3},
                                  "ground": {"scale": [0.25 * gui_scale / 0.625] * 3}}})
        write(ASSETS / "models/item" / f"{name}.json", item)
        # blockstates
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {
            f"facing={f},roll={r}": turned(f"{MOD}:block/{name}", *orientation(f, r)) for f in facings for r in rolls}})
        if len(cells) > 1:
            variants = {}
            for i in range(1, len(cells)):
                for f in facings:
                    for r in rolls:
                        variants[f"facing={f},roll={r},slice={i}"] = turned(f"{MOD}:block/{name}_part_{i}", *orientation(f, r))
            write(ASSETS / "blockstates" / f"{name}_part.json", {"variants": variants})
        # the controller drops the engine; the fillers have no loot table (noLootTable in the block); the old small jet's
        # id is a stand-in with no loot table either (it becomes mobile_small_jet_t3), so it gets no file (audit B26)
        if name != "mobile_jet_engine":
            write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
                "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    # the small jet under its new id (MB-20k, the id list's renames): the same models; "mobile_jet_engine" stays the
    # stand-in's blockstate (it becomes the new block when set down or loaded)
    write(ASSETS / "blockstates" / "mobile_small_jet_t3.json", {"variants": {
        f"facing={f},roll={r}": turned(f"{MOD}:block/mobile_jet_engine", *orientation(f, r)) for f in facings for r in rolls}})
    write(ASSETS / "models/item" / "mobile_small_jet_t3.json", {"parent": f"{MOD}:item/mobile_jet_engine"})
    write(DATA / MOD / "loot_tables/blocks" / "mobile_small_jet_t3.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:mobile_small_jet_t3"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    # the Small Jet T4 (MB-30c, D214): STAND-IN: the T3's models, the nacelle in the control plate's light grey and the
    # nozzle in the throttle knob's teal (the T4's white composite and teal glow, DS22); the band keeps the channel's tint
    t4 = {"particle": f"{MOD}:block/mobile_control_plate", "nacelle": f"{MOD}:block/mobile_control_plate", "nozzle": f"{MOD}:block/mobile_throttle_knob"}
    write(ASSETS / "models/block" / "mobile_small_jet_t4.json", {"parent": f"{MOD}:block/mobile_jet_engine", "textures": t4})
    write(ASSETS / "models/item" / "mobile_small_jet_t4.json", {"parent": f"{MOD}:item/mobile_jet_engine", "textures": t4})
    write(ASSETS / "blockstates" / "mobile_small_jet_t4.json", {"variants": {
        f"facing={f},roll={r}": turned(f"{MOD}:block/mobile_small_jet_t4", *orientation(f, r)) for f in facings for r in rolls}})
    write(DATA / MOD / "loot_tables/blocks" / "mobile_small_jet_t4.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:mobile_small_jet_t4"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    print(f"jet engines: {len(TEXTURES)} textures, {total_models} block models, 5 item models, 7 blockstates, 5 loot tables")


if __name__ == "__main__":
    main()
