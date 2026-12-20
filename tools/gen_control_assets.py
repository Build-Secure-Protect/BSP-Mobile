#!/usr/bin/env python3
"""Writes the control blocks' assets (MB-15b, D85, D86; Look A of tools/preview/controls_concepts.html): the Mobile
Throttle (a half-height quadrant, its handle in eleven positions, a channel plate tinted by the block's colour handler,
a lamp off, gold on HOLD, red when the lift falls short) and the Mobile Channel Receiver (an iron block with redstone
studs and a tinted plate on every face). Textures, block and item models, blockstates (the throttle's multipart) and
loot tables. Edit this script, never the output.

  python3 tools/gen_control_assets.py
"""
from gen_core_assets import png, write, MOD, ASSETS, DATA, orientation, turned, _plate, IRON, IRON_D, IRON_L, DARK, GOLD, TIER_COLOURS

TEAL = (0x19, 0xD3, 0xB0, 255)
RED = (0xD8, 0x32, 0x2C, 255)
RED_D = (0x8A, 0x1C, 0x18, 255)
FACINGS = ("north", "east", "south", "west")


def solid(c):
    return [[c] * 16 for _ in range(16)]


def throttle_top():
    rows = _plate(IRON, IRON_D, IRON_L)
    for y in range(2, 14):            # the slot, front (north, row 2) to back (row 13)
        for x in (7, 8):
            rows[y][x] = DARK
    for y in (2, 7, 13):              # tick marks: off, half, full
        rows[y][5] = rows[y][10] = IRON_L
    return rows


def plate():
    rows = solid((0xF0, 0xF0, 0xF0, 255))
    for i in range(16):
        rows[0][i] = rows[15][i] = rows[i][0] = rows[i][15] = (0xB4, 0xB4, 0xB4, 255)
    return rows


def lamp(colour, rim):
    rows = solid(colour)
    for i in range(16):
        rows[0][i] = rows[15][i] = rows[i][0] = rows[i][15] = rim
    return rows


def receiver_side():
    rows = _plate(IRON, IRON_D, IRON_L, corners=False)
    for x, y in ((1, 1), (2, 1), (1, 2), (13, 1), (14, 1), (14, 2), (1, 13), (1, 14), (2, 14), (14, 13), (13, 14), (14, 14)):
        rows[y][x] = RED
    return rows


TEXTURES = {
    "mobile_throttle_top": throttle_top, "mobile_throttle_side": lambda: _plate(IRON, IRON_D, IRON_L),
    "mobile_control_plate": plate, "mobile_throttle_handle": lambda: solid(IRON_L), "mobile_throttle_knob": lambda: solid(TEAL),
    "mobile_throttle_lamp_off": lambda: lamp(DARK, IRON_D), "mobile_throttle_lamp_hold": lambda: lamp(GOLD, (0xB8, 0x90, 0x2A, 255)),
    "mobile_throttle_lamp_short": lambda: lamp(RED, RED_D), "mobile_channel_receiver_side": receiver_side,
}


def tex(name):
    return f"{MOD}:block/{name}"


def face(texture, uv=None, tint=False, cull=None):
    f = {"texture": texture}
    if uv:
        f["uv"] = uv
    if tint:
        f["tintindex"] = 0
    if cull:
        f["cullface"] = cull
    return f


# the throttle's tiers (MB-50c, D293): the T1's model in each tier's colours (DS43, DS44): T2 olive with iron notches,
# T3 yellow and T4 white with a teal lit scale along the slot
THROTTLE_TIERS = {t: colours + (t >= 3,) for t, colours in TIER_COLOURS.items()}  # (body, edge, light, lit scale)


def throttle_tier_top(base, dark, light, lit):
    rows = _plate(base, dark, light)
    for y in range(2, 14):
        for x in (7, 8):
            rows[y][x] = DARK
    if lit:                           # the lit scale: a tick a row, longer at off, half and full
        for y in range(2, 14):
            rows[y][5] = rows[y][10] = TEAL
        for y in (2, 7, 13):
            rows[y][4] = rows[y][11] = TEAL
    else:
        for y in (2, 7, 13):
            rows[y][5] = rows[y][10] = IRON_L
    return rows


def rolled(model):
    """A propeller's blockstate (MB-30a, D203): facing six ways, and when it faces up or down its roll turns it about its front."""
    variants = {}
    for f in ("north", "east", "south", "west", "up", "down"):
        for r in ("north", "east", "south", "west"):
            variants[f"facing={f},roll={r}"] = turned(model, *orientation(f, r if f in ("up", "down") else "north"))
    return {"variants": variants}


