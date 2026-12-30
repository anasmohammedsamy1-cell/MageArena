#!/usr/bin/env python3
"""
S11 feedback-pass art generator (pure stdlib).

Produces, for each of the 7 Spell Essence Fruit species:
  - an animated 16x64 item icon strip (4 frames) + .png.mcmeta under
    assets/mage_arena/textures/item/<species>.png
  - animated 16x64 crop stage strips (4 frames) + .png.mcmeta under
    assets/mage_arena/textures/block/<species>_crop_stage{0..3}.png
and the violet Fire Ball orb/core/ring textures (hue-shifted recolors of the
existing fire ball textures) used by Rock Soup tier-3 Fire Ball visuals.

Animation model: each base map is drawn in 4 frames. Pixels whose palette
entry kind is "glow" pulse through a brightness cycle; "spark" pixels pulse
with a per-pixel phase so glints drift. Voidcap additionally draws two motes
orbiting its cap. Frame order is the vertical strip order; .mcmeta lists
frames [0,1,2,3] with a frametime in ticks.

Also writes a contact sheet to docs/art-preview/s11_feedback_contact.png
(frame 0 and frame 2 side by side) for visual review.

Usage:  python3 tools/art/generate_s11_feedback.py
"""

from __future__ import annotations

import json
import math
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mage_arena"
PREVIEW = ROOT / "docs" / "art-preview"

GLOW_CYCLE = [1.0, 0.72, 1.28, 0.86]
SPARK_CYCLE = [0.5, 1.0, 1.45, 0.8]


