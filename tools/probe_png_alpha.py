#!/usr/bin/env python3
"""Temporary probe helper: print PNG dimensions and alpha maps from a jar.

Usage: python3 tools/probe_png_alpha.py <minecraft-clientonly-deobf.jar>
Decodes 8-bit non-interlaced PNGs with the stdlib only. Prints each texture's
size, an alpha map ('#' opaque / '.' transparent), and any .mcmeta content.
"""
from __future__ import annotations

import struct
import sys
import zipfile
import zlib

NAMES = [
    "assets/minecraft/textures/entity/villager/profession/armorer.png",
    "assets/minecraft/textures/entity/villager/profession/cleric.png",
    "assets/minecraft/textures/entity/villager/profession/farmer.png",
    "assets/minecraft/textures/entity/villager/type/plains.png",
    "assets/minecraft/textures/entity/villager/villager.png",
    "assets/minecraft/textures/entity/villager/baby/plains.png",
]


def decode(png: bytes):
    pos = 8
    idat = b""
    palette = None
    trns = b""
    width = height = bit_depth = color_type = None
    while pos < len(png):
        length = struct.unpack(">I", png[pos : pos + 4])[0]
        tag = png[pos + 4 : pos + 8]
        data = png[pos + 8 : pos + 8 + length]
        if tag == b"IHDR":
            width, height, bit_depth, color_type = struct.unpack(">IIBB", data[:10])
        elif tag == b"PLTE":
            palette = [tuple(data[i : i + 3]) for i in range(0, len(data), 3)]
        elif tag == b"tRNS":
            trns = data
        elif tag == b"IDAT":
            idat += data
        elif tag == b"IEND":
            break
        pos += 12 + length
    raw = zlib.decompress(idat)
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color_type]
    bpp = channels * (bit_depth // 8)
    stride = width * bpp
    out = bytearray()
    prev = bytearray(stride)
    p = 0
    for _y in range(height):
        f = raw[p]
        p += 1
        line = bytearray(raw[p : p + stride])
        p += stride
        if f == 1:
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 255
        elif f == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 255
        elif f == 3:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 255
        elif f == 4:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i - bpp] if i >= bpp else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 255
        out += line
        prev = line
    return width, height, bit_depth, color_type, channels, palette, trns, out


def main() -> None:
    jar = zipfile.ZipFile(sys.argv[1])
    names = jar.namelist()
    for name in NAMES:
        if name not in names:
            print(f"--- {name} MISSING")
            continue
        w, h, bd, ct, ch, palette, trns, px = decode(jar.read(name))
        print(f"--- {name} {w}x{h} colortype={ct} bitdepth={bd}")

        def alpha_at(index: int) -> int:
            if ct == 3:
                pi = px[index]
                return trns[pi] if pi < len(trns) else 255
            if ch == 4:
                return px[index * 4 + 3]
            return 255

        for y in range(h):
            row = "".join("#" if alpha_at(y * w + x) > 127 else "." for x in range(w))
            print(row)
        if ct == 3 and palette:
            used = sorted({px[i] for i in range(w * h) if alpha_at(i) > 127})
            print("PALETTE:", {i: "#%02x%02x%02x" % palette[i] for i in used if i < len(palette)})
        meta = name + ".mcmeta"
        if meta in names:
            print("MCMETA:", jar.read(meta).decode("utf-8", "replace").replace("\n", " "))


if __name__ == "__main__":
    main()