def throttle_models():
    common = {"plate": tex("mobile_control_plate"), "handle": tex("mobile_throttle_handle"), "knob": tex("mobile_throttle_knob"),
              "off": tex("mobile_throttle_lamp_off"), "hold": tex("mobile_throttle_lamp_hold"), "short": tex("mobile_throttle_lamp_short")}
    textures = {"particle": tex("mobile_throttle_side"), "top": tex("mobile_throttle_top"), "side": tex("mobile_throttle_side")} | common
    # the body has no side walls of its own: a bank's levers drop the walls between them (MB-50a, D286), so each wall
    # is its own model, drawn on a lone lever and on a bank's outer ends
    base = [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": {
                "up": face("#top"), "down": face("#side", cull="down"), "north": face("#side", [0, 8, 16, 16], cull="north"),
                "south": face("#side", [0, 8, 16, 16], cull="south")}},
            # the channel plate on the front (north in the model)
            {"from": [2, 2, -0.25], "to": [10, 6, 0], "faces": {"north": face("#plate", [2, 2, 10, 6], tint=True),
                                                                 "up": face("#plate", [2, 0, 10, 1], tint=True),
                                                                 "east": face("#plate", [0, 2, 1, 6], tint=True),
                                                                 "west": face("#plate", [0, 2, 1, 6], tint=True)}}]
    walls = {side: [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": {side: face("#side", [0, 8, 16, 16], cull=side)}}] for side in ("west", "east")}
    # a bank's end caps (D286): a cheek a little taller than the desk on the outer side of its first (left, west in the
    # model) and last (right, east) levers, a name plate on its outside; the stand-in for DS44's caps
    caps = {"west": [{"from": [-1, 0, 1], "to": [0, 10, 15], "faces": {d: face("#side", [1, 6, 15, 16] if d in ("west", "east") else [0, 6, 1, 16])
                                                                             for d in ("north", "south", "east", "west")} | {"up": face("#side", [0, 1, 1, 15])}},
                     {"from": [-1.25, 4, 4], "to": [-1, 8, 12], "faces": {"west": face("#plate", [4, 4, 12, 8])}}],
            "east": [{"from": [16, 0, 1], "to": [17, 10, 15], "faces": {d: face("#side", [1, 6, 15, 16] if d in ("west", "east") else [0, 6, 1, 16])
                                                                              for d in ("north", "south", "east", "west")} | {"up": face("#side", [0, 1, 1, 15])}},
                     {"from": [17, 4, 4], "to": [17.25, 8, 12], "faces": {"east": face("#plate", [4, 4, 12, 8])}}]}
    handles = []
    for level in range(11):
        z = 12 - level            # back (z 12) closed, front (z 2) full
        els = [{"from": [7, 8, z], "to": [9, 12, z + 2], "faces": {d: face("#handle") for d in ("north", "south", "east", "west")}},
               {"from": [6, 12, z - 0.5], "to": [10, 14, z + 2.5], "faces": {d: face("#knob") for d in ("north", "south", "east", "west", "up", "down")}}]
        handles.append(els)
        write(ASSETS / "models/block" / f"mobile_throttle_handle_{level}.json", {"textures": textures, "elements": els})
    for state in ("off", "hold", "short"):
        write(ASSETS / "models/block" / f"mobile_throttle_lamp_{state}.json", {"textures": textures, "elements": [
            {"from": [11, 2, -0.25], "to": [14, 6, 0], "faces": {"north": face("#" + state), "up": face("#" + state, [11, 0, 14, 1])}}]})

    def body(prefix, item_id, tex_):
        """The body, walls, caps and item of one tier (prefix mobile_throttle for T1, mobile_throttle_tN above); the
        handles and lamps are shared by every tier."""
        write(ASSETS / "models/block" / f"{prefix}.json", {"parent": "minecraft:block/block", "textures": tex_, "elements": base})
        for side, els in walls.items():
            write(ASSETS / "models/block" / f"{prefix}_wall_{side}.json", {"textures": tex_, "elements": els})
        for side, els in caps.items():
            write(ASSETS / "models/block" / f"{prefix}_cap_{side}.json", {"textures": tex_, "elements": els})
        # the item: the base with the handle half open and the lamp off
        write(ASSETS / "models/block" / f"{prefix}_inventory.json", {"parent": "minecraft:block/block", "textures": tex_,
              "elements": base + walls["west"] + walls["east"] + handles[5] + [{"from": [11, 2, -0.25], "to": [14, 6, 0], "faces": {"north": face("#off")}}]})
        write(ASSETS / "models/item" / f"{item_id}.json", {"parent": f"{MOD}:block/{prefix}_inventory"})
        parts = []
        for f in FACINGS:
            x, y = orientation(f)
            parts.append({"when": {"facing": f}, "apply": turned(f"{MOD}:block/{prefix}", x, y)})
            # a bank's place across (MB-50a): walls on a lone lever and the outer ends, caps on the first and last levers
            parts.append({"when": {"facing": f, "across": "single|first"}, "apply": turned(f"{MOD}:block/{prefix}_wall_west", x, y)})
            parts.append({"when": {"facing": f, "across": "single|last"}, "apply": turned(f"{MOD}:block/{prefix}_wall_east", x, y)})
            parts.append({"when": {"facing": f, "across": "first"}, "apply": turned(f"{MOD}:block/{prefix}_cap_west", x, y)})
            parts.append({"when": {"facing": f, "across": "last"}, "apply": turned(f"{MOD}:block/{prefix}_cap_east", x, y)})
            for level in range(11):
                parts.append({"when": {"facing": f, "level": str(level)}, "apply": turned(f"{MOD}:block/mobile_throttle_handle_{level}", x, y)})
            parts.append({"when": {"facing": f, "hold": "false"}, "apply": turned(f"{MOD}:block/mobile_throttle_lamp_off", x, y)})
            parts.append({"when": {"facing": f, "hold": "true", "short": "false"}, "apply": turned(f"{MOD}:block/mobile_throttle_lamp_hold", x, y)})
            parts.append({"when": {"facing": f, "hold": "true", "short": "true"}, "apply": turned(f"{MOD}:block/mobile_throttle_lamp_short", x, y)})
        return parts

    parts = body("mobile_throttle", "mobile_throttle_t1", textures)  # MB-22h, D165: the T1's models keep their old names
    for block_id in ("mobile_throttle_t1", "mobile_throttle"):  # the T1 throttle, and the stand-in under its old id (MB-22h)
        write(ASSETS / "blockstates" / f"{block_id}.json", {"multipart": parts})
    for t, (b, d, l, lit) in THROTTLE_TIERS.items():
        png(ASSETS / "textures/block" / f"mobile_throttle_t{t}_top.png", throttle_tier_top(b, d, l, lit))
        png(ASSETS / "textures/block" / f"mobile_throttle_t{t}_side.png", _plate(b, d, l))
        tier_tex = {"particle": tex(f"mobile_throttle_t{t}_side"), "top": tex(f"mobile_throttle_t{t}_top"), "side": tex(f"mobile_throttle_t{t}_side")} | common
        write(ASSETS / "blockstates" / f"mobile_throttle_t{t}.json", {"multipart": body(f"mobile_throttle_t{t}", f"mobile_throttle_t{t}", tier_tex)})


def receiver_models():
    textures = {"particle": tex("mobile_channel_receiver_side"), "side": tex("mobile_channel_receiver_side"), "plate": tex("mobile_control_plate")}
    els = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {d: face("#side", cull=d) for d in ("north", "south", "east", "west", "up", "down")}}]
    e = 0.01
    for d, frm, to in (("north", [4, 4, -e], [12, 12, 0]), ("south", [4, 4, 16], [12, 12, 16 + e]), ("west", [-e, 4, 4], [0, 12, 12]),
                       ("east", [16, 4, 4], [16 + e, 12, 12]), ("down", [4, -e, 4], [12, 0, 12]), ("up", [4, 16, 4], [12, 16 + e, 12])):
        els.append({"from": frm, "to": to, "faces": {d: face("#plate", [4, 4, 12, 12], tint=True, cull=d)}})
    write(ASSETS / "models/block" / "mobile_channel_receiver.json", {"parent": "minecraft:block/block", "textures": textures, "elements": els})
    write(ASSETS / "models/item" / "mobile_channel_receiver.json", {"parent": f"{MOD}:block/mobile_channel_receiver"})
    write(ASSETS / "blockstates" / "mobile_channel_receiver.json", {"variants": {"": {"model": f"{MOD}:block/mobile_channel_receiver"}}})


