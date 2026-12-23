#!/usr/bin/env python3
"""Writes the test vehicles (docs/TESTING.md, "Test vehicles"), each in two forms:

  docs/vehicles/<name>.schem  a Sponge schematic (version 2) for WorldEdit: //schem load <name>, //paste
  docs/vehicles/<name>.nbt    a saved construct for the mod's own /mobile paste <name> (config/bsp_mobile/constructs/)

Each vehicle has a Mobile Core, a Mobile Helm facing north with the driver's place behind it (south) kept free, and
the parts its test needs, with fuel or coal aboard. Parts that join (wings, engines, jets, tanks...) are laid tile by tile
and given their places by form(), multiblocks their fillers by the functions named after them, as the game would on placing
them; VehicleGameTests pastes every vehicle and fails when the game disagrees. Coordinates are x east, y up, z south; the helm's facing is north (-z), so W drives north.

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


FLUID = "minecraft:lava"


def data(entity, *children):
    """A block entity's data: its id (for the WorldEdit schematic) and its saved fields."""
    return entity, list(children)


def fuel(tier=1, mb=None):
    """A Mobile Fuel Tank tile full of lava (MB-15h; the T2 to T4 hold more)."""
    mb = mb or {1: 8000, 2: 12000, 3: 16000, 4: 24000}[tier]
    return (f"bsp_mobile:mobile_fuel_tank_t{tier}", {}, data("bsp_mobile:mobile_fuel_tank", fluid(mb)))


def fluid(mb):
    return named(10, "Tank", compound([t_str("FluidName", FLUID), t_int("Amount", mb)]))


def tank():
    return fuel(1)


def stack(slot, item, count):
    return compound([t_byte("Slot", slot), t_str("id", item), t_byte("Count", count)])


def coal(pieces):
    """A Mobile Firebox's fuel slot."""
    return data("bsp_mobile:mobile_firebox", named(10, "Slot", compound([t_int("Size", 1), compound_list("Items", [stack(0, "minecraft:coal", pieces)])])))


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


# ---------------------------------------------------------------- the vehicles of the full in-game tests (MB-25e, D185)

NORTH, SOUTH = {"facing": "north"}, {"facing": "south"}
ORANGE = 1
ENGINE_ID = "bsp_mobile:mobile_engine"
BALLOON_T2 = "bsp_mobile:mobile_balloon_t2"


def box(b, x0, x1, y0, y1, z0, z1, what):
    for y in range(y0, y1 + 1):
        deck(b, x0, x1, y, z0, z1, what)


def mast(b, x, z, y, top, lift, height=1):
    """A fence mast from y up to top, with a column of lifting tiles on it."""
    for h in range(y, top + 1):
        b[(x, h, z)] = FENCE
    for h in range(top + 1, top + 1 + height):
        b[(x, h, z)] = lift


def line(b, tier, *cells):
    for c in cells:
        b[c] = f"bsp_mobile:mobile_fuel_line_t{tier}"


def lift_rotor(b, x, y, z, name="mobile_lift_rotor"):
    """A Lift Rotor or Coaxial lifting up, its 2 x 2 base from (x, z) north and east (LiftRotorBlock.base, roll north)."""
    props = {"facing": "up", "roll": "north"}
    b[(x, y, z)] = (f"bsp_mobile:{name}", props)
    for i, (dx, dz) in enumerate(((0, -1), (1, 0), (1, -1)), 1):
        b[(x + dx, y, z + dz)] = (f"bsp_mobile:{name}_part", {**props, "slice": str(i)})


def ducted_fan(b, x, y, z):
    """A Ducted Fan lifting up round its hub (DuctedFanBlock.SQUARE: first edge north, second east)."""
    props = {"facing": "up", "roll": "north"}
    b[(x, y, z)] = ("bsp_mobile:mobile_ducted_fan", props)
    slices = [(i, j) for i in range(-2, 3) for j in range(-2, 3) if (i, j) != (0, 0)]
    for n, (i, j) in enumerate(slices, 1):
        b[(x + j, y, z - i)] = ("bsp_mobile:mobile_ducted_fan_part", {**props, "slice": str(n)})


