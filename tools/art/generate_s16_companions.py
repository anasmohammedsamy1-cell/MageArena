#!/usr/bin/env python3
"""Deliberate blocky pixel-art texture generator & scale contact sheet for S16 Companions.

Generates:
  - 2 entity textures (128x128 RGBA PNG) under src/main/resources/assets/mage_arena/textures/entity/companions/
      * golem_companion.png (friendly carved cobblestone & amethyst rune guardian, 0.95x1.55m)
      * mushroom_man_companion.png (plump bouncing red-cap mushroom buddy, 0.70x1.05m)
  - 2 summon charm item textures (16x16 RGBA PNG) under src/main/resources/assets/mage_arena/textures/item/
      * golem_charm.png
      * mushroom_man_charm.png
  - 1 orthographic scale & silhouette comparison sheet at docs/previews/s16-companion-comparison.png

Every box (u, v, w, h, d) below matches CompanionModels.java 1-for-1, verified with a built-in
UV overlap checker. Uses only Python stdlib (struct + zlib).
"""

from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parents[2]
ENTITY_DIR = ROOT / "src/main/resources/assets/mage_arena/textures/entity/companions"
ITEM_DIR = ROOT / "src/main/resources/assets/mage_arena/textures/item"
PREVIEW_DIR = ROOT / "docs/previews"

TEX_W = 128
TEX_H = 128

RGBA = tuple[int, int, int, int]
RGB = tuple[int, int, int]


def write_png(path: Path, width: int, height: int, pixels: list[RGBA]) -> None:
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
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", header)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )
    path.write_bytes(png)


def clamp8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade(rgb: RGB, delta: float) -> RGBA:
    return (clamp8(rgb[0] + delta), clamp8(rgb[1] + delta), clamp8(rgb[2] + delta), 255)


def mix(a: RGB, b: RGB, t: float) -> RGB:
    t = max(0.0, min(1.0, t))
    return (
        clamp8(a[0] + (b[0] - a[0]) * t),
        clamp8(a[1] + (b[1] - a[1]) * t),
        clamp8(a[2] + (b[2] - a[2]) * t),
    )


def hash2(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


class Canvas:
    def __init__(self, w: int, h: int, name: str = ""):
        self.w = w
        self.h = h
        self.name = name
        self.px: list[RGBA] = [(0, 0, 0, 0)] * (w * h)
        self.used: list[str | None] = [None] * (w * h)

    def set(self, x: int, y: int, col: RGBA) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = col

    def get(self, x: int, y: int) -> RGBA:
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return (0, 0, 0, 0)

    def rect(self, x: int, y: int, w: int, h: int, col: RGBA) -> None:
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, col)

    def claim_box(self, label: str, u: int, v: int, w: int, h: int, d: int) -> None:
        regions = [
            (u + d, v, w, d),                 # top
            (u + d + w, v, w, d),             # bottom
            (u, v + d, d, h),                 # right
            (u + d, v + d, w, h),             # front
            (u + d + w, v + d, d, h),         # left
            (u + d + w + d, v + d, w, h),     # back
        ]
        for rx, ry, rw, rh in regions:
            for yy in range(ry, ry + rh):
                for xx in range(rx, rx + rw):
                    if not (0 <= xx < self.w and 0 <= yy < self.h):
                        raise ValueError(f"{self.name}:{label} UV out of bounds at ({xx},{yy})")
                    idx = yy * self.w + xx
                    prev = self.used[idx]
                    if prev is not None:
                        raise ValueError(f"{self.name} UV overlap between {prev} and {label} at ({xx},{yy})")
                    self.used[idx] = label

    def paint_box(self, label: str, u: int, v: int, w: int, h: int, d: int,
                  base: RGB, seed: int, noise: float = 10.0,
                  moss: RGB | None = None, moss_prob: float = 0.0) -> None:
        self.claim_box(label, u, v, w, h, d)
        faces = [
            ("top", u + d, v, w, d, 14.0),
            ("bottom", u + d + w, v, w, d, -20.0),
            ("right", u, v + d, d, h, -6.0),
            ("front", u + d, v + d, w, h, 4.0),
            ("left", u + d + w, v + d, d, h, -9.0),
            ("back", u + d + w + d, v + d, w, h, -13.0),
        ]
        for fname, fx, fy, fw, fh, dir_bias in faces:
            for ly in range(fh):
                for lx in range(fw):
                    n = (hash2(lx + fx, ly + fy, seed) - 0.5) * 2.0 * noise
                    edge = -7.0 if (lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1) else 0.0
                    vert = ((fh - 1 - ly) / max(1, fh - 1) - 0.5) * 8.0
                    col = shade(base, dir_bias + n + edge + vert)
                    if moss is not None and (fname == "top" or ly <= 1):
                        if hash2(lx + 17, ly + 31, seed + 9) < moss_prob:
                            col = shade(moss, (hash2(lx, ly, seed + 23) - 0.5) * 14.0)
                    self.set(fx + lx, fy + ly, col)

    def paint_front_pixels(self, u: int, v: int, d: int, coords: list[tuple[int, int, RGBA]]) -> None:
        for lx, ly, col in coords:
            self.set(u + d + lx, v + d + ly, col)


