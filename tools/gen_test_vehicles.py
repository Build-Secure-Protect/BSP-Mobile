#!/usr/bin/env python3
"""Writes the three test vehicles (docs/TESTING.md, "Test vehicles"), each in two forms:

  docs/vehicles/<name>.schem  a Sponge schematic (version 2) for WorldEdit: //schem load <name>, //paste
  docs/vehicles/<name>.nbt    a saved construct for the mod's own /mobile paste <name> (config/bsp_mobile/constructs/)

Each vehicle has a Mobile Core, a Mobile Helm facing north with the driver's place behind it (south) kept free, and
the parts its test needs. Coordinates are x east, y up, z south; the helm's facing is north (-z), so W drives north.

  python3 tools/gen_test_vehicles.py
"""
import gzip
import struct
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "docs/vehicles"
DATA_VERSION = 3465  # Minecraft 1.20.1

PLANKS = "minecraft:oak_planks"
FENCE = "minecraft:oak_fence"
CORE = "bsp_mobile:mobile_core"
HELM = ("bsp_mobile:mobile_helm_t1", {"facing": "north"})
ENGINE = ("bsp_mobile:mobile_engine", {"facing": "south"})   # blows south, pushes north (D97)
FLOATER = "bsp_mobile:mobile_pontoon_t1"
BALLOON = "bsp_mobile:mobile_balloon_t1"
WING = "bsp_mobile:mobile_wing_t1"
JET = ("bsp_mobile:mobile_small_jet_t3", {"facing": "south", "roll": "north"})   # the exhaust south: pushes north, the way it flies
LIFT_JET = ("bsp_mobile:mobile_small_jet_t3", {"facing": "down", "roll": "north"})  # blows down: lifts (MB-15a)
LINE = "bsp_mobile:mobile_fuel_line_t1"


def tank():
    """A Mobile Fuel Tank full of lava (MB-15h): filled in the structure file; empty in the WorldEdit schematic."""
    return ("bsp_mobile:mobile_fuel_tank_t1", {}, [named(10, "Tank", compound([t_str("FluidName", "minecraft:lava"), t_int("Amount", 8000)]))])


def deck(blocks, x0, x1, y, z0, z1, what=PLANKS):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            blocks[(x, y, z)] = what


def test_raft():
    """Driving and floating (MB-4): a 7 x 5 deck on four floaters, two engines at the stern. 43 blocks, no lift."""
    b = {}
    for x, z in ((0, 0), (6, 0), (0, 4), (6, 4)):
        b[(x, 0, z)] = FLOATER
    deck(b, 0, 6, 1, 0, 4)
    b[(3, 2, 1)] = CORE
    b[(3, 2, 3)] = HELM          # the driver stands at (3, 2, 4), the deck's south edge, looking north
    b[(0, 2, 4)] = ENGINE
    b[(6, 2, 4)] = ENGINE
    b[(1, 2, 4)] = tank()        # each engine touches a tank (MB-15h)
    b[(5, 2, 4)] = tank()
    return b


def test_airship():
    """Balloons (MB-7, MB-15a): a 5 x 5 deck, four balloons on fence masts at the corners (so the lift stands round the
    centre of mass and can be balanced), two engines at the stern. 41 blocks."""
    b = {}
    deck(b, 0, 4, 0, 0, 4)
    b[(2, 1, 1)] = CORE
    b[(2, 1, 3)] = HELM          # the driver stands at (2, 1, 4)
    b[(1, 1, 4)] = ENGINE
    b[(3, 1, 4)] = ENGINE
    b[(1, 1, 3)] = tank()        # each engine touches a tank (MB-15h)
    b[(3, 1, 3)] = tank()
    for x, z in ((0, 0), (4, 0), (0, 4), (4, 4)):
        b[(x, 1, z)] = FENCE
        b[(x, 2, z)] = FENCE
        b[(x, 3, z)] = BALLOON
    return b


def test_jet():
    """Jets and wings (MB-7, MB-15a): a 3 x 7 deck, two jet engines at the stern pushing north, two lift jets under the
    middle of the deck blowing down (one fore, one aft, so the lift balances), two wings each side. 31 blocks."""
    b = {}
    deck(b, 1, 3, 0, 0, 6)
    b[(2, 1, 1)] = CORE
    b[(2, 1, 4)] = HELM          # the driver stands at (2, 1, 5)
    b[(1, 1, 6)] = JET
    b[(3, 1, 6)] = JET
    b[(2, -1, 1)] = LIFT_JET
    b[(2, -1, 5)] = LIFT_JET
    b[(2, 1, 6)] = tank()        # between the stern jets (MB-15h)
    b[(2, -1, 3)] = tank()       # under the deck, joined to the lift jets by lines
    b[(2, -1, 2)] = LINE         # its sides joined in connect_lines
    b[(2, -1, 4)] = LINE
    for z in (2, 3):
        b[(0, 0, z)] = WING
        b[(4, 0, z)] = WING
    return b


def test_car():
    """Wheels (MB-15j): a 5 x 5 deck on four wheels at the corners rolling north, the front pair steering. 29 blocks, no fuel needed."""
    b = {}
    deck(b, 0, 4, 1, 0, 4)
    for x, z in ((0, 0), (4, 0), (0, 4), (4, 4)):
        b[(x, 0, z)] = ("bsp_mobile:mobile_wheel", {"facing": "north"})
    b[(2, 2, 1)] = CORE
    b[(2, 2, 3)] = HELM          # the driver stands at (2, 2, 4)
    return b


