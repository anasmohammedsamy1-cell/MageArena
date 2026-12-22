#!/usr/bin/env python3
"""
Pure-stdlib generator for Mage Arena pixel-art textures, particle JSON definitions,
and 8x contact sheets (neutral & dark backgrounds) under docs/art-preview/.

Usage:
    python3 tools/art/generate_art.py

Zero external dependencies (uses only Python stdlib: json, pathlib, struct, zlib).
"""

from __future__ import annotations

import json
import struct
import zlib
from pathlib import Path

from sprites import all_sprites, particle_definitions

ROOT = Path(__file__).resolve().parents[2]
ASSETS_DIR = ROOT / "src" / "main" / "resources" / "assets" / "mage_arena"
PREVIEW_DIR = ROOT / "docs" / "art-preview"
SCALE = 4

# Minimal 3x5 / 4x5 uppercase pixel font for crisp labels on contact sheets
FONT: dict[str, list[str]] = {
    "A": ["010", "101", "111", "101", "101"],
    "B": ["110", "101", "110", "101", "110"],
    "C": ["011", "100", "100", "100", "011"],
    "D": ["110", "101", "101", "101", "110"],
    "E": ["111", "100", "110", "100", "111"],
    "F": ["111", "100", "110", "100", "100"],
    "G": ["011", "100", "101", "101", "011"],
    "H": ["101", "101", "111", "101", "101"],
    "I": ["111", "010", "010", "010", "111"],
    "J": ["001", "001", "001", "101", "010"],
    "K": ["101", "101", "110", "101", "101"],
    "L": ["100", "100", "100", "100", "111"],
    "M": ["10001", "11011", "10101", "10001", "10001"],
    "N": ["1001", "1101", "1011", "1001", "1001"],
    "O": ["010", "101", "101", "101", "010"],
    "P": ["110", "101", "110", "100", "100"],
    "Q": ["010", "101", "101", "011", "001"],
    "R": ["110", "101", "110", "101", "101"],
    "S": ["011", "100", "010", "001", "110"],
    "T": ["111", "010", "010", "010", "010"],
    "U": ["101", "101", "101", "101", "111"],
    "V": ["101", "101", "101", "010", "010"],
    "W": ["10001", "10001", "10101", "11011", "10001"],
    "X": ["101", "101", "010", "101", "101"],
    "Y": ["101", "101", "010", "010", "010"],
    "Z": ["111", "001", "010", "100", "111"],
    "0": ["111", "101", "101", "101", "111"],
    "1": ["010", "110", "010", "010", "111"],
    "2": ["111", "001", "111", "100", "111"],
    "3": ["111", "001", "111", "001", "111"],
    "4": ["101", "101", "111", "001", "001"],
    "5": ["111", "100", "111", "001", "111"],
    "6": ["111", "100", "111", "101", "111"],
    "7": ["111", "001", "001", "010", "010"],
    "8": ["111", "101", "111", "101", "111"],
    "9": ["111", "101", "111", "001", "111"],
    "_": ["000", "000", "000", "000", "111"],
    "-": ["000", "000", "111", "000", "000"],
    " ": ["00", "00", "00", "00", "00"],
    "/": ["001", "001", "010", "100", "100"],
    ".": ["0", "0", "0", "0", "1"],
    ":": ["0", "1", "0", "1", "0"],
    "(": ["01", "10", "10", "10", "01"],
    ")": ["10", "01", "01", "01", "10"],
}


def hex_to_rgba(value: str) -> tuple[int, int, int, int]:
    h = value.lstrip("#")
    if len(h) == 6:
        h += "FF"
    if len(h) != 8:
        raise ValueError(f"Invalid hex colour: {value!r}")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16)


def render_rgba(grid: list[str], palette: dict[str, str]) -> list[list[tuple[int, int, int, int]]]:
    rgba_pal = {k: hex_to_rgba(v) for k, v in palette.items()}
    return [[rgba_pal[ch] for ch in row] for row in grid]