def hex_rgb(h: str) -> tuple[int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


# ---------------------------------------------------------------------------
# Minimal PNG writer / reader (8-bit RGBA, color type 6)
# ---------------------------------------------------------------------------

def _chunk(typ: bytes, data: bytes) -> bytes:
    return struct.pack(">I", len(data)) + typ + data + struct.pack(
        ">I", zlib.crc32(typ + data) & 0xFFFFFFFF)


def write_png(path: Path, w: int, h: int, rows: list[list[tuple[int, int, int, int]]]) -> None:
    raw = b"".join(
        b"\x00" + b"".join(struct.pack("BBBB", *px) for px in row) for row in rows)
    png = (b"\x89PNG\r\n\x1a\n"
           + _chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
           + _chunk(b"IDAT", zlib.compress(raw))
           + _chunk(b"IEND", b""))
    path.write_bytes(png)


def read_png(path: Path) -> tuple[int, int, list[list[tuple[int, int, int, int]]]]:
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", path
    pos = 8
    idat = b""
    w = h = 0
    bit_depth = color_type = 0
    while pos < len(data):
        ln = struct.unpack(">I", data[pos:pos + 4])[0]
        typ = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + ln]
        if typ == b"IHDR":
            w, h, bit_depth, color_type = struct.unpack(">IIBB", body[:10])
        elif typ == b"IDAT":
            idat += body
        elif typ == b"IEND":
            break
        pos += 12 + ln
    assert bit_depth == 8 and color_type in (2, 6), (path, bit_depth, color_type)
    bpp = 4 if color_type == 6 else 3
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows: list[list[tuple[int, int, int, int]]] = []
    prev = bytearray(stride)
    p = 0
    for _y in range(h):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + (a + prev[i]) // 2) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i - bpp] if i >= bpp else 0
                pp = a + b - c
                pa, pb, pc = abs(pp - a), abs(pp - b), abs(pp - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        row = []
        for x in range(w):
            o = x * bpp
            if bpp == 4:
                row.append((line[o], line[o + 1], line[o + 2], line[o + 3]))
            else:
                row.append((line[o], line[o + 1], line[o + 2], 255))
        rows.append(row)
        prev = line
    return w, h, rows


def scale_brightness(px: tuple[int, int, int, int], m: float) -> tuple[int, int, int, int]:
    return (min(255, int(px[0] * m)), min(255, int(px[1] * m)),
            min(255, int(px[2] * m)), px[3])


# ---------------------------------------------------------------------------
# Frame derivation + animated sprite writing
# ---------------------------------------------------------------------------

def frames_from_map(rows_spec, palette, orbit=None):
    """palette: char -> (hex, kind) kind in {None,'glow','spark'}; '.' transparent."""
    assert len(rows_spec) == 16 and all(len(r) == 16 for r in rows_spec)
    frames = []
    for f in range(4):
        grid = []
        for y in range(16):
            row = []
            for x in range(16):
                ch = rows_spec[y][x]
                if ch == ".":
                    row.append((0, 0, 0, 0))
                    continue
                hexv, kind = palette[ch]
                r, g, b = hex_rgb(hexv)
                if kind == "glow":
                    m = GLOW_CYCLE[f]
                    r, g, b = (min(255, int(v * m)) for v in (r, g, b))
                elif kind == "spark":
                    m = SPARK_CYCLE[(f + x * 3 + y * 5) % 4]
                    r, g, b = (min(255, int(v * m)) for v in (r, g, b))
                row.append((r, g, b, 255))
            grid.append(row)
        if orbit is not None:
            cx, cy, rad, mote_char = orbit
            hexv, _kind = palette[mote_char]
            mr, mg, mb = hex_rgb(hexv)
            for k in range(2):
                ang = math.radians(f * 90 + k * 180 + 30)
                mx = int(round(cx + math.cos(ang) * rad))
                my = int(round(cy + math.sin(ang) * rad * 0.72))
                if 0 <= mx < 16 and 0 <= my < 16 and grid[my][mx][3] == 0:
                    grid[my][mx] = (mr, mg, mb, 255)
        frames.append(grid)
    return frames


def save_animated(path: Path, rows_spec, palette, frametime: int, orbit=None) -> None:
    frames = frames_from_map(rows_spec, palette, orbit)
    strip = [px for fr in frames for px in fr]
    write_png(path, 16, 64, strip)
    mcmeta = {"animation": {"frametime": frametime, "interpolate": False,
                             "frames": [0, 1, 2, 3]}}
    path.with_suffix(".png.mcmeta").write_text(json.dumps(mcmeta, indent=2) + "\n")


# ---------------------------------------------------------------------------
# Species definitions: palettes + pixel maps (16 rows of 16 chars)
# ---------------------------------------------------------------------------

def M(*rows: str) -> list[str]:
    assert len(rows) == 16, len(rows)
    for r in rows:
        assert len(r) == 16, repr(r)
    return list(rows)


SPECIES = []

# --- Ember Berry: flame-leaf berry, hot glowing core ------------------------
SPECIES.append(dict(
    id="ember_berry",
    palette={
        "k": ("#571A05", None), "r": ("#C23B0A", None), "o": ("#F0600A", None),
        "O": ("#FF9E2C", None), "G": ("#FFD23F", "glow"), "W": ("#FFF7D6", "spark"),
        "F": ("#F48C06", None), "f": ("#DC4A00", None), "s": ("#8A3B12", None),
        "t": ("#5E8C31", None), "l": ("#7CB342", None),
    },
    item=M(
        "................",
        "......FF........",
        ".....FFFF.......",
        "....FfFFFF......",
        "....FFFfFF......",
        ".....FFFF.......",
        "....kkkkkk......",
        "...koOOOOOOk....",
        "..koOOOOOOOOk...",
        "..kosGGGGsok....",
        "..kOOOGGGGOOk...",
        "...koOOOOOOk....",
        "....kkkkkkk.....",
        "................",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
        "................",
            "................",
        "................",
            "................",
        "................",
            "................",
        "................",
            "................",
        "................",
            ".......t........",
        "......tlt.......",
            ".....tlllt......",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......F........",
            "......FFt.......",
            ".....FFtt.......",
            "....kFFk.t......",
            ".....kk..ll.....",
            "......t..lt.....",
            "......tt........",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
        "......FF........",
            ".....FFFF.......",
            "....FfFFfF......",
            ".....FFFF..l....",
            "......kkk.tt....",
            ".....koOOk.lt...",
            "....koOOOk.t....",
            "....kOGGOk......",
            ".....kkkkk......",
            "......t.........",
            "......tt........",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "......FF........",
            ".....FFFF...F...",
            "....FfFFFF..FF..",
            "....FFFfFF.FF...",
            ".l...FFFF..kk...",
            "..lt.kkkkk.koOk.",
            "...lkGrrrk.koOk.",
            "..ll.kOGGkkoOk..",
            ".....kOOOk.kk...",
            "......t..kkk....",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
        ),
    ],
))