# what a fuel line joins (FuelLineBlock.joins): lines, tanks, engines and jets
JOINS = (LINE, "bsp_mobile:mobile_fuel_tank_t1", "bsp_mobile:mobile_engine", "bsp_mobile:mobile_jet_engine", "bsp_mobile:mobile_small_jet_t3",
         "bsp_mobile:mobile_jet_engine_medium", "bsp_mobile:mobile_jet_engine_large",
         "bsp_mobile:mobile_jet_engine_medium_part", "bsp_mobile:mobile_jet_engine_large_part")
SIDES = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def connect_lines(blocks):
    """Gives every fuel line its six sides as the game would on placing it, since a schematic is pasted as written."""
    out = dict(blocks)
    for (x, y, z), block in blocks.items():
        if state_of(block)[0] != LINE:
            continue
        props = {}
        for side, (dx, dy, dz) in SIDES.items():
            other = blocks.get((x + dx, y + dy, z + dz))
            props[side] = "true" if other is not None and state_of(other)[0] in JOINS else "false"
        out[(x, y, z)] = (LINE, props)
    return out


VEHICLES = {"test_raft": test_raft, "test_airship": test_airship, "test_jet": test_jet, "test_car": test_car}


# ---------------------------------------------------------------- NBT

def tag_string(s):
    e = s.encode("utf-8")
    return struct.pack(">H", len(e)) + e


def named(tag_type, name, payload):
    return bytes([tag_type]) + tag_string(name) + payload


def compound(children):
    return b"".join(children) + b"\x00"


def t_int(name, v):
    return named(3, name, struct.pack(">i", v))


def t_short(name, v):
    return named(2, name, struct.pack(">h", v))


def t_str(name, s):
    return named(8, name, tag_string(s))


def int_list(name, values):
    return named(9, name, bytes([3]) + struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values))


def compound_list(name, items):
    return named(9, name, bytes([10]) + struct.pack(">i", len(items)) + b"".join(items))


def int_array(name, values):
    return named(11, name, struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values))


def byte_array(name, data):
    return named(7, name, struct.pack(">i", len(data)) + bytes(data))


def varint(v):
    out = []
    while True:
        if v < 0x80:
            out.append(v)
            return out
        out.append((v & 0x7F) | 0x80)
        v >>= 7


def state_of(block):
    """(name, properties dict) for a block entry (a third item, the block entity's data, is left out here)."""
    if isinstance(block, tuple):
        return block[0], block[1]
    return block, {}


def nbt_of(block):
    """The block entity's data children for a block entry, or None."""
    return block[2] if isinstance(block, tuple) and len(block) > 2 else None


def normalise(blocks):
    xs = [p[0] for p in blocks]; ys = [p[1] for p in blocks]; zs = [p[2] for p in blocks]
    ox, oy, oz = min(xs), min(ys), min(zs)
    shifted = {(x - ox, y - oy, z - oz): v for (x, y, z), v in blocks.items()}
    return shifted, (max(xs) - ox + 1, max(ys) - oy + 1, max(zs) - oz + 1)


def structure_nbt(blocks):
    """Vanilla structure template, the form the mod saves and pastes (Blueprints)."""
    blocks, (w, h, d) = normalise(blocks)
    palette, index = [], {}
    entries = []
    for pos in sorted(blocks):
        name, props = state_of(blocks[pos])
        key = (name, tuple(sorted(props.items())))
        if key not in index:
            index[key] = len(palette)
            children = [t_str("Name", name)]
            if props:
                children.append(named(10, "Properties", compound([t_str(k, v) for k, v in sorted(props.items())])))
            palette.append(compound(children))
        extra = nbt_of(blocks[pos])
        children = [int_list("pos", list(pos)), t_int("state", index[key])]
        if extra is not None:
            children.append(named(10, "nbt", compound(extra)))
        entries.append(compound(children))
    root = compound([
        int_list("size", [w, h, d]),
        compound_list("palette", palette),
        compound_list("blocks", entries),
        compound_list("entities", []),
        t_int("MobileBlocks", len(entries)),
        t_int("DataVersion", DATA_VERSION),
    ])
    return gzip.compress(named(10, "", root))


def sponge_schematic(blocks):
    """Sponge schematic version 2 (WorldEdit 7.2): block data as varints in x, then z, then y order."""
    blocks, (w, h, d) = normalise(blocks)
    palette = {"minecraft:air": 0}
    data = []
    for y in range(h):
        for z in range(d):
            for x in range(w):
                block = blocks.get((x, y, z))
                if block is None:
                    data += varint(0)
                    continue
                name, props = state_of(block)
                key = name + ("[" + ",".join(f"{k}={v}" for k, v in sorted(props.items())) + "]" if props else "")
                if key not in palette:
                    palette[key] = len(palette)
                data += varint(palette[key])
    root = compound([
        t_int("Version", 2),
        t_int("DataVersion", DATA_VERSION),
        t_short("Width", w),
        t_short("Height", h),
        t_short("Length", d),
        int_array("Offset", [0, 0, 0]),
        t_int("PaletteMax", len(palette)),
        named(10, "Palette", compound([t_int(k, v) for k, v in palette.items()])),
        byte_array("BlockData", data),
    ])
    return gzip.compress(named(10, "Schematic", root))


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, build in VEHICLES.items():
        blocks = connect_lines(build())
        (OUT / f"{name}.schem").write_bytes(sponge_schematic(blocks))
        (OUT / f"{name}.nbt").write_bytes(structure_nbt(blocks))
        kinds = {}
        for v in blocks.values():
            kinds[state_of(v)[0].split(":")[1]] = kinds.get(state_of(v)[0].split(":")[1], 0) + 1
        print(f"{name}: {len(blocks)} blocks, {', '.join(f'{n} {k}' for k, n in sorted(kinds.items()))}")


if __name__ == "__main__":
    main()