def write_png(path: Path, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    height = len(pixels)
    width = len(pixels[0]) if height else 0
    path.parent.mkdir(parents=True, exist_ok=True)

    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter type 0 (None)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    compressed = zlib.compress(bytes(raw), level=9)
    png_bytes = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", compressed) + chunk(b"IEND", b"")
    path.write_bytes(png_bytes)


def new_canvas(w: int, h: int, color: tuple[int, int, int, int]) -> list[list[tuple[int, int, int, int]]]:
    return [[color for _ in range(w)] for _ in range(h)]


def draw_rect(canvas: list[list[tuple[int, int, int, int]]], x: int, y: int, w: int, h: int,
              color: tuple[int, int, int, int]) -> None:
    ch = len(canvas)
    cw = len(canvas[0])
    for py in range(max(0, y), min(ch, y + h)):
        row = canvas[py]
        for px in range(max(0, x), min(cw, x + w)):
            row[px] = color


def draw_checker(canvas: list[list[tuple[int, int, int, int]]], x: int, y: int, w: int, h: int,
                 c1: tuple[int, int, int, int], c2: tuple[int, int, int, int], cell: int = 8) -> None:
    for py in range(y, y + h):
        for px in range(x, x + w):
            if ((px - x) // cell + (py - y) // cell) % 2 == 0:
                canvas[py][px] = c1
            else:
                canvas[py][px] = c2


def blit_scaled(canvas: list[list[tuple[int, int, int, int]]],
                src: list[list[tuple[int, int, int, int]]],
                dx: int, dy: int, scale: int) -> None:
    cw = len(canvas[0])
    ch = len(canvas)
    for sy, row in enumerate(src):
        for sx, (sr, sg, sb, sa) in enumerate(row):
            if sa == 0:
                continue
            alpha = sa / 255.0
            for oy in range(scale):
                py = dy + sy * scale + oy
                if not (0 <= py < ch):
                    continue
                crow = canvas[py]
                for ox in range(scale):
                    px = dx + sx * scale + ox
                    if not (0 <= px < cw):
                        continue
                    dr, dg, db, da = crow[px]
                    out_r = int(sr * alpha + dr * (1.0 - alpha))
                    out_g = int(sg * alpha + dg * (1.0 - alpha))
                    out_b = int(sb * alpha + db * (1.0 - alpha))
                    crow[px] = (out_r, out_g, out_b, 255)


def draw_text(canvas: list[list[tuple[int, int, int, int]]], x: int, y: int, text: str,
              color: tuple[int, int, int, int], scale: int = 2) -> None:
    cx = x
    for ch in text.upper():
        glyph = FONT.get(ch, FONT[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "1":
                    draw_rect(canvas, cx + gx * scale, y + gy * scale, scale, scale, color)
        cx += (len(glyph[0]) + 1) * scale


def render_contact_sheet(sprites: list[dict], out_path: Path, dark: bool) -> None:
    if dark:
        bg = (20, 16, 26, 255)
        card_a = (26, 22, 34, 255)
        card_b = (36, 30, 46, 255)
        border = (98, 72, 138, 255)
        title_col = (240, 224, 255, 255)
        label_col = (212, 198, 232, 255)
    else:
        bg = (132, 132, 132, 255)
        card_a = (114, 114, 114, 255)
        card_b = (146, 146, 146, 255)
        border = (62, 62, 62, 255)
        title_col = (255, 255, 255, 255)
        label_col = (245, 245, 245, 255)

    pad = 24
    gap = 18
    label_h = 20
    # Compute grouped layout rows
    groups: list[tuple[str, list[dict]]] = []
    by_group: dict[str, list[dict]] = {}
    for sp in sprites:
        g = sp["group"]
        if g not in by_group:
            by_group[g] = []
            groups.append((g, by_group[g]))
        by_group[g].append(sp)

    # First pass: calculate max width and total height
    max_per_row = 6
    rows_layout: list[tuple[str | None, list[dict]]] = []
    max_w = 0
    total_h = pad + 26

    for gname, items in groups:
        if gname == "Spell Pages":
            continue
        rows_layout.append((gname, []))
        total_h += 24
        if gname == "Book":
            # Book row puts 16x16 and 64x32 side by side cleanly
            row_w = sum(sp["width"] * SCALE + 16 for sp in items) + gap * (len(items) - 1)
            row_h = max(sp["height"] * SCALE for sp in items) + label_h + 16
            rows_layout.append((None, items))
            max_w = max(max_w, row_w + pad * 2)
            total_h += row_h + gap
        elif gname == "HUD":
            bars = [s for s in items if s["width"] >= 120]
            mics = [s for s in items if s["width"] < 120]
            if bars:
                row_w = sum(sp["width"] * SCALE + 16 for sp in bars) + gap * (len(bars) - 1)
                row_h = max(sp["height"] * SCALE for sp in bars) + label_h + 16
                rows_layout.append((None, bars))
                max_w = max(max_w, row_w + pad * 2)
                total_h += row_h + gap
            if mics:
                row_w = sum(sp["width"] * SCALE + 16 for sp in mics) + gap * (len(mics) - 1)
                row_h = max(sp["height"] * SCALE for sp in mics) + label_h + 16
                rows_layout.append((None, mics))
                max_w = max(max_w, row_w + pad * 2)
                total_h += row_h + gap
        else:
            for i in range(0, len(items), max_per_row):
                chunk_items = items[i:i + max_per_row]
                row_w = sum(max(sp["width"] * SCALE, 128) + 16 for sp in chunk_items) + gap * (len(chunk_items) - 1)
                row_h = max(sp["height"] * SCALE for sp in chunk_items) + label_h + 16
                rows_layout.append((None, chunk_items))
                max_w = max(max_w, row_w + pad * 2)
                total_h += row_h + gap

    total_h += pad
    canvas = new_canvas(max_w, total_h, bg)

    theme = "DARK" if dark else "NEUTRAL"
    draw_text(canvas, pad, pad - 4, f"MAGE ARENA 2X ART PREVIEW 4X ({theme})", title_col, scale=2)
    cy = pad + 26

    for gname, items in rows_layout:
        if gname is not None:
            draw_text(canvas, pad, cy + 4, gname, title_col, scale=2)
            draw_rect(canvas, pad, cy + 18, max_w - pad * 2, 2, border)
            cy += 24
            continue

        cx = pad
        row_h = max(sp["height"] * SCALE for sp in items) + label_h + 16
        for sp in items:
            sw = sp["width"] * SCALE
            sh = sp["height"] * SCALE
            box_w = max(sw, 128) + 16 if sp["width"] == 32 and sp["group"] != "Book" and sp["group"] != "HUD" else sw + 16
            box_h = sh + 16
            draw_rect(canvas, cx - 2, cy - 2, box_w + 4, box_h + 4, border)
            draw_checker(canvas, cx, cy, box_w, box_h, card_a, card_b, cell=8)
            img = render_rgba(sp["grid"], sp["palette"])
            ox = cx + (box_w - sw) // 2
            oy = cy + (box_h - sh) // 2
            blit_scaled(canvas, img, ox, oy, SCALE)
            draw_text(canvas, cx, cy + box_h + 6, sp["name"].upper(), label_col, scale=1)
            cx += box_w + gap
        cy += row_h + gap

    write_png(out_path, canvas)


def render_spell_pages_sheet(sprites: list[dict], out_path: Path) -> None:
    """Renders all 16 illustrated 64x32 spell-book textures in a clean 4x4 grid at 8x scale (cropped to active UV 34x19)."""
    pages = [s for s in sprites if s["group"] == "Spell Pages"]
    if not pages:
        return
    bg = (20, 16, 26, 255)
    card_a = (30, 24, 38, 255)
    card_b = (40, 32, 52, 255)
    border = (110, 82, 154, 255)
    title_col = (240, 224, 255, 255)
    label_col = (224, 208, 245, 255)

    cols = 4
    rows = (len(pages) + cols - 1) // cols
    uv_w, uv_h = 68, 38
    sw, sh = uv_w * SCALE, uv_h * SCALE
    pad = 24
    gap = 18
    label_h = 20
    box_w = sw + 16
    box_h = sh + 16
    total_w = pad * 2 + cols * box_w + (cols - 1) * gap
    total_h = pad + 32 + rows * (box_h + label_h + gap) + pad
    canvas = new_canvas(total_w, total_h, bg)
    draw_text(canvas, pad, pad - 2, "MAGE ARENA 16 SPELL BOOK PAGES 2X (UV 68X38 AT 4X)", title_col, scale=2)
    cy = pad + 32
    for idx, sp in enumerate(pages):
        r = idx // cols
        c = idx % cols
        cx = pad + c * (box_w + gap)
        ry = cy + r * (box_h + label_h + gap)
        draw_rect(canvas, cx - 2, ry - 2, box_w + 4, box_h + 4, border)
        draw_checker(canvas, cx, ry, box_w, box_h, card_a, card_b, cell=8)
        full = render_rgba(sp["grid"], sp["palette"])
        cropped = [row[:uv_w] for row in full[:uv_h]]
        blit_scaled(canvas, cropped, cx + 8, ry + 8, SCALE)
        short_label = sp["name"].replace("spell_book_page_", "").upper()
        draw_text(canvas, cx + 4, ry + box_h + 6, short_label, label_col, scale=2)
    write_png(out_path, canvas)


def write_preview_readme(sprites: list[dict]) -> None:
    lines = [
        "# Mage Arena Art Preview (8x Contact Sheets)",
        "",
        "Generated by `python3 tools/art/generate_art.py` from palette-indexed pixel maps in `tools/art/sprites.py`.",
        "",
        "- `contact_sheet_neutral.png`: all 2x book, particle & HUD sprites scaled 4x on a neutral grey checkerboard.",
        "- `contact_sheet_dark.png`: all 2x book, particle & HUD sprites scaled 4x on a dark background (for checking glow, white cores, and dark purple edges).",
        "- `contact_sheet_spell_pages_8x.png`: all 16 illustrated 128×64 open Spell Book page textures cropped to active `BookModel` UV (`68×38`) scaled 4x.",
        "",
        "**Override rule:** replace any PNG at its exact path and dimensions (or ship the same path in a resource pack) with zero code changes.",
        "",
        "| Sprite | Path | Size | Unique opaque colors | Description |",
        "|---|---|---|---|---|",
    ]
    for sp in sprites:
        used_chars = {ch for row in sp["grid"] for ch in row if sp["palette"][ch] != "#00000000"}
        used_cols = {sp["palette"][ch] for ch in used_chars}
        lines.append(
            f"| `{sp['name']}` | `src/main/resources/assets/mage_arena/{sp['path']}` | "
            f"{sp['width']}×{sp['height']} | {len(used_cols)} | {sp['description']} |"
        )
    (PREVIEW_DIR / "README.md").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> None:
    sprites = all_sprites()
    for sp in sprites:
        img = render_rgba(sp["grid"], sp["palette"])
        write_png(ASSETS_DIR / sp["path"], img)

    for pid, textures in particle_definitions().items():
        pfile = ASSETS_DIR / "particles" / f"{pid}.json"
        pfile.parent.mkdir(parents=True, exist_ok=True)
        pfile.write_text(json.dumps({"textures": textures}, indent=2) + "\n", encoding="utf-8")

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    render_contact_sheet(sprites, PREVIEW_DIR / "contact_sheet_neutral.png", dark=False)
    render_contact_sheet(sprites, PREVIEW_DIR / "contact_sheet_dark.png", dark=True)
    render_spell_pages_sheet(sprites, PREVIEW_DIR / "contact_sheet_spell_pages_8x.png")
    write_preview_readme(sprites)

    print(f"Generated {len(sprites)} 2x PNG sprites, {len(particle_definitions())} particle JSONs, and 3 contact sheets.")


if __name__ == "__main__":
    main()
