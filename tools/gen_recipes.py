#!/usr/bin/env python3
"""Writes the crafting recipes (owner decisions D22, D24 and D27): the three parts the Mobile Core is made of, each a shaped
recipe in the crafting table, the core itself from the three parts, and the Mobile Core Lock. Edit this script, never the output.

The BSP metals come from BSP-Core (bsp_core:tetrium_ingot, bsp_core:magnatite_ingot; BSP-Core is a required mod, so
the recipes always load). Everything else is vanilla.

  python3 tools/gen_recipes.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = "bsp_mobile"
RECIPES = ROOT / "src/main/resources/data" / MOD / "recipes"

TETRIUM = "bsp_core:tetrium_ingot"
MAGNATITE = "bsp_core:magnatite_ingot"

# name -> (pattern of three rows, key letter -> item id)
RECIPES_SHAPED = {
    # 4 Tetrium Ingots at the corners, 4 Redstone at the edges, a Diamond in the middle
    "mobile_core_processor": (["TRT", "RDR", "TRT"], {"T": TETRIUM, "R": "minecraft:redstone", "D": "minecraft:diamond"}),
    # a Compass in the middle, 4 Tetrium Ingots at the edges, 4 Glass Panes at the corners
    "mobile_core_gps": (["GTG", "TCT", "GTG"], {"G": "minecraft:glass_pane", "T": TETRIUM, "C": "minecraft:compass"}),
    # 4 Magnatite Ingots at the edges, 4 Iron Bars at the corners, a Gold Ingot in the middle
    "mobile_core_gyroscope": (["BMB", "MGM", "BMB"], {"B": "minecraft:iron_bars", "M": MAGNATITE, "G": "minecraft:gold_ingot"}),
    # the Mobile Core Lock (D27): 4 Tetrium Ingots at the edges, 4 Iron Ingots at the corners, a Magnatite Ingot in the middle
    "mobile_core_lock": (["ITI", "TMT", "ITI"], {"I": "minecraft:iron_ingot", "T": TETRIUM, "M": MAGNATITE}),
    # the Mobile Helm (D43): Iron Ingots round a Compass, a Tetrium Ingot on top
    "mobile_helm_t1": (["ITI", "ICI", "III"], {"I": "minecraft:iron_ingot", "T": TETRIUM, "C": "minecraft:compass"}),
    # the parts (D57)
    "mobile_engine": (["IMI", "IRI", "III"], {"I": "minecraft:iron_ingot", "M": MAGNATITE, "R": "minecraft:redstone_block"}),
    "mobile_pontoon_t1": (["III", "WBW", "III"], {"I": "minecraft:iron_ingot", "W": "minecraft:white_wool", "B": "minecraft:bucket"}),
    "mobile_balloon_t1": (["TWT", "WPW", "TWT"], {"T": TETRIUM, "W": "minecraft:white_wool", "P": "minecraft:phantom_membrane"}),
    # the controls (MB-15b): a throttle from a lever, iron and Tetrium; a receiver from redstone, iron and a comparator
    "mobile_throttle_t1": ([" L ", "ITI", "III"], {"L": "minecraft:lever", "I": "minecraft:iron_ingot", "T": TETRIUM}),
    "mobile_channel_receiver": (["IRI", "RCR", "IRI"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "C": "minecraft:comparator"}),
    # the first repair tool (MB-15f)
    "mobile_repair_wrench": (["  I", " T ", "I  "], {"I": "minecraft:iron_ingot", "T": TETRIUM}),
    # fuel (MB-15h): a tank from iron round a bucket
    "mobile_fuel_tank_t1": (["III", "IBI", "III"], {"I": "minecraft:iron_ingot", "B": "minecraft:bucket"}),
    # the Firebox (MB-60c, D332): a Furnace in iron, on bricks
    "mobile_firebox": (["III", "IFI", "BBB"], {"I": "minecraft:iron_ingot", "F": "minecraft:furnace", "B": "minecraft:bricks"}),
    # the Combustors (MB-60d, D339): T2 a Blast Furnace between two Fuel Lines in iron and copper; T3 the T2 ringed by Tetrium
    "mobile_combustor_t2": (["ILI", "CBC", "ILI"], {"I": "minecraft:iron_ingot", "L": f"{MOD}:mobile_fuel_line_t1", "C": "minecraft:copper_ingot",
                                                    "B": "minecraft:blast_furnace"}),
    "mobile_combustor_t3": (["TTT", "TXT", "TTT"], {"T": TETRIUM, "X": f"{MOD}:mobile_combustor_t2"}),
    # the Power Couplings (MB-60e, D347): a Redstone Block in copper and iron; the Heavy four of them round iron blocks and a Redstone Block
    "mobile_power_coupling": (["ICI", "CRC", "ICI"], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "R": "minecraft:redstone_block"}),
    "mobile_heavy_power_coupling": (["PBP", "BRB", "PBP"], {"P": f"{MOD}:mobile_power_coupling", "B": "minecraft:iron_block", "R": "minecraft:redstone_block"}),
    # ground (MB-15j): a wheel from black wool round iron; a track from wheels and iron
    "mobile_wheel": (["III", "BIB", " B "], {"I": "minecraft:iron_ingot", "B": "minecraft:black_wool"}),
    # the Damage Control console (MB-15i)
    "mobile_damage_control": ([" G ", "IRI", "ITI"], {"G": "minecraft:glass_pane", "I": "minecraft:iron_ingot", "R": "minecraft:redstone", "T": TETRIUM}),
    "mobile_small_jet_t3": (["M M", "EBE", "M M"], {"M": MAGNATITE, "E": f"{MOD}:mobile_engine", "B": "minecraft:blaze_rod"}),
    # the Small Jet T4 (MB-30c, D212): the T3 ringed by Magnatite
    "mobile_small_jet_t4": (["MMM", "MJM", "MMM"], {"M": MAGNATITE, "J": f"{MOD}:mobile_small_jet_t3"}),
    # the jet engine family (D83): four small jets round a Blaze Rod with Magnatite at the corners; four Medium jets round a
    # Netherite Ingot with Tetrium at the corners
    # the Medium and Large are crafted no more (MB-20k, D155): they are Built Jets now; old stacks still place and re-form
    # Iron Bars at the corners, the GPS top-middle, the Processor left-middle, the Gyroscope right-middle,
    # a Tetrium Ingot bottom-middle, an Amethyst Block in the middle
    "mobile_core": (["BSB", "PAY", "BTB"], {"B": "minecraft:iron_bars", "S": f"{MOD}:mobile_core_gps", "P": f"{MOD}:mobile_core_processor",
                                          "Y": f"{MOD}:mobile_core_gyroscope", "T": TETRIUM, "A": "minecraft:amethyst_block"}),
}


# the T2 to T4 throttles (MB-50c, D291): the throttle below with four of its tier's material on its sides (T2 iron
# left and right, copper above and below), making one
for _t, _side, _top in ((2, "minecraft:iron_ingot", "minecraft:copper_ingot"), (3, TETRIUM, TETRIUM), (4, MAGNATITE, MAGNATITE)):
    RECIPES_SHAPED[f"mobile_throttle_t{_t}"] = ([" A ", "BTB", " A "], {"A": _top, "B": _side, "T": f"{MOD}:mobile_throttle_t{_t - 1}"})

# the Dual Throttle (MB-50d, D297): two T1 throttles side by side over an iron ingot, making one T1; each tier above
# the tier below with four of its tier's material on its sides (D291)
RECIPES_SHAPED["mobile_dual_throttle_t1"] = (["TT", "I "], {"T": f"{MOD}:mobile_throttle_t1", "I": "minecraft:iron_ingot"})
for _t, _side, _top in ((2, "minecraft:iron_ingot", "minecraft:copper_ingot"), (3, TETRIUM, TETRIUM), (4, MAGNATITE, MAGNATITE)):
    RECIPES_SHAPED[f"mobile_dual_throttle_t{_t}"] = ([" A ", "BTB", " A "], {"A": _top, "B": _side, "T": f"{MOD}:mobile_dual_throttle_t{_t - 1}"})

# the T2 to T4 helms (MB-50e, D291): the helm below ringed by eight of its tier's material (T2 four iron on the sides,
# four copper on the corners), making one
for _t, _side, _corner in ((2, "minecraft:iron_ingot", "minecraft:copper_ingot"), (3, TETRIUM, TETRIUM), (4, MAGNATITE, MAGNATITE)):
    RECIPES_SHAPED[f"mobile_helm_t{_t}"] = (["CSC", "SHS", "CSC"], {"C": _corner, "S": _side, "H": f"{MOD}:mobile_helm_t{_t - 1}"})

# the Bridge Console (MB-50f, D304): T3 a T3 helm ringed by eight Tetrium ingots; T4 the T3 console ringed by eight
# Magnatite ingots; each making one
RECIPES_SHAPED["mobile_bridge_console_t3"] = (["MMM", "MHM", "MMM"], {"M": TETRIUM, "H": f"{MOD}:mobile_helm_t3"})
RECIPES_SHAPED["mobile_bridge_console_t4"] = (["MMM", "MHM", "MMM"], {"M": MAGNATITE, "H": f"{MOD}:mobile_bridge_console_t3"})

# the Engineer's Wrench (MB-19a, D112, D126): two iron ingots and a copper ingot on a stick; each tier above the wrench
# below with three of its tier's material
RECIPES_SHAPED["mobile_engineers_wrench_t1"] = ([" I ", " CI", "S  "], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "S": "minecraft:stick"})
for _t, _m in ((2, "minecraft:iron_ingot"), (3, "minecraft:gold_ingot"), (4, TETRIUM), (5, MAGNATITE)):
    RECIPES_SHAPED[f"mobile_engineers_wrench_t{_t}"] = ([" M ", "MWM"], {"M": _m, "W": f"{MOD}:mobile_engineers_wrench_t{_t - 1}"})

# the Fuel Tank T2 to T4 (MB-60g, D359): the tier below ringed by copper and iron, then by eight Tetrium, then by eight Magnatite
RECIPES_SHAPED["mobile_fuel_tank_t2"] = (["CIC", "IXI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "X": f"{MOD}:mobile_fuel_tank_t1"})
RECIPES_SHAPED["mobile_fuel_tank_t3"] = (["MMM", "MXM", "MMM"], {"M": TETRIUM, "X": f"{MOD}:mobile_fuel_tank_t2"})
RECIPES_SHAPED["mobile_fuel_tank_t4"] = (["MMM", "MXM", "MMM"], {"M": MAGNATITE, "X": f"{MOD}:mobile_fuel_tank_t3"})

# the Pressure Sphere (MB-60i, D359): four T4 tanks round a Netherite Ingot, Magnatite at the corners
RECIPES_SHAPED["mobile_pressure_sphere"] = (["MTM", "TNT", "MTM"], {"M": MAGNATITE, "T": f"{MOD}:mobile_fuel_tank_t4", "N": "minecraft:netherite_ingot"})

# shaped recipes that make more than one: name -> (pattern, key, count)
RECIPES_COUNTED = {
    "mobile_wing_t1": (["TTT", "III"], {"T": TETRIUM, "I": "minecraft:iron_ingot"}, 2),
    # reinforcement (MB-15g): a frame (makes 4) and plating (makes 8)
    "mobile_structural_frame": (["IBI", "BTB", "IBI"], {"I": "minecraft:iron_ingot", "B": "minecraft:iron_bars", "T": TETRIUM}, 4),
    "mobile_hull_plating": (["III", "IMI", "III"], {"I": "minecraft:iron_ingot", "M": MAGNATITE}, 8),
    "mobile_fuel_line_t1": (["IGI"], {"I": "minecraft:iron_ingot", "G": "minecraft:gold_nugget"}, 8),
    # the line's fittings (MB-20a, D144): a line with a lever, a line with a comparator
    "mobile_fuel_valve": (["L", "F"], {"L": "minecraft:lever", "F": f"{MOD}:mobile_fuel_line_t1"}, 1),
    "mobile_flow_gauge": (["C", "F"], {"C": "minecraft:comparator", "F": f"{MOD}:mobile_fuel_line_t1"}, 1),
    # the Air Propellers (MB-20b, D146): iron blades round a gold hub; the Heavy, four Lights round Tetrium
    "mobile_air_propeller_light_t1": ([" I ", "IGI", " I "], {"I": "minecraft:iron_ingot", "G": "minecraft:gold_ingot"}, 1),
    "mobile_air_propeller_heavy_t1": ([" L ", "LTL", " L "], {"L": f"{MOD}:mobile_air_propeller_light_t1", "T": TETRIUM}, 1),
    # the T2 Air Propellers (MB-30a, D170, D201): the T1 ringed by iron on the sides and copper on the corners
    "mobile_air_propeller_light_t2": (["CIC", "IPI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "P": f"{MOD}:mobile_air_propeller_light_t1"}, 1),
    "mobile_air_propeller_heavy_t2": (["CIC", "IPI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "P": f"{MOD}:mobile_air_propeller_heavy_t1"}, 1),
    # the Contra-rotating Air Propeller T2 (MB-30b, D208): two Heavy T2s above and below a gold block
    "mobile_air_propeller_contra_t2": (["CHC", "IGI", "CHC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "G": "minecraft:gold_block",
                                                               "H": f"{MOD}:mobile_air_propeller_heavy_t2"}, 1),
    # the Paddlewheels (MB-20c, D148): spruce boards round an iron block; the Large, four Smalls round Tetrium
    "mobile_paddlewheel_small": (["SPS", "PIP", "SPS"], {"S": "minecraft:stick", "P": "minecraft:spruce_planks", "I": "minecraft:iron_block"}, 1),
    "mobile_paddlewheel_large": ([" W ", "WTW", " W "], {"W": f"{MOD}:mobile_paddlewheel_small", "T": TETRIUM}, 1),
    # the Marine Propellers (MB-20d, D149): copper blades round an iron ingot; the Large, four screws round Tetrium
    "mobile_marine_propeller": ([" C ", "CIC", " C "], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot"}, 1),
    "mobile_marine_propeller_large": ([" M ", "MTM", " M "], {"M": f"{MOD}:mobile_marine_propeller", "T": TETRIUM}, 1),
    # MB-30h (D402): a Large Marine Propeller ringed by eight Tetrium ingots
    "mobile_marine_propeller_ducted": (["TTT", "TLT", "TTT"], {"T": TETRIUM, "L": f"{MOD}:mobile_marine_propeller_large"}, 1),
    "mobile_azimuth_pod": (["MPM", "MLM", "MMM"], {"M": MAGNATITE, "P": "minecraft:piston", "L": f"{MOD}:mobile_marine_propeller_large"}, 1),  # MB-30i (D411)
    # the Lift Rotor (MB-20e, D150): three Heavy Air Propellers over an iron and gold gearbox
    "mobile_lift_rotor": (["HHH", "IGI"], {"H": f"{MOD}:mobile_air_propeller_heavy_t1", "I": "minecraft:iron_block", "G": "minecraft:gold_block"}, 1),
    # MB-30g (D234): two Lift Rotors above and below a gold block, iron either side, copper in the corners
    "mobile_lift_rotor_coaxial": (["CRC", "IGI", "CRC"], {"R": f"{MOD}:mobile_lift_rotor", "G": "minecraft:gold_block", "I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot"}, 1),
    "mobile_ducted_fan": (["MMM", "MRM", "MMM"], {"M": MAGNATITE, "R": f"{MOD}:mobile_lift_rotor"}, 1),  # MB-30j (D418)
    # the gyros (MB-20f, D151): the core's gyroscope in gold; then four of the size below, round Tetrium or Magnatite
    "mobile_gyro": ([" G ", "GYG", " G "], {"G": "minecraft:gold_ingot", "Y": f"{MOD}:mobile_core_gyroscope"}, 1),
    "mobile_gyro_medium": (["YY", "YY"], {"Y": f"{MOD}:mobile_gyro"}, 1),
    "mobile_gyro_large": ([" M ", "MTM", " M "], {"M": f"{MOD}:mobile_gyro_medium", "T": TETRIUM}, 1),
    "mobile_control_moment_gyro": ([" L ", "LXL", " L "], {"L": f"{MOD}:mobile_gyro_large", "X": MAGNATITE}, 1),
    # the Built Jet (MB-20h, D152): Tetrium round a small jet makes four tiles; the chamber, a blast furnace in blaze and iron
    "mobile_jet_t3": (["ITI", "TJT", "ITI"], {"I": "minecraft:iron_ingot", "T": TETRIUM, "J": f"{MOD}:mobile_small_jet_t3"}, 4),
    # the Built Jet T4 (MB-30d, D218): as the T3's, Magnatite for Tetrium round the Small Jet T4
    "mobile_jet_t4": (["IMI", "MJM", "IMI"], {"I": "minecraft:iron_ingot", "M": MAGNATITE, "J": f"{MOD}:mobile_small_jet_t4"}, 4),
    "mobile_combustion_chamber": (["IBI", "BFB", "IBI"], {"I": "minecraft:iron_ingot", "B": "minecraft:blaze_powder", "F": "minecraft:blast_furnace"}, 1),
    # the Vectoring Nozzle (MB-20i, D153): a Built Jet tile in Tetrium with a piston to swing it
    "mobile_vectoring_nozzle_t3": (["TPT", "TJT"], {"T": TETRIUM, "P": "minecraft:piston", "J": f"{MOD}:mobile_jet_t3"}, 1),
    # the Vectoring Nozzle T4 (MB-30e, D224): the T3's shape, Magnatite and a Built Jet T4 tile
    "mobile_vectoring_nozzle_t4": (["MPM", "MJM"], {"M": MAGNATITE, "P": "minecraft:piston", "J": f"{MOD}:mobile_jet_t4"}, 1),
    # the Lift Fan (MB-20j, D154): Tetrium and iron round a Heavy Air Propeller makes four tiles
    "mobile_lift_fan_t3": (["TIT", "IHI", "TIT"], {"T": TETRIUM, "I": "minecraft:iron_ingot", "H": f"{MOD}:mobile_air_propeller_heavy_t1"}, 4),
    # the Lift Fan T4 (MB-30f, D228): as the T3's, Magnatite for Tetrium round a Heavy Air Propeller T2
    "mobile_lift_fan_t4": (["MIM", "IHI", "MIM"], {"M": MAGNATITE, "I": "minecraft:iron_ingot", "H": f"{MOD}:mobile_air_propeller_heavy_t2"}, 4),
    "mobile_track": (["III", "WTW"], {"I": "minecraft:iron_ingot", "W": f"{MOD}:mobile_wheel", "T": TETRIUM}, 2),
    # the control surfaces (MB-40a, D247): a Rudder is a wing between two iron ingots over a piston, making one
    "mobile_rudder_t1": (["IWI", " P "], {"I": "minecraft:iron_ingot", "W": f"{MOD}:mobile_wing_t1", "P": "minecraft:piston"}, 1),
    # the Elevator (MB-40b, D255): the same with the piston above the wing
    "mobile_elevator_t1": ([" P ", "IWI"], {"I": "minecraft:iron_ingot", "W": f"{MOD}:mobile_wing_t1", "P": "minecraft:piston"}, 1),
    # the Aileron (MB-40c, D262): a wing between two pistons, iron above and below, making a pair
    "mobile_aileron_t1": ([" I ", "PWP", " I "], {"I": "minecraft:iron_ingot", "W": f"{MOD}:mobile_wing_t1", "P": "minecraft:piston"}, 2),
    # the Flap (MB-40d, D269): a wing between two iron ingots, a piston above and a redstone dust below
    "mobile_flap_t1": ([" P ", "IWI", " R "], {"I": "minecraft:iron_ingot", "W": f"{MOD}:mobile_wing_t1", "P": "minecraft:piston", "R": "minecraft:redstone"}, 1),
    # the Ship's Rudder (MB-40e, D275): spruce planks beside iron, copper (the brass edge) and iron
    "mobile_ships_rudder": (["SI", "SC", "SI"], {"S": "minecraft:spruce_planks", "I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot"}, 1),
    # the Balloon T2 (MB-40f, D362 by D279): a Balloon T1 ringed by iron ingots on the sides and copper on the corners
    "mobile_balloon_t2": (["CIC", "IBI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "B": f"{MOD}:mobile_balloon_t1"}, 1),
    # the Rigid Cell (MB-40g, D366): a Balloon T2 with iron bars on the sides and iron ingots on the corners; the T3 a
    # Rigid Cell ringed by eight Tetrium ingots (D279)
    "mobile_rigid_cell_t2": (["IRI", "RBR", "IRI"], {"I": "minecraft:iron_ingot", "R": "minecraft:iron_bars", "B": f"{MOD}:mobile_balloon_t2"}, 1),
    "mobile_rigid_cell_t3": (["TTT", "TCT", "TTT"], {"T": TETRIUM, "C": f"{MOD}:mobile_rigid_cell_t2"}, 1),
    # the Pontoon T2 and T3 (MB-40h, D371 by D279): the tier below ringed by iron and copper, then by Tetrium
    "mobile_pontoon_t2": (["CIC", "IPI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "P": f"{MOD}:mobile_pontoon_t1"}, 1),
    "mobile_pontoon_t3": (["TTT", "TPT", "TTT"], {"T": TETRIUM, "P": f"{MOD}:mobile_pontoon_t2"}, 1),
    # the Wing T2 to T4 (MB-40i, D377 by D279): the tier below ringed by iron and copper, then Tetrium, then Magnatite
    "mobile_wing_t2": (["CIC", "IWI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "W": f"{MOD}:mobile_wing_t1"}, 1),
    "mobile_wing_t3": (["TTT", "TWT", "TTT"], {"T": TETRIUM, "W": f"{MOD}:mobile_wing_t2"}, 1),
    "mobile_wing_t4": (["MMM", "MWM", "MMM"], {"M": MAGNATITE, "W": f"{MOD}:mobile_wing_t3"}, 1),
    # the control surfaces T2 to T4 (MB-40j, D380 by D279): each the same surface of the tier below ringed by iron and
    # copper, then Tetrium, then Magnatite, making one (an aileron too)
    **{f"mobile_{job}_t{t}": (ring, {**metals, "S": f"{MOD}:mobile_{job}_t{t - 1}"}, 1)
       for job in ("rudder", "elevator", "aileron", "flap")
       for t, ring, metals in ((2, ["CIC", "ISI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot"}),
                               (3, ["TTT", "TST", "TTT"], {"T": TETRIUM}),
                               (4, ["MMM", "MSM", "MMM"], {"M": MAGNATITE}))},
}
# the Fuel Line T2 to T4 (MB-60h, D359): eight lines of the tier below round a copper, then a Tetrium, then a Magnatite ingot make eight
for _t, _m in ((2, "minecraft:copper_ingot"), (3, TETRIUM), (4, MAGNATITE)):
    RECIPES_COUNTED[f"mobile_fuel_line_t{_t}"] = (["LLL", "LML", "LLL"], {"L": f"{MOD}:mobile_fuel_line_t{_t - 1}", "M": _m}, 8)


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main():
    for name, (pattern, key) in RECIPES_SHAPED.items():
        used = {c for row in pattern for c in row if c != " "}
        if used != set(key):
            raise SystemExit(f"{name}: the pattern uses {sorted(used)} but the key defines {sorted(key)}")
        write(RECIPES / f"{name}.json", {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "pattern": pattern,
            "key": {k: {"item": v} for k, v in key.items()},
            "result": {"item": f"{MOD}:{name}", "count": 1},
        })
    for name, (pattern, key, count) in RECIPES_COUNTED.items():
        write(RECIPES / f"{name}.json", {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "pattern": pattern,
            "key": {k: {"item": v} for k, v in key.items()},
            "result": {"item": f"{MOD}:{name}", "count": count},
        })
    print(f"{len(RECIPES_SHAPED) + len(RECIPES_COUNTED)} shaped recipes -> {RECIPES.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