# --- Frostbloom: crystalline ice flower -------------------------------------
SPECIES.append(dict(
    id="frostbloom",
    palette={
        "k": ("#1D4E5E", None), "c": ("#7FE7F2", None), "C": ("#38BDF8", None),
        "i": ("#0EA5C4", None), "G": ("#A5F3FC", "glow"), "W": ("#E8FDFF", "spark"),
        "t": ("#2E7D6B", None), "l": ("#3FA98A", None),
    },
    item=M(
        "................",
        ".......W........",
        "......kCk.......",
        "..W...kCk...W...",
        "...c.kCCCk.c....",
        "....ckCCCk......",
        "..c.kCGGCk.c....",
        ".cCkCGGGGkCc....",
        "....kCGGGCk.....",
        "..c.kCCCCCk.c...",
        "...c.kCCCk.c....",
        "......kCk.......",
        ".......k........",
        "................",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......tt........",
            ".....tllt.......",
            "......tt........",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......c........",
            "......cCc.......",
            "......tct.......",
            ".....tlllt......",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            ".......W........",
            "......kCk.......",
            "..c..kCCCk..c...",
            "....ckCCCk......",
            ".....kCGk.......",
            "..c..ttt..c.....",
            "....tltlt.......",
            ".....ttt........",
            "......t.........",
            "................",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            ".......W........",
            "......kCk...W...",
            "..W...kCk..c....",
            "...c.kCCCk.c....",
            "....ckCCCk......",
            ".c..kCGGGDk..c.."[:16].replace("D", "C"),
            "....kCGGGCk.t...",
            "..c.ktCCCkt.l...",
            "....ttttlt......",
            ".....ttt.t......",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
        ),
    ],
))

# --- Voidcap: indigo mushroom, luminous underside, orbiting motes ------------
SPECIES.append(dict(
    id="voidcap",
    palette={
        "k": ("#1E1440", None), "v": ("#3B1D8F", None), "V": ("#6D28D9", None),
        "p": ("#A78BFA", "spark"), "G": ("#C4B5FD", "glow"), "u": ("#7C3AED", None),
        "s": ("#E9E4FF", None), "W": ("#F5F0FF", "spark"),
    },
    orbit=(7.5, 4.0, 6.0, "G"),
    item=M(
        "................",
        ".....kkkkkk.....",
        "...kkvvvvvvkk...",
        "..kvVVVVVVVVvk..",
        ".kVvVVppVVVVvVk.",
        ".kVVVVVVVVVVVVk.",
        "kvvvvvvvvvvvvvvk",
        ".kuGGGGGGGGGGuk.",
        "..kssssssssssk..",
        "...ksssssssk....",
        "...ksssssssk....",
        "....kkkkkkk.....",
        "................",
        "................",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......G........",
            "......sGs.......",
            "......sss.......",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......kkk.......",
            ".....kvvvk......",
            ".....kuuk.......",
            "......ss........",
            "......ss........",
            "......ss........",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "....kkkkkk......",
            "...kvvvvvvk.....",
            "..kvVVVVVVvk....",
            "..kuGGGGGGuk....",
            "....ssssss......",
            ".....ssss.......",
            ".....ssss.......",
            "......ss........",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "....kkkkkk......",
            "..kkvvvvvvkk....",
            ".kVvVVVVVVvVk...",
            ".kVVVVppVVVVk...",
            "kvvvvvvvvvvvvk..",
            ".kuGGGGGGGGuk...",
            "...ssssssssk....",
            "....ssssssk.....",
            "....ssssssk.....",
            ".....kkkkk......",
            "................",
            "................",
            "................",
            "................",
        ),
    ],
))