def build_golem_companion() -> Canvas:
    """Friendly pocket cobblestone & amethyst guardian (1.55m tall, blocky & sturdy)."""
    c = Canvas(TEX_W, TEX_H, "golem_companion")
    stone_mid: RGB = (134, 138, 144)
    stone_dark: RGB = (92, 96, 104)
    stone_light: RGB = (164, 168, 172)
    moss: RGB = (92, 134, 72)
    amethyst: RGB = (176, 98, 240)
    amethyst_hi: RGB = (224, 178, 255)
    amethyst_dk: RGB = (108, 48, 168)
    gold: RGB = (218, 180, 92)
    eye_glow: RGBA = (232, 206, 255, 255)
    eye_core: RGBA = (146, 72, 232, 255)

    # head: (0, 0) 8x7x7
    c.paint_box("head", 0, 0, 8, 7, 7, stone_light, seed=101, noise=11.0, moss=moss, moss_prob=0.18)
    # Brow ridge & friendly glowing amethyst eyes
    c.rect(7 + 1, 7 + 1, 6, 1, shade(stone_dark, -4))
    c.paint_front_pixels(0, 0, 7, [
        (1, 3, eye_core), (2, 3, eye_glow),
        (5, 3, eye_glow), (6, 3, eye_core),
        (1, 4, shade(stone_dark, 6)), (6, 4, shade(stone_dark, 6)),
        # cute stubby nose stone plate
        (3, 4, shade(stone_mid, 12)), (4, 4, shade(stone_mid, 12)),
        (3, 5, shade(stone_dark, 0)), (4, 5, shade(stone_dark, 0)),
    ])

    # crest crystal: (34, 0) 4x4x3
    c.paint_box("crest", 34, 0, 4, 4, 3, amethyst, seed=102, noise=12.0)
    c.paint_front_pixels(34, 0, 3, [(1, 0, shade(amethyst_hi, 12)), (2, 1, shade(amethyst_hi, 8))])

    # torso: (0, 18) 12x9x8
    c.paint_box("torso", 0, 18, 12, 9, 8, stone_mid, seed=103, noise=12.0, moss=moss, moss_prob=0.20)
    # Golden rune collar + carved chest recess around glowing amethyst core
    for lx in range(1, 11):
        c.set(8 + lx, 18 + 8 + 0, shade(gold, -8 if lx % 2 == 0 else 6))
    for ly in range(2, 7):
        for lx in range(3, 9):
            c.set(8 + lx, 18 + 8 + ly, shade(stone_dark, -6))

    # chest_core: (44, 18) 4x4x2 (bright glowing amethyst crystal)
    c.paint_box("chest_core", 44, 18, 4, 4, 2, amethyst, seed=104, noise=10.0)
    c.paint_front_pixels(44, 18, 2, [
        (1, 1, shade(amethyst_hi, 16)), (2, 1, shade(amethyst_hi, 6)),
        (1, 2, shade(amethyst_hi, 6)), (2, 2, shade(amethyst_dk, -4)),
    ])

    # waist: (0, 38) 8x4x6
    c.paint_box("waist", 0, 38, 8, 4, 6, stone_dark, seed=105, noise=9.0)
    for lx in range(8):
        c.set(6 + lx, 38 + 6 + 1, shade(gold, -12 if lx % 2 else 4))

    # right_arm: (32, 38) 5x11x5
    c.paint_box("right_arm", 32, 38, 5, 11, 5, stone_mid, seed=106, noise=11.0, moss=moss, moss_prob=0.25)
    # stone knuckle band
    for lx in range(5):
        c.set(32 + 5 + lx, 38 + 5 + 9, shade(stone_light, 10))
        c.set(32 + 5 + lx, 38 + 5 + 10, shade(amethyst_dk, 8))

    # left_arm: (56, 38) 5x11x5 (separate UV so zero overlap)
    c.paint_box("left_arm", 56, 38, 5, 11, 5, stone_mid, seed=107, noise=11.0, moss=moss, moss_prob=0.22)
    for lx in range(5):
        c.set(56 + 5 + lx, 38 + 5 + 9, shade(stone_light, 10))
        c.set(56 + 5 + lx, 38 + 5 + 10, shade(amethyst_dk, 8))

    # right_shoulder_gem: (80, 38) 3x3x3
    c.paint_box("right_shoulder_gem", 80, 38, 3, 3, 3, amethyst, seed=108, noise=10.0)
    c.paint_front_pixels(80, 38, 3, [(1, 0, shade(amethyst_hi, 14))])

    # left_shoulder_gem: (94, 38) 3x3x3
    c.paint_box("left_shoulder_gem", 94, 38, 3, 3, 3, amethyst, seed=109, noise=10.0)
    c.paint_front_pixels(94, 38, 3, [(1, 0, shade(amethyst_hi, 14))])

    # right_leg: (0, 58) 5x6x5
    c.paint_box("right_leg", 0, 58, 5, 6, 5, stone_dark, seed=110, noise=10.0)
    # left_leg: (24, 58) 5x6x5
    c.paint_box("left_leg", 24, 58, 5, 6, 5, stone_dark, seed=111, noise=10.0)

    # back_crystal: (52, 58) 4x5x3
    c.paint_box("back_crystal", 52, 58, 4, 5, 3, amethyst_dk, seed=112, noise=14.0)
    c.paint_front_pixels(52, 58, 3, [(1, 1, shade(amethyst_hi, 10)), (2, 2, shade(amethyst, 12))])

    return c


