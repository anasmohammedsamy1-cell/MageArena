#!/usr/bin/env python3
"""Pure-stdlib generator for Mage Arena villager profession textures (S14 feedback fix).

Minecraft 26.4.1's VillagerProfessionLayer builds the profession texture id as
<code>textures/entity/<path>/profession/<profession-id-path>.png</code> in the
profession's own namespace, so these files must ship at:
  assets/mage_arena/textures/entity/villager/profession/arcane_wizard.png
  assets/mage_arena/textures/entity/villager/profession/soup_sweetie.png
(plus zombie_villager copies for cured zombie villagers).

Painting masks mirror the vanilla 64x64 profession UV coverage (armorer robe
layout; cleric/farmer head-and-hat rows for the wizard hat). The biome/type
overlay still renders underneath, so the design reads in every villager type.

Usage: python3 tools/art/generate_villager_professions.py
"""
from __future__ import annotations

import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TEXTURES = ROOT / "src" / "main" / "resources" / "assets" / "mage_arena" / "textures" / "entity"

ARMORER_MASK = [
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "........########........................########................",
    ".......##########......................##########...............",
    ".......##########...............################################",
    ".......##########...............#########..##..#################",
    ".......##########......................##########...............",
    ".......##########......................####..####...............",
    ".......##......##...............................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................####...#........",
    "................................................####...#........",
    "................................................####...#........",
    "................................................####...#........",
    "............................................################....",
    "............................................################....",
    "............................................#######.####.###....",
    "...................................................#............",
    "...................................................#............",
    "...................................................#............",
    "...................................................#............",
    "...................................................#............",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "......##....##..............................################....",
    "......##....##..............................################....",
    "......##....##..............................################....",
    "......##....##..............................################....",
    "......##....##..........................########################",
    "......##....##..........................########################",
    "......##....##......##....##............########################",
    "......########......##....##............########################",
    ".....##########.....##....##....................................",
    ".....##########.....##....##....................................",
    ".....##########.....##....##....................................",
    "....############....##.#####....................................",
    "...##############...########....................................",
    "############################....................................",
    "######################..####....................................",
    "############################....................................",
    "############################....................................",
    "############################....................................",
    "..################......##......................................",
    "..################......##......................................",
    "..################......##......................................",
    "..################......##......................................",
    "..################......##......................................",
    "..################..............................................",
    "...##############...............................................",
    "................................................................",
]
HEAD_MASK = [
    "........................................########................",
    "........................................########................",
    "........................................########................",
    "........................................########................",
    "........................................########................",
    "........................................########................",
    "........................................########................",
    "........................................########................",
    "................................################################",
    "................................################################",
    "................................################################",
    "................................################################",
    "................................................................",
    "................................................................",
]


def hex_rgba(value: str) -> tuple[int, int, int, int]:
    value = value.lstrip("#")
    return (int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), 255)


TRANSPARENT = (0, 0, 0, 0)


def noise(x: int, y: int, seed: int) -> int:
    n = (x * 374761393 + y * 668265263 + seed * 974711) & 0xFFFFFFFF
    n = ((n >> 13) ^ n) * 1274126177 & 0xFFFFFFFF
    return (n >> 16) & 3


def write_png(path: Path, pixels) -> None:
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw += bytes((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", 64, 64, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def arcane_wizard():
    pixels = [[TRANSPARENT] * 64 for _ in range(64)]
    robe = hex_rgba("#5b2a86")
    robe_light = hex_rgba("#7340ad")
    robe_dark = hex_rgba("#401b63")
    trim = hex_rgba("#e8b73c")
    gem = hex_rgba("#c77dff")
    star = hex_rgba("#f4e3ff")
    for y in range(64):
        for x in range(64):
            in_robe = ARMORER_MASK[y][x] == "#"
            in_head = y < 14 and HEAD_MASK[y][x] == "#"
            if not (in_robe or in_head):
                continue
            n = noise(x, y, 3)
            if y < 7:
                c = robe_dark if n else robe  # tall pointed hat crown
                if x in (43, 44) and y in (2, 5):
                    c = star
            elif y < 10 and (40 <= x < 50 or 7 <= x < 17):
                c = trim if n else robe_light  # gold hat band / headband
            elif 38 <= y <= 44 and 6 <= x < 14:
                c = robe_dark  # shadowed shoulders
            elif y >= 51 and x < 28:
                c = robe_dark if n < 2 else robe  # robe hem band
            else:
                c = robe_light if n == 3 else (robe_dark if n == 0 else robe)
            if y in (46, 47) and x in (12, 21):
                c = trim  # clasp studs down the robe front
            if (x, y) in {(15, 30), (52, 40), (47, 58), (20, 57)}:
                c = star
            if (x, y) in {(16, 31), (53, 41)}:
                c = gem
            pixels[y][x] = c
    return pixels


def soup_sweetie():
    pixels = [[TRANSPARENT] * 64 for _ in range(64)]
    dress = hex_rgba("#8a5a33")
    dress_dark = hex_rgba("#6e4525")
    apron = hex_rgba("#f0e2c4")
    apron_dark = hex_rgba("#d9c49c")
    scarf = hex_rgba("#f5efdd")
    scarf_tie = hex_rgba("#c0392b")
    broth = hex_rgba("#d98e2b")
    for y in range(64):
        for x in range(64):
            if ARMORER_MASK[y][x] != "#":
                continue
            n = noise(x, y, 5)
            if y < 14:
                c = scarf if n else apron_dark  # cook headscarf / band
                if y in (12, 13) and 7 <= x < 17:
                    c = scarf_tie  # neckerchief knot row
            elif 38 <= y <= 44 and 6 <= x < 14:
                c = dress_dark  # sleeves
            elif y >= 48 and x < 28 and not (20 <= x < 28 and y < 56):
                c = apron if n else apron_dark  # apron panel over the robe front
            elif y >= 61:
                c = dress_dark  # hem
            else:
                c = dress if n else dress_dark
            if (x, y) in {(13, 52), (14, 52), (13, 53), (14, 53)}:
                c = broth  # embroidered soup spot on the apron
            pixels[y][x] = c
    return pixels


def main() -> None:
    wizard = arcane_wizard()
    soup = soup_sweetie()
    targets = {
        "villager/profession/arcane_wizard.png": wizard,
        "villager/profession/soup_sweetie.png": soup,
        "zombie_villager/profession/arcane_wizard.png": wizard,
        "zombie_villager/profession/soup_sweetie.png": soup,
    }
    for relative, pixels in targets.items():
        write_png(TEXTURES / relative, pixels)
        print("wrote", relative)
    hat_meta = '{\n  "villager": {\n    "hat": "full"\n  }\n}\n'
    for relative in ("villager/profession/arcane_wizard.png.mcmeta",
                     "zombie_villager/profession/arcane_wizard.png.mcmeta"):
        path = TEXTURES / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(hat_meta, encoding="utf-8")
        print("wrote", relative)


if __name__ == "__main__":
    main()
