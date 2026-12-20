#!/usr/bin/env python3
"""Writes the Mobile Core's assets (owner decisions D13 and D14, the Gyro Cage with the grey / teal / gold states, and
R1 to R3): the textures, the block model, the item model, the blockstate, the loot table and the tags. Edit this
script, never the output.

The block model is twelve cage bars, 2 pixels thick, along the cube's edges (the cage face texture, open in the
middle) and a 10-pixel translucent violet heart (the heart face texture). The ring is not in the model: the client's
renderer draws it in the state's colour. The loot table copies the construct's name and tier onto the dropped item.

Also the three parts the core is crafted from (D22, D25): the Mobile Core Processor, GPS and Gyroscope, each a 16 x 16
icon from a pixel map (the Style B maps of tools/preview/part_icon_concepts.html, letter for letter) and a plain item
model. The recipes come from tools/gen_recipes.py.

  python3 tools/gen_core_assets.py
"""
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = "bsp_mobile"
ASSETS = ROOT / "src/main/resources/assets" / MOD
DATA = ROOT / "src/main/resources/data"
NAME = "mobile_core"

IRON, IRON_D, IRON_L = (0x5B, 0x62, 0x70, 255), (0x3B, 0x42, 0x50, 255), (0x8A, 0x93, 0xA3, 255)
CLEAR = (0, 0, 0, 0)
VIO, VIO_L, VIO_M, VIO_D = (0x6B, 0x4E, 0xA8), (0xB5, 0x8C, 0xFF), (0x8F, 0x6F, 0xD0), (0x4A, 0x35, 0x76)

# The part icons' palette: one letter per colour, the same letters as the mock-up page; '.' is clear.
PART_PALETTE = {
    "k": (0x1B, 0x1F, 0x27, 255), "d": (0x3B, 0x42, 0x50, 255), "i": (0x5B, 0x62, 0x70, 255), "l": (0x8A, 0x93, 0xA3, 255),
    "e": (0xD7, 0xDD, 0xE8, 255),
    "w": (0x4A, 0x35, 0x76, 255), "v": (0x6B, 0x4E, 0xA8, 255), "V": (0xB5, 0x8C, 0xFF, 255),
    "n": (0x2E, 0x4A, 0x66, 255), "m": (0x4A, 0x6B, 0x8A, 255), "M": (0x7F, 0xA3, 0xC4, 255),
    "g": (0xFF, 0xD2, 0x3A, 255), "G": (0xB8, 0x90, 0x2A, 255), "r": (0xD8, 0x32, 0x2C, 255),
    "t": (0x19, 0xD3, 0xB0, 255), "T": (0x0F, 0x8F, 0x78, 255), "u": (0x0A, 0x5C, 0x4E, 255), "a": (0xCF, 0xE8, 0xF0, 255),
    ".": CLEAR,
}
# Style B (D25): the parts drawn as objects, and the Mobile Core Lock (D28, the Padlock: an iron shackle over a Tetrium
# body with a teal keyhole). A square Tetrium chip with sixteen gold pins and a teal die on its trace
# square; a handheld GPS with a red-tipped antenna, a teal screen with a blip, two buttons and a gold key; a Magnatite
# gimbal on an iron base with a gold ball at the pivot.
PARTS = {
    "mobile_core_processor": [
        "................",
        "................",
        "....g.g.g.g.....",
        "...kkkkkkkkkk...",
        "..gkVVVVVVVVkg..",
        "...kVvvvvvvwk...",
        "..gkVvwwwwvwkg..",
        "...kVvwttwvwk...",
        "..gkVvwttwvwkg..",
        "...kVvwwwwvwk...",
        "..gkVvvvvvvwkg..",
        "...kwwwwwwwwk...",
        "...kkkkkkkkkk...",
        "....g.g.g.g.....",
        "................",
        "................"],
    "mobile_core_gps": [
        "..........r.....",
        "..........l.....",
        "..........l.....",
        "....dddddddd....",
        "....dkkkkkkd....",
        "....dkaTTTkd....",
        "....dkTttTkd....",
        "....dkTTTakd....",
        "....dkkkkkkd....",
        "....diiiiiid....",
        "....dikkikkd....",
        "....diiiiiid....",
        "....dikggkid....",
        "....diiiiiid....",
        "....dddddddd....",
        "................"],
    "mobile_core_gyroscope": [
        "................",
        "......mmmm......",
        "....mm....mm....",
        "...m...MM...m...",
        "..m...M..M...m..",
        "..m..M....M..m..",
        "..m..M....M..m..",
        "..mllMlgglMllm..",
        "..m..M.gG.M..m..",
        "..m..M....M..m..",
        "..m..M....M..m..",
        "..m...M..M...m..",
        "...m...MM...m...",
        "....mm....mm....",
        "....ddmmmmdd....",
        "....dddddddd...."],
    "mobile_core_lock": [
        "................",
        ".....llllll.....",
        "....ld....dl....",
        "....l......l....",
        "....l......l....",
        "....l......l....",
        "....l......l....",
        "...VVVVVVVVVw...",
        "...Vvvvvvvvvw...",
        "...Vvvvttvvvw...",
        "...Vvvvttvvvw...",
        "...Vvvvvtvvvw...",
        "...Vvvvvtvvvw...",
        "...Vvvvvvvvvw...",
        "...wwwwwwwwww...",
        "................"],
}