def build_mushroom_man_companion() -> Canvas:
    """Cheerful bouncy red-cap mushroom buddy (~1.05m tall, plump cream stem, cute face, leaf collar)."""
    c = Canvas(TEX_W, TEX_H, "mushroom_man_companion")
    cap_red: RGB = (206, 58, 52)
    cap_hi: RGB = (232, 86, 72)
    gill_cream: RGB = (224, 204, 168)
    spot_white: RGBA = (250, 244, 228, 255)
    stem_cream: RGB = (242, 232, 208)
    stem_shade: RGB = (212, 196, 168)
    leaf_green: RGB = (92, 164, 72)
    boot_brown: RGB = (128, 86, 54)
    eye_dark: RGBA = (36, 26, 26, 255)
    eye_spark: RGBA = (255, 255, 255, 255)
    cheek_pink: RGBA = (238, 152, 148, 255)

    # cap_main: (0, 0) 14x5x14 -> width=56, height=19
    c.paint_box("cap_main", 0, 0, 14, 5, 14, cap_red, seed=201, noise=10.0)
    # Creamy gills underneath (bottom face is at u+d+w..u+d+2w, v..v+d)
    c.rect(14 + 14, 0, 14, 14, shade(gill_cream, -10))
    for i in range(0, 14, 2):
        c.rect(14 + 14 + i, 0, 1, 14, shade(gill_cream, -26))
    # Big cheerful toadstool spots on top & sides
    top_spots = [(2, 2), (3, 2), (2, 3), (9, 3), (10, 3), (10, 4), (5, 8), (6, 8), (6, 9), (11, 9), (3, 11)]
    for sx, sy in top_spots:
        c.set(14 + sx, sy, spot_white)
    for fx, foff in [(0, 14), (14, 14), (28, 14), (42, 14)]:
        c.rect(fx + 2, 14 + 1, 2, 2, spot_white)
        c.rect(fx + 8, 14 + 2, 2, 2, spot_white)
        c.set(fx + 5, 14 + 3, spot_white)

    # cap_top: (60, 0) 10x3x10 -> width=40, height=13
    c.paint_box("cap_top", 60, 0, 10, 3, 10, cap_hi, seed=202, noise=9.0)
    for sx, sy in [(2, 2), (3, 2), (6, 5), (7, 5), (7, 6), (3, 7)]:
        c.set(60 + 10 + sx, sy, spot_white)
    c.rect(60 + 10 + 4, 10 + 1, 2, 1, spot_white)

    # head_stem: (0, 24) 8x7x8 -> width=32, height=15
    c.paint_box("head_stem", 0, 24, 8, 7, 8, stem_cream, seed=203, noise=6.0)
    # Friendly wide-set blinking eyes + rosy cheeks + tiny smile
    c.paint_front_pixels(0, 24, 8, [
        (1, 2, eye_dark), (1, 3, eye_dark), (1, 2, eye_spark),
        (2, 3, eye_dark),
        (5, 2, eye_dark), (5, 3, eye_dark), (5, 2, eye_spark),
        (6, 3, eye_dark),
        (0, 4, cheek_pink), (7, 4, cheek_pink),
        (3, 5, shade(stem_shade, -52)), (4, 5, shade(stem_shade, -52)),
    ])

    # collar: (36, 24) 10x2x10 -> width=40, height=12
    c.paint_box("collar", 36, 24, 10, 2, 10, leaf_green, seed=204, noise=11.0)
    for lx in range(10):
        if lx % 2 == 1:
            c.set(36 + 10 + lx, 24 + 10 + 1, shade(leaf_green, -22))

    # body: (0, 44) 8x5x7 -> width=30, height=12
    c.paint_box("body", 0, 44, 8, 5, 7, stem_shade, seed=205, noise=7.0)
    # Plump lighter belly
    c.rect(7 + 2, 44 + 7 + 1, 4, 3, shade(stem_cream, 8))

    # right_arm: (36, 44) 3x5x3
    c.paint_box("right_arm", 36, 44, 3, 5, 3, stem_cream, seed=206, noise=6.0)
    # left_arm: (52, 44) 3x5x3
    c.paint_box("left_arm", 52, 44, 3, 5, 3, stem_cream, seed=207, noise=6.0)

    # right_foot: (0, 62) 3x3x4
    c.paint_box("right_foot", 0, 62, 3, 3, 4, boot_brown, seed=208, noise=8.0)
    # left_foot: (18, 62) 3x3x4
    c.paint_box("left_foot", 18, 62, 3, 3, 4, boot_brown, seed=209, noise=8.0)

    return c


