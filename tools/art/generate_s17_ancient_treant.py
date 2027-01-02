#!/usr/bin/env python3
"""Deterministic texture & preview-sheet generator for S17 (stdlib only, no PIL required).

Generates:
  - src/main/resources/assets/mage_arena/textures/entity/bosses/ancient_treant.png (128x128 RGBA)
  - docs/previews/s17-hollow-titan-oak-preview.png (980x620 RGBA contact & cross-section sheet)

Every UV box (u, v, w, h, d) matches AncientTreantModels.java 1-for-1 and is verified for strict
128x128 bounds and zero overlap before writing.
"""

from __future__ import annotations

import math
import random
import struct
import zlib
from dataclasses import dataclass
from pathlib import Path
from typing import Callable

ROOT = Path(__file__).resolve().parents[2]
OUT_TEX = ROOT / "src/main/resources/assets/mage_arena/textures/entity/bosses/ancient_treant.png"
OUT_PREVIEW = ROOT / "docs/previews/s17-hollow-titan-oak-preview.png"

TEX_SIZE = 128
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

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.write_bytes(png)


class Canvas:
    def __init__(self, w: int, h: int, bg: RGBA = (0, 0, 0, 0)) -> None:
        self.w = w
        self.h = h
        self.px: list[RGBA] = [bg] * (w * h)

    def set(self, x: int, y: int, c: RGBA) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            if c[3] == 255:
                self.px[y * self.w + x] = c
            elif c[3] > 0:
                dr, dg, db, da = self.px[y * self.w + x]
                a = c[3] / 255.0
                inv = 1.0 - a
                self.px[y * self.w + x] = (
                    int(round(c[0] * a + dr * inv)),
                    int(round(c[1] * a + dg * inv)),
                    int(round(c[2] * a + db * inv)),
                    max(da, c[3]),
                )

    def get(self, x: int, y: int) -> RGBA:
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return (0, 0, 0, 0)

    def fill_rect(self, x0: int, y0: int, x1: int, y1: int, fill: RGBA, outline: RGBA | None = None) -> None:
        for y in range(max(0, y0), min(self.h, y1)):
            for x in range(max(0, x0), min(self.w, x1)):
                if outline is not None and (x == x0 or x == x1 - 1 or y == y0 or y == y1 - 1):
                    self.set(x, y, outline)
                else:
                    self.set(x, y, fill)

    def stroke_rect(self, x0: int, y0: int, x1: int, y1: int, color: RGBA) -> None:
        for x in range(x0, x1):
            self.set(x, y0, color)
            self.set(x, y1 - 1, color)
        for y in range(y0, y1):
            self.set(x0, y, color)
            self.set(x1 - 1, y, color)

    def fill_ellipse(self, cx: int, cy: int, rx: int, ry: int, fill: RGBA, outline: RGBA | None = None) -> None:
        for y in range(cy - ry, cy + ry + 1):
            for x in range(cx - rx, cx + rx + 1):
                nx = (x - cx) / max(1, rx)
                ny = (y - cy) / max(1, ry)
                d = nx * nx + ny * ny
                if d <= 1.0:
                    if outline is not None and d >= 0.86:
                        self.set(x, y, outline)
                    else:
                        self.set(x, y, fill)

    def draw_line(self, x0: int, y0: int, x1: int, y1: int, color: RGBA, thickness: int = 1) -> None:
        steps = max(abs(x1 - x0), abs(y1 - y0), 1)
        half = thickness // 2
        for i in range(steps + 1):
            t = i / steps
            x = int(round(x0 + (x1 - x0) * t))
            y = int(round(y0 + (y1 - y0) * t))
            for dy in range(-half, half + 1):
                for dx in range(-half, half + 1):
                    if dx * dx + dy * dy <= max(1, half * half + 1):
                        self.set(x + dx, y + dy, color)

    def blit_scaled(self, src: "Canvas", dx: int, dy: int, scale: int) -> None:
        for y in range(src.h):
            for x in range(src.w):
                c = src.get(x, y)
                if c[3] == 0:
                    continue
                for sy in range(scale):
                    for sx in range(scale):
                        self.set(dx + x * scale + sx, dy + y * scale + sy, c)


