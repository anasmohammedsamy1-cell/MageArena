#!/usr/bin/env python3
"""Deliberate blocky pixel-art texture generator & scale contact sheet for S15 regular mobs.

Generates:
  - 10 entity textures (128x128 RGBA PNG) under src/main/resources/assets/mage_arena/textures/entity/mobs/
  - 10 spawn egg textures (16x16 RGBA PNG) under src/main/resources/assets/mage_arena/textures/item/
  - 1 orthographic scale & silhouette comparison sheet at docs/previews/s15-mob-comparison.png

Every box (u, v, w, h, d) below matches S15MobModels.java 1-for-1, verified with a built-in
UV overlap checker. Uses only Python stdlib (struct + zlib).
"""

from pathlib import Path
import math
import struct
import zlib

ROOT = Path(__file__).resolve().parents[2]
ENTITY_DIR = ROOT / "src/main/resources/assets/mage_arena/textures/entity/mobs"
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

    def get(self, x: int, y: int) -> RGBA:
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return (0, 0, 0, 0)

    def set(self, x: int, y: int, col: RGBA) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = col

    def rect(self, x: int, y: int, w: int, h: int, col: RGBA) -> None:
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, col)

    def claim_box(self, label: str, u: int, v: int, w: int, h: int, d: int) -> None:
        # Standard MC box UV footprint: top/bottom strip + 4 side faces
        regions = [
            (u + d, v, w * 2, d),
            (u, v + d, (w + d) * 2, h),
        ]
        for rx, ry, rw, rh in regions:
            if rx < 0 or ry < 0 or rx + rw > self.w or ry + rh > self.h:
                raise ValueError(f"{self.name}:{label} out of bounds ({rx},{ry},{rw},{rh}) on {self.w}x{self.h}")
            for yy in range(ry, ry + rh):
                for xx in range(rx, rx + rw):
                    idx = yy * self.w + xx
                    prev = self.used[idx]
                    if prev is not None:
                        raise ValueError(f"{self.name}: UV overlap between {prev} and {label} at ({xx},{yy})")
                    self.used[idx] = label

    def face_rects(self, u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + d + w + d, v + d, w, h),
        }

    def paint_shaded_box(
        self,
        label: str,
        u: int,
        v: int,
        w: int,
        h: int,
        d: int,
        base: RGB,
        *,
        pattern: str = "bevel",
        accent: RGB | None = None,
        accent2: RGB | None = None,
        seed: int = 1,
        edge_ao: float = 18.0,
    ) -> dict[str, tuple[int, int, int, int]]:
        """Paint a Minecraft-style shaded box with deliberate pixel-art surface texture."""
        self.claim_box(label, u, v, w, h, d)
        faces = self.face_rects(u, v, w, h, d)
        face_bias = {
            "top": 20.0,
            "front": 4.0,
            "left": -6.0,
            "right": -10.0,
            "back": -18.0,
            "bottom": -26.0,
        }
        acc = accent if accent is not None else mix(base, (255, 255, 255), 0.25)
        acc2 = accent2 if accent2 is not None else mix(base, (0, 0, 0), 0.35)

        for fname, (fx, fy, fw, fh) in faces.items():
            bias = face_bias[fname]
            for ly in range(fh):
                for lx in range(fw):
                    col = self._sample_pattern(pattern, fname, lx, ly, fw, fh, base, acc, acc2, seed)
                    # Gentle directional gradient (top brighter, bottom darker)
                    grad = 0.0
                    if fname not in ("top", "bottom") and fh > 1:
                        grad = (0.5 - ly / max(1, fh - 1)) * 18.0
                    # Crisp pixel bevel / ambient occlusion at face borders
                    border_d = 0.0
                    if fw >= 3 and fh >= 3:
                        if ly == 0 and fname in ("front", "left", "right", "back"):
                            border_d += 7.0
                        elif ly == fh - 1:
                            border_d -= edge_ao * 0.8
                        if lx == 0 or lx == fw - 1:
                            border_d -= edge_ao * 0.45
                    elif min(fw, fh) == 2 and (lx == fw - 1 and ly == fh - 1):
                        border_d -= edge_ao * 0.35
                    self.set(fx + lx, fy + ly, shade(col, bias + grad + border_d))
        return faces

    def _sample_pattern(
        self, pattern: str, face: str, x: int, y: int, w: int, h: int, base: RGB, acc: RGB, acc2: RGB, seed: int
    ) -> RGB:
        n = hash2(x + ord(face[0]) * 7, y, seed)
        if pattern == "cloth":
            # Subtle vertical drapery folds
            fold = math.sin((x + 0.5) * 1.45 + seed * 0.3) * 0.5 + 0.5
            col = mix(acc2, base, 0.45 + fold * 0.55)
            if y >= h - 2 and h >= 5 and face not in ("top", "bottom"):
                col = mix(col, acc2, 0.35)
            return shade(col, (n - 0.5) * 8)[:3]
        if pattern == "stone":
            # Crisp carved basalt blocks with mortar seams & highlight corners
            bx = x % 4
            by = y % 4
            if (by == 0 and y > 0) or (bx == 0 and (y // 4) % 2 == 0 and x > 0) or (bx == 2 and (y // 4) % 2 == 1):
                return mix(base, acc2, 0.58)
            if by == 1 and bx in (1, 2):
                return mix(base, acc, 0.22)
            return shade(base, (n - 0.5) * 10)[:3]
        if pattern == "crystal":
            # Sharp diagonal amethyst facets + crisp specular band
            diag = (x + y) % 5
            if diag == 0:
                return mix(base, (255, 245, 255), 0.72)
            if diag == 1:
                return mix(base, acc, 0.55)
            if diag == 4:
                return mix(base, acc2, 0.45)
            return base
        if pattern == "bark":
            # Deep vertical wood-grain fissures + occasional moss flecks
            ridge = (x + (1 if (y // 4) % 2 == 0 else 0)) % 3
            if ridge == 0:
                return mix(base, acc2, 0.52)
            if ridge == 2:
                return mix(base, (128, 96, 68), 0.2)
            if n > 0.88 and y > 1:
                return acc
            return base
        if pattern == "leaves":
            # Clustered Minecraft leaf pixel blocks
            cluster = hash2(x // 2, y // 2, seed + 17)
            if cluster > 0.68:
                return mix(base, acc, 0.48)
            if cluster < 0.24:
                return mix(base, acc2, 0.48)
            return base
        if pattern == "mud":
            # Layered dripping swamp mud lumps + mossy top pixels
            blob = hash2(x // 2, y // 2, seed + 31)
            if face == "top" or (y <= 1 and blob > 0.55):
                return mix(acc, base, 0.25 if blob > 0.5 else 0.7)
            if blob < 0.25:
                return mix(base, acc2, 0.5)
            if blob > 0.82:
                return mix(base, acc, 0.3)
            return shade(base, (n - 0.5) * 10)[:3]
        if pattern == "bone":
            # Clean ivory with hairline weathered joints
            if y % 4 == 0 and y > 0 and n > 0.55:
                return mix(base, acc2, 0.38)
            if x == 0 or (x == w - 1 and w >= 3):
                return mix(base, acc2, 0.22)
            return mix(base, acc, 0.14 if n > 0.65 else 0.0)
        if pattern == "armor":
            # Brushed dark iron with crisp top-left rivets & metallic sheen
            if (x == 1 and y == 1) or (x == w - 2 and y == 1) or (x == 1 and y == h - 2):
                return mix(base, acc, 0.45)
            if (x + y) % 5 == 1 and face in ("front", "top"):
                return mix(base, acc, 0.24)
            return shade(base, (n - 0.5) * 8)[:3]
        if pattern == "frog":
            # Organic speckled amphibian skin
            spot = hash2(x // 2, y // 2, seed + 53)
            if spot > 0.78:
                return mix(base, acc2, 0.45)
            if spot < 0.18:
                return mix(base, acc, 0.28)
            return base
        if pattern == "feather":
            # Overlapping scalloped wing/body plumage
            row = y % 2
            col_step = (x + row) % 3
            if col_step == 0:
                return mix(base, acc2, 0.34)
            if x >= w - 2 and face in ("top", "front", "bottom"):
                return mix(base, acc, 0.55)
            return shade(base, (n - 0.5) * 8)[:3]
        if pattern == "obsidian":
            # Forged volcanic obsidian with glowing hairline magma seams
            vein = ((x * 2 + y * 3) % 7 == 0) and (n > 0.55)
            if vein:
                return acc
            if (x + y * 2) % 6 == 2:
                return mix(base, acc2, 0.38)
            return base
        if pattern == "mushroom":
            # Glossy domed cap
            if (x + y) % 4 == 0:
                return mix(base, acc, 0.22)
            return shade(base, (n - 0.5) * 8)[:3]
        # Default crisp bevel
        return shade(base, (n - 0.5) * 8)[:3]

    def save(self, path: Path) -> None:
        write_png(path, self.w, self.h, self.px)


def make_shadow_wizard() -> None:
    """Tall slender hooded void wizard with wide curved hat, rune mantle, draped sleeves & void staff."""
    c = Canvas(TEX_W, TEX_H, "shadow_wizard")
    robe = (42, 30, 74)
    robe_dark = (22, 14, 42)
    violet = (176, 98, 255)
    gold = (226, 186, 86)
    skin = (74, 62, 92)

    head = c.paint_shaded_box("head", 0, 0, 7, 7, 7, skin, pattern="cloth", accent2=(18, 12, 30), seed=11)
    fx, fy, fw, fh = head["front"]
    c.rect(fx, fy, fw, 3, shade(robe_dark, -4))               # deep hood shadow
    c.rect(fx, fy + 3, 1, 4, shade(robe, -6))                 # hood sides
    c.rect(fx + fw - 1, fy + 3, 1, 4, shade(robe, -6))
    c.rect(fx + 1, fy + 4, 2, 1, (224, 152, 255, 255))        # luminous eyes
    c.rect(fx + 4, fy + 4, 2, 1, (224, 152, 255, 255))
    c.set(fx + 2, fy + 4, (255, 240, 255, 255))               # eye glint
    c.set(fx + 4, fy + 4, (255, 240, 255, 255))

    c.paint_shaded_box("brim", 0, 20, 12, 1, 12, robe_dark, pattern="cloth", accent=violet, accent2=(14, 8, 24), seed=12)
    c.rect(12, 32, 12, 1, (*violet, 255))
    c.paint_shaded_box("hat_mid", 52, 0, 7, 5, 7, robe, pattern="cloth", accent=gold, accent2=robe_dark, seed=13)
    c.rect(59, 10, 7, 1, (*gold, 255))                        # gold hat band
    c.paint_shaded_box("hat_tip", 84, 0, 5, 6, 5, shade(robe, 8)[:3], pattern="cloth", accent=violet, accent2=robe_dark, seed=14)
    c.paint_shaded_box("hat_curl", 106, 0, 3, 4, 3, shade(robe, 16)[:3], pattern="cloth", accent2=robe_dark, seed=15)

    c.paint_shaded_box("collar", 0, 36, 9, 3, 6, robe_dark, pattern="cloth", accent=gold, accent2=(14, 8, 24), seed=16)
    c.rect(6, 42, 9, 1, (*gold, 255))
    torso = c.paint_shaded_box("torso", 34, 36, 7, 12, 5, robe, pattern="cloth", accent=violet, accent2=robe_dark, seed=17)
    tx, ty, tw, th = torso["front"]
    c.rect(tx + 3, ty, 1, th, (*violet, 255))                 # center arcane stole
    c.rect(tx + 2, ty + 1, 3, 1, (*gold, 255))
    c.rect(tx + 2, ty + 6, 3, 1, (*gold, 255))
    c.rect(tx, ty + 8, tw, 1, (*gold, 255))                   # sash belt
    c.set(tx + 3, ty + 8, (255, 224, 118, 255))               # clasp

    skirt = c.paint_shaded_box("skirt", 0, 56, 9, 13, 7, robe, pattern="cloth", accent=violet, accent2=robe_dark, seed=18)
    sx, sy, sw, sh = skirt["front"]
    c.rect(sx + 4, sy, 1, sh - 2, (*violet, 255))             # vertical split trim
    c.rect(sx, sy + sh - 2, sw, 1, (*gold, 255))              # ornate hem border
    bx, by, bw, bh = skirt["back"]
    c.rect(bx + 1, by + sh - 2, bw - 2, 1, (*violet, 255))

    arm = c.paint_shaded_box("arm", 40, 56, 4, 12, 4, shade(robe, 6)[:3], pattern="cloth", accent=violet, accent2=robe_dark, seed=19)
    ax, ay, aw, ah = arm["front"]
    c.rect(ax, ay + 9, aw, 1, (*gold, 255))
    c.rect(ax, ay + 10, aw, 2, (112, 96, 132, 255))           # slender pale hands

    sleeve = c.paint_shaded_box("sleeve", 60, 56, 5, 6, 5, robe_dark, pattern="cloth", accent=violet, accent2=(12, 8, 22), seed=20)
    c.rect(sleeve["front"][0], sleeve["front"][1] + 5, 5, 1, (*gold, 255))

    # Tall crooked void staff + glowing focus orb
    c.paint_shaded_box("staff", 84, 56, 2, 22, 2, (82, 58, 42), pattern="bark", accent=(120, 86, 62), accent2=(42, 26, 18), seed=21)
    c.paint_shaded_box("staff_head", 96, 56, 4, 4, 4, violet, pattern="crystal", accent=(235, 198, 255), accent2=(88, 32, 168), seed=22)
    c.paint_shaded_box("orb", 96, 68, 3, 3, 3, (148, 212, 255), pattern="crystal", accent=(240, 250, 255), accent2=(54, 98, 186), seed=23)
    c.paint_shaded_box("foot", 0, 80, 3, 2, 4, (28, 20, 38), pattern="armor", accent=(90, 76, 118), accent2=(10, 6, 16), seed=24)

    c.save(ENTITY_DIR / "shadow_wizard.png")


def make_ember_wizard() -> None:
    """Distinct Nether pyromancer: horned iron crown, spiked obsidian mantle, split cinder coat, brazier staff."""
    c = Canvas(TEX_W, TEX_H, "ember_wizard")
    obsidian = (38, 30, 34)
    crimson = (132, 28, 24)
    ember = (255, 148, 32)
    flame = (255, 228, 92)
    brass = (196, 134, 52)
    skin = (74, 48, 44)

    head = c.paint_shaded_box("head", 0, 0, 7, 8, 7, skin, pattern="obsidian", accent=(196, 78, 36), accent2=(22, 14, 16), seed=31)
    fx, fy, fw, fh = head["front"]
    c.rect(fx, fy, fw, 2, (*obsidian, 255))                   # scorched brow
    c.rect(fx + 1, fy + 3, 2, 1, (*flame, 255))               # blazing eyes
    c.rect(fx + 4, fy + 3, 2, 1, (*flame, 255))
    c.set(fx + 1, fy + 3, (255, 255, 210, 255))
    c.set(fx + 5, fy + 3, (255, 255, 210, 255))
    c.rect(fx + 2, fy + 6, 3, 1, (48, 20, 18, 255))           # jaw scar

    # Crown band & curving horns (completely unlike Shadow Wizard's pointed hat!)
    c.paint_shaded_box("crown", 32, 0, 9, 3, 9, brass, pattern="armor", accent=flame, accent2=(98, 56, 22), seed=32)
    c.paint_shaded_box("horn", 72, 0, 2, 7, 2, (28, 20, 22), pattern="obsidian", accent=ember, accent2=(12, 8, 10), seed=33)
    c.paint_shaded_box("crown_spike", 84, 0, 2, 4, 2, flame, pattern="crystal", accent=(255, 255, 200), accent2=ember, seed=34)

    # Heavy spiked magma mantle / pauldrons
    mantle = c.paint_shaded_box("mantle", 0, 20, 13, 4, 7, obsidian, pattern="obsidian", accent=ember, accent2=(18, 12, 14), seed=35)
    c.rect(mantle["front"][0], mantle["front"][1] + 3, 13, 1, (*brass, 255))
    c.paint_shaded_box("pauldron", 44, 20, 5, 5, 6, crimson, pattern="armor", accent=brass, accent2=(52, 12, 12), seed=36)

    torso = c.paint_shaded_box("torso", 70, 20, 8, 12, 5, crimson, pattern="cloth", accent=ember, accent2=(56, 12, 14), seed=37)
    tx, ty, tw, th = torso["front"]
    c.rect(tx + 2, ty + 1, 4, 6, (*obsidian, 255))            # obsidian chestplate
    c.rect(tx + 3, ty + 2, 2, 4, (*ember, 255))               # glowing furnace slit
    c.rect(tx + 3, ty + 3, 2, 2, (*flame, 255))
    c.rect(tx, ty + 8, tw, 1, (*brass, 255))                  # forged brass belt

    # Split cinder coat tails (open front showing greaves!)
    c.paint_shaded_box("coat_side", 0, 42, 4, 12, 5, crimson, pattern="cloth", accent=ember, accent2=(44, 10, 12), seed=38)
    c.paint_shaded_box("coat_back", 22, 42, 9, 13, 2, obsidian, pattern="obsidian", accent=ember, accent2=(22, 12, 12), seed=39)
    c.rect(24, 54, 9, 2, (*ember, 255))

    # Gauntleted arms
    arm = c.paint_shaded_box("arm", 50, 42, 4, 12, 4, obsidian, pattern="armor", accent=brass, accent2=(18, 12, 14), seed=40)
    c.rect(arm["front"][0], arm["front"][1] + 6, 4, 1, (*ember, 255))
    c.rect(arm["front"][0], arm["front"][1] + 9, 4, 2, (*brass, 255))

    # Armored legs
    c.paint_shaded_box("leg", 70, 42, 3, 12, 4, (58, 34, 34), pattern="armor", accent=brass, accent2=(28, 14, 14), seed=41)

    # Brazier halberd staff + dual obsidian prongs + glowing molten core
    c.paint_shaded_box("staff", 90, 42, 2, 24, 2, (46, 36, 34), pattern="armor", accent=ember, accent2=(18, 12, 12), seed=42)
    c.paint_shaded_box("prong", 102, 42, 2, 5, 2, obsidian, pattern="obsidian", accent=flame, accent2=(16, 10, 10), seed=43)
    c.paint_shaded_box("core", 102, 54, 4, 4, 4, ember, pattern="crystal", accent=(255, 250, 190), accent2=(186, 48, 16), seed=44)

    c.save(ENTITY_DIR / "ember_wizard.png")


def make_skeleton_army() -> None:
    """Lean armored skeletal foot soldier with nasal helm, ribcage breastplate, shield & broad blade."""
    c = Canvas(TEX_W, TEX_H, "skeleton_army")
    bone = (218, 212, 194)
    bone_d = (132, 122, 104)
    iron = (76, 84, 96)
    iron_l = (146, 158, 174)
    rust = (142, 78, 48)
    cloak = (68, 36, 38)

    head = c.paint_shaded_box("head", 0, 0, 7, 7, 7, bone, pattern="bone", accent=(242, 238, 224), accent2=bone_d, seed=51)
    fx, fy, fw, fh = head["front"]
    c.rect(fx + 1, fy + 2, 2, 2, (24, 22, 26, 255))           # hollow eye sockets
    c.rect(fx + 4, fy + 2, 2, 2, (24, 22, 26, 255))
    c.set(fx + 3, fy + 4, (44, 38, 34, 255))                  # nasal cavity
    c.rect(fx + 1, fy + 6, 5, 1, (*bone_d, 255))              # teeth line
    c.set(fx + 2, fy + 6, (34, 30, 28, 255))
    c.set(fx + 4, fy + 6, (34, 30, 28, 255))

    c.paint_shaded_box("helm", 32, 0, 8, 3, 8, iron, pattern="armor", accent=iron_l, accent2=(38, 42, 50), seed=52)
    c.paint_shaded_box("nasal", 68, 0, 1, 4, 1, iron_l, pattern="armor", accent=(210, 220, 232), accent2=iron, seed=53)
    c.paint_shaded_box("crest", 76, 0, 2, 3, 6, cloak, pattern="cloth", accent=(128, 56, 56), accent2=(38, 18, 20), seed=54)

    torso = c.paint_shaded_box("torso", 0, 18, 7, 11, 4, (46, 48, 54), pattern="armor", accent=iron_l, accent2=(20, 22, 26), seed=55)
    tx, ty, tw, th = torso["front"]
    # Clear exposed skeletal ribs over dark ribcage backing!
    for ry in (1, 3, 5):
        c.rect(tx + 1, ty + ry, 5, 1, (*bone, 255))
        c.set(tx + 3, ty + ry, (*bone_d, 255))
    c.rect(tx + 3, ty, 1, 7, (*bone, 255))                    # sternum
    c.rect(tx, ty + 8, tw, 1, (*rust, 255))                   # weathered leather belt
    c.rect(tx + 2, ty + 8, 3, 1, (*iron_l, 255))              # buckle
    c.rect(tx + 1, ty + 9, 5, 2, (*bone_d, 255))              # pelvis

    c.paint_shaded_box("pauldron", 26, 18, 4, 3, 4, iron, pattern="armor", accent=iron_l, accent2=(34, 38, 46), seed=56)
    c.paint_shaded_box("bone_arm", 46, 18, 2, 12, 2, bone, pattern="bone", accent=(244, 240, 228), accent2=bone_d, seed=57)
    c.paint_shaded_box("bone_leg", 58, 18, 2, 12, 2, bone, pattern="bone", accent=(244, 240, 228), accent2=bone_d, seed=58)
    c.paint_shaded_box("cloak", 72, 18, 6, 12, 1, cloak, pattern="cloth", accent=(118, 52, 52), accent2=(34, 16, 18), seed=59)

    # Buckler shield (wood + iron rim + boss)
    sh = c.paint_shaded_box("shield", 0, 38, 6, 7, 1, rust, pattern="bark", accent=(172, 108, 68), accent2=(74, 42, 24), seed=60)
    sx, sy, sw, shh = sh["front"]
    c.rect(sx, sy, sw, 1, (*iron, 255))
    c.rect(sx, sy + shh - 1, sw, 1, (*iron, 255))
    c.rect(sx, sy, 1, shh, (*iron, 255))
    c.rect(sx + sw - 1, sy, 1, shh, (*iron, 255))
    c.rect(sx + 2, sy + 2, 2, 2, (*iron_l, 255))              # shield boss

    # Broad iron sword
    c.paint_shaded_box("blade", 20, 38, 2, 13, 1, iron_l, pattern="armor", accent=(232, 240, 248), accent2=iron, seed=61)
    c.paint_shaded_box("hilt", 30, 38, 4, 1, 2, rust, pattern="armor", accent=(206, 168, 72), accent2=(64, 34, 18), seed=62)

    c.save(ENTITY_DIR / "skeleton_army.png")


def make_bone_dog() -> None:
    """Long low quadrupedal skeletal hound: skull+jaw, ribcage, dorsal spine, slender bony legs, jointed tail."""
    c = Canvas(TEX_W, TEX_H, "bone_dog")
    bone = (224, 218, 200)
    bone_d = (138, 126, 108)
    marrow = (58, 44, 42)
    red_eye = (255, 76, 52)

    skull = c.paint_shaded_box("skull", 0, 0, 6, 5, 6, bone, pattern="bone", accent=(246, 242, 232), accent2=bone_d, seed=71)
    fx, fy, fw, fh = skull["front"]
    c.rect(fx + 1, fy + 2, 1, 1, (*red_eye, 255))             # glowing ember eyes
    c.rect(fx + 4, fy + 2, 1, 1, (*red_eye, 255))
    c.set(fx + 1, fy + 1, (*bone_d, 255))                     # fierce brow
    c.set(fx + 4, fy + 1, (*bone_d, 255))

    snout = c.paint_shaded_box("snout", 28, 0, 4, 2, 5, bone, pattern="bone", accent=(246, 242, 232), accent2=bone_d, seed=72)
    c.rect(snout["front"][0] + 1, snout["front"][1], 2, 1, (36, 30, 30, 255))  # nostrils
    c.paint_shaded_box("jaw", 50, 0, 4, 1, 4, shade(bone, -18)[:3], pattern="bone", accent2=bone_d, seed=73)
    c.paint_shaded_box("ear", 70, 0, 2, 3, 1, bone_d, pattern="bone", accent=bone, accent2=(90, 78, 66), seed=74)

    chest = c.paint_shaded_box("chest", 0, 16, 6, 6, 7, marrow, pattern="obsidian", accent=bone, accent2=(34, 24, 24), seed=75)
    for side in ("left", "right"):
        rx, ry, rw, rh = chest[side]
        for x in (1, 3, 5):
            if x < rw:
                c.rect(rx + x, ry, 1, rh - 1, (*bone, 255))   # crisp curving white ribs!
    c.rect(chest["top"][0] + 2, chest["top"][1], 2, 7, (*bone, 255))  # dorsal spine

    c.paint_shaded_box("pelvis", 30, 16, 4, 4, 7, marrow, pattern="bone", accent=bone, accent2=(44, 34, 32), seed=76)
    c.paint_shaded_box("spine_fin", 56, 16, 1, 2, 5, bone, pattern="bone", accent=(248, 244, 232), accent2=bone_d, seed=77)
    c.paint_shaded_box("leg_upper", 0, 34, 2, 5, 2, bone, pattern="bone", accent=(248, 244, 232), accent2=bone_d, seed=78)
    c.paint_shaded_box("leg_lower", 14, 34, 2, 4, 2, shade(bone, -14)[:3], pattern="bone", accent2=bone_d, seed=79)
    c.paint_shaded_box("tail", 28, 34, 2, 2, 7, bone, pattern="bone", accent=(248, 244, 232), accent2=bone_d, seed=80)

    c.save(ENTITY_DIR / "bone_dog.png")


def make_boggart() -> None:
    """Short hunched asymmetrical mud creature with moss hump, dragging long arm, reeds & glowing eyes."""
    c = Canvas(TEX_W, TEX_H, "boggart")
    mud = (82, 62, 46)
    silt = (50, 38, 28)
    moss = (84, 124, 52)
    reed = (128, 138, 66)
    eye = (242, 224, 78)

    head = c.paint_shaded_box("head", 0, 0, 8, 6, 7, mud, pattern="mud", accent=moss, accent2=silt, seed=91)
    fx, fy, fw, fh = head["front"]
    c.rect(fx, fy, fw, 1, (*moss, 255))
    c.rect(fx + 1, fy + 2, 2, 1, (*eye, 255))                 # jaundiced ambush eyes
    c.rect(fx + 5, fy + 3, 2, 1, (*eye, 255))                 # crooked asymmetric glare!
    c.rect(fx + 2, fy + 5, 4, 1, (32, 24, 18, 255))           # muddy gaping mouth

    c.paint_shaded_box("body", 34, 0, 8, 8, 6, mud, pattern="mud", accent=moss, accent2=silt, seed=92)
    c.paint_shaded_box("hump", 68, 0, 5, 6, 5, moss, pattern="leaves", accent=reed, accent2=(44, 68, 28), seed=93)
    c.paint_shaded_box("arm_long", 0, 22, 3, 12, 3, shade(mud, -8)[:3], pattern="mud", accent=moss, accent2=silt, seed=94)
    c.paint_shaded_box("arm_short", 18, 22, 3, 8, 3, mud, pattern="mud", accent=moss, accent2=silt, seed=95)
    c.paint_shaded_box("leg", 36, 22, 3, 5, 3, silt, pattern="mud", accent=mud, accent2=(28, 20, 14), seed=96)
    c.paint_shaded_box("reed", 54, 22, 1, 5, 1, reed, pattern="leaves", accent=(168, 178, 84), accent2=(64, 78, 36), seed=97)
    c.paint_shaded_box("moss_tuft", 64, 22, 4, 3, 3, moss, pattern="leaves", accent=reed, accent2=(42, 64, 26), seed=98)

    c.save(ENTITY_DIR / "boggart.png")


def make_frog_warrior() -> None:
    """Stocky wide-headed frog warrior with protruding eyes, recessed mouth, vivid pink tongue & spear."""
    c = Canvas(TEX_W, TEX_H, "frog_warrior")
    skin = (74, 138, 62)
    skin_d = (42, 86, 36)
    belly = (192, 206, 124)
    leather = (116, 78, 44)
    gold = (224, 184, 68)
    tongue_base = (226, 78, 112)
    tongue_tip = (255, 142, 166)

    head = c.paint_shaded_box("head", 0, 0, 10, 5, 8, skin, pattern="frog", accent=(106, 172, 82), accent2=skin_d, seed=101)
    fx, fy, fw, fh = head["front"]
    # Dark recessed mouth cavity right where the animated tongue erupts!
    c.rect(fx + 1, fy + 3, 8, 2, (88, 24, 38, 255))
    c.rect(fx + 2, fy + 3, 6, 1, (48, 12, 20, 255))
    c.rect(fx + 2, fy + 4, 6, 1, (*tongue_base, 255))         # curled tongue hint inside mouth

    eye = c.paint_shaded_box("eye_bump", 40, 0, 3, 3, 3, skin, pattern="frog", accent=(118, 182, 88), accent2=skin_d, seed=102)
    ex, ey, ew, eh = eye["front"]
    c.rect(ex, ey, 3, 2, (248, 218, 68, 255))                 # golden frog iris
    c.rect(ex + 1, ey, 1, 2, (20, 24, 18, 255))               # vertical slit pupil
    c.set(ex, ey, (255, 250, 196, 255))                       # glossy highlight

    c.paint_shaded_box("jaw", 56, 0, 9, 2, 7, belly, pattern="frog", accent=(218, 228, 164), accent2=(132, 144, 82), seed=103)

    # Dedicated vivid glossy coral-pink tongue shaft & tip!
    t_shaft = c.paint_shaded_box(
        "tongue_shaft", 0, 20, 2, 1, 16, tongue_base, pattern="bevel", accent=tongue_tip, accent2=(164, 36, 66), seed=104
    )
    tx, ty, tw, th = t_shaft["top"]
    c.rect(tx, ty + 1, 1, th - 2, (246, 118, 146, 255))       # wet specular groove
    t_tip = c.paint_shaded_box(
        "tongue_tip", 40, 20, 3, 1, 4, tongue_tip, pattern="bevel", accent=(255, 206, 216), accent2=tongue_base, seed=105
    )
    c.rect(t_tip["front"][0], t_tip["front"][1], 3, 1, (255, 212, 224, 255))

    torso = c.paint_shaded_box("torso", 0, 42, 9, 9, 7, skin, pattern="frog", accent=(106, 172, 82), accent2=skin_d, seed=106)
    bx, by, bw, bh = torso["front"]
    c.rect(bx + 1, by + 1, 7, 6, (*belly, 255))               # cream amphibian belly
    c.rect(bx, by + 7, bw, 2, (*leather, 255))                # warrior loin belt
    c.rect(bx + 3, by + 7, 3, 2, (*gold, 255))                # brass emblem buckle

    c.paint_shaded_box("pauldron", 36, 42, 4, 3, 4, leather, pattern="armor", accent=gold, accent2=(64, 42, 24), seed=107)
    c.paint_shaded_box("arm", 56, 42, 3, 9, 3, skin, pattern="frog", accent=(112, 176, 86), accent2=skin_d, seed=108)
    c.paint_shaded_box("thigh", 72, 42, 4, 6, 5, skin_d, pattern="frog", accent=skin, accent2=(24, 54, 22), seed=109)
    c.paint_shaded_box("foot", 94, 42, 5, 2, 6, skin, pattern="frog", accent=belly, accent2=skin_d, seed=110)

    # Swamp spear (shaft + broad iron blade)
    c.paint_shaded_box("spear_shaft", 0, 62, 2, 22, 2, leather, pattern="bark", accent=(156, 114, 72), accent2=(64, 40, 22), seed=111)
    c.paint_shaded_box("spear_head", 14, 62, 3, 6, 1, (186, 202, 214), pattern="armor", accent=(238, 246, 255), accent2=(96, 108, 122), seed=112)

    c.save(ENTITY_DIR / "frog_warrior.png")


def make_thorn_treant() -> None:
    """Tall ancient forest guardian (>=3.2 blocks) with deep bark, amber hollow eyes, layered canopy & thorns."""
    c = Canvas(TEX_W, TEX_H, "thorn_treant")
    bark = (86, 58, 38)
    bark_d = (48, 32, 20)
    leaf = (56, 108, 42)
    leaf_l = (104, 162, 68)
    leaf_d = (30, 62, 26)
    thorn = (158, 124, 88)
    glow = (255, 198, 66)

    head = c.paint_shaded_box("head", 0, 0, 10, 10, 8, bark, pattern="bark", accent=leaf, accent2=bark_d, seed=121)
    fx, fy, fw, fh = head["front"]
    c.rect(fx + 1, fy + 3, 3, 2, (28, 18, 12, 255))           # hollow sockets
    c.rect(fx + 6, fy + 3, 3, 2, (28, 18, 12, 255))
    c.rect(fx + 2, fy + 3, 2, 2, (*glow, 255))                # glowing amber eyes
    c.rect(fx + 6, fy + 3, 2, 2, (*glow, 255))
    c.rect(fx + 2, fy + 7, 6, 2, (28, 18, 12, 255))           # jagged wooden mouth
    c.set(fx + 3, fy + 7, (*glow, 255))
    c.set(fx + 6, fy + 8, (*glow, 255))

    c.paint_shaded_box("canopy_lo", 40, 0, 18, 6, 14, leaf, pattern="leaves", accent=leaf_l, accent2=leaf_d, seed=122)
    c.paint_shaded_box("canopy_hi", 0, 24, 12, 5, 10, leaf_l, pattern="leaves", accent=(148, 198, 86), accent2=leaf, seed=123)
    c.paint_shaded_box("trunk", 48, 24, 12, 16, 8, bark, pattern="bark", accent=leaf, accent2=bark_d, seed=124)
    tx, ty, tw, th = 56, 32, 12, 16
    c.rect(tx + 4, ty + 4, 4, 6, (34, 20, 14, 255))           # heartwood fissure
    c.rect(tx + 5, ty + 5, 2, 4, (*glow, 255))                # ancient sap core!

    c.paint_shaded_box("arm_upper", 0, 52, 6, 12, 6, bark, pattern="bark", accent=leaf, accent2=bark_d, seed=125)
    c.paint_shaded_box("arm_lower", 28, 52, 7, 11, 6, shade(bark, -10)[:3], pattern="bark", accent=leaf, accent2=bark_d, seed=126)
    c.paint_shaded_box("root_leg", 58, 52, 6, 13, 6, bark_d, pattern="bark", accent=bark, accent2=(28, 18, 12), seed=127)
    c.paint_shaded_box("root_foot", 86, 52, 7, 3, 9, bark_d, pattern="bark", accent=leaf, accent2=(26, 16, 10), seed=128)
    c.paint_shaded_box("thorn", 92, 24, 2, 5, 2, thorn, pattern="bone", accent=(214, 186, 148), accent2=(84, 56, 36), seed=129)
    c.paint_shaded_box("vine", 104, 24, 2, 8, 1, leaf, pattern="leaves", accent=leaf_l, accent2=leaf_d, seed=130)

    c.save(ENTITY_DIR / "thorn_treant.png")


def make_sporeling() -> None:
    """Compact mushroom creature with tiered glossy spotted cap, warm gills, chubby stem & tiny feet."""
    c = Canvas(TEX_W, TEX_H, "sporeling")
    cap = (138, 62, 164)
    cap_d = (78, 28, 102)
    spot = (212, 244, 126)
    stem = (224, 214, 188)
    stem_d = (164, 148, 122)

    cap_main = c.paint_shaded_box("cap_main", 0, 0, 12, 4, 12, cap, pattern="mushroom", accent=(194, 114, 224), accent2=cap_d, seed=141)
    for (ox, oy, w, h) in [(2, 2, 2, 2), (7, 1, 2, 2), (5, 6, 3, 2), (9, 8, 2, 2)]:
        c.rect(cap_main["top"][0] + ox, cap_main["top"][1] + oy, w, h, (*spot, 255))
    for side in ("front", "back", "left", "right"):
        sx, sy, sw, sh = cap_main[side]
        c.rect(sx + 2, sy + 1, 2, 1, (*spot, 255))
        if sw >= 10:
            c.rect(sx + 8, sy + 2, 2, 1, (*spot, 255))
    # Warm pleated mushroom gills underneath cap!
    gx, gy, gw, gh = cap_main["bottom"]
    for i in range(0, gw, 2):
        c.rect(gx + i, gy, 1, gh, (194, 168, 134, 255))

    cap_top = c.paint_shaded_box("cap_top", 54, 0, 8, 2, 8, shade(cap, 12)[:3], pattern="mushroom", accent=(214, 136, 240), accent2=cap, seed=142)
    c.rect(cap_top["top"][0] + 2, cap_top["top"][1] + 2, 2, 2, (*spot, 255))
    c.rect(cap_top["top"][0] + 5, cap_top["top"][1] + 4, 2, 2, (*spot, 255))

    stem_box = c.paint_shaded_box("stem", 0, 22, 6, 5, 6, stem, pattern="bone", accent=(246, 242, 226), accent2=stem_d, seed=143)
    fx, fy, fw, fh = stem_box["front"]
    c.rect(fx + 1, fy + 2, 1, 2, (36, 24, 48, 255))           # cute-but-creepy dark eyes
    c.rect(fx + 4, fy + 2, 1, 2, (36, 24, 48, 255))
    c.set(fx + 1, fy + 2, (*spot, 255))                       # spore glint
    c.set(fx + 4, fy + 2, (*spot, 255))

    c.paint_shaded_box("arm", 28, 22, 2, 3, 2, stem_d, pattern="bone", accent=stem, accent2=(116, 102, 82), seed=144)
    c.paint_shaded_box("foot", 40, 22, 2, 3, 3, stem_d, pattern="bone", accent=stem, accent2=(116, 102, 82), seed=145)

    c.save(ENTITY_DIR / "sporeling.png")


def make_crystal_golem() -> None:
    """Enormous 3.75x2.2 stone-and-amethyst monolith brute with faceted crystal spires & glowing rune core."""
    c = Canvas(TEX_W, TEX_H, "crystal_golem")
    stone = (102, 110, 128)
    stone_d = (54, 60, 74)
    stone_l = (152, 162, 182)
    crystal = (164, 92, 242)
    crystal_d = (86, 36, 148)
    bright = (232, 206, 255)

    head = c.paint_shaded_box("head", 0, 0, 10, 9, 9, stone, pattern="stone", accent=stone_l, accent2=stone_d, seed=151)
    fx, fy, fw, fh = head["front"]
    c.rect(fx + 1, fy + 3, 8, 2, (32, 24, 46, 255))           # deep visor slot
    c.rect(fx + 2, fy + 3, 2, 2, (*bright, 255))              # glowing runic eyes
    c.rect(fx + 6, fy + 3, 2, 2, (*bright, 255))
    c.rect(fx + 4, fy + 6, 2, 2, (*crystal, 255))             # forehead/chin rune

    chest = c.paint_shaded_box("chest", 42, 0, 20, 16, 12, stone, pattern="stone", accent=stone_l, accent2=stone_d, seed=152)
    cx, cy, cw, ch = chest["front"]
    c.rect(cx + 5, cy + 3, 10, 10, (*stone_d, 255))           # recessed chest bezel
    c.rect(cx + 6, cy + 4, 8, 8, (*crystal, 255))             # glowing amethyst heart!
    c.rect(cx + 8, cy + 6, 4, 4, (*bright, 255))
    c.set(cx + 9, cy + 7, (255, 250, 255, 255))
    c.rect(cx + 1, cy + 2, 2, 12, (*crystal_d, 255))          # etched side runes
    c.rect(cx + 17, cy + 2, 2, 12, (*crystal_d, 255))

    c.paint_shaded_box("pelvis", 0, 32, 14, 7, 10, stone_d, pattern="stone", accent=stone, accent2=(34, 38, 48), seed=153)
    c.paint_shaded_box("arm_upper", 52, 32, 8, 13, 8, stone, pattern="stone", accent=stone_l, accent2=stone_d, seed=154)
    fist = c.paint_shaded_box("fist", 0, 56, 10, 15, 9, stone_d, pattern="stone", accent=stone_l, accent2=(32, 36, 46), seed=155)
    c.rect(fist["front"][0] + 1, fist["front"][1] + 11, 8, 2, (*crystal, 255))  # glowing knuckles

    leg = c.paint_shaded_box("leg", 42, 56, 7, 16, 7, stone_d, pattern="stone", accent=stone, accent2=(30, 34, 44), seed=156)
    c.rect(leg["front"][0] + 1, leg["front"][1] + 10, 5, 2, (*stone_l, 255))    # greave band

    # Faceted removable crystal clusters (hidden cleanly after shatter!)
    c.paint_shaded_box("spire_lg", 86, 32, 5, 13, 5, crystal, pattern="crystal", accent=bright, accent2=crystal_d, seed=157)
    c.paint_shaded_box("spire_sm", 74, 56, 4, 8, 4, shade(crystal, 18)[:3], pattern="crystal", accent=bright, accent2=crystal_d, seed=158)
    c.paint_shaded_box("crystal_core", 94, 56, 6, 8, 4, bright, pattern="crystal", accent=(255, 250, 255), accent2=crystal, seed=159)

    c.save(ENTITY_DIR / "crystal_golem.png")


def make_storm_hawk() -> None:
    """Wide-winged avian storm raptor (~2.85 block wingspan) with layered feathers, hooked beak, tail fan & talons."""
    c = Canvas(TEX_W, TEX_H, "storm_hawk")
    slate = (58, 76, 112)
    slate_d = (34, 46, 72)
    wing_l = (128, 158, 204)
    bolt = (156, 236, 255)
    beak = (232, 184, 54)
    beak_d = (148, 108, 24)

    head = c.paint_shaded_box("head", 0, 0, 6, 5, 7, slate, pattern="feather", accent=bolt, accent2=slate_d, seed=161)
    fx, fy, fw, fh = head["front"]
    c.rect(fx, fy + 1, 2, 1, (*bolt, 255))                    # fierce electric eyes
    c.rect(fx + 4, fy + 1, 2, 1, (*bolt, 255))
    c.set(fx + 1, fy + 1, (255, 255, 255, 255))
    c.set(fx + 4, fy + 1, (255, 255, 255, 255))

    c.paint_shaded_box("crest", 28, 0, 4, 2, 4, wing_l, pattern="feather", accent=bolt, accent2=slate, seed=162)
    c.paint_shaded_box("beak_up", 46, 0, 2, 2, 4, beak, pattern="bevel", accent=(255, 224, 116), accent2=beak_d, seed=163)
    c.paint_shaded_box("beak_tip", 60, 0, 2, 2, 1, beak_d, pattern="bevel", accent=beak, accent2=(92, 64, 14), seed=164)

    torso = c.paint_shaded_box("torso", 0, 16, 7, 6, 11, slate, pattern="feather", accent=wing_l, accent2=slate_d, seed=165)
    bx, by, bw, bh = torso["bottom"]
    c.rect(bx + 1, by + 1, bw - 2, bh - 2, (*wing_l, 255))    # pale underbelly countershading

    # Broad two-segment articulated wings (total ~2.85 blocks wingspan!)
    win = c.paint_shaded_box("wing_inner", 40, 16, 10, 2, 7, slate, pattern="feather", accent=wing_l, accent2=slate_d, seed=166)
    c.rect(win["top"][0], win["top"][1] + 5, 10, 2, (*wing_l, 255))

    wout = c.paint_shaded_box("wing_outer", 0, 36, 11, 1, 6, wing_l, pattern="feather", accent=bolt, accent2=slate, seed=167)
    wx, wy, ww, wh = wout["top"]
    c.rect(wx, wy + 5, ww, 1, (*bolt, 255))                   # lightning-tipped primary feathers!
    c.rect(wx + ww - 2, wy + 1, 2, 4, (*bolt, 255))

    wfeather = c.paint_shaded_box("wing_tip", 40, 36, 5, 1, 3, slate_d, pattern="feather", accent=bolt, accent2=(20, 28, 46), seed=168)
    c.rect(wfeather["top"][0] + 2, wfeather["top"][1], 3, 2, (*bolt, 255))

    tail = c.paint_shaded_box("tail", 0, 52, 9, 1, 10, slate_d, pattern="feather", accent=bolt, accent2=(22, 30, 48), seed=169)
    c.rect(tail["top"][0], tail["top"][1] + 8, 9, 2, (*wing_l, 255))
    c.rect(tail["top"][0] + 3, tail["top"][1] + 9, 3, 1, (*bolt, 255))

    c.paint_shaded_box("talon", 42, 52, 2, 5, 2, beak, pattern="armor", accent=(255, 224, 116), accent2=beak_d, seed=170)
    c.paint_shaded_box("claw", 54, 52, 3, 1, 3, (34, 38, 46), pattern="bevel", accent=beak_d, accent2=(14, 16, 20), seed=171)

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


def make_egg(name: str, primary: RGB, secondary: RGB, accent: RGB, seed: int) -> None:
    c = Canvas(16, 16, name)
    for y, row in enumerate(EGG_ROWS):
        for x, ch in enumerate(row):
            if ch != "X":
                continue
            border = (
                y == 0
                or EGG_ROWS[y - 1][x] != "X"
                or y == 15
                or EGG_ROWS[y + 1][x] != "X"
                or x == 0
                or row[x - 1] != "X"
                or x == 15
                or row[x + 1] != "X"
            )
            dist_hi = math.hypot(x - 5.5, y - 5.0)
            if border:
                col = shade(primary, -46)[:3]
            elif dist_hi < 2.1:
                col = mix(primary, (255, 255, 255), 0.34)
            elif y >= 11:
                col = shade(primary, -22)[:3]
            else:
                n = hash2(x, y, seed)
                col = shade(primary, (n - 0.5) * 14)[:3]
            c.set(x, y, (*col, 255))
    # Deliberate organic speckle spots
    spots = [(5, 7), (6, 7), (6, 8), (10, 5), (10, 6), (9, 10), (10, 10), (4, 11), (8, 8)]
    for i, (sx, sy) in enumerate(spots):
        if EGG_ROWS[sy][sx] == "X":
            col = accent if i % 4 == 0 else secondary
            c.set(sx, sy, (*col, 255))
    c.save(ITEM_DIR / f"{name}_spawn_egg.png")


# Orthographic front-view silhouette boxes (x_min, x_max, y_feet_up_min, y_feet_up_max, rgb)
# Coordinates in Minecraft pixels (16 px = 1 block), y=0 is ground, +y is UP.
SILHOUETTES: list[tuple[str, str, list[tuple[float, float, float, float, RGB]]]] = [
    ("Player (ref)", "1.80m", [
        (-4, 4, 24, 32, (112, 124, 138)),
        (-4, 4, 12, 24, (92, 106, 122)),
        (-8, -4, 12, 24, (84, 96, 112)),
        (4, 8, 12, 24, (84, 96, 112)),
        (-4, 0, 0, 12, (64, 72, 86)),
        (0, 4, 0, 12, (64, 72, 86)),
    ]),
    ("Sporeling", "0.85m", [
        (-6, 6, 8, 12, (138, 62, 164)),
        (-4, 4, 12, 14, (162, 84, 188)),
        (-3, 3, 3, 8, (224, 214, 188)),
        (-5, -3, 4, 7, (164, 148, 122)),
        (3, 5, 4, 7, (164, 148, 122)),
        (-2.8, -0.8, 0, 3, (164, 148, 122)),
        (0.8, 2.8, 0, 3, (164, 148, 122)),
    ]),
    ("Bone Dog", "0.90m", [
        (-3.5, 3.5, 9, 14, (224, 218, 200)),
        (-2, 2, 10, 12, (255, 76, 52)),
        (-3, 3, 6, 12, (58, 44, 42)),
        (-2.8, -0.8, 0, 8, (206, 198, 180)),
        (0.8, 2.8, 0, 8, (206, 198, 180)),
        (-0.8, 0.8, 12, 15, (224, 218, 200)),
    ]),
    ("Boggart", "1.15m", [
        (-4, 4, 12, 18, (82, 62, 46)),
        (1, 6, 11, 17, (84, 124, 52)),
        (-4, 4, 5, 13, (68, 50, 36)),
        (-7, -4, 1, 13, (62, 46, 34)),
        (4, 7, 5, 13, (82, 62, 46)),
        (-3.5, -0.5, 0, 5, (50, 38, 28)),
        (0.5, 3.5, 0, 5, (50, 38, 28)),
    ]),
    ("Frog Warrior", "1.45m", [
        (-5, 5, 17, 22, (74, 138, 62)),
        (-4.5, -1.5, 21, 24, (248, 218, 68)),
        (1.5, 4.5, 21, 24, (248, 218, 68)),
        (-3, 3, 18, 19, (226, 78, 112)),  # visible mouth tongue hint
        (-4.5, 4.5, 8, 17, (74, 138, 62)),
        (-3.5, 3.5, 10, 16, (192, 206, 124)),
        (-8, -4.5, 7, 16, (74, 138, 62)),
        (4.5, 8, 7, 16, (74, 138, 62)),
        (-9.5, -7.5, 2, 24, (116, 78, 44)),  # spear
        (-10, -7, 24, 30, (186, 202, 214)),
        (-5, -1, 0, 8, (42, 86, 36)),
        (1, 5, 0, 8, (42, 86, 36)),
    ]),
    ("Skeleton Army", "1.99m", [
        (-4, 4, 25, 28, (76, 84, 96)),
        (-3.5, 3.5, 22, 29, (218, 212, 194)),
        (-3.5, 3.5, 11, 22, (46, 48, 54)),
        (-2.5, 2.5, 16, 21, (218, 212, 194)),
        (-7, -3.5, 20, 23, (76, 84, 96)),
        (3.5, 7, 20, 23, (76, 84, 96)),
        (-6, -4, 10, 21, (218, 212, 194)),
        (4, 6, 10, 21, (218, 212, 194)),
        (5, 11, 10, 17, (142, 78, 48)),   # shield
        (-8, -6, 12, 25, (146, 158, 174)), # blade
        (-3, -1, 0, 12, (218, 212, 194)),
        (1, 3, 0, 12, (218, 212, 194)),
    ]),
    ("Shadow Wizard", "2.15m", [
        (-2.5, 2.5, 31, 37, (50, 38, 84)),
        (-3.5, 3.5, 26, 31, (42, 30, 74)),
        (-6, 6, 25, 26, (22, 14, 42)),
        (-3.5, 3.5, 19, 25, (74, 62, 92)),
        (-4.5, 4.5, 10, 20, (42, 30, 74)),
        (-4.5, 4.5, 0, 11, (36, 24, 64)),
        (-8.5, -4.5, 10, 20, (22, 14, 42)),
        (4.5, 8.5, 10, 20, (22, 14, 42)),
        (-10, -8, 1, 24, (82, 58, 42)),
        (-11, -7, 24, 28, (176, 98, 255)),
    ]),
    ("Ember Wizard", "2.20m", [
        (-6, -4, 28, 35, (28, 20, 22)),   # horns
        (4, 6, 28, 35, (28, 20, 22)),
        (-4.5, 4.5, 26, 29, (196, 134, 52)),
        (-3.5, 3.5, 19, 27, (74, 48, 44)),
        (-7.5, 7.5, 19, 23, (38, 30, 34)), # spiked mantle
        (-4, 4, 8, 20, (132, 28, 24)),
        (-8, -4, 9, 20, (38, 30, 34)),
        (4, 8, 9, 20, (38, 30, 34)),
        (-4, -1, 0, 10, (58, 34, 34)),
        (1, 4, 0, 10, (58, 34, 34)),
        (-11, -9, 1, 26, (46, 36, 34)),
        (-12, -8, 26, 30, (255, 148, 32)),
    ]),
    ("Storm Hawk", "0.9m x 2.85m", [
        (-3, 3, 18, 23, (58, 76, 112)),
        (-1, 1, 19, 21, (232, 184, 54)),
        (-3.5, 3.5, 12, 19, (58, 76, 112)),
        (-13.5, -3.5, 16, 18, (58, 76, 112)),
        (-24, -13.5, 16, 17, (128, 158, 204)),
        (3.5, 13.5, 16, 18, (58, 76, 112)),
        (13.5, 24, 16, 17, (128, 158, 204)),
        (-2.5, -0.5, 8, 12, (232, 184, 54)),
        (0.5, 2.5, 8, 12, (232, 184, 54)),
    ]),
    ("Thorn Treant", "3.25m", [
        (-9, 9, 41, 47, (56, 108, 42)),
        (-6, 6, 47, 52, (104, 162, 68)),
        (-5, 5, 31, 41, (86, 58, 38)),
        (-6, 6, 15, 31, (86, 58, 38)),
        (-12.5, -6, 10, 32, (74, 48, 32)),
        (6, 12.5, 10, 32, (74, 48, 32)),
        (-10, -8, 32, 37, (158, 124, 88)),
        (8, 10, 32, 37, (158, 124, 88)),
        (-6, -1, 0, 15, (48, 32, 20)),
        (1, 6, 0, 15, (48, 32, 20)),
    ]),
    ("Crystal Golem", "3.75m x 2.2m", [
        (-5, 5, 42, 51, (102, 110, 128)),
        (-10, 10, 26, 42, (102, 110, 128)),
        (-4, 4, 30, 38, (164, 92, 242)),
        (-15, -10, 39, 53, (164, 92, 242)), # shoulder crystals
        (10, 15, 39, 53, (164, 92, 242)),
        (-12, -8, 42, 60, (232, 206, 255)),
        (8, 12, 42, 60, (232, 206, 255)),
        (-18, -10, 10, 38, (82, 88, 106)),
        (10, 18, 10, 38, (82, 88, 106)),
        (-7, 7, 16, 26, (54, 60, 74)),
        (-7.5, -1.5, 0, 16, (54, 60, 74)),
        (1.5, 7.5, 0, 16, (54, 60, 74)),
    ]),
]


def render_contact_sheet() -> None:
    """Renders exact-scale orthographic silhouette sheet with 1-block horizontal grid lines."""
    px_per_mc = 3
    slot_w = 170
    w = slot_w * len(SILHOUETTES) + 40
    h = 260
    ground_y = 228
    c = Canvas(w, h, "contact_sheet")
    c.rect(0, 0, w, h, (24, 28, 36, 255))

    # 1-block horizontal reference grid (0m..4m)
    for m in range(5):
        gy = ground_y - m * 16 * px_per_mc
        line_col = (196, 204, 218, 255) if m == 0 else (54, 62, 78, 255)
        c.rect(0, gy, w, 2 if m == 0 else 1, line_col)

    for idx, (_name, _size, boxes) in enumerate(SILHOUETTES):
        cx = 20 + idx * slot_w + slot_w // 2
        if idx % 2 == 1:
            c.rect(20 + idx * slot_w, 8, slot_w, ground_y - 8, (28, 33, 42, 255))
        for x0, x1, y0, y1, rgb in boxes:
            rx0 = int(round(cx + x0 * px_per_mc))
            rx1 = int(round(cx + x1 * px_per_mc))
            ry0 = int(round(ground_y - y1 * px_per_mc))
            ry1 = int(round(ground_y - y0 * px_per_mc))
            rw = max(1, rx1 - rx0)
            rh = max(1, ry1 - ry0)
            c.rect(rx0, ry0, rw, rh, (*rgb, 255))
            # Dark 1px crisp silhouette outline
            border = shade(rgb, -56)
            c.rect(rx0, ry0, rw, 1, border)
            c.rect(rx0, ry0 + rh - 1, rw, 1, border)
            c.rect(rx0, ry0, 1, rh, border)
            c.rect(rx0 + rw - 1, ry0, 1, rh, border)

    c.save(PREVIEW_DIR / "s15-mob-comparison.png")


def main() -> None:
    make_shadow_wizard()
    make_ember_wizard()
    make_skeleton_army()
    make_bone_dog()
    make_boggart()
    make_frog_warrior()
    make_thorn_treant()
    make_sporeling()
    make_crystal_golem()
    make_storm_hawk()

    eggs = [
        ("shadow_wizard", (42, 30, 74), (176, 98, 255), (226, 186, 86), 201),
        ("ember_wizard", (132, 28, 24), (255, 148, 32), (255, 228, 92), 202),
        ("skeleton_army", (212, 206, 188), (76, 84, 96), (142, 78, 48), 203),
        ("bone_dog", (220, 212, 192), (58, 44, 42), (255, 76, 52), 204),
        ("boggart", (82, 62, 46), (84, 124, 52), (242, 224, 78), 205),
        ("frog_warrior", (74, 138, 62), (192, 206, 124), (226, 78, 112), 206),
        ("thorn_treant", (86, 58, 38), (56, 108, 42), (255, 198, 66), 207),
        ("sporeling", (138, 62, 164), (212, 244, 126), (224, 214, 188), 208),
        ("crystal_golem", (102, 110, 128), (164, 92, 242), (232, 206, 255), 209),
        ("storm_hawk", (58, 76, 112), (156, 236, 255), (232, 184, 54), 210),
    ]
    for name, primary, secondary, accent, seed in eggs:
        make_egg(name, primary, secondary, accent, seed)

    render_contact_sheet()
    print(f"Generated 10x 128x128 entity textures, 10x 16x16 spawn eggs, and contact sheet {PREVIEW_DIR / 's15-mob-comparison.png'}")


if __name__ == "__main__":
    main()