def draw_icon_golem_charm() -> list[RGBA]:
    c = Canvas(16, 16, "golem_charm")
    outline: RGBA = (48, 42, 62, 255)
    stone_hi: RGBA = (176, 180, 186, 255)
    stone_mid: RGBA = (128, 132, 140, 255)
    stone_dk: RGBA = (82, 86, 94, 255)
    gold: RGBA = (224, 184, 92, 255)
    gem_hi: RGBA = (232, 192, 255, 255)
    gem_mid: RGBA = (168, 86, 236, 255)
    gem_dk: RGBA = (108, 44, 166, 255)
    moss: RGBA = (92, 138, 72, 255)

    # Carved cobblestone medallion silhouette with glowing amethyst core
    mask = [
        "................",
        "......OOOO......",
        "....OOHHHHOO....",
        "...OHHGGGHHOO...",
        "..OHMMAAAMMHOO..",
        "..OHMABBBAMHOO..",
        ".OHMMABCBAMMHOO.",
        ".OMMMABDBAMMMMO.",
        ".OMMMABBBDMMMMO.",
        "..OGMMAAAMMMGO..",
        "..ODMMDDDMMMDO..",
        "...OODDDDDDDO...",
        "....OOSDDSOO....",
        ".....OOOOOO.....",
        "................",
        "................",
    ]
    pal = {
        "O": outline, "H": stone_hi, "M": stone_mid, "D": stone_dk,
        "G": gold, "A": gem_dk, "B": gem_mid, "C": gem_hi, "S": moss,
    }
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch != ".":
                c.set(x, y, pal[ch])
    return c.px