def png(path, pixels):
    """pixels: rows of (r, g, b) or (r, g, b, a) tuples; the first pixel decides which."""
    h, w = len(pixels), len(pixels[0])
    alpha = len(pixels[0][0]) == 4
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6 if alpha else 2, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def cage_face():
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            bar = x < 2 or x > 13 or y < 2 or y > 13
            if not bar:
                row.append(CLEAR)
                continue
            outer = x in (0, 15) or y in (0, 15)
            row.append(IRON_D if outer else IRON)
        rows.append(row)
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15), (1, 1), (14, 1), (1, 14), (14, 14)):
        rows[y][x] = IRON_L
    for i in (7, 8):
        rows[0][i] = rows[15][i] = rows[i][0] = rows[i][15] = IRON_L
    return rows


def heart_face():
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            d = x - y
            row.append(VIO_D if edge else VIO_L if d in (3, 4, -6) else VIO_M if d in (5, -5) else VIO)
        rows.append(row)
    return rows


def textures():
    t = ASSETS / "textures/block"
    png(t / f"{NAME}_cage.png", cage_face())
    png(t / f"{NAME}_heart.png", heart_face())


def part_pixels(rows):
    """A pixel map (16 rows of 16 letters) as rows of RGBA tuples; a wrong size or an unknown letter is an error."""
    if len(rows) != 16 or any(len(r) != 16 for r in rows):
        raise SystemExit("a part icon must be 16 rows of 16 letters")
    return [[PART_PALETTE[c] for c in row] for row in rows]