def ducted_marine(b, x, y, z):
    """A Ducted Marine Propeller pulling north (DuctedMarinePropellerBlock.RING: first edge up, second east)."""
    props = {"facing": "north", "roll": "north"}
    b[(x, y, z)] = ("bsp_mobile:mobile_marine_propeller_ducted", props)
    ring = [(i, j) for i in range(-1, 2) for j in range(-1, 2) if (i, j) != (0, 0)]
    for n, (i, j) in enumerate(ring, 1):
        b[(x + j, y + i, z)] = ("bsp_mobile:mobile_marine_propeller_ducted_part", {**props, "slice": str(n)})


def medium_gyro(b, x, y, z):
    """A Gyro 2x2x2 facing north from its corner (GyroBlock.cells: north, then east, then up)."""
    for n in range(8):
        at = (x + (n // 2) % 2, y + n // 4, z - n % 2)
        b[at] = ("bsp_mobile:mobile_gyro_medium", NORTH) if n == 0 else ("bsp_mobile:mobile_gyro_medium_part", {**NORTH, "slice": str(n)})


def sphere(b, x, y, z, mb):
    """A Pressure Sphere with its controller, the middle of its bottom layer, at (x, y, z) (PressureSphere.offset)."""
    for n in range(27):
        at = (x + n % 3 - 1, y + n // 9, z + (n % 9) // 3 - 1)
        if n == 4:
            b[at] = ("bsp_mobile:mobile_pressure_sphere", NORTH, data("bsp_mobile:mobile_fuel_tank", fluid(mb)))
        else:
            b[at] = ("bsp_mobile:mobile_pressure_sphere_part", {**NORTH, "slice": str(n)})


def gearbox(b, x, y, z, mode):
    """A Gearbox Coupling with its ports south, from its corner (DriveCoupling.cells: east, up, then north)."""
    for n in range(8):
        at = (x + n % 2, y + (n // 2) % 2, z - n // 4)
        name, props = ("mobile_gearbox_coupling", {}) if n == 0 else ("mobile_gearbox_coupling_part", {"slice": str(n)})
        b[at] = (f"bsp_mobile:{name}", {**SOUTH, "mode": mode, **props})


def surface(job, channel=None):
    """A T1 control surface tile, its trailing edge south; a flap on a dye channel."""
    props = {**SOUTH, "upright": "true" if job == "rudder" else "false"}
    if channel is None:
        return (f"bsp_mobile:mobile_{job}_t1", props)
    return (f"bsp_mobile:mobile_{job}_t1", props, data("bsp_mobile:mobile_control_surface", t_int("Channel", channel)))


def test_winged_jet():
    """Wings and control surfaces (D6 to D10): it takes off from its wheels, with nothing aboard that lifts but its wings."""
    b = {}
    deck(b, 3, 5, 0, 0, 10)
    for x0 in (0, 6):
        deck(b, x0, x0 + 2, 0, 3, 5, WING)
        deck(b, x0, x0 + 2, 0, 10, 10, surface("elevator"))   # at the tail
    for tip, flap in ((0, 1), (8, 6)):
        box(b, tip, tip, 0, 0, 6, 7, surface("aileron"))      # at each wing tip
        deck(b, flap, flap + 1, 0, 6, 6, surface("flap", ORANGE))
    box(b, 4, 4, 1, 3, 10, 10, surface("rudder"))
    b[(3, 1, 9)] = JET
    b[(5, 1, 9)] = JET
    b[(4, 1, 9)] = fuel(4)
    b[(4, 1, 2)] = CORE
    b[(4, 1, 5)] = HELM                                       # the driver stands at (4, 1, 6)
    b[(5, 1, 5)] = ("bsp_mobile:mobile_throttle_t1", {**SOUTH, "channel": str(ORANGE)})   # beside the helm: the flaps
    for z in (1, 5, 8):
        b[(3, -1, z)] = b[(5, -1, z)] = ("bsp_mobile:mobile_wheel", NORTH)
    return b


def test_propellers():
    """Every Air Propeller on an engine of its size (E1 to E3, E13), hovering on balloons: from the west a Light T2, a
    Heavy T1, a Contra-rotating, a Heavy T2 and a Light T1, their discs side by side off the bow."""
    b = {}
    deck(b, 0, 20, 0, 1, 2)
    deck(b, 7, 13, 0, 3, 5)
    line(b, 1, *((x, 0, 0) for x in range(21)))
    for x in (3, 8, 12, 17):
        b[(x, 0, 0)] = fuel(4)                                # in the bow's fuel line, under the engines
    for x, name, tiles in ((1, "light_t2", 1), (5, "heavy_t1", 2), (10, "contra_t2", 3), (15, "heavy_t2", 2), (19, "light_t1", 1)):
        b[(x, 1, -1)] = (f"bsp_mobile:mobile_air_propeller_{name}", {**NORTH, "roll": "north"})
        box(b, x, x, 1, 1, 0, tiles - 1, (ENGINE_ID, SOUTH))
    b[(8, 1, 4)] = CORE
    b[(10, 1, 4)] = HELM                                      # the driver stands at (10, 1, 5)
    for x, z in ((0, 2), (20, 2), (7, 0), (13, 0), (7, 5), (13, 5)):
        mast(b, x, z, 1, 3, BALLOON_T2)
    return b


def test_jet_rig():
    """The Built Jets and their nozzles, the small jets and the Lift Fans, T3 against T4 (E4 to E7), hovering on the fans.
    From the west: a small T3, a Built Jet T3 one wide, one 2 x 2 x 3 with T3 nozzles, a Built Jet T4 with a T3 nozzle (which
    does nothing for it) and a small T4."""
    b = {}
    deck(b, 0, 11, 0, 3, 7)
    deck(b, 4, 7, 0, 0, 2)
    exhaust = {"facing": "south", "roll": "north"}
    t3, t4, nozzle = ("bsp_mobile:mobile_jet_t3", exhaust), ("bsp_mobile:mobile_jet_t4", exhaust), ("bsp_mobile:mobile_vectoring_nozzle_t3", exhaust)
    b[(0, 1, 5)] = JET
    box(b, 2, 2, 1, 1, 5, 7, t3)
    box(b, 5, 6, 1, 2, 5, 7, t3)
    box(b, 5, 6, 1, 2, 8, 8, nozzle)
    box(b, 8, 8, 1, 1, 5, 7, t4)
    b[(8, 1, 8)] = nozzle
    b[(9, 1, 5)] = ("bsp_mobile:mobile_small_jet_t4", exhaust)
    line(b, 1, *((x, 0, 4) for x in range(10)))               # one line across, and one branch up to one tile of each jet
    line(b, 1, *((x, 0, 5) for x in (0, 2, 5, 8, 9)))
    line(b, 1, (5, -1, 4), (5, -1, 5))                        # down to the fans
    for x in (3, 7):
        box(b, x, x, 1, 3, 4, 4, fuel(4))
    down = {"facing": "down", "roll": "north"}
    deck(b, 5, 6, -1, 2, 3, ("bsp_mobile:mobile_lift_fan_t3", down))
    deck(b, 5, 6, -1, 6, 7, ("bsp_mobile:mobile_lift_fan_t4", down))
    b[(4, 1, 0)] = CORE
    b[(5, 1, 1)] = HELM                                       # the driver stands at (5, 1, 2)
    return b


def test_lifters():
    """A Lift Rotor, a Coaxial and a Ducted Fan, each on an engine of its size (E8)."""
    b = {}
    deck(b, 0, 10, 0, 0, 10)
    lift_rotor(b, 1, 1, 3)
    box(b, 1, 2, 1, 1, 4, 5, (ENGINE_ID, SOUTH))              # four tiles
    lift_rotor(b, 8, 1, 3, "mobile_lift_rotor_coaxial")
    box(b, 8, 9, 1, 1, 4, 6, (ENGINE_ID, SOUTH))              # six
    ducted_fan(b, 5, 1, 8)
    box(b, 5, 6, 0, 0, 7, 9, (ENGINE_ID, SOUTH))              # six, in the deck under the hub
    for x in (3, 7):
        b[(x, 1, 4)] = b[(x, 2, 4)] = fuel(4)
    line(b, 1, *((x, 1, 4) for x in (4, 5, 6)), (5, 0, 4), (5, 0, 5), (5, 0, 6))
    b[(5, 1, 0)] = CORE
    b[(5, 1, 1)] = HELM                                       # the driver stands at (5, 1, 2)
    return b


def test_boat():
    """A paddlewheel one wide and one three wide, a marine propeller, a Ducted Marine Propeller and a Ship's Rudder (E9,
    E11, E14), with room under the stern for an Azimuth Pod (E10). For water."""
    b = {}
    deck(b, 0, 6, 1, 0, 10)
    for x in (0, 6):
        for z in (0, 7):
            deck(b, x, x, 0, z, z + 2, FLOATER)               # few enough that the wheels and the screws reach the water
    wheel = ("bsp_mobile:mobile_paddlewheel_small", NORTH)
    b[(-1, 1, 5)] = wheel
    b[(0, 1, 5)] = (ENGINE_ID, SOUTH)
    deck(b, 7, 9, 1, 5, 5, wheel)
    box(b, 6, 6, 1, 1, 4, 6, (ENGINE_ID, SOUTH))
    ducted_marine(b, 3, -1, 9)
    box(b, 3, 3, 1, 1, 7, 9, (ENGINE_ID, SOUTH))
    b[(0, 0, 10)] = ("bsp_mobile:mobile_marine_propeller", {**NORTH, "roll": "north"})
    b[(0, 1, 10)] = (ENGINE_ID, SOUTH)
    box(b, 3, 3, -2, 0, 11, 11, ("bsp_mobile:mobile_ships_rudder", SOUTH))
    line(b, 1, (1, 1, 5), (3, 1, 5), (5, 1, 5), (3, 1, 6), *((1, 1, z) for z in range(6, 11)))
    b[(2, 1, 5)] = fuel(4)
    b[(4, 1, 5)] = fuel(4)
    b[(3, 2, 1)] = CORE
    b[(3, 2, 3)] = HELM                                       # the driver stands at (3, 2, 4)
    return b


def test_lopsided():
    """An airship on Rigid Cells, heavy on its east side, with a Gyro and a lever that turns it off (D11, E12)."""
    b = {}
    deck(b, 0, 6, 0, 0, 6)
    for x, z in ((0, 0), (4, 0), (0, 6), (4, 6)):
        mast(b, x, z, 1, 3, "bsp_mobile:mobile_rigid_cell_t2")
    for z in (2, 3, 4):
        b[(6, 1, z)] = "minecraft:iron_block"
    medium_gyro(b, 1, 1, 3)
    b[(1, 1, 4)] = ("minecraft:lever", {"face": "floor", "facing": "north", "powered": "false"})
    b[(3, 1, 1)] = CORE
    b[(3, 1, 4)] = HELM                                       # the driver stands at (3, 1, 5)
    for x in (2, 4):
        b[(x, 1, 5)] = fuel(1)
    b[(2, 1, 6)] = b[(5, 1, 5)] = ENGINE
    return b


def test_fuel():
    """Fuel lines of every tier, a valve and a gauge with a lamp between one tank of each tier and an engine, and a
    Pressure Sphere feeding another (F1, F3, F5)."""
    b = {}
    deck(b, 0, 8, 0, 0, 9)
    for tier in (1, 2, 3, 4):
        b[(tier, 1, 1)] = fuel(tier)
        line(b, tier, (1, 1, tier + 1))
    line(b, 4, (1, 1, 6))
    b[(1, 1, 7)] = ("bsp_mobile:mobile_fuel_valve", {"open": "true"})
    b[(1, 1, 8)] = "bsp_mobile:mobile_flow_gauge"
    b[(1, 1, 9)] = ENGINE
    b[(2, 1, 8)] = ("minecraft:comparator", {"facing": "west"})   # reads the gauge, to the lamp east of it
    b[(3, 1, 8)] = "minecraft:redstone_lamp"
    sphere(b, 4, 1, 4, 200000)
    line(b, 1, (6, 1, 4), *((7, 1, z) for z in range(4, 9)))
    b[(7, 1, 9)] = ENGINE
    b[(6, 1, 1)] = CORE
    b[(5, 1, 7)] = HELM                                       # the driver stands at (5, 1, 8)
    for x, z in ((0, 0), (8, 0), (0, 9), (8, 9)):
        mast(b, x, z, 1, 3, BALLOON_T2, 2)
    return b


def balloon_deck(w, d):
    """A deck on four T2 balloons, its core at the bow and its helm north of the middle."""
    b = {}
    deck(b, 0, w, 0, 0, d)
    b[(w // 2, 1, 0)] = CORE
    b[(w // 2, 1, 2)] = HELM                                  # the driver stands south of it
    for x, z in ((0, 0), (w, 0), (0, d), (w, d)):
        mast(b, x, z, 1, 3, BALLOON_T2)
    return b


def test_firebox():
    """One Firebox full of coal and two engines with no fuel line or tank: they run on the energy bus alone (F6 to F8)."""
    b = balloon_deck(6, 6)
    b[(3, 1, 5)] = ("bsp_mobile:mobile_firebox", SOUTH, coal(64))
    b[(1, 1, 6)] = b[(5, 1, 6)] = ENGINE
    return b


def test_boiler():
    """A four-block Boiler fed by a hopper of coal, and four single Fireboxes left empty to compare (F9)."""
    b = balloon_deck(8, 8)
    deck(b, 4, 5, 1, 5, 6, ("bsp_mobile:mobile_firebox", SOUTH))
    b[(3, 1, 6)] = ("minecraft:hopper", {"facing": "east", "enabled": "true"},
                    data("minecraft:hopper", compound_list("Items", [stack(0, "minecraft:coal", 64), stack(1, "minecraft:coal", 64)])))
    for z in (4, 6):
        for x in (1, 7):
            b[(x, 1, z)] = ("bsp_mobile:mobile_firebox", SOUTH)
    b[(1, 1, 8)] = b[(3, 1, 8)] = b[(5, 1, 8)] = b[(7, 1, 8)] = ENGINE
    return b


def test_combustor():
    """A Combustor on a tank of lava, an engine on the energy bus, and a Power Coupling with room all round it for a
    generator at its side and a battery at its front (F10, F11)."""
    b = balloon_deck(8, 8)
    b[(6, 1, 5)] = ("bsp_mobile:mobile_combustor_t2", SOUTH)
    b[(6, 1, 4)] = fuel(4)
    b[(2, 1, 5)] = ("bsp_mobile:mobile_power_coupling", SOUTH)
    b[(4, 1, 8)] = ENGINE
    return b


def test_create():
    """Create's half (F13 to F15): a Creative Motor turns a Drive Coupling that feeds the bus; a second one, OUT, turns a
    fan; a Gearbox Coupling, OUT, turns a shaft in each of its four ports. Two engines run on the bus. Needs Create."""
    b = balloon_deck(8, 8)
    shaft = lambda axis: ("create:shaft", {"axis": axis, "waterlogged": "false"})
    b[(1, 1, 3)] = ("bsp_mobile:mobile_drive_coupling", {"facing": "south", "mode": "in"})
    b[(1, 1, 4)] = shaft("z")
    b[(1, 1, 5)] = ("create:creative_motor", {"facing": "north"}, data("create:motor", t_int("ScrollValue", 256)))
    b[(7, 1, 3)] = ("bsp_mobile:mobile_drive_coupling", {"facing": "south", "mode": "out"})
    b[(7, 1, 4)] = shaft("z")
    b[(7, 1, 5)] = ("create:encased_fan", {"facing": "south"})
    gearbox(b, 4, 1, 6, "out")
    for x in (4, 5):
        for y in (1, 2):
            b[(x, y, 7)] = shaft("z")
    b[(2, 1, 8)] = b[(6, 1, 8)] = ENGINE
    return b


# ---------------------------------------------------------------- the places of tiles that join (Grown)

DIRS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def neg(a):
    return tuple(-c for c in a)


def frame(name, props):
    """(front, left, down) of a part (Grown.Tile.frame)."""
    f = DIRS[props.get("facing", "north")]
    if "lift_fan" in name:                                    # its front is its roll, its bottom the way it blows
        front = DIRS[props.get("roll", "north")]
        return front, cross(f, front), f
    return f, cross((0, 1, 0), f), (0, -1, 0)


def family(name, props):
    """The longest a box of these tiles may be (along, across, up), or None for a block that does not join."""
    n = name.split(":")[1]
    tier = int(n[-1]) if n[-3:-1] == "_t" else 1
    upright = props.get("upright") == "true"
    if n.startswith("mobile_wing_"):
        return (2 + tier, 1, 2 + tier) if upright else (2 + tier, 2 + tier, 1)
    if n.startswith(("mobile_rudder_", "mobile_elevator_", "mobile_aileron_", "mobile_flap_")):
        return (2, 1, 2 + tier) if upright else (2, 2 + tier, 1)
    if n == "mobile_ships_rudder":
        return 1, 1, 3
    if n == "mobile_engine":
        return 3, 2, 1
    if n in ("mobile_jet_t3", "mobile_jet_t4"):
        return 3 + tier, tier, tier
    if n.startswith("mobile_lift_fan_"):
        return 2 + tier, 2 + tier, 2
    if n.startswith("mobile_paddlewheel_"):
        return 1, 3, 1
    if n.startswith(("mobile_fuel_tank_", "mobile_balloon_", "mobile_pontoon_")):
        return (2 + tier,) * 3
    if n == "mobile_firebox":
        return 2, 2, 3
    if n.startswith("mobile_combustor_"):
        return 1, 5, 1
    if n.startswith("mobile_rigid_cell_"):
        return 1, 1, 1                                        # laid one by one here
    return None


def place(index, size):
    return "single" if size == 1 else "first" if index == 0 else "last" if index == size - 1 else "middle"


def stage(from_intake, length):
    """A Built Jet tile's stage (BuiltJetBlock.stage)."""
    if from_intake == 0 or length < 2:
        return "intake"
    if length <= 3:
        return "turbine" if from_intake == length - 1 else "combustion"
    return "nozzle" if from_intake == length - 1 else "turbine" if from_intake == length - 2 else "combustion"


def spot_props(name, props, spot):
    """The state a tile takes for its place: spot is ((index, size) along, across, up)."""
    n = name.split(":")[1]
    along, across, up = (place(*s) for s in spot)
    if n.startswith(("mobile_wing_", "mobile_rudder_", "mobile_elevator_", "mobile_aileron_", "mobile_flap_")):
        return {"along": up if props.get("upright") == "true" else across, "across": along}   # the span or hinge line, then the chord
    if n == "mobile_ships_rudder":
        return {"up": up}
    if n == "mobile_engine":
        return {"along": along, "across": across, "bay": "hatch" if spot[0][0] % 2 == 0 else "louvre"}
    if n.startswith("mobile_paddlewheel_"):
        return {"along": across}
    if n.startswith("mobile_combustor_"):
        return {"across": across}
    out = {"along": along, "across": across, "up": up}
    if n.startswith("mobile_jet_t"):
        out["stage"] = stage(spot[0][1] - 1 - spot[0][0], spot[0][1])
    if n.startswith("mobile_lift_fan_"):
        (a, na), (c, nc) = spot[0], spot[1]
        s, longest = min(na, nc), max(na, nc)
        li, si = (a, c) if na >= nc else (c, a)
        u, v = li % s + 0.5 - s / 2, si + 0.5 - s / 2
        out["fan"] = "true" if li // s < longest // s and u * u + v * v <= s * s / 4 else "false"
    if n.startswith("mobile_fuel_tank_"):
        out["window"] = "true" if spot[0][0] == 0 and spot[1][0] == (spot[1][1] - 1) // 2 else "false"
    return out


def form(blocks):
    """Gives every tile that joins its place. Tiles that touch must make one whole box within their family's limits."""
    out, seen = dict(blocks), set()
    for start, block in blocks.items():
        name, props = state_of(block)
        limits = family(name, props)
        if limits is None or start in seen:
            continue
        cells, queue = {start}, [start]
        while queue:
            p = queue.pop()
            for d in DIRS.values():
                q = tuple(a + c for a, c in zip(p, d))
                if q not in cells and q in blocks and state_of(blocks[q]) == (name, props):
                    cells.add(q)
                    queue.append(q)
        seen |= cells
        lo, hi = [min(c[i] for c in cells) for i in range(3)], [max(c[i] for c in cells) for i in range(3)]
        size = [h - l + 1 for l, h in zip(lo, hi)]
        ways = frame(name, props)
        sizes = [next(size[i] for i in range(3) if w[i]) for w in ways]
        whole = len(cells) == size[0] * size[1] * size[2] and all(s <= m for s, m in zip(sizes, limits))
        if "fuel_tank" in name:
            whole &= size[0] == size[2]
        if not whole:
            raise SystemExit(f"{name} at {start}: its {len(cells)} tiles do not make one box within {limits}")
        for c in cells:
            # how far from the box's face each way looks at
            spot = [next(((hi[i] - c[i]) if w[i] > 0 else (c[i] - lo[i])) for i in range(3) if w[i]) for w in ways]
            placed = {**props, **spot_props(name, props, list(zip(spot, sizes))), "formed": "true"}
            out[c] = (name, placed, *blocks[c][2:]) if isinstance(blocks[c], tuple) else (name, placed)
    return out


# what a fuel line joins (FuelLineBlock.joins): lines, the valve and the gauge, tanks, the Pressure Sphere, engines and jets
JOINS = ("mobile_fuel_line_", "mobile_fuel_valve", "mobile_flow_gauge", "mobile_fuel_tank_", "mobile_pressure_sphere", "mobile_engine",
         "mobile_jet_engine", "mobile_small_jet_")


def joins(block):
    return block is not None and state_of(block)[0].split(":")[1].startswith(JOINS)


def connect_lines(blocks):
    """Gives every fuel line, valve and gauge its six sides as the game would on placing it, since a schematic is pasted as written."""
    out = dict(blocks)
    for (x, y, z), block in blocks.items():
        name, props = state_of(block)
        if not name.startswith(("bsp_mobile:mobile_fuel_line_", "bsp_mobile:mobile_fuel_valve", "bsp_mobile:mobile_flow_gauge")):
            continue
        sides = {side: "true" if joins(blocks.get((x + dx, y + dy, z + dz))) else "false" for side, (dx, dy, dz) in DIRS.items()}
        out[(x, y, z)] = (name, {**props, **sides})
    return out


def connect_fences(blocks):
    """Gives every fence its four sides: it joins fences and whole blocks beside it."""
    out = dict(blocks)
    whole = (FENCE, PLANKS, ENGINE_ID, "minecraft:iron_block", "bsp_mobile:mobile_fuel_tank_t1")
    for (x, y, z), block in blocks.items():
        if block != FENCE:
            continue
        beside = {side: blocks.get((x + DIRS[side][0], y, z + DIRS[side][2])) for side in ("north", "east", "south", "west")}
        out[(x, y, z)] = (FENCE, {side: "true" if other is not None and state_of(other)[0] in whole else "false" for side, other in beside.items()})
    return out


VEHICLES = {v.__name__: v for v in (test_raft, test_airship, test_jet, test_car, test_winged_jet, test_propellers, test_jet_rig, test_lifters,
                                    test_boat, test_lopsided, test_fuel, test_firebox, test_boiler, test_combustor, test_create)}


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


def t_byte(name, v):
    return named(1, name, struct.pack(">b", v))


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
    """The block entity's (id, saved fields) for a block entry, or None."""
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
            children.append(named(10, "nbt", compound([t_str("id", extra[0])] + extra[1])))
        entries.append(compound(children))
    root = compound([
        int_list("size", [w, h, d]),
        compound_list("palette", palette),
        compound_list("blocks", entries),
        compound_list("entities", []),
        t_int("MobileBlocks", len(entries)),
        t_int("DataVersion", DATA_VERSION),
    ])
    return gzip.compress(named(10, "", root), mtime=0)   # the same bytes every run


def sponge_schematic(blocks):
    """Sponge schematic version 2 (WorldEdit 7.2): block data as varints in x, then z, then y order, and the block entities."""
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
    entities = [compound([int_array("Pos", list(pos)), t_str("Id", nbt_of(b)[0])] + nbt_of(b)[1]) for pos, b in sorted(blocks.items()) if nbt_of(b)]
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
        compound_list("BlockEntities", entities),
    ])
    return gzip.compress(named(10, "Schematic", root), mtime=0)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, build in VEHICLES.items():
        blocks = connect_fences(connect_lines(form(build())))
        (OUT / f"{name}.schem").write_bytes(sponge_schematic(blocks))
        (OUT / f"{name}.nbt").write_bytes(structure_nbt(blocks))
        kinds = {}
        for v in blocks.values():
            kinds[state_of(v)[0].split(":")[1]] = kinds.get(state_of(v)[0].split(":")[1], 0) + 1
        print(f"{name}: {len(blocks)} blocks, {', '.join(f'{n} {k}' for k, n in sorted(kinds.items()))}")


if __name__ == "__main__":
    main()