# --- Stormleaf: teal leaf, gold lightning veins ------------------------------
SPECIES.append(dict(
    id="stormleaf",
    palette={
        "k": ("#06382E", None), "t": ("#0E7569", None), "T": ("#14B8A6", None),
        "L": ("#5EEAD4", None), "G": ("#FACC15", "glow"), "g": ("#FDE68A", "spark"),
        "d": ("#065F46", None),
    },
    item=M(
        "..........LL....",
        ".........LgL....",
        "........LgGL....",
        ".......LgGtGL...",
        "......LGtGttL...",
        ".....LGtGtTGt...",
        "....LGtTGtttL...",
        "...LGtTGtttTL...",
        "..LGtTGttttTL...",
        ".LGtTGtttttT....",
        "LGtTGtttttt.....",
        "LtTGtttttt......",
        "LTTGttttt.......",
        ".kkkkkk.........",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......tt........",
            ".....tLLt.......",
            ".....tttt.......",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "....LL..........",
            ".....LtL........",
            "......LGt.......",
            ".......tt.......",
            ".......tt.......",
            "......tt........",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            ".......LL.......",
            "......LgGL......",
            ".....LGtGtL.....",
            "....LGtTGttL....",
            ".....tttttt.....",
            "......tt..LL....",
            "......tt.LgL....",
            "......tt..Gt....",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "......LL........",
            ".....LgGL.......",
            "....LGtGtL..LL..",
            "...LGtTGttTLgL..",
            "..LGtTGtttTLGt..",
            "...tttttttttt...",
            "....tt..LL.t....",
            "....tt.LgGLt....",
            "....tt.LGt.t....",
            "....tt.tt.......",
            "....tttt........",
            "................",
            "................",
            "................",
            "................",
        ),
    ],
))

# --- Dawnpetal: gold/pink sunburst flower ------------------------------------
SPECIES.append(dict(
    id="dawnpetal",
    palette={
        "k": ("#831843", None), "p": ("#F472B6", None), "P": ("#FBCFE8", None),
        "G": ("#FBBF24", "glow"), "g": ("#FDE68A", "spark"), "W": ("#FFF7ED", "spark"),
        "t": ("#65A30D", None), "l": ("#84CC16", None),
    },
    item=M(
        "................",
        "......PPPP......",
        "....PPpGGpPP....",
        "..PPpGGGGGGpPP..",
        "..PpGGGGGGGGpP..",
        "...pGGgGGgGp....",
        "....PPGGGGPP....",
        "......PPPP..l...",
        ".....tttt..ll...",
        "....tttt...llll.",
        "....tt..........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......ll........",
            ".....lltl.......",
            "......tt........",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......PP........",
            ".....PgGP.......",
            ".....tGGtt......",
            "....tlllt.......",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            ".....PPPP.......",
            "...PPpGGpPP.....",
            "..PPpGGGGpPP....",
            "...pGGGGGGp.....",
            ".....tttt.......",
            "...tllttllt.....",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            ".....PPPP.......",
            "...PPpGGpPP..P..",
            "..PPpGGGGGpPPpP.",
            "..PpGGgGGGGpPP..",
            "...pGGGGGGGp....",
            ".....PPPPPP.....",
            "......tt..l.....",
            "...tlltt.ll.l...",
            "......tt........",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
        ),
    ],
))

