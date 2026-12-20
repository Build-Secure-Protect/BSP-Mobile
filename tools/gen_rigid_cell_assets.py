#!/usr/bin/env python3
"""Writes the Rigid Cell's stand-in assets (MB-40g; D142, D367): the lattice textures, the block models (whole and
popped), the item models, the blockstates, the loot tables and the weights of the Mobile Rigid Cell (T2) and T3. Edit
this script, never the output.

Stand-ins until DS34's riveted iron lattice with one-axis braces arrives. A tile is a riveted lattice (cut out: the
gaps see through) round a gas cell set in a pixel; the cell wears the Balloon T2's silver (its texture, written by
gen_core_assets.py) with two bands that take the envelope's channel colour (tint index 0, the engine's band overlay).
Popped (below half its health), the lattice alone shows. The T2's lattice is iron, the T3's darker, in Tetrium's
blue-grey. The tile's place in its envelope (`along`, `across`, `up`, `formed`) and its `facing` do not change the
stand-in.

  python3 tools/gen_rigid_cell_assets.py
"""
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = "bsp_mobile"
ASSETS = ROOT / "src/main/resources/assets" / MOD
DATA = ROOT / "src/main/resources/data"

CELL_TEX = f"{MOD}:block/mobile_balloon_t2"
BAND_TEX = f"{MOD}:block/mobile_part_band"
# each tier: its lattice's base, dark edge and rivet colours
TIERS = {
    "mobile_rigid_cell_t2": ((0x5B, 0x62, 0x70, 255), (0x3B, 0x42, 0x50, 255), (0x9A, 0xA3, 0xB3, 255)),
    "mobile_rigid_cell_t3": ((0x45, 0x55, 0x6B, 255), (0x2A, 0x34, 0x44, 255), (0x8C, 0xA6, 0xC4, 255)),
}
# the weights for the engine (D100), kilograms (D365)
MASSES = {"mobile_rigid_cell_t2": 150, "mobile_rigid_cell_t3": 150}
CLEAR = (0, 0, 0, 0)


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def png(path, pixels):
    """pixels: rows of (r, g, b, a) tuples."""
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def lattice(base, dark, rivet):
    """A 2-pixel frame round the face and one brace across its middle (one axis), riveted; clear between."""
    rows = [[CLEAR] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            frame = x in (0, 1, 14, 15) or y in (0, 1, 14, 15)
            brace = y in (7, 8)
            if frame or brace:
                rows[y][x] = dark if x in (0, 15) or y in (0, 15) else base
    for x in (1, 5, 10, 14):
        rows[1][x] = rows[14][x] = rivet
        rows[7][x] = rivet
    for y in (1, 5, 10, 14):
        rows[y][1] = rows[y][14] = rivet
    return rows


def faces(tex, cull=True, tint=False, uv=None):
    out = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        f = {"texture": tex}
        if cull:
            f["cullface"] = d
        if tint:
            f["tintindex"] = 0
        if uv:
            f["uv"] = uv
        out[d] = f
    return out


def frame_element():
    return {"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces("#frame")}


def cell_elements():
    """The gas cell set in a pixel, with two tinted bands round its sides."""
    side = {d: {"texture": "#band", "uv": [0, 6, 16, 10], "tintindex": 0} for d in ("north", "south", "east", "west")}
    els = [{"from": [1, 1, 1], "to": [15, 15, 15], "faces": faces("#cell", cull=False)}]
    for lo in (3, 10):
        els.append({"from": [0.95, lo, 0.95], "to": [15.05, lo + 3, 15.05], "faces": side})
    return els


def tier(name, colours):
    png(ASSETS / "textures/block" / f"{name}_frame.png", lattice(*colours))
    textures = {"particle": f"{MOD}:block/{name}_frame", "frame": f"{MOD}:block/{name}_frame", "cell": CELL_TEX, "band": BAND_TEX}
    write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                                     "textures": textures, "elements": cell_elements() + [frame_element()]})
    write(ASSETS / "models/block" / f"{name}_popped.json", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                                            "textures": textures, "elements": [frame_element()]})
    write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    write(ASSETS / "blockstates" / f"{name}.json", {"variants": {
        "popped=false": {"model": f"{MOD}:block/{name}"}, "popped=true": {"model": f"{MOD}:block/{name}_popped"}}})
    write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def main():
    for name, colours in TIERS.items():
        tier(name, colours)
    # the engine reads every file in vs_mass: the rigid cells keep their own beside the others
    write(DATA / MOD / "vs_mass" / "bsp_mobile_rigid_cells.json", [{"block": f"{MOD}:{b}", "mass": m} for b, m in MASSES.items()])
    print(f"rigid cells: {len(TIERS)} tiers, a lattice texture, 2 block models, an item model, a blockstate and a loot table each; weights")


if __name__ == "__main__":
    main()