def parts():
    for name, rows in PARTS.items():
        png(ASSETS / "textures/item" / f"{name}.png", part_pixels(rows))
        write(ASSETS / "models/item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def bar(frm, to):
    """A cage bar: long faces show a strip of the cage texture, end faces a corner of it."""
    faces = {}
    for side in ("north", "south", "east", "west", "up", "down"):
        faces[side] = {"texture": "#cage", "uv": [0, 0, 16, 2]}
    size = [to[i] - frm[i] for i in range(3)]
    # the two faces across the bar's short ends
    axis = size.index(16)
    ends = {0: ("east", "west"), 1: ("up", "down"), 2: ("north", "south")}[axis]
    for side in ends:
        faces[side] = {"texture": "#cage", "uv": [0, 0, 2, 2]}
    return {"from": frm, "to": to, "faces": faces}


def models():
    elements = []
    for a in (0, 14):
        for b in (0, 14):
            elements.append(bar([0, a, b], [16, a + 2, b + 2]))   # along x
            elements.append(bar([a, 0, b], [a + 2, 16, b + 2]))   # along y
            elements.append(bar([a, b, 0], [a + 2, b + 2, 16]))   # along z
    elements.append({"from": [3, 3, 3], "to": [13, 13, 13],
                     "faces": {s: {"texture": "#heart", "uv": [3, 3, 13, 13]} for s in ("north", "south", "east", "west", "up", "down")}})
    write(ASSETS / "models/block" / f"{NAME}.json", {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:translucent",
        "textures": {"cage": f"{MOD}:block/{NAME}_cage", "heart": f"{MOD}:block/{NAME}_heart", "particle": f"{MOD}:block/{NAME}_cage"},
        "elements": elements})
    write(ASSETS / "models/item" / f"{NAME}.json", {"parent": f"{MOD}:block/{NAME}"})
    write(ASSETS / "blockstates" / f"{NAME}.json", {"variants": {"": {"model": f"{MOD}:block/{NAME}"}}})


def data():
    write(DATA / MOD / "loot_tables/blocks" / f"{NAME}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1,
        "entries": [{"type": "minecraft:item", "name": f"{MOD}:{NAME}", "functions": [
            {"function": "minecraft:copy_nbt", "source": "block_entity", "ops": [
                {"source": "Name", "target": "BlockEntityTag.Name", "op": "replace"},
                {"source": "Tier", "target": "BlockEntityTag.Tier", "op": "replace"}]}]}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write(DATA / "minecraft/tags/blocks/mineable/pickaxe.json", {"replace": False, "values": [f"{MOD}:{NAME}", f"{MOD}:mobile_helm_t1", f"{MOD}:mobile_helm", f"{MOD}:mobile_engine",
                                                                                                f"{MOD}:mobile_pontoon_t1", f"{MOD}:mobile_floater", f"{MOD}:mobile_wing_t1", f"{MOD}:mobile_wing", f"{MOD}:mobile_jet_engine",
                                                                                                f"{MOD}:mobile_jet_engine_medium", f"{MOD}:mobile_jet_engine_large", f"{MOD}:mobile_jet_engine_medium_part", f"{MOD}:mobile_jet_engine_large_part",
                                                                                                f"{MOD}:mobile_throttle_t1", f"{MOD}:mobile_throttle", f"{MOD}:mobile_channel_receiver", f"{MOD}:mobile_structural_frame",
                                                                                                f"{MOD}:mobile_fuel_tank_t1", f"{MOD}:mobile_fuel_line_t1", f"{MOD}:mobile_fuel_line", f"{MOD}:mobile_damage_control",
                                                                                                f"{MOD}:mobile_wheel", f"{MOD}:mobile_track", f"{MOD}:mobile_fuel_valve", f"{MOD}:mobile_flow_gauge",
                                                                                                f"{MOD}:mobile_air_propeller_light_t1", f"{MOD}:mobile_air_propeller_heavy_t1",
                                                                                                f"{MOD}:mobile_marine_propeller", f"{MOD}:mobile_marine_propeller_large",
                                                                                                f"{MOD}:mobile_lift_rotor", f"{MOD}:mobile_lift_rotor_part",
                                                                                                f"{MOD}:mobile_gyro", f"{MOD}:mobile_gyro_medium", f"{MOD}:mobile_gyro_medium_part",
                                                                                                f"{MOD}:mobile_gyro_large", f"{MOD}:mobile_gyro_large_part",
                                                                                                f"{MOD}:mobile_control_moment_gyro", f"{MOD}:mobile_control_moment_gyro_part",
                                                                                                f"{MOD}:mobile_jet_t3", f"{MOD}:mobile_vectoring_nozzle_t3", f"{MOD}:mobile_small_jet_t3",
                                                                                                f"{MOD}:mobile_lift_fan_t3",
                                                                                                f"{MOD}:mobile_rudder_t1", f"{MOD}:mobile_elevator_t1", f"{MOD}:mobile_aileron_t1", f"{MOD}:mobile_flap_t1", f"{MOD}:mobile_ships_rudder",  # the control surfaces (MB-40a to MB-40e)
                                                                                                *[f"{MOD}:mobile_{j}_t{t}" for j in ("rudder", "elevator", "aileron", "flap") for t in (2, 3, 4)],  # and their tiers (MB-40j)
                                                                                                f"{MOD}:mobile_rigid_cell_t2", f"{MOD}:mobile_rigid_cell_t3",  # the Rigid Cell (MB-40g)
                                                                                                f"{MOD}:mobile_pontoon_t2", f"{MOD}:mobile_pontoon_t3",  # the Pontoon T2, T3 (MB-40h)
                                                                                                f"{MOD}:mobile_wing_t2", f"{MOD}:mobile_wing_t3", f"{MOD}:mobile_wing_t4"]})  # the Wing T2 to T4 (MB-40i)
    write(DATA / "minecraft/tags/blocks/mineable/axe.json", {"replace": False, "values": [f"{MOD}:mobile_paddlewheel_small", f"{MOD}:mobile_paddlewheel_large"]})
    write(DATA / "minecraft/tags/blocks/mineable/hoe.json", {"replace": False, "values": [f"{MOD}:mobile_balloon_t1", f"{MOD}:mobile_balloon",
                                                                                              f"{MOD}:mobile_balloon_t2"]})  # the Balloon T2 (MB-40f)
    write(DATA / "minecraft/tags/blocks/needs_stone_tool.json", {"replace": False, "values": [f"{MOD}:{NAME}"]})
    # the parts' weights for the engine (MB-15a, D100), in its units (kilograms; a block of oak planks is 500)
    write(DATA / MOD / "vs_mass" / "bsp_mobile.json", [{"block": f"{MOD}:{b}", "mass": m} for b, m in MASSES.items()])
    # blocks a core never takes (R5): BSP-Core's admin blocks and Anti Totem blocks; each optional, so the tag loads without BSP-Core
    admin = ["bank_atm", "safety_deposit_box", "land_office", "vendor_post", "market_stall", "stall_display", "score_screen", "anti_totem", "admin_rack"]
    write(DATA / MOD / "tags/blocks/never_mobile.json", {"replace": False, "values": [{"id": f"bsp_core:{b}", "required": False} for b in admin]})


HELM = "mobile_helm"


def helm_pedestal_face():
    """A riveted iron face for the pedestal: 16 x 16, bars at the edges, rivets at the corners."""
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            row.append(IRON_D if edge else IRON)
        rows.append(row)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        rows[y][x] = IRON_L
    return rows


def helm_wheel_face():
    """The wheel: a Tetrium rim, four iron spokes, a teal hub; clear elsewhere (drawn flat, facing the driver)."""
    rows = [[CLEAR] * 16 for _ in range(16)]
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if 6.0 <= d <= 7.6:
                rows[y][x] = (0x6B, 0x4E, 0xA8, 255) if (x + y) % 3 else (0xB5, 0x8C, 0xFF, 255)
            elif d < 6.0 and (x in (7, 8) or y in (7, 8) or abs(x - y) <= 0 or abs(x + y - 15) <= 0):
                rows[y][x] = IRON_L if d > 2 else (0x19, 0xD3, 0xB0, 255)
    return rows


def helm():
    t = ASSETS / "textures/block"
    png(t / f"{HELM}_pedestal.png", helm_pedestal_face())
    png(t / f"{HELM}_wheel.png", helm_wheel_face())
    ped = {"texture": "#pedestal"}
    elements = [
        {"from": [2, 0, 2], "to": [14, 2, 14], "faces": {s: dict(ped) for s in ("north", "south", "east", "west", "up", "down")}},   # the base plate
        {"from": [4, 2, 4], "to": [12, 12, 12], "faces": {s: dict(ped) for s in ("north", "south", "east", "west", "up", "down")}},  # the column
        {"from": [7, 10, 1], "to": [9, 12, 8], "faces": {s: dict(ped) for s in ("north", "south", "east", "west", "up", "down")}},  # the shaft to the wheel
        # the wheel: a thin slab at the front (north), both faces the wheel texture, so it reads from either side
        {"from": [1, 4, 1], "to": [15, 18, 2], "faces": {"north": {"texture": "#wheel"}, "south": {"texture": "#wheel"}}},
    ]
    write(ASSETS / "models/block" / f"{HELM}.json", {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout",
        "textures": {"pedestal": f"{MOD}:block/{HELM}_pedestal", "wheel": f"{MOD}:block/{HELM}_wheel", "particle": f"{MOD}:block/{HELM}_pedestal"},
        "elements": elements})
    write(ASSETS / "models/item" / f"{HELM}_t1.json", {"parent": f"{MOD}:block/{HELM}"})  # the item's id is the T1 helm (MB-22h, D165)
    # facing: the wheel stands at the north side of the model; the driver faces the wheel, so the block's facing is where the driver looks
    # the T1 helm and the stand-in under its old id show the same model (MB-22h, D165); the model keeps its name
    for block_id in (f"{HELM}_t1", HELM):
        write(ASSETS / "blockstates" / f"{block_id}.json", {"variants": {
            "facing=north": {"model": f"{MOD}:block/{HELM}"},
            "facing=east": {"model": f"{MOD}:block/{HELM}", "y": 90},
            "facing=south": {"model": f"{MOD}:block/{HELM}", "y": 180},
            "facing=west": {"model": f"{MOD}:block/{HELM}", "y": 270}}})
    write(DATA / MOD / "loot_tables/blocks" / f"{HELM}_t1.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{HELM}_t1"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


# The part blocks (D52, D56): name -> (texture painter, kind). Full cubes but the wing, a bottom half-slab.
def _plate(base, dark, light, band=None, band_rows=(), corners=True):
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            c = dark if edge else base
            if band is not None and y in band_rows:
                c = band
            row.append(c)
        rows.append(row)
    if corners:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            rows[y][x] = light
    return rows


GOLD = (0xFF, 0xD2, 0x3A, 255)
TEAL = (0x19, 0xD3, 0xB0, 255)
DARK = (0x1B, 0x1F, 0x27, 255)
VIO4 = (0xB5, 0x8C, 0xFF, 255)
VIO_D4 = (0x4A, 0x35, 0x76, 255)
VIO_M4 = (0x8F, 0x6F, 0xD0, 255)


def engine_face():
    return _plate(IRON, IRON_D, IRON_L, GOLD, (6, 7, 8, 9))


SOOT = (0x2A, 0x2C, 0x30, 255)


def _disc(rows, r, colour):
    for y in range(16):
        for x in range(16):
            if (x + 0.5 - 8) ** 2 + (y + 0.5 - 8) ** 2 <= r * r:
                rows[y][x] = colour


def band_overlay():
    """The parts' band, light grey to be tinted with the channel's colour (gold for an engine on the helm)."""
    rows = [[(0xF2, 0xF2, 0xF2, 255)] * 16 for _ in range(16)]
    for x in range(16):
        rows[6][x] = rows[9][x] = (0xC8, 0xC8, 0xC8, 255)
    for x in (2, 13):
        rows[7][x] = rows[8][x] = (0xB0, 0xB0, 0xB0, 255)
    return rows


def grey(rows):
    """A texture as light greys keeping its shading, for a tint to colour."""
    out = []
    for row in rows:
        r2 = []
        for c in row:
            lum = int(0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2])
            v = 120 + lum * 135 // 255
            r2.append((v, v, v, c[3] if len(c) > 3 else 255))
        out.append(r2)
    return out


def engine_intake():
    """The end that leads (Look A of tools/preview/engine_facing_concepts.html): a dark slatted grille."""
    rows = _plate(IRON, IRON_D, IRON_L)
    for y in range(3, 13):
        for x in range(3, 13):
            rows[y][x] = DARK if y % 2 == 1 else IRON_D
    return rows


def engine_exhaust():
    """The end that blows: a sooted nozzle in a gold ring."""
    rows = _plate(IRON, IRON_D, IRON_L)
    _disc(rows, 6.5, GOLD)
    _disc(rows, 5.2, SOOT)
    _disc(rows, 3.4, DARK)
    return rows


# The weights of this mod's blocks for the engine (D100), kilograms. A jet's fillers weigh what its controller does.
MASSES = {
    "mobile_core": 3000, "mobile_helm_t1": 800, "mobile_engine": 2000, "mobile_pontoon_t1": 300, "mobile_balloon_t1": 50, "mobile_wing_t1": 150,
    "mobile_jet_engine": 1200, "mobile_jet_engine_medium": 800, "mobile_jet_engine_medium_part": 800,
    "mobile_jet_engine_large": 700, "mobile_jet_engine_large_part": 700,
    "mobile_throttle_t1": 300, "mobile_channel_receiver": 400, "mobile_structural_frame": 4000, "mobile_fuel_tank_t1": 1500, "mobile_fuel_line_t1": 200, "mobile_damage_control": 1000, "mobile_wheel": 400, "mobile_track": 800,
    "mobile_fuel_valve": 250, "mobile_flow_gauge": 250,
    "mobile_air_propeller_light_t1": 300, "mobile_air_propeller_heavy_t1": 700,
    "mobile_paddlewheel_small": 400, "mobile_paddlewheel_large": 900,
    "mobile_marine_propeller": 300, "mobile_marine_propeller_large": 800,
    "mobile_lift_rotor": 1500, "mobile_lift_rotor_part": 1500,
    "mobile_gyro": 500, "mobile_gyro_medium": 800, "mobile_gyro_medium_part": 800, "mobile_gyro_large": 1000, "mobile_gyro_large_part": 1000,
    "mobile_control_moment_gyro": 900, "mobile_control_moment_gyro_part": 900,
    "mobile_jet_t3": 600, "mobile_vectoring_nozzle_t3": 300, "mobile_lift_fan_t3": 500, "mobile_small_jet_t3": 1200,
    "mobile_balloon_t2": 50,  # the Balloon T2 weighs as the T1 (MB-40f, D360)
    "mobile_pontoon_t2": 300, "mobile_pontoon_t3": 300,  # the Pontoon T2, T3 weigh as the T1 (MB-40h, D369)
    "mobile_wing_t2": 150, "mobile_wing_t3": 150, "mobile_wing_t4": 150,  # the Wing T2 to T4 weigh as the T1 (MB-40i, D373)
}


def orientation(facing, roll="north"):
    """A facing (and a vertical engine's roll) as a blockstate's x and y turns of a model built facing north (JetSize.orientation)."""
    y_of = {"north": 0, "east": 90, "south": 180, "west": 270}
    if facing == "down":
        return 90, y_of[roll]
    if facing == "up":
        return 270, (y_of[roll] + 180) % 360
    return 0, y_of[facing]


def turned(model, x, y):
    out = {"model": model}
    if x:
        out["x"] = x
    if y:
        out["y"] = y
    return out


def floater_face():
    return _plate(IRON, IRON_D, IRON_L, TEAL, (3, 8, 12), corners=False)


def balloon_face():
    rows = _plate((0x6B, 0x4E, 0xA8, 255), VIO_D4, VIO4, None, (), corners=False)
    for y in range(16):
        for x in range(16):
            if (x + y) % 4 == 0 and 0 < x < 15 and 0 < y < 15:
                rows[y][x] = VIO_M4
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14), (2, 1), (13, 1), (1, 2), (14, 2), (2, 14), (13, 14), (1, 13), (14, 13)):
        rows[y][x] = IRON
    return rows


def wing_face():
    rows = _plate(IRON_L, IRON, (0xB9, 0xC1, 0xCF, 255), VIO4, (0, 1), corners=False)
    return rows


# part blocks whose id changed (DR19 section 4): model and texture name -> the block's id now
RENAMED = {"mobile_balloon": "mobile_balloon_t1", "mobile_wing": "mobile_wing_t1", "mobile_floater": "mobile_pontoon_t1"}

PART_BLOCKS = {
    "mobile_engine": (engine_face, "cube"),
    "mobile_floater": (floater_face, "cube"),
    "mobile_balloon": (balloon_face, "cube"),
    "mobile_wing": (wing_face, "slab"),
}


def part_blocks():
    for name, (painter, kind) in PART_BLOCKS.items():
        png(ASSETS / "textures/block" / f"{name}.png", painter())
        if name == "mobile_engine":
            # the engine faces six ways (D97): the nozzle on the north face of the model, the grille on the south
            png(ASSETS / "textures/block" / "mobile_engine_intake.png", engine_intake())
            png(ASSETS / "textures/block" / "mobile_engine_exhaust.png", engine_exhaust())
            # the band is an overlay that takes the channel's colour (MB-15b, Look A of tools/preview/controls_concepts.html)
            png(ASSETS / "textures/block" / "mobile_part_band.png", band_overlay())
            side = f"{MOD}:block/{name}"
            faces = {d: {"texture": f"#{d}", "cullface": d} for d in ("north", "south", "east", "west", "up", "down")}
            band = lambda d: {"texture": "#band", "uv": [0, 6, 16, 10], "tintindex": 0, "cullface": d}
            write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": {
                "particle": side, "north": f"{MOD}:block/mobile_engine_exhaust", "south": f"{MOD}:block/mobile_engine_intake",
                "east": side, "west": side, "up": side, "down": side, "band": f"{MOD}:block/mobile_part_band"},
                "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces},
                             {"from": [-0.01, 6, 0], "to": [16.01, 10, 16], "faces": {"east": band("east"), "west": band("west")}},
                             {"from": [0, -0.01, 6], "to": [16, 16.01, 10], "faces": {"up": band("up"), "down": band("down")}}]})
        elif name == "mobile_balloon":
            # the fabric takes the channel's colour, violet while it answers the helm (MB-15b)
            png(ASSETS / "textures/block" / f"{name}.png", grey(painter()))
            write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/leaves", "textures": {"all": f"{MOD}:block/{name}"}})
        elif kind == "cube":
            write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{name}"}})
        else:
            write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/slab", "textures": {"bottom": f"{MOD}:block/{name}", "top": f"{MOD}:block/{name}", "side": f"{MOD}:block/{name}"}})
        # a part whose id changed (DR19 section 4) keeps its model's name; the block, item and loot take the new id, and
        # the old id's stand-in shows the same model for the tick it lasts (MB-17c)
        block_id = RENAMED.get(name, name)
        if block_id != name:
            write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
        write(ASSETS / "models/item" / f"{block_id}.json", {"parent": f"{MOD}:block/{name}"})
        if name == "mobile_wing":
            # flat: the slab; upright (a fin, MB-17d): the slab stood on its edge across its leading edge, the same look
            # until the design's wing pieces arrive
            write(ASSETS / "blockstates" / f"{block_id}.json", {"variants": {
                "upright=false": {"model": f"{MOD}:block/{name}"},
                **{f"upright=true,facing={f}": {"model": f"{MOD}:block/{name}", "x": 90, "y": 90 if f in ("north", "south") else 180}
                   for f in ("north", "east", "south", "west")}}})
        elif name == "mobile_engine":
            write(ASSETS / "blockstates" / f"{name}.json", {"variants": {
                f"facing={f}": turned(f"{MOD}:block/{name}", *orientation(f)) for f in ("north", "east", "south", "west", "up", "down")}})
        else:
            write(ASSETS / "blockstates" / f"{block_id}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
        write(DATA / MOD / "loot_tables/blocks" / f"{block_id}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{block_id}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


# The Balloon T2 (MB-40f, D361): the T1's quilted face in doped silver, untinted, with two bands round its sides that take
# the channel's colour (the engine's band overlay; violet on the helm). A stand-in (D142) until DS34's Ribbed Envelope.
SILVER, SILVER_D, SILVER_L, SILVER_M = (0xC9, 0xCE, 0xD6, 255), (0x7E, 0x86, 0x94, 255), (0xEE, 0xF1, 0xF5, 255), (0xA9, 0xB0, 0xBC, 255)


def balloon_t2_face():
    rows = _plate(SILVER, SILVER_D, SILVER_L, None, (), corners=False)
    for y in range(16):
        for x in range(16):
            if (x + y) % 4 == 0 and 0 < x < 15 and 0 < y < 15:
                rows[y][x] = SILVER_M
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14), (2, 1), (13, 1), (1, 2), (14, 2), (2, 14), (13, 14), (1, 13), (14, 13)):
        rows[y][x] = IRON
    return rows