# The Mobile Repair Wrench (MB-15f, Look A of tools/preview/repair_concepts.html): one letter a pixel.
WRENCH = ["................", "..........ll....", ".........l..l...", "........l....l..", ".........l...l..", "..........llll..",
          ".........llld...", "........lld.....", ".......lld......", "......lid.......", ".....tTd........", "....tTT.........",
          "...tTT..........", "..tTT...........", "..TT............", "................"]
WRENCH_PALETTE = {".": (0, 0, 0, 0), "d": IRON_D, "i": IRON, "l": IRON_L, "t": TEAL, "T": (0x0F, 0x8F, 0x78, 255)}


def wrench():
    png(ASSETS / "textures/item" / "mobile_repair_wrench.png", [[WRENCH_PALETTE[ch] for ch in row] for row in WRENCH])
    write(ASSETS / "models/item" / "mobile_repair_wrench.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/mobile_repair_wrench"}})


def frame_face():
    """The Structural Frame, Look A of tools/preview/reinforcement_concepts.html: a dark plate, a light lattice, rivets."""
    rows = solid(IRON_D)
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15) or abs(x - y) <= 1 or abs(x + y - 15) <= 1:
                rows[y][x] = IRON_L
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        rows[y][x] = IRON_L
    return rows


def plating_overlay():
    """Hull Plating's rim, Look A: two pixels of iron round each face, rivets at the corners, the middle clear."""
    clear = (0, 0, 0, 0)
    rows = [[clear] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if x <= 1 or y <= 1 or x >= 14 or y >= 14:
                rows[y][x] = IRON if (x + y) % 5 else IRON_D
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14), (7, 1), (8, 14), (1, 8), (14, 7)):
        rows[y][x] = IRON_L
    return rows


PLATE_ICON = ["................", "................", "..dddddddddddd..", "..dlliiiiiilld..", "..dliiiiiiiild..", "..diiiiiiiiiid..",
              "..diiiiiiiiiid..", "..diiiiiiiiiid..", "..diiiiiiiiiid..", "..diiiiiiiiiid..", "..diiiiiiiiiid..", "..dliiiiiiiild..",
              "..dlliiiiiilld..", "..dddddddddddd..", "................", "................"]


def reinforcement():
    png(ASSETS / "textures/block" / "mobile_structural_frame.png", frame_face())
    write(ASSETS / "models/block" / "mobile_structural_frame.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex("mobile_structural_frame")}})
    write(ASSETS / "models/item" / "mobile_structural_frame.json", {"parent": f"{MOD}:block/mobile_structural_frame"})
    write(ASSETS / "blockstates" / "mobile_structural_frame.json", {"variants": {"": {"model": f"{MOD}:block/mobile_structural_frame"}}})
    png(ASSETS / "textures/block" / "mobile_plating_overlay.png", plating_overlay())
    png(ASSETS / "textures/item" / "mobile_hull_plating.png", [[WRENCH_PALETTE[ch] for ch in row] for row in PLATE_ICON])
    write(ASSETS / "models/item" / "mobile_hull_plating.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/mobile_hull_plating"}})


FUEL = (0xFF, 0x8A, 0x1D, 255)
GLASS = (0x9F, 0xD3, 0xFF, 255)
HAZARD = ((0xFF, 0xD2, 0x3A, 255), (0x1B, 0x1F, 0x27, 255))


# the hoops' colour by tier (MB-60g, DS38: T2 olive, T3 yellow, T4 white); T1 keeps its dark iron
TANK_HOOPS = {1: None, 2: (0x7A, 0x84, 0x3E, 255), 3: (0xE0, 0xB8, 0x2E, 255), 4: (0xE8, 0xE6, 0xDC, 255)}