# Minimal 3x5 bitmap font for clean crisp labels without PIL.
FONT_3X5: dict[str, list[str]] = {
    "A": ["010", "101", "111", "101", "101"], "B": ["110", "101", "110", "101", "110"],
    "C": ["011", "100", "100", "100", "011"], "D": ["110", "101", "101", "101", "110"],
    "E": ["111", "100", "110", "100", "111"], "F": ["111", "100", "110", "100", "100"],
    "G": ["011", "100", "101", "101", "011"], "H": ["101", "101", "111", "101", "101"],
    "I": ["111", "010", "010", "010", "111"], "J": ["001", "001", "001", "101", "010"],
    "K": ["101", "101", "110", "101", "101"], "L": ["100", "100", "100", "100", "111"],
    "M": ["101", "111", "111", "101", "101"], "N": ["110", "101", "101", "101", "101"],
    "O": ["010", "101", "101", "101", "010"], "P": ["110", "101", "110", "100", "100"],
    "Q": ["010", "101", "101", "111", "011"], "R": ["110", "101", "110", "101", "101"],
    "S": ["011", "100", "010", "001", "110"], "T": ["111", "010", "010", "010", "010"],
    "U": ["101", "101", "101", "101", "111"], "V": ["101", "101", "101", "101", "010"],
    "W": ["101", "101", "111", "111", "101"], "X": ["101", "101", "010", "101", "101"],
    "Y": ["101", "101", "010", "010", "010"], "Z": ["111", "001", "010", "100", "111"],
    "0": ["111", "101", "101", "101", "111"], "1": ["010", "110", "010", "010", "111"],
    "2": ["110", "001", "010", "100", "111"], "3": ["110", "001", "010", "001", "110"],
    "4": ["101", "101", "111", "001", "001"], "5": ["111", "100", "110", "001", "110"],
    "6": ["011", "100", "111", "101", "111"], "7": ["111", "001", "010", "010", "010"],
    "8": ["111", "101", "111", "101", "111"], "9": ["111", "101", "111", "001", "110"],
    "-": ["000", "000", "111", "000", "000"], "+": ["000", "010", "111", "010", "000"],
    ":": ["000", "010", "000", "010", "000"], "=": ["000", "111", "000", "111", "000"],
    ".": ["000", "000", "000", "000", "010"], ",": ["000", "000", "000", "010", "100"],
    "/": ["001", "001", "010", "100", "100"], "(": ["010", "100", "100", "100", "010"],
    ")": ["010", "001", "001", "001", "010"], " ": ["000", "000", "000", "000", "000"],
}


def draw_text(canvas: Canvas, x: int, y: int, text: str, color: RGBA, scale: int = 2) -> None:
    cx = x
    for ch in text.upper():
        glyph = FONT_3X5.get(ch, FONT_3X5[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "1":
                    for sy in range(scale):
                        for sx in range(scale):
                            canvas.set(cx + gx * scale + sx, y + gy * scale + sy, color)
        cx += 4 * scale


@dataclass(frozen=True)
class BoxUV:
    name: str
    u: int
    v: int
    w: int
    h: int
    d: int

    @property
    def rect(self) -> tuple[int, int, int, int]:
        return (self.u, self.v, self.u + 2 * (self.d + self.w), self.v + self.d + self.h)

    def faces(self) -> dict[str, tuple[int, int, int, int]]:
        u, v, w, h, d = self.u, self.v, self.w, self.h, self.d
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + 2 * d + w, v + d, w, h),
        }


# EXACT match with AncientTreantModels.java
BOXES: list[BoxUV] = [
    BoxUV("crown_lo", 0, 0, 24, 8, 18),
    BoxUV("arm", 85, 0, 8, 18, 8),
    BoxUV("trunk", 0, 27, 18, 26, 13),
    BoxUV("head", 63, 27, 14, 12, 12),
    BoxUV("crown_hi", 0, 67, 16, 7, 12),
    BoxUV("forearm", 57, 67, 9, 16, 9),
    BoxUV("horn", 94, 67, 4, 10, 4),
    BoxUV("thorn", 111, 67, 4, 7, 4),
    BoxUV("leg", 0, 93, 9, 16, 9),
    BoxUV("foot", 37, 93, 11, 5, 13),
    BoxUV("heart_core", 86, 93, 7, 8, 2),
]