def balloon_t2():
    name = "mobile_balloon_t2"
    png(ASSETS / "textures/block" / f"{name}.png", balloon_t2_face())
    side = f"{MOD}:block/{name}"
    faces = {d: {"texture": "#all", "cullface": d} for d in ("north", "south", "east", "west", "up", "down")}
    band = lambda d: {"texture": "#band", "uv": [0, 6, 16, 10], "tintindex": 0, "cullface": d}
    sides = ("north", "south", "east", "west")
    bands = [{"from": [-0.01, lo, -0.01], "to": [16.01, lo + 3, 16.01], "faces": {d: band(d) for d in sides}} for lo in (3, 10)]
    write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": {
        "particle": side, "all": side, "band": f"{MOD}:block/mobile_part_band"},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}] + bands})
    write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
    write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
    write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


# The Pontoon T2 and T3 (MB-40h, D370): the T1's banded plate in light steel with red-oxide bands (T2) and in dark
# steel with black bands (T3); one model for both styles, as the T1, until DS35's casks and sponsons arrive.
PONTOON_TIERS = {
    "mobile_pontoon_t2": ((0xA4, 0xAC, 0xB8, 255), (0x6A, 0x72, 0x80, 255), (0xC8, 0xCE, 0xD8, 255), (0x8E, 0x3B, 0x2A, 255)),
    "mobile_pontoon_t3": ((0x3E, 0x44, 0x4E, 255), (0x24, 0x28, 0x30, 255), (0x5C, 0x64, 0x70, 255), (0x14, 0x15, 0x18, 255)),
}