def tank_side(level, tier=1):
    """The drum's side, Look A of tools/preview/fuel_concepts.html: hoops, a hazard band, a gauge filled to level (0 to 4).
    T2 to T4 (MB-60g) paint the hoops in their tier's colour."""
    rows = solid(IRON)
    for x in range(16):
        for y in (0, 1, 14, 15):
            rows[y][x] = TANK_HOOPS[tier] or IRON_D
        for y in (4, 5):
            rows[y][x] = HAZARD[((x + y) // 2) % 2]
    for y in range(7, 14):
        for x in range(6, 10):
            rows[y][x] = DARK if x in (6, 9) else GLASS
    filled = {0: 0, 1: 1, 2: 3, 3: 4, 4: 5}[level]
    for y in range(13 - filled, 13):
        for x in (7, 8):
            rows[y][x] = FUEL
    return rows


def tank_top():
    rows = solid(IRON_D)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 2.5 < d < 4:
                rows[y][x] = GOLD
            elif d <= 2.5:
                rows[y][x] = IRON_L
    return rows


def line_tex(tier=1):
    """The line's pipe: dark iron with a stripe along it, iron at T1, the tier's colour at T2 to T4 (MB-60h)."""
    rows = solid(IRON_D)
    for x in range(16):
        rows[7][x] = rows[8][x] = TANK_HOOPS.get(tier) or IRON
    return rows


def fuel():
    for lvl in range(5):
        png(ASSETS / "textures/block" / f"mobile_fuel_tank_side_{lvl}.png", tank_side(lvl))
        write(ASSETS / "models/block" / f"mobile_fuel_tank_{lvl}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "side": tex(f"mobile_fuel_tank_side_{lvl}"), "top": tex("mobile_fuel_tank_top"), "bottom": tex("mobile_fuel_tank_top")}})
    png(ASSETS / "textures/block" / "mobile_fuel_tank_top.png", tank_top())
    # the T1 tank grows to fit (MB-17b): one placeholder look for every tile until the design's drum arrives (its level
    # comes by the state sync, not blockstate)
    write(ASSETS / "blockstates" / "mobile_fuel_tank_t1.json", {"variants": {"": {"model": f"{MOD}:block/mobile_fuel_tank_3"}}})
    write(ASSETS / "models/item" / "mobile_fuel_tank_t1.json", {"parent": f"{MOD}:block/mobile_fuel_tank_3"})
    # the tank under its old id (a stand-in that becomes the T1 tank on its first tick)
    write(ASSETS / "blockstates" / "mobile_fuel_tank.json", {"variants": {"": {"model": f"{MOD}:block/mobile_fuel_tank_3"}}})
    # the T2 to T4 tanks (MB-60g): the T1's stand-in with the hoops in the tier's colour, one look for every tile
    for t in (2, 3, 4):
        name = f"mobile_fuel_tank_t{t}"
        png(ASSETS / "textures/block" / f"{name}_side.png", tank_side(3, t))
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "side": tex(f"{name}_side"), "top": tex("mobile_fuel_tank_top"), "bottom": tex("mobile_fuel_tank_top")}})
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    png(ASSETS / "textures/block" / "mobile_fuel_line.png", line_tex())
    textures = {"particle": tex("mobile_fuel_line"), "line": tex("mobile_fuel_line"), "gold": tex("mobile_throttle_lamp_hold")}
    sides = ("north", "south", "east", "west", "up", "down")
    core = [{"from": [5, 5, 5], "to": [11, 11, 11], "faces": {d: face("#line") for d in sides}}]
    arm = [{"from": [5, 5, 0], "to": [11, 11, 5], "faces": {d: face("#line") for d in ("east", "west", "up", "down")} | {"north": face("#line", cull="north")}},
           {"from": [4.5, 4.5, 3.5], "to": [11.5, 11.5, 4.5], "faces": {d: face("#gold") for d in sides}}]
    write(ASSETS / "models/block" / "mobile_fuel_line_core.json", {"parent": "minecraft:block/block", "textures": textures, "elements": core})
    write(ASSETS / "models/block" / "mobile_fuel_line_arm.json", {"parent": "minecraft:block/block", "textures": textures, "elements": arm})
    parts = [{"apply": {"model": f"{MOD}:block/mobile_fuel_line_core"}}]
    for d in ("north", "east", "south", "west", "up", "down"):
        x, y = orientation(d)
        parts.append({"when": {d: "true"}, "apply": turned(f"{MOD}:block/mobile_fuel_line_arm", x, y)})
    for block_id in ("mobile_fuel_line_t1", "mobile_fuel_line"):  # the T1 line, and the stand-in under its old id (MB-22h)
        write(ASSETS / "blockstates" / f"{block_id}.json", {"multipart": parts})
    east = [{"from": [11, 5, 5], "to": [16, 11, 11], "faces": {d: face("#line") for d in sides}}]
    west = [{"from": [0, 5, 5], "to": [5, 11, 11], "faces": {d: face("#line") for d in sides}}]
    write(ASSETS / "models/item" / "mobile_fuel_line_t1.json", {"parent": "minecraft:block/block", "textures": textures, "elements": core + east + west})
    # the T2 to T4 lines (MB-60h): the T1's pipe with its stripe in the tier's colour, the same gold couplings
    for t in (2, 3, 4):
        name = f"mobile_fuel_line_t{t}"
        png(ASSETS / "textures/block" / f"{name}.png", line_tex(t))
        tiered = textures | {"particle": tex(name), "line": tex(name)}
        write(ASSETS / "models/block" / f"{name}_core.json", {"parent": "minecraft:block/block", "textures": tiered, "elements": core})
        write(ASSETS / "models/block" / f"{name}_arm.json", {"parent": "minecraft:block/block", "textures": tiered, "elements": arm})
        tier_parts = [{"apply": {"model": f"{MOD}:block/{name}_core"}}]
        for d in ("north", "east", "south", "west", "up", "down"):
            x, y = orientation(d)
            tier_parts.append({"when": {d: "true"}, "apply": turned(f"{MOD}:block/{name}_arm", x, y)})
        write(ASSETS / "blockstates" / f"{name}.json", {"multipart": tier_parts})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": "minecraft:block/block", "textures": tiered, "elements": core + east + west})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    # the valve and the flow gauge (MB-20a, D118): STAND-INS until the design's gate valve and dial arrive (D142): the
    # line's arms round a bigger hub in textures the mod already has, gold while the valve passes, red while it is shut
    hub = lambda key: [{"from": [4, 4, 4], "to": [12, 12, 12], "faces": {d: face(key) for d in sides}}]
    fit = textures | {"open": tex("mobile_throttle_lamp_hold"), "shut": tex("mobile_throttle_lamp_short"), "dial": tex("mobile_control_plate")}
    for name, key in (("mobile_fuel_valve_open", "#open"), ("mobile_fuel_valve_shut", "#shut"), ("mobile_flow_gauge_core", "#dial")):
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": fit, "elements": hub(key)})
    arms = [p for p in parts if "when" in p]
    write(ASSETS / "blockstates" / "mobile_fuel_valve.json", {"multipart": [
        {"when": {"open": "true", "powered": "false"}, "apply": {"model": f"{MOD}:block/mobile_fuel_valve_open"}},
        {"when": {"OR": [{"open": "false"}, {"powered": "true"}]}, "apply": {"model": f"{MOD}:block/mobile_fuel_valve_shut"}}] + arms})
    write(ASSETS / "blockstates" / "mobile_flow_gauge.json", {"multipart": [{"apply": {"model": f"{MOD}:block/mobile_flow_gauge_core"}}] + arms})
    write(ASSETS / "models/item" / "mobile_fuel_valve.json", {"parent": "minecraft:block/block", "textures": fit, "elements": hub("#open") + east + west})
    write(ASSETS / "models/item" / "mobile_flow_gauge.json", {"parent": "minecraft:block/block", "textures": fit, "elements": hub("#dial") + east + west})
    # the Air Propellers (MB-20b): STAND-INS until the design's hub, spinner and blades arrive (D142): a hub in the
    # engine's texture with the jet's turbine on its front, bigger for the Heavy; facing six ways (built facing north),
    # and a roll when facing up or down (MB-30a, D203). The T2s (MB-30a, D204): the same hubs, their sides the jet's nacelle
    for name, lo, hi, side in (("mobile_air_propeller_light_t1", 3, 13, "mobile_engine"), ("mobile_air_propeller_heavy_t1", 2, 14, "mobile_engine"),
                               ("mobile_air_propeller_light_t2", 3, 13, "mobile_jet_nacelle"), ("mobile_air_propeller_heavy_t2", 2, 14, "mobile_jet_nacelle")):
        props = {"particle": tex(side), "side": tex(side), "front": tex("mobile_jet_turbine")}
        faces = {d: face("#side") for d in ("south", "east", "west", "up", "down")} | {"north": face("#front")}
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": props,
                                                         "elements": [{"from": [lo, lo, lo], "to": [hi, hi, hi], "faces": faces}]})
        write(ASSETS / "blockstates" / f"{name}.json", rolled(f"{MOD}:block/{name}"))
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    # the Contra-rotating Air Propeller T2 (MB-30b, D210): STAND-IN: the Heavy T2's hub, the turbine on its front and back (two discs)
    name = "mobile_air_propeller_contra_t2"
    props = {"particle": tex("mobile_jet_nacelle"), "side": tex("mobile_jet_nacelle"), "front": tex("mobile_jet_turbine")}
    faces = {d: face("#side") for d in ("east", "west", "up", "down")} | {"north": face("#front"), "south": face("#front")}
    write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": props,
                                                     "elements": [{"from": [2, 2, 2], "to": [14, 14, 14], "faces": faces}]})
    write(ASSETS / "blockstates" / f"{name}.json", rolled(f"{MOD}:block/{name}"))
    write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    # the Marine Propellers (MB-20d): STAND-INS until the design's housings and blades arrive (D142): a hub in the
    # engine's texture with the jet's blade on its front (8 px for the screw, 12 px for the Large), facing six ways
    marine = {"particle": tex("mobile_engine"), "side": tex("mobile_engine"), "front": tex("mobile_jet_blade")}
    for name, lo, hi in (("mobile_marine_propeller", 4, 12), ("mobile_marine_propeller_large", 2, 14)):
        faces = {d: face("#side") for d in ("south", "east", "west", "up", "down")} | {"north": face("#front")}
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": marine,
                                                         "elements": [{"from": [lo, lo, lo], "to": [hi, hi, hi], "faces": faces}]})
        write(ASSETS / "blockstates" / f"{name}.json", rolled(f"{MOD}:block/{name}"))  # with its roll (MB-30a, D203)
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    # the Lift Rotor (MB-20e): STAND-INS until the design's gearbox, mast and blades arrive (D142): the base a full block
    # in the engine's texture, the controller's face (the way it lifts) the jet's turbine; the fillers plain
    rotor = {"particle": tex("mobile_engine"), "side": tex("mobile_engine"), "front": tex("mobile_jet_turbine")}
    full = {d: face("#side") for d in ("south", "east", "west", "up", "down")}
    write(ASSETS / "models/block" / "mobile_lift_rotor.json", {"parent": "minecraft:block/block", "textures": rotor,
                                                             "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": full | {"north": face("#front")}}]})
    write(ASSETS / "models/block" / "mobile_lift_rotor_part.json", {"parent": "minecraft:block/block", "textures": rotor,
                                                                  "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": full | {"north": face("#side")}}]})
    write(ASSETS / "blockstates" / "mobile_lift_rotor.json", {"multipart": [{"when": {"facing": d}, "apply": turned(f"{MOD}:block/mobile_lift_rotor", *orientation(d))}
                                                                           for d in ("north", "east", "south", "west", "up", "down")]})
    write(ASSETS / "blockstates" / "mobile_lift_rotor_part.json", {"multipart": [{"apply": {"model": f"{MOD}:block/mobile_lift_rotor_part"}}]})
    write(ASSETS / "models/item" / "mobile_lift_rotor.json", {"parent": f"{MOD}:block/mobile_lift_rotor"})
    # the gyros (MB-20f): STAND-INS until the design's armillary rings arrive (D142): the core's cage round its heart,
    # a full block for every cell of the cube (no turn needed: the cage looks the same every way)
    cage = {"particle": tex("mobile_core_cage"), "cage": tex("mobile_core_cage"), "heart": tex("mobile_core_heart")}
    cube = [{"from": [3, 3, 3], "to": [13, 13, 13], "faces": {d: face("#heart") for d in ("north", "south", "east", "west", "up", "down")}},
            {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {d: face("#cage") for d in ("north", "south", "east", "west", "up", "down")}}]
    write(ASSETS / "models/block" / "mobile_gyro.json", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",  # the cage is see-through (MB-22e)
                                                       "textures": cage, "elements": cube})
    for name in ("mobile_gyro", "mobile_gyro_medium", "mobile_gyro_large", "mobile_control_moment_gyro"):
        write(ASSETS / "blockstates" / f"{name}.json", {"multipart": [{"apply": {"model": f"{MOD}:block/mobile_gyro"}}]})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/mobile_gyro"})
    for name in ("mobile_gyro_medium_part", "mobile_gyro_large_part", "mobile_control_moment_gyro_part"):
        write(ASSETS / "blockstates" / f"{name}.json", {"multipart": [{"apply": {"model": f"{MOD}:block/mobile_gyro"}}]})
    # the Built Jet (MB-20h): STAND-INS until the design's Turbofan slices arrive (D142): a full block in the jet's
    # nacelle, its exhaust face (north, built facing north) the nozzle on a nozzle tile, its intake face (south) the lip on
    # an intake tile, the turbine's face showing on a turbine tile's sides; turned six ways by facing
    built = {"particle": tex("mobile_jet_nacelle"), "side": tex("mobile_jet_nacelle"), "lip": tex("mobile_jet_lip"),
             "nozzle": tex("mobile_jet_nozzle"), "turbine": tex("mobile_jet_turbine"), "duct": tex("mobile_jet_duct")}
    looks = {"intake": {"south": "#lip"}, "combustion": {}, "turbine": {d: "#turbine" for d in ("east", "west", "up", "down")}, "nozzle": {"north": "#nozzle"}}
    for stage, special in looks.items():
        faces = {d: face(special.get(d, "#side")) for d in ("north", "south", "east", "west", "up", "down")}
        write(ASSETS / "models/block" / f"mobile_jet_t3_{stage}.json", {"parent": "minecraft:block/block", "textures": built,
                                                                      "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}]})
    write(ASSETS / "blockstates" / "mobile_jet_t3.json", {"multipart": [
        {"when": {"facing": d, "stage": st}, "apply": turned(f"{MOD}:block/mobile_jet_t3_{st}", *orientation(d))}
        for d in ("north", "east", "south", "west", "up", "down") for st in looks]})
    write(ASSETS / "models/item" / "mobile_jet_t3.json", {"parent": f"{MOD}:block/mobile_jet_t3_intake"})
    # the Built Jet T4 (MB-30d, D221): STAND-INS: the T3's stage models with the control plate's light grey as the shell
    t4 = {"particle": tex("mobile_control_plate"), "side": tex("mobile_control_plate")}
    for stage in looks:
        write(ASSETS / "models/block" / f"mobile_jet_t4_{stage}.json", {"parent": f"{MOD}:block/mobile_jet_t3_{stage}", "textures": t4})
    write(ASSETS / "blockstates" / "mobile_jet_t4.json", {"multipart": [
        {"when": {"facing": d, "stage": st}, "apply": turned(f"{MOD}:block/mobile_jet_t4_{st}", *orientation(d))}
        for d in ("north", "east", "south", "west", "up", "down") for st in looks]})
    write(ASSETS / "models/item" / "mobile_jet_t4.json", {"parent": f"{MOD}:block/mobile_jet_t4_intake"})
    write(ASSETS / "models/item" / "mobile_combustion_chamber.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:block/mobile_jet_turbine"}})
    # the Vectoring Nozzle (MB-20i): a STAND-IN until the design's collar and nozzle arrive (D142): a 12 px block in the
    # jet's duct, its exhaust face (north) the nozzle, turned six ways
    vec = {"particle": tex("mobile_jet_duct"), "side": tex("mobile_jet_duct"), "nozzle": tex("mobile_jet_nozzle")}
    vfaces = {d: face("#side") for d in ("south", "east", "west", "up", "down")} | {"north": face("#nozzle")}
    write(ASSETS / "models/block" / "mobile_vectoring_nozzle_t3.json", {"parent": "minecraft:block/block", "textures": vec,
                                                                      "elements": [{"from": [2, 2, 2], "to": [14, 14, 14], "faces": vfaces}]})
    write(ASSETS / "blockstates" / "mobile_vectoring_nozzle_t3.json", {"multipart": [
        {"when": {"facing": d}, "apply": turned(f"{MOD}:block/mobile_vectoring_nozzle_t3", *orientation(d))} for d in ("north", "east", "south", "west", "up", "down")]})
    write(ASSETS / "models/item" / "mobile_vectoring_nozzle_t3.json", {"parent": f"{MOD}:block/mobile_vectoring_nozzle_t3"})
    # the Vectoring Nozzle T4 (MB-30e, D226): STAND-IN: the T3's block with the control plate's light grey sides
    write(ASSETS / "models/block" / "mobile_vectoring_nozzle_t4.json", {"parent": f"{MOD}:block/mobile_vectoring_nozzle_t3",
                                                                       "textures": {"particle": tex("mobile_control_plate"), "side": tex("mobile_control_plate")}})
    write(ASSETS / "blockstates" / "mobile_vectoring_nozzle_t4.json", {"multipart": [
        {"when": {"facing": d}, "apply": turned(f"{MOD}:block/mobile_vectoring_nozzle_t4", *orientation(d))} for d in ("north", "east", "south", "west", "up", "down")]})
    write(ASSETS / "models/item" / "mobile_vectoring_nozzle_t4.json", {"parent": f"{MOD}:block/mobile_vectoring_nozzle_t4"})
    # the Lift Fan (MB-20j): STAND-INS until the design's Armoured panel arrives (D142): full blocks in the jet's nacelle;
    # a fan tile shows the turbine on its blowing face (north, built facing north) and the lip on the other; a housing
    # plate is plain; turned six ways by facing
    fanTex = {"particle": tex("mobile_jet_nacelle"), "side": tex("mobile_jet_nacelle"), "turbine": tex("mobile_jet_turbine"), "lip": tex("mobile_jet_lip")}
    for name, faces in (("mobile_lift_fan_t3_fan", {"north": "#turbine", "south": "#lip"}), ("mobile_lift_fan_t3_plate", {})):
        f6 = {d: face(faces.get(d, "#side")) for d in ("north", "south", "east", "west", "up", "down")}
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": fanTex,
                                                         "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": f6}]})
    write(ASSETS / "blockstates" / "mobile_lift_fan_t3.json", {"multipart": [
        {"when": {"facing": d, "fan": str(fn).lower()}, "apply": turned(f"{MOD}:block/mobile_lift_fan_t3_{'fan' if fn else 'plate'}", *orientation(d))}
        for d in ("north", "east", "south", "west", "up", "down") for fn in (True, False)]})
    write(ASSETS / "models/item" / "mobile_lift_fan_t3.json", {"parent": f"{MOD}:block/mobile_lift_fan_t3_fan"})
    # the Lift Fan T4 (MB-30f, D230): STAND-INS: the T3's fan and plate with the control plate's light grey as the housing
    for piece in ("fan", "plate"):
        write(ASSETS / "models/block" / f"mobile_lift_fan_t4_{piece}.json", {"parent": f"{MOD}:block/mobile_lift_fan_t3_{piece}",
                                                                             "textures": {"particle": tex("mobile_control_plate"), "side": tex("mobile_control_plate")}})
    write(ASSETS / "blockstates" / "mobile_lift_fan_t4.json", {"multipart": [
        {"when": {"facing": d, "fan": str(fn).lower()}, "apply": turned(f"{MOD}:block/mobile_lift_fan_t4_{'fan' if fn else 'plate'}", *orientation(d))}
        for d in ("north", "east", "south", "west", "up", "down") for fn in (True, False)]})
    write(ASSETS / "models/item" / "mobile_lift_fan_t4.json", {"parent": f"{MOD}:block/mobile_lift_fan_t4_fan"})
    # the Paddlewheels (MB-20c): STAND-INS until the design's stern wheel arrives (D142): an axle hub in the wheel's
    # textures, the hub's face on the axle's ends; the paddle box a frame-textured shell; facing four ways
    wheel = {"particle": tex("mobile_wheel_hub"), "hub": tex("mobile_wheel_hub"), "tyre": tex("mobile_wheel_tyre"), "box": tex("mobile_structural_frame")}
    for name in ("mobile_paddlewheel_small", "mobile_paddlewheel_large"):
        for boxed in (False, True):
            key = "#box" if boxed else "#tyre"
            lo, hi = (2, 14) if boxed else (3, 13)
            faces = {d: face(key) for d in ("north", "south", "up", "down")} | {d: face("#hub") for d in ("east", "west")}
            write(ASSETS / "models/block" / f"{name}{'_boxed' if boxed else ''}.json", {"parent": "minecraft:block/block", "textures": wheel,
                                                                                    "elements": [{"from": [lo, lo, lo], "to": [hi, hi, hi], "faces": faces}]})
        write(ASSETS / "blockstates" / f"{name}.json", {"multipart": [
            {"when": {"facing": d, "boxed": str(b).lower()}, "apply": turned(f"{MOD}:block/{name}{'_boxed' if b else ''}", *orientation(d))}
            for d in ("north", "east", "south", "west") for b in (False, True)]})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})