def assert_uv_packing(boxes: list[BoxUV]) -> None:
    for b in boxes:
        x0, y0, x1, y1 = b.rect
        if x0 < 0 or y0 < 0 or x1 > TEX_SIZE or y1 > TEX_SIZE:
            raise ValueError(f"UV box '{b.name}' out of bounds: {b.rect} vs {TEX_SIZE}")
    for i in range(len(boxes)):
        a = boxes[i]
        ax0, ay0, ax1, ay1 = a.rect
        for j in range(i + 1, len(boxes)):
            b = boxes[j]
            bx0, by0, bx1, by1 = b.rect
            if ax0 < bx1 and ax1 > bx0 and ay0 < by1 and ay1 > by0:
                raise ValueError(f"UV overlap between '{a.name}' {a.rect} and '{b.name}' {b.rect}")


def clamp(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade(rgb: RGB, factor: float) -> RGBA:
    return (clamp(rgb[0] * factor), clamp(rgb[1] * factor), clamp(rgb[2] * factor), 255)


def mix(a: RGB, b: RGB, t: float) -> RGB:
    return (clamp(a[0] + (b[0] - a[0]) * t), clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t))


def paint_face(
    canvas: Canvas, x0: int, y0: int, w: int, h: int, rng: random.Random,
    fn: Callable[[int, int, int, int, random.Random], RGBA]
) -> None:
    for y in range(h):
        for x in range(w):
            canvas.set(x0 + x, y0 + y, fn(x, y, w, h, rng))


BARK_DEEP: RGB = (34, 24, 15)
BARK_DARK: RGB = (47, 33, 21)
BARK_MID: RGB = (78, 54, 34)
BARK_LIGHT: RGB = (114, 82, 51)
MOSS_DARK: RGB = (39, 68, 29)
MOSS_MID: RGB = (64, 108, 42)
MOSS_BRIGHT: RGB = (103, 152, 56)
LEAF_DARK: RGB = (29, 59, 25)
LEAF_MID: RGB = (51, 98, 36)
LEAF_LIGHT: RGB = (89, 146, 52)
LEAF_GOLD: RGB = (132, 168, 62)
HEART_DARK: RGB = (92, 34, 22)
HEART_AMBER: RGB = (224, 128, 38)
HEART_CORE: RGB = (255, 220, 108)
EYE_GLOW: RGB = (255, 194, 62)
EYE_HOT: RGB = (255, 244, 180)
HORN_TIP: RGB = (128, 108, 78)