# --- Stonebud: jade/ochre mineral bud -----------------------------------------
SPECIES.append(dict(
    id="stonebud",
    palette={
        "k": ("#3F3F2A", None), "j": ("#4D908E", None), "J": ("#90BE6D", None),
        "o": ("#D9A441", None), "O": ("#F2C14E", None), "G": ("#B7E4C7", "glow"),
        "W": ("#F1FAEE", "spark"), "d": ("#577590", None), "t": ("#6B7F4E", None),
        "m": ("#7A8B5A", None),
    },
    item=M(
        "................",
        "......JJ........",
        ".....JOJOj......",
        "....JOjJOJO.....",
        "....JOjJOjO.....",
        "...JOOjjOOOj....",
        "...JOjjjkjOJ....",
        "..JJjjjOOjjJJ...",
        "..JJjjjjOOjjJ...",
        "...kkkkkkkkk....",
        "....tttttt......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......o........",
            "......omo.......",
            "......ttt.......",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......J........",
            "......JOj.......",
            "......tjj.......",
            ".....tmmt.......",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "......JJ........",
            ".....JOJOj......",
            ".....JOjJO......",
            "......ttt.......",
            "...tmttmt.......",
            ".....ttt........",
            ".....ttt........",
            "................",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            ".....JJ.........",
            "....JOJOj..JJ...",
            "....JOjJOJOjO...",
            "...JOjjkjOOOj...",
            "...JOjjjOOjj....",
            "....kkkkkkk.....",
            "....tttttt......",
            "..tmttttmt......",
            ".....ttt........",
            ".....ttt........",
            "................",
            "................",
            "................",
            "................",
            "................",
        ),
    ],
))

# --- Wildroot: magenta/green twisted vine, luminous seed ---------------------
SPECIES.append(dict(
    id="wildroot",
    palette={
        "k": ("#3B0764", None), "m": ("#A21CAF", None), "M": ("#D946EF", None),
        "v": ("#65A30D", None), "V": ("#84CC16", None), "G": ("#F0ABFC", "glow"),
        "W": ("#FAE8FF", "spark"), "t": ("#4D7C0F", None),
    },
    item=M(
        "................",
        "....kkkkkk......",
        "...kMMMMMMk.....",
        "..kMMkkkkkMMk...",
        "..kMk.....kMk...",
        "..kMk..GG.kMk...",
        "...kMMkGGkMMk...",
        "....kkMGkMkk....",
        ".....kMMkk......",
        "....kvvvvvk.....",
        "....kVVVVVk.....",
        ".....kvvvk......",
        "......kkk.......",
        "................",
        "................",
        "................",
    ),
    stages=[
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......G........",
            "......vGv.......",
            "......ttt.......",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......kkk.......",
            ".....kMmMk......",
            ".....ktvvt......",
            "......tt........",
            "......tt........",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "................",
            "................",
            "....kkkkkk......",
            "...kMMMMMMk.....",
            "...kMMkkkMk.....",
            "...kMkGGkMk.....",
            "....kkMMkk......",
            ".....tttt.......",
            "....tvttvt......",
            ".....tttt.......",
            "................",
            "................",
            "................",
            "................",
        ),
        M(
            "................",
            "................",
            "...kkkkkk.......",
            "..kMMMMMMk..kk..",
            "..kMMkkkkMk.kMk.",
            "..kMk..GGkMkkMk.",
            "..kMMkGGkMMkkk..",
            "...kkMMMMkk.....",
            ".....tttt.......",
            "....tttttt......",
            "...kvvvvvvk.....",
            "...kVVVVVVk.....",
            "....kkkkkk......",
            "................",
            "................",
            "................",
        ),
    ],
))


# ---------------------------------------------------------------------------
# Violet fire-ball orb recolor (hue shift orange -> violet, keep luminance)
# ---------------------------------------------------------------------------

def _rgb_to_hsv(r, g, b):
    mx, mn = max(r, g, b), min(r, g, b)
    d = mx - mn
    if d == 0:
        h = 0.0
    elif mx == r:
        h = (60 * ((g - b) / d)) % 360
    elif mx == g:
        h = 60 * ((b - r) / d) + 120
    else:
        h = 60 * ((r - g) / d) + 240
    s = 0.0 if mx == 0 else d / mx
    return h, s, mx / 255.0