def console_screen():
    """The Damage Control desk's screen, Look A of tools/preview/console_concepts.html: dark glass with a teal wire model."""
    rows = solid((0x0C, 0x14, 0x18, 255))
    for i in range(16):
        rows[0][i] = rows[15][i] = rows[i][0] = rows[i][15] = IRON_D
    for x, y in ((4, 9), (5, 8), (6, 7), (7, 6), (8, 6), (9, 6), (10, 7), (11, 8), (12, 9), (4, 10), (12, 10), (4, 11), (12, 11), (5, 12), (6, 12), (7, 12),
                 (8, 12), (9, 12), (10, 12), (11, 12), (8, 7), (8, 8), (8, 9), (8, 10), (8, 11), (10, 10), (11, 10)):
        rows[y][x] = TEAL
    rows[11][10] = (0xD8, 0x32, 0x2C, 255)
    return rows


def console():
    png(ASSETS / "textures/block" / "mobile_damage_control_screen.png", console_screen())
    textures = {"particle": tex("mobile_throttle_side"), "side": tex("mobile_throttle_side"), "screen": tex("mobile_damage_control_screen")}
    sides = ("north", "south", "east", "west")
    els = [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": {d: face("#side", [0, 8, 16, 16], cull=d) for d in sides} | {"down": face("#side", cull="down"), "up": face("#side")}},
           {"from": [1, 8, 2], "to": [15, 10, 15], "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 22.5},
            "faces": {"up": face("#screen"), "north": face("#side", [1, 6, 15, 8]), "south": face("#side", [1, 6, 15, 8]),
                      "east": face("#side", [2, 6, 15, 8]), "west": face("#side", [2, 6, 15, 8])}}]
    write(ASSETS / "models/block" / "mobile_damage_control.json", {"parent": "minecraft:block/block", "textures": textures, "elements": els})
    write(ASSETS / "models/item" / "mobile_damage_control.json", {"parent": f"{MOD}:block/mobile_damage_control"})
    write(ASSETS / "blockstates" / "mobile_damage_control.json", {"variants": {f"facing={f}": turned(f"{MOD}:block/mobile_damage_control", *orientation(f)) for f in FACINGS}})