def pontoon_tiers():
    for name, (base, dark, light, band) in PONTOON_TIERS.items():
        png(ASSETS / "textures/block" / f"{name}.png", _plate(base, dark, light, band, (3, 8, 12), corners=False))
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{name}"}})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


# The Wing T2 to T4 (MB-40i, D376): the T1's slab in DS36's tier skins, its leading edge's glow line amber (T2, T3) or
# teal (T4): riveted aluminium, yellow, and white with a Tetrium teal stripe. No navigation lights until the design's
# models (D375). Flat as a slab, upright (a fin) the slab stood on its edge, as the T1.
AMBER = (0xF0, 0xA8, 0x30, 255)
WING_TIERS = {
    "mobile_wing_t2": ((0xC4, 0xCA, 0xD2, 255), (0x8C, 0x94, 0xA0, 255), (0xEE, 0xF1, 0xF4, 255), AMBER, None),
    "mobile_wing_t3": ((0xE8, 0xC2, 0x2A, 255), (0xA8, 0x86, 0x10, 255), (0xF8, 0xE0, 0x70, 255), AMBER, None),
    "mobile_wing_t4": ((0xF0, 0xF2, 0xF4, 255), (0xB8, 0xBE, 0xC6, 255), (0xFF, 0xFF, 0xFF, 255), TEAL, (0x1E, 0x8F, 0x80, 255)),
}