def _hsv_to_rgb(h, s, v):
    c = v * s
    x = c * (1 - abs((h / 60) % 2 - 1))
    m = v - c
    if h < 60:
        rp, gp, bp = c, x, 0
    elif h < 120:
        rp, gp, bp = x, c, 0
    elif h < 180:
        rp, gp, bp = 0, c, x
    elif h < 240:
        rp, gp, bp = 0, x, c
    elif h < 300:
        rp, gp, bp = x, 0, c
    else:
        rp, gp, bp = c, 0, x
    return (int((rp + m) * 255), int((gp + m) * 255), int((bp + m) * 255))


def violet_recolor(src: Path, dst: Path) -> None:
    w, h, rows = read_png(src)
    out = []
    for row in rows:
        orow = []
        for (r, g, b, a) in row:
            if a == 0:
                orow.append((r, g, b, a))
                continue
            hue, sat, val = _rgb_to_hsv(r, g, b)
            if sat > 0.18:
                hue = (hue + 225) % 360
                sat = min(1.0, sat * 1.15)
            nr, ng, nb = _hsv_to_rgb(hue, sat, val)
            orow.append((nr, ng, nb, a))
        out.append(orow)
    write_png(dst, w, h, out)
    meta_src = src.with_suffix(".png.mcmeta")
    if meta_src.exists():
        dst.with_suffix(".png.mcmeta").write_text(meta_src.read_text())


# ---------------------------------------------------------------------------
# Contact sheet (frame 0 + frame 2 per sprite, 4x nearest)
# ---------------------------------------------------------------------------

def contact_sheet() -> None:
    scale = 4
    cell = 16 * scale
    cols = 2 * (1 + 4)  # item + 4 stages, frame0+frame2 pairs
    rows_n = len(SPECIES)
    W = cols * cell + (cols + 1) * 4
    H = rows_n * cell + (rows_n + 1) * 4
    sheet = [[(24, 24, 28, 255)] * W for _ in range(H)]
    for si, sp in enumerate(SPECIES):
        sprites = [sp["item"]] + list(sp["stages"])
        for ci, spec_rows in enumerate(sprites):
            frames = frames_from_map(spec_rows, sp["palette"], sp.get("orbit"))
            for fi, fr in enumerate((frames[0], frames[2])):
                ox = 4 + (ci * 2 + fi) * (cell + 4)
                oy = 4 + si * (cell + 4)
                for y in range(16):
                    for x in range(16):
                        px = fr[y][x]
                        for dy in range(scale):
                            for dx in range(scale):
                                sheet[oy + y * scale + dy][ox + x * scale + dx] = px
    PREVIEW.mkdir(parents=True, exist_ok=True)
    write_png(PREVIEW / "s11_feedback_contact.png", W, H, sheet)


def main() -> None:
    item_dir = ASSETS / "textures" / "item"
    block_dir = ASSETS / "textures" / "block"
    for sp in SPECIES:
        sid = sp["id"]
        save_animated(item_dir / f"{sid}.png", sp["item"], sp["palette"], 6,
                      sp.get("orbit"))
        for stage in range(4):
            save_animated(block_dir / f"{sid}_crop_stage{stage}.png",
                          sp["stages"][stage], sp["palette"], 10,
                          sp.get("orbit") if stage == 3 else None)
        print(f"{sid}: item + 4 crop stages written")
    # Violet orb set for Rock Soup tier 3.
    for name in ("fire_ball_orb", "fire_ball_core", "fire_ball_ring"):
        violet_recolor(item_dir / f"{name}.png", item_dir / f"{name}_violet.png")
        print(f"{name}_violet.png recolored")
    contact_sheet()
    print("contact sheet:", PREVIEW / "s11_feedback_contact.png")


if __name__ == "__main__":
    main()