def bark_pixel(x: int, y: int, w: int, h: int, rng: random.Random, mossy_top: bool, sf: float) -> RGBA:
    ridge = math.sin((x + rng.uniform(-0.2, 0.2)) * 1.15 + math.sin(y * 0.35) * 0.7)
    t = max(0.0, min(1.0, 0.5 + 0.38 * ridge + rng.uniform(-0.10, 0.10)))
    if t < 0.35:
        col = mix(BARK_DEEP, BARK_DARK, t / 0.35)
    elif t < 0.75:
        col = mix(BARK_DARK, BARK_MID, (t - 0.35) / 0.40)
    else:
        col = mix(BARK_MID, BARK_LIGHT, (t - 0.75) / 0.25)
    if (x * 7 + y) % 19 == 0 and y % 4 != 0:
        col = mix(col, BARK_DEEP, 0.55)
    if x == 0 or x == w - 1 or y == h - 1:
        col = mix(col, BARK_DEEP, 0.22)
    if mossy_top and y < max(2, h // 4) and rng.random() < (0.72 - y * 0.15):
        col = mix(MOSS_DARK, MOSS_MID, rng.uniform(0.2, 1.0))
        if y == 0 and rng.random() < 0.45:
            col = MOSS_BRIGHT
    return shade(col, sf)


def foliage_pixel(x: int, y: int, w: int, h: int, rng: random.Random, sf: float) -> RGBA:
    cluster = math.sin(x * 0.85) * math.cos(y * 0.95) + rng.uniform(-0.45, 0.45)
    if cluster < -0.35:
        col = LEAF_DARK
    elif cluster < 0.25:
        col = LEAF_MID
    elif cluster < 0.78:
        col = LEAF_LIGHT
    else:
        col = LEAF_GOLD
    if y == h - 1:
        col = mix(col, LEAF_DARK, 0.45)
    return shade(col, sf)


def build_texture() -> Canvas:
    assert_uv_packing(BOXES)
    rng = random.Random(171717)
    tex = Canvas(TEX_SIZE, TEX_SIZE, (0, 0, 0, 0))
    face_shade = {"top": 1.12, "bottom": 0.72, "front": 1.02, "back": 0.86, "left": 0.92, "right": 0.90}

    for box in BOXES:
        for fname, (fx, fy, fw, fh) in box.faces().items():
            sf = face_shade[fname]
            if box.name in ("crown_lo", "crown_hi"):
                paint_face(tex, fx, fy, fw, fh, rng, lambda x, y, w, h, r, s=sf: foliage_pixel(x, y, w, h, r, s))
            elif box.name == "heart_core":
                def heart_fn(x: int, y: int, w: int, h: int, r: random.Random, fn: str = fname, s: float = sf) -> RGBA:
                    if fn != "front":
                        return shade(HEART_DARK, s)
                    dx = (x - (w - 1) / 2.0) / max(1.0, w / 2.0)
                    dy = (y - (h - 1) / 2.0) / max(1.0, h / 2.0)
                    dist = math.sqrt(dx * dx + dy * dy)
                    if dist < 0.42:
                        return (*HEART_CORE, 255)
                    if dist < 0.78:
                        return (*mix(HEART_AMBER, HEART_CORE, (0.78 - dist) / 0.36), 255)
                    return shade(HEART_DARK, 1.0 + r.uniform(-0.08, 0.08))
                paint_face(tex, fx, fy, fw, fh, rng, heart_fn)
            elif box.name in ("horn", "thorn"):
                def horn_fn(x: int, y: int, w: int, h: int, r: random.Random, bn: str = box.name, s: float = sf) -> RGBA:
                    t = 1.0 - (y / max(1.0, h - 1))
                    base = mix(BARK_MID, HORN_TIP if bn == "horn" else MOSS_BRIGHT, t * 0.8)
                    if x == 0 or x == w - 1:
                        base = mix(base, BARK_DEEP, 0.28)
                    return shade(mix(base, BARK_LIGHT, max(0.0, min(1.0, r.uniform(0.0, 0.14)))), s)
                paint_face(tex, fx, fy, fw, fh, rng, horn_fn)
            elif box.name == "head":
                def head_fn(x: int, y: int, w: int, h: int, r: random.Random, fn: str = fname, s: float = sf) -> RGBA:
                    col = bark_pixel(x, y, w, h, r, fn != "bottom", s)
                    if fn == "front":
                        if y == 3 and 2 <= x <= w - 3:
                            return shade(BARK_DEEP, 0.95)
                        if y in (4, 5) and (x in (3, 4) or x in (w - 5, w - 4)):
                            return (*(EYE_HOT if (y == 4 and x in (3, w - 4)) else EYE_GLOW), 255)
                        if 8 <= y <= 10 and 4 <= x <= w - 5:
                            if y == 9 and 5 <= x <= w - 6:
                                return (*mix(HEART_DARK, HEART_AMBER, 0.35), 255)
                            return (*BARK_DEEP, 255)
                        if y in (6, 7) and x in (1, w - 2):
                            return shade(MOSS_MID, 1.0)
                    return col
                paint_face(tex, fx, fy, fw, fh, rng, head_fn)
            elif box.name == "trunk":
                def trunk_fn(x: int, y: int, w: int, h: int, r: random.Random, fn: str = fname, s: float = sf) -> RGBA:
                    col = bark_pixel(x, y, w, h, r, fn in ("front", "back", "left", "right"), s)
                    if fn == "front":
                        dx = abs(x - (w - 1) / 2.0)
                        dy = abs(y - 12.0)
                        if dx < 4.5 and dy < 5.5:
                            return (*mix(BARK_DEEP, HEART_DARK, 0.45), 255)
                        if dy < 3.5 and 5.2 <= dx <= 6.2 and y % 2 == 0:
                            return (*mix(MOSS_BRIGHT, HEART_AMBER, 0.5), 255)
                    return col
                paint_face(tex, fx, fy, fw, fh, rng, trunk_fn)
            else:
                mossy = box.name in ("arm", "forearm", "leg", "foot") and fname in ("top", "front", "left", "right")
                paint_face(tex, fx, fy, fw, fh, rng, lambda x, y, w, h, r, m=mossy, s=sf: bark_pixel(x, y, w, h, r, m, s))
    return tex


def sample_avg(tex: Canvas, box: BoxUV, fname: str) -> RGBA:
    fx, fy, fw, fh = box.faces()[fname]
    rs = gs = bs = n = 0
    for y in range(fy, fy + fh):
        for x in range(fx, fx + fw):
            r, g, b, _ = tex.get(x, y)
            rs += r; gs += g; bs += b; n += 1
    return (rs // max(1, n), gs // max(1, n), bs // max(1, n), 255)


def draw_boss_ortho(canvas: Canvas, tex: Canvas, ox: int, oy: int, scale: int, view: str) -> None:
    by = {b.name: b for b in BOXES}

    def rect(x: float, y: float, w: float, h: float, box_name: str, face: str) -> None:
        c = sample_avg(tex, by[box_name], face)
        canvas.fill_rect(
            ox + int(round(x * scale)), oy + int(round(y * scale)),
            ox + int(round((x + w) * scale)), oy + int(round((y + h) * scale)),
            c, (18, 16, 14, 255),
        )

    if view in ("front", "back"):
        rect(-8, -49, 16, 7, "crown_hi", view)
        rect(-12, -42, 24, 8, "crown_lo", view)
        rect(-11, -40, 4, 10, "horn", view)
        rect(7, -40, 4, 10, "horn", view)
        rect(-7, -34, 14, 12, "head", view)
        rect(-9, -22, 18, 26, "trunk", view)
        if view == "front":
            rect(-3.5, -14, 7, 8, "heart_core", "front")
            canvas.fill_rect(ox - 4 * scale, oy - 30 * scale, ox - 2 * scale, oy - 28 * scale, (*EYE_GLOW, 255))
            canvas.fill_rect(ox + 2 * scale, oy - 30 * scale, ox + 4 * scale, oy - 28 * scale, (*EYE_GLOW, 255))
        rect(-17, -22, 8, 18, "arm", view)
        rect(9, -22, 8, 18, "arm", view)
        rect(-17.5, -5, 9, 16, "forearm", view)
        rect(8.5, -5, 9, 16, "forearm", view)
        rect(-10, 4, 9, 16, "leg", view)
        rect(1, 4, 9, 16, "leg", view)
        rect(-11, 19, 11, 5, "foot", view)
        rect(0, 19, 11, 5, "foot", view)
    elif view == "side":
        rect(-6, -49, 12, 7, "crown_hi", "left")
        rect(-9, -42, 18, 8, "crown_lo", "left")
        rect(-6, -34, 12, 12, "head", "left")
        rect(-6.5, -22, 13, 26, "trunk", "left")
        rect(-4.5, 4, 9, 16, "leg", "left")
        rect(-7.5, 19, 13, 5, "foot", "left")
        rect(-4, -22, 8, 18, "arm", "left")
        rect(-4.5, -5, 9, 16, "forearm", "left")
    else:
        rect(-12, -9, 24, 18, "crown_lo", "top")
        rect(-8, -6, 16, 12, "crown_hi", "top")
        rect(-17, -4, 8, 8, "arm", "top")
        rect(9, -4, 8, 8, "arm", "top")


def build_preview(tex: Canvas) -> Canvas:
    W, H = 980, 620
    c = Canvas(W, H, (22, 26, 22, 255))

    # Header
    c.fill_rect(16, 14, W - 16, 52, (34, 46, 31, 255), (74, 108, 52, 255))
    draw_text(c, 28, 28, "S17 ANCIENT TREANT (128X128 UV) + HOLLOW TITAN OAK", (235, 240, 220, 255), 2)

    # Left: texture atlas 2x + UV bounds
    c.fill_rect(16, 66, 290, 358, (16, 18, 16, 255), (66, 86, 58, 255))
    draw_text(c, 24, 74, "UV ATLAS 2X (NO OVERLAP)", (195, 220, 175, 255), 2)
    c.blit_scaled(tex, 24, 94, 2)
    for b in BOXES:
        x0, y0, x1, y1 = b.rect
        c.stroke_rect(24 + x0 * 2, 94 + y0 * 2, 24 + x1 * 2, 94 + y1 * 2, (245, 200, 90, 220))

    # Right: boss ortho projections
    c.fill_rect(304, 66, W - 16, 358, (28, 33, 27, 255), (66, 86, 58, 255))
    draw_text(c, 318, 74, "BOSS ORTHO (~4.56M TALL)", (195, 220, 175, 255), 2)
    draw_boss_ortho(c, tex, 392, 258, 3, "front")
    draw_text(c, 372, 338, "FRONT", (180, 195, 175, 255), 2)
    draw_boss_ortho(c, tex, 540, 258, 3, "side")
    draw_text(c, 524, 338, "SIDE", (180, 195, 175, 255), 2)
    draw_boss_ortho(c, tex, 688, 258, 3, "back")
    draw_text(c, 670, 338, "BACK", (180, 195, 175, 255), 2)
    draw_boss_ortho(c, tex, 855, 210, 3, "top")
    draw_text(c, 842, 338, "TOP", (180, 195, 175, 255), 2)

    # Bottom: Hollow Titan Oak vertical cross-section
    c.fill_rect(16, 372, W - 16, H - 16, (20, 24, 21, 255), (66, 86, 58, 255))
    draw_text(c, 28, 382, "HOLLOW TITAN OAK CROSS-SECTION: 130X130, -40..+90", (195, 220, 175, 255), 2)
    cx, gy = W // 2, 522
    c.fill_rect(36, gy, W - 36, H - 40, (42, 34, 26, 255))
    c.draw_line(36, gy, W - 36, gy, (92, 134, 58, 255), 2)
    for rx in (-210, -140, -70, 0, 70, 140, 210):
        c.draw_line(cx + rx // 4, gy, cx + rx, gy + 54, (82, 56, 34, 255), 5)
    c.fill_ellipse(cx, gy + 36, 58, 20, (56, 40, 26, 255), (140, 102, 58, 255))
    c.fill_rect(cx - 56, 446, cx + 56, gy + 18, (78, 54, 34, 255), (42, 28, 18, 255))
    c.fill_rect(cx - 38, 448, cx + 38, gy + 16, (32, 25, 20, 255))
    c.fill_ellipse(cx, 434, 190, 34, (42, 86, 32, 255), (74, 128, 46, 255))
    c.fill_ellipse(cx, 436, 114, 22, (32, 30, 24, 255), (112, 152, 62, 255))

    markers = [
        (cx - 28, gy + 36, (230, 180, 70, 255), "S1"),
        (cx + 12, gy - 12, (230, 180, 70, 255), "S2"),
        (cx - 14, gy - 32, (230, 180, 70, 255), "S3"),
        (cx + 10, gy - 54, (230, 180, 70, 255), "S4"),
        (cx - 10, gy - 72, (230, 180, 70, 255), "S5"),
        (cx - 122, gy + 34, (210, 70, 70, 255), "N1"),
        (cx + 118, gy - 46, (210, 70, 70, 255), "N2"),
        (cx - 135, gy - 76, (210, 70, 70, 255), "N3"),
        (cx + 148, gy + 28, (90, 200, 230, 255), "H1"),
        (cx - 115, gy - 18, (90, 200, 230, 255), "H2"),
        (cx + 145, gy - 76, (90, 200, 230, 255), "H3"),
        (cx, 434, (255, 110, 60, 255), "BOSS"),
        (cx + 52, 434, (130, 240, 120, 255), "ALT"),
    ]
    for mx, my, mc, label in markers:
        c.fill_ellipse(mx, my, 5, 5, mc)
        draw_text(c, mx + 8, my - 4, label, mc, 1)
    draw_text(c, 36, H - 34, "S1-S5 SEALS   N1-N3 NESTS   H1-H3 HIDDEN   BOSS + ALTAR", (210, 220, 200, 255), 2)
    return c


def main() -> None:
    tex = build_texture()
    write_png(OUT_TEX, tex.w, tex.h, tex.px)
    preview = build_preview(tex)
    write_png(OUT_PREVIEW, preview.w, preview.h, preview.px)
    print(f"Wrote {OUT_TEX} ({tex.w}x{tex.h})")
    print(f"Wrote {OUT_PREVIEW} ({preview.w}x{preview.h})")


if __name__ == "__main__":
    main()
