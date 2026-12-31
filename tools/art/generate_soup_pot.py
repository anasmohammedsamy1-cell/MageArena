#!/usr/bin/env python3
"""Pure-stdlib generator for the Mage Arena Soup Pot block textures (S14 feedback fix).

Writes three 16x16 block textures under
src/main/resources/assets/mage_arena/textures/block/:
  - soup_pot_pot.png   dark riveted iron pot body with an amethyst stud
  - soup_pot_wood.png  dark stand planks under the pot
  - soup_pot_soup.png  bubbling broth surface (2-frame vertical strip) + .mcmeta

Usage: python3 tools/art/generate_soup_pot.py
Zero external dependencies (stdlib only: struct, zlib, pathlib).
"""
from __future__ import annotations

import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src" / "main" / "resources" / "assets" / "mage_arena" / "textures" / "block"


def hex_rgba(value: str) -> tuple[int, int, int, int]:
    value = value.lstrip("#")
    return (int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), 255)


def write_png(path: Path, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    height = len(pixels)
    width = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw += bytes((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    path.write_bytes(png)


def noise(x: int, y: int, seed: int) -> int:
    """Deterministic small hash -> 0..3, for stable grain without random module state."""
    n = (x * 374761393 + y * 668265263 + seed * 974711) & 0xFFFFFFFF
    n = ((n >> 13) ^ n) * 1274126177 & 0xFFFFFFFF
    return (n >> 16) & 3


def pot_texture() -> list[list[tuple[int, int, int, int]]]:
    # Dark iron with a lighter top band, rivet row, vertical shading, amethyst stud.
    rows: list[list[tuple[int, int, int, int]]] = []
    top_band = hex_rgba("#565d68")
    band_mid = hex_rgba("#454b55")
    body = hex_rgba("#3a3f47")
    body_dark = hex_rgba("#2e333b")
    body_light = hex_rgba("#4a505b")
    rivet = hex_rgba("#7d8590")
    shadow = hex_rgba("#23262c")
    gem_hi = hex_rgba("#d9a7ff")
    gem = hex_rgba("#a355e8")
    gem_dark = hex_rgba("#6d28b8")
    for y in range(16):
        row = []
        for x in range(16):
            n = noise(x, y, 1)
            if y < 2:
                c = top_band if n < 3 else band_mid
            elif y == 2:
                c = band_mid
            elif y >= 14:
                c = shadow if n < 2 else body_dark
            elif x in (0, 15):
                c = body_dark
            elif x in (3, 4, 11, 12) and n == 0:
                c = body_light
            else:
                c = body if n else body_dark
            if y == 5 and x in (1, 4, 7, 10, 13):
                c = rivet
            row.append(c)
        rows.append(row)
    # Amethyst stud at the centre of the belly (the pot recipe uses an amethyst shard).
    rows[8][7] = gem_dark
    rows[8][8] = gem_dark
    rows[9][7] = gem
    rows[9][8] = gem_hi
    rows[10][7] = gem_dark
    rows[10][8] = gem
    return rows


def stand_wood_texture() -> list[list[tuple[int, int, int, int]]]:
    rows: list[list[tuple[int, int, int, int]]] = []
    plank_a = hex_rgba("#6b4a2b")
    plank_b = hex_rgba("#5d3f24")
    grain = hex_rgba("#4c3319")
    seam = hex_rgba("#382612")
    nail = hex_rgba("#8a8f96")
    for y in range(16):
        row = []
        for x in range(16):
            n = noise(x, y, 7)
            if y in (3, 11):
                c = seam
            elif y < 3 or 4 <= y < 11:
                c = plank_a if n else plank_b
            else:
                c = plank_b if n else plank_a
            if n == 3 and y not in (3, 11):
                c = grain
            row.append(c)
        rows.append(row)
    for y in (1, 9):
        rows[y][1] = nail
        rows[y][14] = nail
    return rows


def soup_frame(shift: int) -> list[list[tuple[int, int, int, int]]]:
    broth = hex_rgba("#c97a1e")
    broth_dark = hex_rgba("#a85f12")
    broth_light = hex_rgba("#e09a35")
    cream = hex_rgba("#f2d492")
    carrot = hex_rgba("#e8641c")
    herb = hex_rgba("#4f8f2f")
    potato = hex_rgba("#e8d9ae")
    rows: list[list[tuple[int, int, int, int]]] = []
    for y in range(16):
        row = []
        for x in range(16):
            n = noise(x, y, 13 + shift)
            c = broth if n < 2 else (broth_dark if n == 2 else broth_light)
            row.append(c)
        rows.append(row)

    def blob(cx: int, cy: int, color, dx: int = 0, dy: int = 0, shape=((0, 0), (1, 0), (0, 1), (1, 1))):
        for ox, oy in shape:
            px, py = (cx + dx + ox) % 16, (cy + dy + oy) % 16
            rows[py][px] = color

    # Cream swirls.
    blob(2, 3, cream, shift, 0, ((0, 0), (1, 0), (2, 0), (1, 1)))
    blob(10, 10, cream, -shift, 0, ((0, 0), (1, 0), (0, 1), (1, 1), (2, 1)))
    blob(12, 2, cream, shift, 0, ((0, 0), (1, 1)))
    # Carrot coins.
    blob(5, 6, carrot, shift, 0)
    blob(9, 13, carrot, -shift, 0)
    blob(13, 7, carrot, shift, 0, ((0, 0),))
    # Potato chunks.
    blob(3, 12, potato, -shift, 0, ((0, 0), (1, 0), (0, 1)))
    blob(11, 5, potato, shift, 0, ((0, 0), (1, 0), (1, 1)))
    # Herb flecks.
    for hx, hy in ((1, 9), (7, 2), (8, 8), (14, 12), (6, 14), (4, 4)):
        rows[hy][(hx + shift) % 16] = herb
    # Bubbles (shifted between frames so the surface reads as simmering).
    for bx, by in ((4, 10), (12, 4), (7, 13)):
        rows[by][(bx + shift) % 16] = broth_light
        rows[by][(bx + 1 + shift) % 16] = cream
    return rows


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    write_png(OUT / "soup_pot_pot.png", pot_texture())
    write_png(OUT / "soup_pot_wood.png", stand_wood_texture())
    soup = soup_frame(0) + soup_frame(1)
    write_png(OUT / "soup_pot_soup.png", soup)
    (OUT / "soup_pot_soup.png.mcmeta").write_text(
        '{\n  "animation": {\n    "frametime": 14,\n    "interpolate": false,\n    "frames": [\n      0,\n      1\n    ]\n  }\n}\n',
        encoding="utf-8",
    )
    print("wrote soup_pot_pot.png, soup_pot_wood.png, soup_pot_soup.png (+mcmeta)")


if __name__ == "__main__":
    main()
