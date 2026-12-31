#!/usr/bin/env python3
"""Procedural blocky vanilla-style pixel art generator for S15 regular mobs and spawn eggs.

Generates:
  - 10 entity textures (64x64 RGBA PNG) under src/main/resources/assets/mage_arena/textures/entity/mobs/
  - 10 spawn egg textures (16x16 RGBA PNG) under src/main/resources/assets/mage_arena/textures/item/

Uses only Python stdlib (struct + zlib) so it runs cleanly in any environment.
"""

from pathlib import Path
import random
import struct
import zlib

ROOT = Path(__file__).resolve().parents[2]
ENTITY_DIR = ROOT / "src/main/resources/assets/mage_arena/textures/entity/mobs"
ITEM_DIR = ROOT / "src/main/resources/assets/mage_arena/textures/item"


def write_png(path: Path, width: int, height: int, pixels: list[tuple[int, int, int, int]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        row = pixels[y * width : (y + 1) * width]
        for r, g, b, a in row:
            raw.extend((r & 255, g & 255, b & 255, a & 255))

    def chunk(ctype: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(ctype + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + ctype + data + struct.pack(">I", crc)

    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.write_bytes(png)


class Canvas:
    def __init__(self, w: int, h: int, fill=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.px = [fill] * (w * h)

    def set(self, x: int, y: int, col: tuple[int, int, int, int]) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = col

    def rect(self, x: int, y: int, w: int, h: int, col: tuple[int, int, int, int]) -> None:
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, col)

    def noise_rect(self, x: int, y: int, w: int, h: int, base: tuple[int, int, int], rng: random.Random, amp: int = 12) -> None:
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                d = rng.randint(-amp, amp)
                r = max(0, min(255, base[0] + d))
                g = max(0, min(255, base[1] + d))
                b = max(0, min(255, base[2] + d))
                self.set(xx, yy, (r, g, b, 255))

    def save(self, path: Path) -> None:
        write_png(path, self.w, self.h, self.px)


def shade(rgb: tuple[int, int, int], delta: int) -> tuple[int, int, int, int]:
    return (
        max(0, min(255, rgb[0] + delta)),
        max(0, min(255, rgb[1] + delta)),
        max(0, min(255, rgb[2] + delta)),
        255,
    )


def paint_box(c: Canvas, u: int, v: int, w: int, h: int, d: int, base: tuple[int, int, int], rng: random.Random, amp: int = 10) -> None:
    # Standard MC box UV layout
    c.noise_rect(u + d, v, w, d, shade(base, 14)[:3], rng, amp)          # top
    c.noise_rect(u + d + w, v, w, d, shade(base, -18)[:3], rng, amp)     # bottom
    c.noise_rect(u, v + d, d, h, shade(base, -8)[:3], rng, amp)          # right
    c.noise_rect(u + d, v + d, w, h, base, rng, amp)                     # front
    c.noise_rect(u + d + w, v + d, d, h, shade(base, -8)[:3], rng, amp)  # left
    c.noise_rect(u + d + w + d, v + d, w, h, shade(base, -16)[:3], rng, amp)  # back


def make_wizard(name: str, robe: tuple[int, int, int], trim: tuple[int, int, int],
                skin: tuple[int, int, int], eye: tuple[int, int, int], seed: int) -> None:
    rng = random.Random(seed)
    c = Canvas(64, 64)
    # Head (0,0) 8x8x8
    paint_box(c, 0, 0, 8, 8, 8, skin, rng, 6)
    c.rect(8, 8, 8, 2, shade(robe, -12))      # hood brow
    c.rect(10, 11, 2, 1, (*eye, 255))         # left eye
    c.rect(13, 11, 2, 1, (*eye, 255))         # right eye
    # Hat brim (0,48) 10x1x10 & cone (32,0) 6x6x6
    paint_box(c, 0, 48, 10, 1, 10, shade(robe, -10)[:3], rng, 8)
    paint_box(c, 32, 0, 6, 6, 6, shade(robe, 6)[:3], rng, 8)
    c.rect(38, 10, 6, 1, (*trim, 255))        # hat band
    # Body/robe (16,16) 8x12x4
    paint_box(c, 16, 16, 8, 12, 4, robe, rng, 10)
    c.rect(23, 20, 2, 12, (*trim, 255))       # front rune trim
    c.rect(20, 27, 8, 1, (*trim, 255))        # belt trim
    # Arms (40,16) 4x12x4
    paint_box(c, 40, 16, 4, 12, 4, shade(robe, 4)[:3], rng, 8)
    c.rect(44, 29, 4, 2, (*trim, 255))        # sleeve cuff
    # Legs (0,16) 4x12x4
    paint_box(c, 0, 16, 4, 12, 4, shade(robe, -22)[:3], rng, 8)
    # Staff / crystal orb accessory (48,36) 2x14x2
    paint_box(c, 48, 36, 2, 14, 2, (92, 62, 36), rng, 8)
    c.rect(50, 36, 2, 3, (*eye, 255))
    c.save(ENTITY_DIR / f"{name}.png")


def make_skeleton_army() -> None:
    rng = random.Random(103)
    c = Canvas(64, 64)
    bone = (212, 208, 194)
    armor = (64, 72, 82)
    rust = (146, 86, 56)
    paint_box(c, 0, 0, 8, 8, 8, bone, rng, 10)
    c.rect(9, 11, 2, 2, (28, 28, 32, 255))
    c.rect(13, 11, 2, 2, (28, 28, 32, 255))
    c.rect(11, 13, 2, 1, (45, 42, 38, 255))
    c.rect(8, 8, 8, 2, (*armor, 255))         # iron band helm
    paint_box(c, 16, 16, 8, 12, 4, armor, rng, 10)
    c.rect(20, 21, 8, 2, (*bone, 255))        # exposed ribs
    c.rect(20, 24, 8, 1, (*bone, 255))
    c.rect(20, 27, 8, 1, (*rust, 255))        # belt
    paint_box(c, 40, 16, 3, 12, 3, bone, rng, 10)
    paint_box(c, 0, 16, 3, 12, 3, bone, rng, 10)
    paint_box(c, 48, 36, 2, 12, 2, (150, 158, 168), rng, 10)  # blade
    c.save(ENTITY_DIR / "skeleton_army.png")


def make_bone_dog() -> None:
    rng = random.Random(104)
    c = Canvas(64, 64)
    bone = (224, 218, 200)
    dark = (88, 76, 68)
    paint_box(c, 0, 0, 6, 6, 6, bone, rng, 8)     # skull
    c.rect(7, 8, 1, 1, (220, 68, 48, 255))        # glowing eyes
    c.rect(10, 8, 1, 1, (220, 68, 48, 255))
    paint_box(c, 24, 0, 4, 3, 4, bone, rng, 8)    # snout
    paint_box(c, 0, 16, 6, 6, 12, dark, rng, 12)  # torso
    for z in range(1, 11, 3):
        c.rect(12 + z, 28, 1, 4, (*bone, 255))    # rib stripes
    paint_box(c, 36, 16, 2, 6, 2, bone, rng, 8)   # legs
    paint_box(c, 48, 16, 2, 2, 7, bone, rng, 8)   # tail
    c.save(ENTITY_DIR / "bone_dog.png")


def make_boggart() -> None:
    rng = random.Random(105)
    c = Canvas(64, 64)
    mud = (78, 60, 46)
    moss = (82, 108, 56)
    eye = (228, 212, 72)
    paint_box(c, 0, 0, 8, 6, 7, mud, rng, 14)
    c.rect(7, 7, 8, 2, (*moss, 255))
    c.rect(9, 10, 2, 1, (*eye, 255))
    c.rect(12, 10, 2, 1, (*eye, 255))
    paint_box(c, 16, 16, 8, 9, 6, mud, rng, 16)
    c.rect(22, 22, 8, 3, (*moss, 255))
    paint_box(c, 44, 16, 3, 8, 3, shade(mud, -10)[:3], rng, 12)
    paint_box(c, 0, 18, 3, 6, 3, shade(mud, -16)[:3], rng, 10)
    c.save(ENTITY_DIR / "boggart.png")


def make_frog_warrior() -> None:
    rng = random.Random(106)
    c = Canvas(64, 64)
    skin = (74, 134, 64)
    belly = (182, 198, 122)
    wrap = (118, 86, 52)
    gold = (212, 174, 68)
    paint_box(c, 0, 0, 9, 6, 7, skin, rng, 10)
    c.rect(9, 9, 2, 2, (240, 222, 92, 255))       # eyes
    c.rect(13, 9, 2, 2, (240, 222, 92, 255))
    c.rect(10, 9, 1, 1, (20, 24, 20, 255))
    c.rect(14, 9, 1, 1, (20, 24, 20, 255))
    c.rect(8, 12, 8, 1, (194, 72, 92, 255))       # mouth line
    paint_box(c, 16, 16, 8, 9, 6, skin, rng, 10)
    c.rect(22, 22, 8, 6, (*belly, 255))           # belly
    c.rect(22, 27, 8, 2, (*wrap, 255))            # loin belt
    c.rect(25, 27, 2, 2, (*gold, 255))
    paint_box(c, 44, 16, 3, 9, 3, skin, rng, 8)
    paint_box(c, 0, 18, 4, 7, 4, shade(skin, -12)[:3], rng, 8)
    paint_box(c, 48, 36, 2, 14, 2, (124, 92, 54), rng, 8)  # spear shaft
    c.rect(50, 36, 2, 3, (186, 198, 208, 255))             # spear tip
    c.save(ENTITY_DIR / "frog_warrior.png")


def make_thorn_treant() -> None:
    rng = random.Random(107)
    c = Canvas(64, 64)
    bark = (82, 58, 40)
    leaf = (58, 102, 46)
    thorn = (128, 86, 62)
    glow = (232, 184, 74)
    paint_box(c, 0, 0, 10, 10, 8, bark, rng, 14)
    c.rect(8, 8, 10, 3, (*leaf, 255))
    c.rect(10, 12, 2, 2, (*glow, 255))            # amber eyes
    c.rect(14, 12, 2, 2, (*glow, 255))
    paint_box(c, 16, 20, 10, 14, 8, bark, rng, 16)
    c.rect(24, 28, 10, 2, (*leaf, 255))
    c.rect(26, 32, 6, 2, (*thorn, 255))
    paint_box(c, 44, 16, 4, 16, 4, shade(bark, -8)[:3], rng, 12)
    paint_box(c, 0, 22, 4, 12, 4, shade(bark, -14)[:3], rng, 12)
    paint_box(c, 32, 0, 8, 5, 8, leaf, rng, 14)   # crown foliage
    c.save(ENTITY_DIR / "thorn_treant.png")


def make_sporeling() -> None:
    rng = random.Random(108)
    c = Canvas(64, 64)
    cap = (124, 68, 148)
    spot = (198, 228, 132)
    stem = (206, 198, 174)
    paint_box(c, 0, 0, 10, 5, 10, cap, rng, 12)   # mushroom cap
    for (sx, sy) in [(11, 11), (15, 12), (18, 11), (13, 4), (17, 6)]:
        c.rect(sx, sy, 2, 1, (*spot, 255))
    paint_box(c, 16, 18, 6, 7, 6, stem, rng, 8)   # stem body
    c.rect(23, 25, 1, 1, (30, 26, 36, 255))
    c.rect(26, 25, 1, 1, (30, 26, 36, 255))
    paint_box(c, 0, 20, 2, 4, 2, shade(stem, -16)[:3], rng, 8)
    c.save(ENTITY_DIR / "sporeling.png")


def make_crystal_golem() -> None:
    rng = random.Random(109)
    c = Canvas(64, 64)
    stone = (108, 116, 132)
    crystal = (164, 112, 228)
    bright = (224, 196, 255)
    paint_box(c, 0, 0, 8, 8, 8, stone, rng, 12)
    c.rect(9, 11, 2, 1, (*bright, 255))
    c.rect(13, 11, 2, 1, (*bright, 255))
    paint_box(c, 16, 18, 12, 14, 8, stone, rng, 14)
    c.rect(25, 26, 10, 6, (*crystal, 255))        # chest crystal core
    c.rect(28, 27, 4, 4, (*bright, 255))
    paint_box(c, 44, 16, 5, 16, 5, shade(stone, -8)[:3], rng, 12)
    paint_box(c, 0, 20, 4, 12, 4, shade(stone, -16)[:3], rng, 10)
    paint_box(c, 36, 0, 4, 6, 4, crystal, rng, 12)  # shoulder crystal shard
    c.save(ENTITY_DIR / "crystal_golem.png")


def make_storm_hawk() -> None:
    rng = random.Random(110)
    c = Canvas(64, 64)
    body = (72, 92, 128)
    wing = (118, 146, 192)
    bolt = (162, 232, 255)
    beak = (228, 184, 64)
    paint_box(c, 0, 0, 6, 5, 6, body, rng, 10)
    c.rect(7, 7, 1, 1, (*bolt, 255))              # electric eyes
    c.rect(10, 7, 1, 1, (*bolt, 255))
    paint_box(c, 24, 0, 2, 2, 3, beak, rng, 6)    # beak
    paint_box(c, 16, 16, 6, 6, 10, body, rng, 10) # torso
    paint_box(c, 0, 32, 12, 2, 6, wing, rng, 12)  # wings
    c.rect(6, 39, 12, 1, (*bolt, 255))            # lightning wing edge
    paint_box(c, 36, 32, 4, 1, 8, shade(body, -14)[:3], rng, 10)  # tail
    paint_box(c, 44, 16, 2, 4, 2, beak, rng, 6)   # talons
    c.save(ENTITY_DIR / "storm_hawk.png")


# Classic blocky Minecraft spawn egg silhouette mask (16x16)
EGG_ROWS = [
    "................",
    "................",
    "......XXXX......",
    ".....XXXXXX.....",
    "....XXXXXXXX....",
    "...XXXXXXXXXX...",
    "...XXXXXXXXXX...",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "...XXXXXXXXXX...",
    "...XXXXXXXXXX...",
    "....XXXXXXXX....",
    ".....XXXXXX.....",
    "................",
]


def make_egg(name: str, primary: tuple[int, int, int], spot: tuple[int, int, int], seed: int) -> None:
    rng = random.Random(seed)
    c = Canvas(16, 16, (0, 0, 0, 0))
    for y, row in enumerate(EGG_ROWS):
        for x, ch in enumerate(row):
            if ch != "X":
                continue
            # Edge shading for crisp vanilla look
            border = (
                y == 0 or EGG_ROWS[y - 1][x] != "X"
                or y == 15 or EGG_ROWS[y + 1][x] != "X"
                or x == 0 or row[x - 1] != "X"
                or x == 15 or row[x + 1] != "X"
            )
            highlight = (x in (5, 6) and y in (4, 5, 6))
            col = primary
            if border:
                col = shade(primary, -42)[:3]
            elif highlight:
                col = shade(primary, 36)[:3]
            else:
                d = rng.randint(-10, 10)
                col = (max(0, min(255, primary[0] + d)), max(0, min(255, primary[1] + d)), max(0, min(255, primary[2] + d)))
            c.set(x, y, (*col, 255))
    # Distinct speckle clusters
    for _ in range(9):
        sx = rng.randint(4, 11)
        sy = rng.randint(4, 12)
        if EGG_ROWS[sy][sx] == "X":
            c.set(sx, sy, (*spot, 255))
            if sx + 1 < 16 and EGG_ROWS[sy][sx + 1] == "X" and rng.random() < 0.55:
                c.set(sx + 1, sy, (*spot, 255))
    c.save(ITEM_DIR / f"{name}_spawn_egg.png")


def main() -> None:
    make_wizard("shadow_wizard", (42, 34, 68), (156, 86, 224), (112, 104, 128), (192, 118, 255), 101)
    make_wizard("ember_wizard", (118, 34, 24), (248, 168, 42), (98, 68, 62), (255, 214, 72), 102)
    make_skeleton_army()
    make_bone_dog()
    make_boggart()
    make_frog_warrior()
    make_thorn_treant()
    make_sporeling()
    make_crystal_golem()
    make_storm_hawk()

    eggs = [
        ("shadow_wizard", (46, 36, 74), (178, 102, 242), 201),
        ("ember_wizard", (134, 38, 24), (255, 194, 56), 202),
        ("skeleton_army", (196, 192, 178), (64, 72, 82), 203),
        ("bone_dog", (214, 208, 190), (206, 68, 52), 204),
        ("boggart", (78, 60, 46), (118, 148, 68), 205),
        ("frog_warrior", (72, 134, 62), (224, 194, 76), 206),
        ("thorn_treant", (82, 58, 40), (74, 132, 56), 207),
        ("sporeling", (124, 68, 148), (198, 232, 128), 208),
        ("crystal_golem", (112, 120, 138), (186, 118, 244), 209),
        ("storm_hawk", (72, 92, 128), (162, 232, 255), 210),
    ]
    for name, primary, spot, seed in eggs:
        make_egg(name, primary, spot, seed)

    print(f"Generated 10 entity textures in {ENTITY_DIR} and 10 spawn egg textures in {ITEM_DIR}")


if __name__ == "__main__":
    main()
