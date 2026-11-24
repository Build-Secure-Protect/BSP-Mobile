#!/usr/bin/env python3
"""The mod's sounds.json (MB-21a, DR7): every id of docs/design/particles-and-sounds.md section 3, as
registry/ModSounds.java registers them, pointed at one of the game's own sound events as a STAND-IN until the design's
sound files arrive (D142). When they do, an entry's "name" becomes "bsp_mobile:<family>/<name>" (the file
sounds/<family>/<name>.ogg) and its "type" goes. Run from anywhere: writes src/main/resources/assets/bsp_mobile/sounds.json."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/bsp_mobile/sounds.json"

LOOPS = {
    "engine.steam_loop": "block.furnace.fire_crackle",
    "engine.radial_loop": "entity.minecart.riding",
    "jet.loop": "item.elytra.flying",
    "liftfan.loop": "item.elytra.flying",
    "rotor.loop": "entity.minecart.riding",
    "prop.loop": "entity.bee.loop",
    "paddle.loop": "block.water.ambient",
    "screw.loop": "block.bubble_column.upwards_ambient",
    "burner.loop": "block.fire.ambient",
    "gyro.loop": "block.beacon.ambient",
    "combustor.loop": "block.blastfurnace.fire_crackle",
    "fire.loop": "block.fire.ambient",
}
FAMILIES = ["engine", "jet", "liftfan", "rotor", "prop", "paddle", "screw", "gyro", "combustor"]
FAMILY_SHOTS = {"start": "block.piston.extend", "stop": "block.piston.contract", "sputter": "block.fire.extinguish"}
SHOTS = {
    "damage.rattle": "block.chain.hit",
    "damage.strain": "entity.iron_golem.damage",
    "damage.break": "block.anvil.destroy",
    "balloon.hiss": "block.fire.extinguish",
    "balloon.pop": "entity.firework_rocket.blast",
    "tank.leak": "block.pointed_dripstone.drip_water",
    "tank.burst": "entity.generic.explode",
    "hull.creak": "block.wooden_door.open",
    "hull.groan": "entity.iron_golem.hurt",
    "alarm.part_lost": "block.note_block.bell",
    "alarm.reactor": "block.note_block.bit",
    "control.lever": "block.lever.click",
}


def entry(event):
    return {"sounds": [{"name": f"minecraft:{event}", "type": "event"}]}


def main():
    out = {k: entry(v) for k, v in LOOPS.items()}
    for f in FAMILIES:
        for shot, event in FAMILY_SHOTS.items():
            out[f"{f}.{shot}"] = entry(event)
    out.update({k: entry(v) for k, v in SHOTS.items()})
    OUT.write_text(json.dumps(out, indent=2) + "\n")
    print(f"{len(out)} sound events -> {OUT.relative_to(ROOT)} (stand-ins from the game's own)")


if __name__ == "__main__":
    main()