RUBBER = (0x16, 0x18, 0x1C, 255)
TREAD = (0x2A, 0x2D, 0x33, 255)


def tyre():
    rows = solid(RUBBER)
    for y in range(16):
        for x in range(16):
            if (x + 2 * y) % 6 < 2:
                rows[y][x] = TREAD
    return rows


def hub():
    rows = solid(IRON)
    for i in range(16):
        rows[0][i] = rows[15][i] = rows[i][0] = rows[i][15] = IRON_D
    for x, y in ((7, 3), (11, 6), (10, 11), (4, 11), (3, 6)):
        rows[y][x] = rows[y][x + 1] = GOLD
    return rows


def plates():
    rows = solid(IRON_D)
    for y in range(16):
        if y % 4 == 0:
            for x in range(16):
                rows[y][x] = IRON
    return rows


def wheels():
    png(ASSETS / "textures/block" / "mobile_wheel_tyre.png", tyre())
    png(ASSETS / "textures/block" / "mobile_wheel_hub.png", hub())
    png(ASSETS / "textures/block" / "mobile_track_plates.png", plates())
    t = {"particle": tex("mobile_wheel_tyre"), "tyre": tex("mobile_wheel_tyre"), "hub": tex("mobile_wheel_hub"), "plates": tex("mobile_track_plates"),
         "iron": tex("mobile_throttle_side")}
    all6 = ("north", "south", "east", "west", "up", "down")
    # the wheel rolls north and south (its axle along x): an octagonal tyre as three boxes, the hub proud of it on both sides
    wheel = [{"from": [3, 0, 3], "to": [13, 16, 13], "faces": {d: face("#tyre") for d in all6}},
             {"from": [3, 3, 0], "to": [13, 13, 16], "faces": {d: face("#tyre") for d in all6}},
             {"from": [3, 3, 0], "to": [13, 13, 16], "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 45}, "faces": {d: face("#tyre") for d in all6}},
             {"from": [2, 4, 4], "to": [14, 12, 12], "faces": {"east": face("#hub"), "west": face("#hub"), "up": face("#iron"), "down": face("#iron"),
                                                              "north": face("#iron"), "south": face("#iron")}}]
    track = [{"from": [1, 13, 0], "to": [15, 16, 16], "faces": {d: face("#plates") for d in all6}},
             {"from": [1, 0, 0], "to": [15, 3, 16], "faces": {d: face("#plates") for d in all6}},
             {"from": [1, 3, 0], "to": [15, 13, 3], "faces": {d: face("#plates") for d in all6}},
             {"from": [1, 3, 13], "to": [15, 13, 16], "faces": {d: face("#plates") for d in all6}},
             {"from": [2, 4, 4], "to": [14, 12, 12], "faces": {"east": face("#hub"), "west": face("#hub"), "up": face("#iron"), "down": face("#iron"),
                                                              "north": face("#iron"), "south": face("#iron")}}]
    for name, els in (("mobile_wheel", wheel), ("mobile_track", track)):
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": t, "elements": els})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {f"facing={f}": turned(f"{MOD}:block/{name}", *orientation(f)) for f in FACINGS}})


def main():
    wrench()
    reinforcement()
    fuel()
    console()
    wheels()
    for name, painter in TEXTURES.items():
        png(ASSETS / "textures/block" / f"{name}.png", painter())
    throttle_models()
    receiver_models()
    for name in ("mobile_throttle_t1", "mobile_throttle_t2", "mobile_throttle_t3", "mobile_throttle_t4", "mobile_channel_receiver", "mobile_structural_frame", "mobile_fuel_tank_t1", "mobile_fuel_line_t1", "mobile_damage_control", "mobile_wheel", "mobile_track",
                 "mobile_fuel_valve", "mobile_flow_gauge", "mobile_air_propeller_light_t1", "mobile_air_propeller_heavy_t1",
                 "mobile_air_propeller_light_t2", "mobile_air_propeller_heavy_t2", "mobile_air_propeller_contra_t2",
                 "mobile_paddlewheel_small", "mobile_paddlewheel_large", "mobile_marine_propeller", "mobile_marine_propeller_large",
                 "mobile_lift_rotor", "mobile_gyro", "mobile_gyro_medium", "mobile_gyro_large", "mobile_control_moment_gyro",
                 "mobile_jet_t3", "mobile_vectoring_nozzle_t3", "mobile_lift_fan_t3", "mobile_jet_t4", "mobile_vectoring_nozzle_t4", "mobile_lift_fan_t4"):
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    # the Engineer's Wrench (MB-19a): the Repair Wrench's picture stands in until the design's spanners arrive (DS54)
    for t in range(1, 6):
        write(ASSETS / "models/item" / f"mobile_engineers_wrench_t{t}.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/mobile_repair_wrench"}})
    print(f"controls: {len(TEXTURES)} textures, the throttle T1 to T4 (base, 2 walls, 2 bank caps, 11 handles, 3 lamps, multipart) and the receiver, 2 loot tables")


if __name__ == "__main__":
    main()