def wing_tier_face(base, dark, light, glow, stripe):
    rows = _plate(base, dark, light, glow, (0, 1), corners=True)
    if stripe is not None:
        for x in range(1, 15):
            rows[8][x] = rows[9][x] = stripe
    else:
        for x in range(2, 15, 3):  # a row of rivets across the chord
            rows[8][x] = light
    return rows


def wing_tiers():
    for name, colours in WING_TIERS.items():
        png(ASSETS / "textures/block" / f"{name}.png", wing_tier_face(*colours))
        tex = f"{MOD}:block/{name}"
        write(ASSETS / "models/block" / f"{name}.json", {"parent": "minecraft:block/slab", "textures": {"bottom": tex, "top": tex, "side": tex}})
        write(ASSETS / "models/item" / f"{name}.json", {"parent": f"{MOD}:block/{name}"})
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {
            "upright=false": {"model": f"{MOD}:block/{name}"},
            **{f"upright=true,facing={f}": {"model": f"{MOD}:block/{name}", "x": 90, "y": 90 if f in ("north", "south") else 180}
               for f in ("north", "east", "south", "west")}}})
        write(DATA / MOD / "loot_tables/blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def main():
    textures()
    models()
    data()
    parts()
    helm()
    part_blocks()
    balloon_t2()
    pontoon_tiers()
    wing_tiers()
    print(f"{NAME}: 2 textures, block model (13 elements), item model, blockstate, loot table, 3 tags; {len(PARTS)} part icons and item models; the helm: 2 textures, model, blockstate, loot table; {len(PART_BLOCKS)} part blocks")


if __name__ == "__main__":
    main()
