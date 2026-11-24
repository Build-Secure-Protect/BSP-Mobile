#!/usr/bin/env python3
"""The mod's particle descriptions (MB-21b, DR6): one particles/<name>.json for every sprite particle of
docs/design/particles-and-sounds.md section 2, as registry/ModParticles.java registers them, each pointing at the
game's own sprites as a STAND-IN until the design's sprites arrive (D142, D157). When they do, an entry's textures
become "bsp_mobile:<name>_<frame>" (the files textures/particle/<name>_<frame>.png). The block particles (debris,
fabric_shred, downwash_dust, wheel_dust) draw chips of the block they carry and have no file. Run from anywhere:
writes src/main/resources/assets/bsp_mobile/particles/."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/bsp_mobile/particles"


def frames(name, first, last):
    step = 1 if last >= first else -1
    return [f"minecraft:{name}_{i}" for i in range(first, last + step, step)]


# dense to wispy, as the game's smoke runs
GENERIC = frames("generic", 7, 0)
SPRITES = {
    "exhaust_smoke": GENERIC,
    "flame_core": ["minecraft:flame"],
    "heat_shimmer": GENERIC,
    "steam_puff": GENERIC,
    "sputter_puff": GENERIC,
    "rcs_puff": GENERIC,
    "spark": frames("spark", 7, 0),
    "damage_smoke": frames("big_smoke", 0, 11),
    "fire_flicker": ["minecraft:flame"],
    "ember": ["minecraft:lava"],
    "fuel_drip": ["minecraft:drip_fall"],
    "fuel_spray": ["minecraft:drip_fall"],
    "water_splash": frames("splash", 0, 3),
    "bubble_trail": ["minecraft:bubble"],
    "foam_churn": GENERIC,
    "air_wash": ["minecraft:generic_0"],
}
BLOCK = ["debris", "fabric_shred", "downwash_dust", "wheel_dust"]


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    wanted = {f"{name}.json" for name in SPRITES}
    for old in OUT.glob("*.json"):
        if old.name not in wanted:
            old.unlink()
    for name, textures in SPRITES.items():
        (OUT / f"{name}.json").write_text(json.dumps({"textures": textures}, indent=2) + "\n")
    print(f"{len(SPRITES)} particle descriptions -> {OUT.relative_to(ROOT)} (stand-ins from the game's own); "
          f"{len(BLOCK)} block particles need none")


if __name__ == "__main__":
    main()