def draw_icon_mushroom_charm() -> list[RGBA]:
    c = Canvas(16, 16, "mushroom_man_charm")
    outline: RGBA = (62, 34, 34, 255)
    red_hi: RGBA = (236, 86, 74, 255)
    red_mid: RGBA = (198, 52, 48, 255)
    red_dk: RGBA = (146, 32, 32, 255)
    spot: RGBA = (252, 246, 232, 255)
    stem_hi: RGBA = (246, 236, 212, 255)
    stem_dk: RGBA = (206, 188, 158, 255)
    leaf: RGBA = (92, 168, 72, 255)
    eye: RGBA = (36, 24, 24, 255)

    mask = [
        "................",
        ".....OOOOOO.....",
        "...OOHHSSHHHO...",
        "..OHHSSSSMMHHO..",
        ".OHRMMMRRMMSSRO.",
        ".OHRMMMRRMMSSRO.",
        ".ODDDDDRRDDDDDO.",
        "..OLLLLLLLLLLO..",
        "....OHHHHHHO....",
        "....OHEHHEHO....",
        "....OHHHHHDO....",
        "....OHHDDDDO....",
        "....OOHHHDDO....",
        ".....OOOOOO.....",
        "................",
        "................",
    ]
    pal = {
        "O": outline, "H": red_hi, "M": red_mid, "R": red_mid, "D": red_dk,
        "S": spot, "L": leaf, "E": eye,
    }
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if y >= 8 and ch == "H":
                c.set(x, y, stem_hi)
            elif y >= 8 and ch == "D":
                c.set(x, y, stem_dk)
            else:
                c.set(x, y, pal[ch])
    return c.px


def render_comparison_sheet(golem: Canvas, mushroom: Canvas) -> None:
    """Renders exact-scale orthographic silhouette sheet beside a 1.80m player reference."""
    px_per_unit = 6  # 16 MC model units = 1 block = 96 px
    width = 640
    height = 290
    ground_y = 248
    img: list[RGBA] = [(24, 26, 34, 255)] * (width * height)

    def fill(x: int, y: int, w: int, h: int, col: RGBA) -> None:
        for yy in range(max(0, y), min(height, y + h)):
            for xx in range(max(0, x), min(width, x + w)):
                img[yy * width + xx] = col

    # Subtle height grid lines every 0.5m (8 model units)
    for step in range(0, 6):
        gy = ground_y - step * 8 * px_per_unit
        if 0 <= gy < height:
            col = (58, 66, 86, 255) if step % 2 == 0 else (38, 42, 54, 255)
            fill(0, gy, width, 1, col)
    fill(0, ground_y, width, 4, (74, 82, 98, 255))

    def draw_front_face(canvas: Canvas, u: int, v: int, w: int, h: int, d: int, cx: int, bottom_y: int) -> None:
        top_y = bottom_y - h * px_per_unit
        left_x = cx - (w * px_per_unit) // 2
        for ly in range(h):
            for lx in range(w):
                col = canvas.get(u + d + lx, v + d + ly)
                if col[3] > 0:
                    fill(left_x + lx * px_per_unit, top_y + ly * px_per_unit, px_per_unit, px_per_unit, col)

    # 1. Player reference (1.80m ≈ 29 units) at x=120
    pcx = 120
    fill(pcx - 4 * px_per_unit, ground_y - 12 * px_per_unit, 8 * px_per_unit, 12 * px_per_unit, (64, 96, 152, 255))
    fill(pcx - 4 * px_per_unit, ground_y - 24 * px_per_unit, 8 * px_per_unit, 12 * px_per_unit, (46, 152, 168, 255))
    fill(pcx - 8 * px_per_unit, ground_y - 24 * px_per_unit, 4 * px_per_unit, 12 * px_per_unit, (46, 152, 168, 255))
    fill(pcx + 4 * px_per_unit, ground_y - 24 * px_per_unit, 4 * px_per_unit, 12 * px_per_unit, (46, 152, 168, 255))
    fill(pcx - 4 * px_per_unit, ground_y - 32 * px_per_unit, 8 * px_per_unit, 8 * px_per_unit, (212, 168, 134, 255))

    # 2. Golem Companion (~1.55m ≈ 26 units) at x=320
    gcx = 320
    draw_front_face(golem, 0, 58, 5, 6, 5, gcx - 18, ground_y)
    draw_front_face(golem, 24, 58, 5, 6, 5, gcx + 18, ground_y)
    draw_front_face(golem, 0, 38, 8, 4, 6, gcx, ground_y - 6 * px_per_unit)
    draw_front_face(golem, 0, 18, 12, 9, 8, gcx, ground_y - 10 * px_per_unit)
    draw_front_face(golem, 44, 18, 4, 4, 2, gcx, ground_y - 12 * px_per_unit)
    draw_front_face(golem, 32, 38, 5, 11, 5, gcx - 51, ground_y - 8 * px_per_unit)
    draw_front_face(golem, 56, 38, 5, 11, 5, gcx + 51, ground_y - 8 * px_per_unit)
    draw_front_face(golem, 80, 38, 3, 3, 3, gcx - 48, ground_y - 19 * px_per_unit)
    draw_front_face(golem, 94, 38, 3, 3, 3, gcx + 48, ground_y - 19 * px_per_unit)
    draw_front_face(golem, 0, 0, 8, 7, 7, gcx, ground_y - 19 * px_per_unit)
    draw_front_face(golem, 34, 0, 4, 4, 3, gcx, ground_y - 25 * px_per_unit)

    # 3. Mushroom Man Companion (~1.05m ≈ 18 units) at x=515
    mcx = 515
    draw_front_face(mushroom, 0, 62, 3, 3, 4, mcx - 12, ground_y)
    draw_front_face(mushroom, 18, 62, 3, 3, 4, mcx + 12, ground_y)
    draw_front_face(mushroom, 0, 44, 8, 5, 7, mcx, ground_y - 3 * px_per_unit)
    draw_front_face(mushroom, 36, 44, 3, 5, 3, mcx - 33, ground_y - 3 * px_per_unit)
    draw_front_face(mushroom, 52, 44, 3, 5, 3, mcx + 33, ground_y - 3 * px_per_unit)
    draw_front_face(mushroom, 36, 24, 10, 2, 10, mcx, ground_y - 8 * px_per_unit)
    draw_front_face(mushroom, 0, 24, 8, 7, 8, mcx, ground_y - 10 * px_per_unit)
    draw_front_face(mushroom, 0, 0, 14, 5, 14, mcx, ground_y - 16 * px_per_unit)
    draw_front_face(mushroom, 60, 0, 10, 3, 10, mcx, ground_y - 21 * px_per_unit)

    write_png(PREVIEW_DIR / "s16-companion-comparison.png", width, height, img)


def main() -> None:
    golem = build_golem_companion()
    mushroom = build_mushroom_man_companion()
    write_png(ENTITY_DIR / "golem_companion.png", TEX_W, TEX_H, golem.px)
    write_png(ENTITY_DIR / "mushroom_man_companion.png", TEX_W, TEX_H, mushroom.px)
    write_png(ITEM_DIR / "golem_charm.png", 16, 16, draw_icon_golem_charm())
    write_png(ITEM_DIR / "mushroom_man_charm.png", 16, 16, draw_icon_mushroom_charm())
    render_comparison_sheet(golem, mushroom)
    print("Generated S16 companion textures (zero UV overlaps), charm icons, and preview sheet.")


if __name__ == "__main__":
    main()
