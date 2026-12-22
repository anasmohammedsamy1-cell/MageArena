"""
Palette-indexed pixel art definitions for Mage Arena.

Style rules (docs/ART_SPEC.md):
- Classic Minecraft pixel art: hard pixels, no anti-aliasing, limited palette per sprite.
- Every character in a pixel grid maps to a hex RGBA colour in its named palette (`.` = transparent).
- Edit any pixel or colour here and re-run `python3 tools/art/generate_art.py` to regenerate PNGs
  and the 8x contact sheets under `docs/art-preview/`.
- Override rule: placing a custom PNG with the same path and dimensions in a resource pack or
  replacing the file in `src/main/resources/assets/mage_arena/textures/` overrides it with zero
  code changes.
"""

from __future__ import annotations

# ---------------------------------------------------------------------------
# Shared named palettes (classic stepped ramps, RGBA hex strings)
# ---------------------------------------------------------------------------

TRANSPARENT = "#00000000"

BOOK_PALETTE = {
    ".": TRANSPARENT,
    # Purple leather cover (4 steps)
    "k": "#1D0B2BFF",  # deepest outline / shadow
    "p": "#3B1759FF",  # dark leather base
    "P": "#5A2484FF",  # mid leather highlight
    "l": "#7B3BB0FF",  # bright leather bevel
    # Gold trim & clasps (4 steps)
    "d": "#6E4A12FF",  # tarnished gold shadow
    "g": "#B8841EFF",  # gold midtone
    "G": "#E6B83EFF",  # gold highlight
    "y": "#FFF099FF",  # gold glint
    # Arcane gem / rune (3 steps)
    "m": "#9D4EDDFF",  # gem edge
    "M": "#E0AAFFFF",  # gem glow
    "w": "#FFFFFFFF",  # gem specular
    # Cream parchment pages (4 steps)
    "s": "#9A8968FF",  # page edge / shadow / gutter
    "c": "#CBB994FF",  # shaded cream
    "C": "#E8D9B5FF",  # main cream page
    "W": "#F7EED6FF",  # bright page highlight
    # Faint ink lines (2 steps)
    "i": "#5C4359FF",  # faded dark-violet ink
    "I": "#85697FFF",  # very faint ink
}

MISSILE_PALETTE = {
    ".": TRANSPARENT,
    "k": "#1A0529FF",  # deepest void purple
    "d": "#3C096CFF",  # dark arcane purple
    "p": "#5A189AFF",  # magic missile primary
    "m": "#9D4EDDFF",  # bright violet
    "l": "#C77DFFFF",  # secondary lilac glow
    "M": "#F0D6FFFF",  # inner bright sheen
    "w": "#FFFFFFFF",  # hot white core
}

RING_PALETTE = {
    ".": TRANSPARENT,
    "d": "#3C096C80",  # outer translucent shadow
    "p": "#5A189ACC",  # mid purple ring
    "m": "#9D4EDDFF",  # bright violet
    "l": "#D8A6FFFF",  # pale glow
    "w": "#FFFFFFFF",  # crisp spark dot
}

GLOW_PALETTE = {
    ".": TRANSPARENT,
    "f": "#7B2CBF44",  # faint outer halo
    "d": "#9D4EDD88",  # soft mid halo
    "m": "#C77DFFCC",  # inner glow step
    "l": "#F2DCFFFF",  # bright bloom
    "w": "#FFFFFFFF",  # pure center
}

SPARK_PALETTE = {
    ".": TRANSPARENT,
    "d": "#5A189AFF",  # dark tip
    "m": "#B56EFFFF",  # violet body
    "l": "#EED8FFFF",  # bright cross
    "w": "#FFFFFFFF",  # pure sparkle
}

SMOKE_PALETTE = {
    ".": TRANSPARENT,
    "k": "#26222AFF",  # charred edge
    "d": "#3E3845FF",  # dark ash
    "m": "#5E5666FF",  # mid smoke
    "l": "#827A8AFF",  # light puff
    "t": "#5E566699",  # fading smoke
    "f": "#3E384555",  # whisper fade
}

PAPER_PALETTE = {
    ".": TRANSPARENT,
    "s": "#9A8968FF",  # torn edge shadow
    "c": "#CFC09EFF",  # cream base
    "C": "#EFE2C2FF",  # bright cream
    "i": "#6E5066FF",  # tiny ink rune mark
}

FROST_PALETTE = {
    ".": TRANSPARENT,
    "d": "#2B88B8FF",  # deep ice blue
    "m": "#62D0FFFF",  # spec 04 freeze primary
    "l": "#B8EEFFFF",  # bright frost
    "w": "#FFFFFFFF",  # crystal glint
}

EMBER_PALETTE = {
    ".": TRANSPARENT,
    "k": "#6A1B0AFF",  # dark coal
    "d": "#C83214FF",  # deep red-orange
    "o": "#FF5A1FFF",  # spec 04 fire primary
    "g": "#FFB703FF",  # bright gold spark
    "w": "#FFF3B0FF",  # hot white-yellow core
}

FIRE_BALL_CORE_PALETTE = {
    ".": TRANSPARENT,
    "k": "#5A1206EE",  # scorched outer ember edge
    "r": "#D92B04FF",  # crimson fire ring
    "o": "#FF7B00FF",  # blazing orange shell
    "y": "#FFC832FF",  # bright solar gold
    "w": "#FFF3B0FF",  # white-hot molten core
}

FIRE_BALL_CORE_FRAMES = [
    [
        "................",
        "......krrk......",
        "....kroooork....",
        "...krooyyoorr...",
        "..krrooyyyoork..",
        "..krooywwyyook..",
        ".krooywwwwyoork.",
        ".krooywwwwyoor..",
        ".krooywwwwyoork.",
        "..krooywwyyook..",
        "..krrooyyyoork..",
        "...krooyyoorr...",
        "....kroooork....",
        "......krrk......",
        "................",
        "................",
    ],
    [
        ".......rk.......",
        ".....kroork.....",
        "...krroooork....",
        "..krooyyyoork...",
        "..kooyywwyook...",
        ".krooywwwwyoork.",
        ".krooywwwwyoor..",
        ".krooywwwwyoor..",
        ".krooywwwwyoork.",
        "..kooyywwyook...",
        "..krooyyyoork...",
        "...krroooork....",
        "....krroork.....",
        "......krk.......",
        "................",
        "................",
    ],
    [
        "................",
        ".....kr..rk.....",
        "...krooooork....",
        "..krrooyyoorr...",
        "..krooyyyyook...",
        ".krooywwwwyoork.",
        ".kroywwwwwyyor..",
        ".kroywwwwwyyor..",
        ".krooywwwwyoork.",
        "..krooyyyyook...",
        "..krrooyyoorr...",
        "...krooooork....",
        "....kr..krk.....",
        "................",
        "................",
        "................",
    ],
    [
        "......k..k......",
        "....krroork.....",
        "...krooyooork...",
        "..krooyyyyoor...",
        "..krooywwyyook..",
        ".krooywwwwyoork.",
        ".kroywwwwwyyork.",
        ".krooywwwwyoork.",
        ".krooywwwwyoork.",
        "..krooywwyyook..",
        "..krooyyyyoor...",
        "...krooyooork...",
        "....krroork.....",
        "......krrk......",
        "................",
        "................",
    ],
]

HIT_PUFF_PALETTE = {
    ".": TRANSPARENT,
    "d": "#3C096CAA",  # outer purple whisper
    "p": "#7B2CBFEE",  # bright hit ring
    "m": "#C77DFFFF",  # violet flare
    "l": "#F5E6FFFF",  # pale flash
    "w": "#FFFFFFFF",  # pinpoint core
}

MANA_PALETTE = {
    ".": TRANSPARENT,
    "k": "#131018FF",  # outer frame border
    "s": "#362C42FF",  # inner stone bevel
    "d": "#59411EFF",  # gold trim shadow
    "g": "#B8841EFF",  # gold corner trim
    "G": "#E8BF4AFF",  # gold corner glint
    "t": "#141D33FF",  # empty trough dark navy
    "T": "#1E2B4AFF",  # empty trough inner line
    # Fill ramp
    "b": "#1B449CFF",  # deep sapphire bottom
    "B": "#2B6CE6FF",  # mid mana blue
    "c": "#4DA3FFFF",  # bright mana top
    "C": "#9AD4FFFF",  # mana crest highlight
    "w": "#E6F6FFFF",  # mana sparkle notch
}

def _mic_palette(cap_dark: str, cap_mid: str, cap_bright: str, accent: str = TRANSPARENT) -> dict[str, str]:
    return {
        ".": TRANSPARENT,
        "k": "#16141BFF",  # pixel outline
        "s": "#54505CFF",  # stand dark metal
        "S": "#9E99A8FF",  # stand bright metal
        "d": cap_dark,
        "m": cap_mid,
        "l": cap_bright,
        "w": "#FFFFFFFF",
        "a": accent,
    }


def _check_grid(name: str, grid: list[str], width: int, height: int, palette: dict[str, str]) -> list[str]:
    if len(grid) != height:
        raise ValueError(f"{name}: expected {height} rows, got {len(grid)}")
    for r_idx, row in enumerate(grid):
        if len(row) != width:
            raise ValueError(f"{name} row {r_idx}: expected {width} cols, got {len(row)}: {row!r}")
        for ch in row:
            if ch not in palette:
                raise ValueError(f"{name} row {r_idx}: unknown palette char {ch!r}")
    return grid


# ---------------------------------------------------------------------------
# 1. Spell Book item icon (16x16)
# ---------------------------------------------------------------------------

ITEM_SPELL_BOOK = [
    "................",
    ".....kkkkkkkkk..",
    "...kkGggggggGgk.",
    "..kGplPPPPPPPlk.",
    "..kPpPPPPPPPPPk.",
    "..kPpPPmMmPPPPk.",
    "..kPpPmMwMmPPPk.",
    "..kPpPPmMmPPPPk.",
    "..kPpPPPPPPPPPk.",
    "..kGpgPPPPPPgGk.",
    "..kpggdPPPPdggk.",
    "..kdsWWCCCCWWsk.",
    "...ksCcciCccCsk.",
    "....kWWCCCCWWk..",
    ".....kkkkkkkk...",
    "................",
]


# ---------------------------------------------------------------------------
# 2. Open Spell Book 3D entity texture (64x32, exact vanilla BookModel UV!)
# ---------------------------------------------------------------------------
# Vanilla BookModel.createBodyLayer() UV regions (LayerDefinition 64x32):
#   right_lid   texOffs(0, 0)   box 6x10x0 -> front/outer [0..5, 0..9], back/inner [6..11, 0..9]
#   seam        texOffs(12, 0)  box 2x10x0 -> outer spine [12..13, 0..9], inner spine [14..15, 0..9]
#   left_lid    texOffs(16, 0)  box 6x10x0 -> front/inner [16..21, 0..9], back/outer [22..27, 0..9]
#   right_pages texOffs(0, 10)  box 5x8x1  -> top [1..5,10], bot [6..10,10],
#                                             -X [0,11..18], front [1..5,11..18],
#                                             +X [6,11..18], back [7..11,11..18]
#   left_pages  texOffs(12, 10) box 5x8x1  -> top [13..17,10], bot [18..22,10],
#                                             -X [12,11..18], front [13..17,11..18],
#                                             +X [18,11..18], back [19..23,11..18]
#   flip_page1/2 texOffs(24, 10) box 5x8x0 -> face A [24..28,10..17], face B [29..33,10..17]

def _blit_text(canvas: list[list[str]], x0: int, y0: int, rows: list[str]) -> None:
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            canvas[y0 + dy][x0 + dx] = ch


def build_spell_book_3d() -> list[str]:
    canvas = [["." for _ in range(64)] for _ in range(32)]

    # Outer cover (purple leather, gold corners/trim, small glowing gem/rune)
    cover_outer_l = [
        "kGgggk",
        "gPllPg",
        "gPmmPg",
        "gPMwPg",
        "gPmMPg",
        "gPPpPg",
        "gPllPg",
        "gPppPg",
        "gPppPg",
        "kGgggk",
    ]
    cover_outer_r = [
        "kgggGk",
        "gPllPg",
        "gPppPg",
        "gPmMPg",
        "gPMwPg",
        "gPmmPg",
        "gPPpPg",
        "gPllPg",
        "gPppPg",
        "kgggGk",
    ]
    # Inner cover lining (deep purple leather with thin gold rim)
    cover_inner = [
        "kgGGgk",
        "gppppg",
        "gpPPpg",
        "gpPPpg",
        "gpPPpg",
        "gpPPpg",
        "gpPPpg",
        "gpPPpg",
        "gppppg",
        "kgGGgk",
    ]
    # Spine / seam (readable ribbed gold bands + dark purple leather)
    spine_outer = [
        "dg",
        "pp",
        "gG",
        "pp",
        "Pm",
        "pM",
        "pp",
        "gG",
        "pp",
        "dg",
    ]
    spine_inner = [
        "dp",
        "pp",
        "pP",
        "pp",
        "pp",
        "pp",
        "pp",
        "pP",
        "pp",
        "dp",
    ]

    # Place covers and spine
    # Put outer decorative cover on BOTH right_lid[0..5] and left_lid[22..27] (outer faces),
    # and inner lining on right_lid[6..11] and left_lid[16..21].
    _blit_text(canvas, 0, 0, cover_outer_r)
    _blit_text(canvas, 6, 0, cover_inner)
    _blit_text(canvas, 12, 0, spine_outer)
    _blit_text(canvas, 14, 0, spine_inner)
    _blit_text(canvas, 16, 0, cover_inner)
    _blit_text(canvas, 22, 0, cover_outer_l)

    # Extra crisp duplicate rune emblem on right/left inner-side covers at x=28..39? No, leave unused pixels transparent!
    # Vanilla BookModel reads only [0..33, 0..18].

    # Page edge strips (top/bottom 5x1 and side 1x8)
    page_edge_h_top = "sCWCs"
    page_edge_h_bot = "scWcs"
    page_edge_v_spine = "sscccssc"
    page_edge_v_outer = "cWWCCWsc"

    # Page faces (5x8) — cream parchment with faint horizontal arcane text lines
    page_face_a = [
        "sWWWs",
        "sIiIs",
        "sCWCs",
        "siiis",
        "sCWWs",
        "sIiis",
        "sCWCs",
        "sCCcs",
    ]
    page_face_b = [
        "sWWWs",
        "siiIs",
        "sCWWs",
        "sIils".replace("l", "i"),
        "sCWCs",
        "siiIs",
        "sCWWs",
        "sCCcs",
    ]

    # Right pages block: texOffs(0, 10), size 5x8x1 -> X: 0..11, Y: 10..18
    _blit_text(canvas, 1, 10, [page_edge_h_top])
    _blit_text(canvas, 6, 10, [page_edge_h_bot])
    for dy in range(8):
        canvas[11 + dy][0] = page_edge_v_spine[dy]
        canvas[11 + dy][6] = page_edge_v_outer[dy]
    _blit_text(canvas, 1, 11, page_face_a)
    _blit_text(canvas, 7, 11, page_face_b)

    # Left pages block: texOffs(12, 10), size 5x8x1 -> X: 12..23, Y: 10..18
    _blit_text(canvas, 13, 10, [page_edge_h_top])
    _blit_text(canvas, 18, 10, [page_edge_h_bot])
    for dy in range(8):
        canvas[11 + dy][12] = page_edge_v_outer[dy]
        canvas[11 + dy][18] = page_edge_v_spine[dy]
    _blit_text(canvas, 13, 11, page_face_b)
    _blit_text(canvas, 19, 11, page_face_a)

    # Flipping page 1 & 2: texOffs(24, 10), size 5x8x0 -> X: 24..33, Y: 10..17
    flip_a = [
        "WWCWs",
        "IiIcs",
        "CWWCs",
        "iiIcs",
        "CWCWs",
        "IiiCs",
        "CWWCs",
        "cCCcs",
    ]
    flip_b = [
        "sWCWW",
        "scIiI",
        "sCWWC",
        "scIii",
        "sCWCW",
        "sciiI",
        "sCWWC",
        "scCCc",
    ]
    _blit_text(canvas, 24, 10, flip_a)
    _blit_text(canvas, 29, 10, flip_b)

    return ["".join(row) for row in canvas]


# ---------------------------------------------------------------------------
# 3. Particle sprites (16x16, multiple frames where animation helps)
# ---------------------------------------------------------------------------

MAGIC_MISSILE_FRAMES = [
    [
        "................",
        "................",
        ".......p........",
        "......pmp.......",
        ".....pmlmp......",
        "....pmMwlmp.....",
        "...pmMwwwlmp....",
        "..dpMwMMwwMpd...",
        "...pmMwwwlmp....",
        "....pmMwlmp.....",
        ".....pmlmp......",
        "......pmp.......",
        ".......d........",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        ".......d........",
        "......pmp.......",
        ".....pmllp......",
        "....pmMwlmp.....",
        "...pmMwwwlmp....",
        "..pmMwwwwwlmp...",
        ".dpMwMwwwMwMpd..",
        "..pmMwwwwwlmp...",
        "...pmMwwwlmp....",
        "....pmMwlmp.....",
        ".....plllp......",
        "......pmp.......",
        ".......p........",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        ".....p...d......",
        "......plp.......",
        ".....pMMMp......",
        "....pMwMwlmp....",
        "...pMwwwwMlp....",
        "..dpMwwwwwMpd...",
        "...pMwwwwMlp....",
        "....pMwMwlmp....",
        ".....pMMMp......",
        "......plp.......",
        "......d...p.....",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        ".......p........",
        "......pdp.......",
        ".....pmlmp......",
        "....pmMwlmp.....",
        "...pmMwwwmmp....",
        "..dplwwwwwlpd...",
        "...pmMwwwmmp....",
        "....pmMwlmp.....",
        ".....pmlmp......",
        "......pdp.......",
        ".......p........",
        "................",
        "................",
        "................",
    ],
]

MAGIC_MISSILE_TRAIL_FRAMES = [
    [
        "................",
        "................",
        "................",
        "................",
        ".......d........",
        "......pmp.......",
        ".....plwlp......",
        "....dmwwwmd.....",
        ".....plwlp......",
        "......pmp.......",
        ".......d........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        "......d.d.......",
        ".....pmllp......",
        ".....pMwwp......",
        ".....pmllp......",
        "......d.d.......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......p........",
        "......pMp.......",
        ".....dmMmd......",
        "......pdp.......",
        ".......k........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "......d.p.......",
        ".......m........",
        "......p.k.......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
]

RING_FRAMES = [
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        "......pmmp......",
        ".....plwwlp.....",
        ".....pm..mp.....",
        ".....pm..mp.....",
        ".....plwwlp.....",
        "......pmmp......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "......pmmp......",
        "....pplwwlpp....",
        "...pmm....mmp...",
        "...pl......lp...",
        "...pw......wp...",
        "...pw......wp...",
        "...pl......lp...",
        "...pmm....mmp...",
        "....pplwwlpp....",
        "......pmmp......",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "......pmmp......",
        "....pdlwwldp....",
        "..ppm......mpp..",
        "..pl........lp..",
        ".pm..........mp.",
        ".pw..........wp.",
        ".pl..........lp.",
        ".pl..........lp.",
        ".pw..........wp.",
        ".pm..........mp.",
        "..pl........lp..",
        "..ppm......mpp..",
        "....pdlwwldp....",
        "......pmmp......",
        "................",
    ],
    [
        ".....p..m..p....",
        "...d........d...",
        "..p..........p..",
        ".m............m.",
        "................",
        "p..............p",
        "w..............w",
        "................",
        "................",
        "w..............w",
        "p..............p",
        "................",
        ".m............m.",
        "..p..........p..",
        "...d........d...",
        ".....p..m..p....",
    ],
]

GLOW_FRAMES = [
    [
        "................",
        "................",
        ".......ff.......",
        "......fddf......",
        ".....fdmmdf.....",
        "....fdmllmddf...",
        "...fdmlwwlmdf...",
        "..fdmlwwwwlmdf..",
        "..fdmlwwwwlmdf..",
        "...fdmlwwlmdf...",
        "...fddmllmmdf...",
        ".....fdmmdf.....",
        "......fddf......",
        ".......ff.......",
        "................",
        "................",
    ],
    [
        "................",
        ".......ff.......",
        "......fddf......",
        ".....fdmmdf.....",
        "....fdmllmdf....",
        "...fdmlwwlmdf...",
        "..fdmlwwwwlmdf..",
        ".fdmlwwwwwwlmdf.",
        ".fdmlwwwwwwlmdf.",
        "..fdmlwwwwlmdf..",
        "...fdmlwwlmdf...",
        "....fdmllmdf....",
        ".....fdmmdf.....",
        "......fddf......",
        ".......ff.......",
        "................",
    ],
]

SPARK_FRAMES = [
    [
        "................",
        "................",
        "................",
        ".......w........",
        ".......l........",
        ".......m........",
        "......mlm.......",
        "...wlmwwwmlw....",
        "......mlm.......",
        ".......m........",
        ".......l........",
        ".......w........",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        ".......d........",
        ".......m........",
        "....d..l..d.....",
        ".....m.l.m......",
        "......lwl.......",
        "..dmmllwllmmd...",
        "......lwl.......",
        ".....m.l.m......",
        "....d..l..d.....",
        ".......m........",
        ".......d........",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......m........",
        "......lwl.......",
        ".....mwwwm......",
        "......lwl.......",
        ".......m........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......d........",
        "......dld.......",
        ".......d........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
]

SMOKE_FRAMES = [
    [
        "................",
        "................",
        "................",
        "................",
        ".....kmmmk......",
        "....kmlllmk.....",
        "....kllmlmk.....",
        "....kmmddmk.....",
        ".....kddddk.....",
        "......kkkk......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        ".....kmmk.......",
        "....kmllmmkk....",
        "...kllmmllmmk...",
        "...kmllllmddk...",
        "...kmmllmdddk...",
        "....kddmddddk...",
        ".....kkdddkk....",
        ".......kkk......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "....t.mm..t.....",
        "...tm.llm.mt....",
        "..tll..m..ddt...",
        "...tm.ll..ddt...",
        "....t..m.dt.....",
        ".....tddt..t....",
        "......tt........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "....f...t.......",
        "..t...f...f.....",
        "................",
        ".....f...t......",
        "...t...f........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
]

PAPER_FLECK_FRAMES = [
    [
        "................",
        "................",
        "................",
        "................",
        ".....sssss......",
        "....sCCCCCs.....",
        "....sCiiCCs.....",
        "....sCCCCcs.....",
        "....sCcics......",
        "....sccccs......",
        ".....ssss.......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "......sss.......",
        ".....sCCCs......",
        "....sCiCcs......",
        "...sCCCcs.......",
        "...scccs........",
        "....sss.........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
]

FROST_FRAMES = [
    [
        "................",
        "................",
        ".......m........",
        "....d..l..d.....",
        "...dml.w.lmd....",
        "....m.lwl.m.....",
        "..d..lwwwl..d...",
        ".mlwlwwwwwlwlm..",
        "..d..lwwwl..d...",
        "....m.lwl.m.....",
        "...dml.w.lmd....",
        "....d..l..d.....",
        ".......m........",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        ".......d........",
        ".......m........",
        ".....m.w.m......",
        "....d..l..d.....",
        "...m..lwl..m....",
        "..d..lwwwl..d...",
        ".mwllwwwwwllwm..",
        "..d..lwwwl..d...",
        "...m..lwl..m....",
        "....d..l..d.....",
        ".....m.w.m......",
        ".......m........",
        ".......d........",
        "................",
        "................",
    ],
]

EMBER_FRAMES = [
    [
        "................",
        "................",
        "................",
        "................",
        ".......d........",
        "......dog.......",
        ".....dowgo......",
        "......ogo.......",
        "......kdk.......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        ".......g........",
        "......gog.......",
        ".....ogwgo......",
        ".....dowod......",
        "......kdk.......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        ".......o........",
        "......ogd.......",
        "......dod.......",
        ".......k........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......d........",
        "......dod.......",
        ".......k........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
]

HIT_PUFF_FRAMES = [
    [
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......m........",
        "......mlm.......",
        ".....mlwlm......",
        "......mlm.......",
        ".......m........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        ".......p........",
        "....p..l..p.....",
        ".....m.w.m......",
        "......lwl.......",
        "...plwwwwwlp....",
        "......lwl.......",
        ".....m.w.m......",
        "....p..l..p.....",
        ".......p........",
        "................",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        ".....d...d......",
        "...p..m.m..p....",
        "..d..l...l..d...",
        "....p.....p.....",
        "...m.......m....",
        "..dl.......ld...",
        "...m.......m....",
        "....p.....p.....",
        "..d..l...l..d...",
        "...p..m.m..p....",
        ".....d...d......",
        "................",
        "................",
        "................",
    ],
    [
        "................",
        "................",
        "................",
        "...d.......d....",
        ".....p...p......",
        "................",
        "..d.........d...",
        "................",
        "..d.........d...",
        "................",
        ".....p...p......",
        "...d.......d....",
        "................",
        "................",
        "................",
        "................",
    ],
]


# ---------------------------------------------------------------------------
# 4. HUD sprites: mana bar (64x8 bg, 60x4 fill) and mic states (16x16)
# ---------------------------------------------------------------------------

MANA_BAR_BG = [
    "kGddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddGk",
    "gsstttttttttttttttttttttttttttttttttttttttttttttttttttttttttttsg",
    "kstTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTtsk",
    "ksttttttttttttttttttttttttttttttttttttttttttttttttttttttttttttsk",
    "ksttttttttttttttttttttttttttttttttttttttttttttttttttttttttttttsk",
    "ksttttttttttttttttttttttttttttttttttttttttttttttttttttttttttttsk",
    "gsstttttttttttttttttttttttttttttttttttttttttttttttttttttttttttsg",
    "kGddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddGk",
]

MANA_BAR_FILL = [
    "CCCCCCCCCCCCCCwCCCCCCCCCCCCCCwCCCCCCCCCCCCCCwCCCCCCCCCCCCCCwCCCC",
    "ccccccccccccccCccccccccccccccCccccccccccccccCccccccccccccccCcccc",
    "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
    "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
]
# Trim fill to exact 60x4 matching ManaHud BAR_WIDTH = 60, BAR_HEIGHT = 4
MANA_BAR_FILL = [row[:60] for row in MANA_BAR_FILL]

MIC_BASE = [
    "................",
    ".....kkkkkk.....",
    "....kdlllllk....",
    "....kdmmmlmk....",
    "....kdmmwlmk....",
    "....kdmmmmmk....",
    "..k.kdmmmmmk.k..",
    "..k.kdmmmmmk.k..",
    "..k..kddddk..k..",
    "...k..kkkk..k...",
    "....kkksskkk....",
    "......kSSk......",
    "......kssk......",
    "....kkkSSkkk....",
    "...kSSSSssssk...",
    "....kkkkkkkk....",
]

def _overlay_grid(base: list[str], overlay: list[str]) -> list[str]:
    out = []
    for br, orow in zip(base, overlay):
        out.append("".join(oc if oc != "." else bc for bc, oc in zip(br, orow)))
    return out


MIC_OFF = _mic_palette("#433F4AFF", "#645F6EFF", "#878291FF")
MIC_LISTENING = _mic_palette("#1F7A3DFF", "#3FD06AFF", "#8FF5AEFF", "#3FD06AFF")
MIC_HEARING = _mic_palette("#A67211FF", "#FFD23FFF", "#FFF1A6FF", "#FFD23FFF")
MIC_HEARD = _mic_palette("#5DA8C9FF", "#B8F2FFFF", "#FFFFFFFF", "#FFFFFFFF")
MIC_MUTED = _mic_palette("#3F3B46FF", "#5E5966FF", "#7E7887FF", "#E04848FF")
MIC_UNAVAILABLE = _mic_palette("#3A353FFF", "#544D59FF", "#706875FF", "#E04848FF")

MIC_WAVES_LISTEN = [
    "................",
    "................",
    "................",
    "................",
    ".a............a.",
    ".a............a.",
    "a..............a",
    "a..............a",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]

MIC_WAVES_HEAR = [
    "................",
    "................",
    "..a..........a..",
    ".a............a.",
    ".a............a.",
    "a..............a",
    "a..............a",
    "a..............a",
    ".a............a.",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]

MIC_SPARKLES_HEARD = [
    "................",
    ".a............a.",
    "..a..........a..",
    "a..a........a..a",
    "................",
    "................",
    "a..............a",
    "................",
    ".a............a.",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]

MIC_SLASH_MUTED = [
    "................",
    "..aa............",
    "...aa...........",
    "....aa..........",
    ".....aa.........",
    "......aa........",
    ".......aa.......",
    "........aa......",
    ".........aa.....",
    "..........aa....",
    "...........aa...",
    "............aa..",
    ".............aa.",
    "................",
    "................",
    "................",
]

MIC_X_UNAVAILABLE = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..........a...a.",
    "...........a.a..",
    "............a...",
    "...........a.a..",
    "..........a...a.",
    "................",
    "................",
]


# ---------------------------------------------------------------------------
# 2b. Per-spell illustrated open Spell Book textures (16 spells, 64x32 UV)
# ---------------------------------------------------------------------------
# Each spell has its own distinct palette-indexed pixel-art rune/magic drawing
# on BOTH the left and right 5x8 cream pages, matching flip-page markings, and
# a cover gem tinted to the spell's identity colour from spec 04.
# Palette chars on spell page art:
#   '.' -> leave underlying cream page pixel
#   '1' -> spell primary colour (dark/strong)
#   '2' -> spell secondary colour (bright/glow)
#   '3' -> spell core highlight (near-white/spark)
#   '4' -> deep ink outline (contrast against cream)

SPELL_PAGE_DEFS: dict[str, dict] = {
    "fire_ball": {
        "c1": "#D93814FF", "c2": "#FF8C1AFF", "c3": "#FFF099FF", "c4": "#5A1A0AFF",
        "left": [
            ".....",
            "..3..",
            "..2..",
            ".232.",
            ".121.",
            "41214",
            ".414.",
            ".....",
        ],
        "right": [
            ".....",
            ".12..",
            "..3..",
            "42314",
            ".212.",
            "..1..",
            "4...4",
            ".....",
        ],
    },
    "freeze": {
        "c1": "#1F8EC8FF", "c2": "#62D0FFFF", "c3": "#FFFFFFFF", "c4": "#124666FF",
        "left": [
            ".....",
            "..2..",
            "2.3.2",
            ".131.",
            "23332",
            ".131.",
            "2.3.2",
            ".....",
        ],
        "right": [
            ".....",
            ".4.4.",
            ".232.",
            "..1..",
            ".232.",
            "4.3.4",
            "..2..",
            ".....",
        ],
    },
    "worm_hole": {
        "c1": "#6D28D9FF", "c2": "#2EC4B6FF", "c3": "#E6FFF8FF", "c4": "#240A4AFF",
        "left": [
            ".....",
            ".111.",
            "1.221",
            "12321",
            "122.1",
            ".111.",
            ".....",
            ".....",
        ],
        "right": [
            ".....",
            "41214",
            "1...2",
            ".232.",
            "2...1",
            "41214",
            ".....",
            ".....",
        ],
    },
    "magic_missile": {
        "c1": "#5A189AFF", "c2": "#C77DFFFF", "c3": "#FFFFFFFF", "c4": "#240046FF",
        "left": [
            ".....",
            "...3.",
            "..21.",
            ".31..",
            "21.3.",
            "..21.",
            ".1...",
            ".....",
        ],
        "right": [
            ".....",
            ".123.",
            "4....",
            "..23.",
            "41...",
            ".123.",
            "4....",
            ".....",
        ],
    },
    "pixie_dust": {
        "c1": "#C92A82FF", "c2": "#FF75B5FF", "c3": "#FFF099FF", "c4": "#5E133CFF",
        "left": [
            ".....",
            "..1..",
            ".121.",
            "12321",
            ".121.",
            "..1..",
            "4...2",
            ".....",
        ],
        "right": [
            ".....",
            ".2.1.",
            "1...2",
            "..3..",
            ".1.2.",
            "4...1",
            "..2..",
            ".....",
        ],
    },
    "polymorph": {
        "c1": "#4B999EFF", "c2": "#A8DADCFF", "c3": "#FFFFFFFF", "c4": "#1D3E42FF",
        "left": [
            ".....",
            ".111.",
            "12.21",
            ".434.",
            "12.21",
            ".111.",
            ".....",
            ".....",
        ],
        "right": [
            ".....",
            "4...4",
            ".232.",
            ".1.1.",
            ".232.",
            "..4..",
            ".1.1.",
            ".....",
        ],
    },
    "sticky_tongue": {
        "c1": "#2AA852FF", "c2": "#80ED99FF", "c3": "#E8FFF0FF", "c4": "#134A26FF",
        "left": [
            ".....",
            ".411.",
            "12..1",
            ".123.",
            "..12.",
            ".12..",
            "41...",
            ".....",
        ],
        "right": [
            ".....",
            ".123.",
            "4...2",
            ".21..",
            "..23.",
            "41...",
            "..12.",
            ".....",
        ],
    },
    "dragons_breath": {
        "c1": "#9D4EDDFF", "c2": "#FF006EFF", "c3": "#FFD6ECFF", "c4": "#3A0845FF",
        "left": [
            ".....",
            "...2.",
            "..23.",
            ".1232",
            "41221",
            ".121.",
            "..4..",
            ".....",
        ],
        "right": [
            ".....",
            "2...4",
            ".12..",
            ".232.",
            "4.12.",
            ".23..",
            "1...4",
            ".....",
        ],
    },
    "thunderbolt": {
        "c1": "#1466B8FF", "c2": "#38BDF8FF", "c3": "#E0F7FFFF", "c4": "#0B2E52FF",
        "left": [
            ".....",
            "..41.",
            ".12..",
            "42321",
            "..12.",
            ".42..",
            ".1...",
            ".....",
        ],
        "right": [
            ".....",
            ".41..",
            "..23.",
            ".421.",
            "4..2.",
            ".13..",
            "..4..",
            ".....",
        ],
    },
    "dark_blast": {
        "c1": "#240046FF", "c2": "#7B2CBFFF", "c3": "#E0AAFFFF", "c4": "#10001FFF",
        "left": [
            ".....",
            ".242.",
            "24142",
            "41314",
            "24142",
            ".242.",
            ".....",
            ".....",
        ],
        "right": [
            ".....",
            "4.2.4",
            ".414.",
            "21312",
            ".414.",
            "4.2.4",
            ".....",
            ".....",
        ],
    },
    "wisp": {
        "c1": "#D9A404FF", "c2": "#FFE66DFF", "c3": "#FFFFFFFF", "c4": "#5E4302FF",
        "left": [
            ".....",
            "..2..",
            ".232.",
            "23332",
            ".121.",
            "..1..",
            ".4.4.",
            ".....",
        ],
        "right": [
            ".....",
            ".4.4.",
            "..3..",
            ".232.",
            "..2..",
            ".1.1.",
            "..4..",
            ".....",
        ],
    },
    "rock": {
        "c1": "#6C584CFF", "c2": "#8D99AEFF", "c3": "#E2E6ECFF", "c4": "#2F2621FF",
        "left": [
            ".....",
            ".232.",
            "22214",
            "21114",
            "41114",
            ".444.",
            ".....",
            ".....",
        ],
        "right": [
            ".....",
            "..23.",
            ".221.",
            "41144",
            ".412.",
            "..4..",
            "4...4",
            ".....",
        ],
    },
    "divine_light": {
        "c1": "#D99A1EFF", "c2": "#FFD166FF", "c3": "#FFF8D6FF", "c4": "#6E4A0CFF",
        "left": [
            ".....",
            "..3..",
            "..2..",
            "32323",
            "..2..",
            "..1..",
            "..4..",
            ".....",
        ],
        "right": [
            ".....",
            "2.3.2",
            ".121.",
            "32323",
            ".121.",
            "2.3.2",
            ".....",
            ".....",
        ],
    },
    "blink": {
        "c1": "#2E8BC0FF", "c2": "#72EFDDFF", "c3": "#FFFFFFFF", "c4": "#123A52FF",
        "left": [
            ".....",
            ".1.2.",
            "..123",
            "...23",
            "..123",
            ".1.2.",
            ".....",
            ".....",
        ],
        "right": [
            ".....",
            "2.1..",
            "321..",
            "32...",
            "321..",
            "2.1..",
            ".....",
            ".....",
        ],
    },
    "doom": {
        "c1": "#7A0419FF", "c2": "#D90429FF", "c3": "#FF99ACFF", "c4": "#1A000AFF",
        "left": [
            ".....",
            ".424.",
            "42224",
            "43434",
            "41214",
            ".414.",
            ".....",
            ".....",
        ],
        "right": [
            ".....",
            "2.4.2",
            ".414.",
            "41314",
            ".424.",
            "2.4.2",
            ".....",
            ".....",
        ],
    },
    "bubble": {
        "c1": "#0096C7FF", "c2": "#48CAE4FF", "c3": "#E6FAFFFF", "c4": "#023E8AFF",
        "left": [
            ".....",
            ".22..",
            "23.2.",
            "2..1.",
            ".11.2",
            "...23",
            "...1.",
            ".....",
        ],
        "right": [
            ".....",
            "...2.",
            ".23.1",
            "2..2.",
            ".11..",
            "..23.",
            "..11.",
            ".....",
        ],
    },
}


def _epx_2x(grid: list[str]) -> list[str]:
    """Scale2x (EPX) hard-pixel 2x upscaler using strictly existing palette chars (zero AA)."""
    h = len(grid)
    w = len(grid[0]) if h else 0
    out = [["." for _ in range(w * 2)] for _ in range(h * 2)]
    def at(x: int, y: int) -> str:
        if 0 <= x < w and 0 <= y < h:
            return grid[y][x]
        return "."
    for y in range(h):
        for x in range(w):
            p = grid[y][x]
            a = at(x, y - 1)
            b = at(x + 1, y)
            c = at(x - 1, y)
            d = at(x, y + 1)
            p1 = a if (c == a and c != d and a != b) else p
            p2 = b if (a == b and a != c and b != d) else p
            p3 = c if (d == c and d != b and c != a) else p
            p4 = d if (b == d and b != a and d != c) else p
            out[y * 2][x * 2] = p1
            out[y * 2][x * 2 + 1] = p2
            out[y * 2 + 1][x * 2] = p3
            out[y * 2 + 1][x * 2 + 1] = p4
    return ["".join(r) for r in out]


def _nearest_2x(grid: list[str]) -> list[str]:
    out: list[str] = []
    for row in grid:
        doubled = "".join(ch * 2 for ch in row)
        out.append(doubled)
        out.append(doubled)
    return out


def _shrink_centered(grid: list[str], factor: float = 0.78) -> list[str]:
    """Shrinks artwork slightly inside the same canvas size so particles look crisp and less obstructive."""
    h = len(grid)
    w = len(grid[0]) if h else 0
    cx = (w - 1) / 2.0
    cy = (h - 1) / 2.0
    out = [["." for _ in range(w)] for _ in range(h)]
    for y in range(h):
        sy = round(cy + (y - cy) / factor)
        if not (0 <= sy < h):
            continue
        for x in range(w):
            sx = round(cx + (x - cx) / factor)
            if 0 <= sx < w:
                out[y][x] = grid[sy][sx]
    return ["".join(r) for r in out]


def _add_leather_and_parchment_detail(canvas: list[list[str]], is_book_uv: bool = False) -> None:
    """Adds subtle classic Minecraft pixel-art grain/bevels using only existing BOOK_PALETTE chars."""
    h = len(canvas)
    w = len(canvas[0]) if h else 0
    for y in range(h):
        for x in range(w):
            ch = canvas[y][x]
            # Subtle leather texture dithering inside solid leather spans
            if ch == "p" and ((x * 3 + y * 7) % 11 == 0):
                if 0 < x < w - 1 and 0 < y < h - 1:
                    if canvas[y - 1][x] == "p" and canvas[y + 1][x] == "p" and canvas[y][x - 1] == "p" and canvas[y][x + 1] == "p":
                        canvas[y][x] = "P"
            elif ch == "P" and ((x * 5 + y * 3) % 13 == 0):
                if 0 < x < w - 1 and 0 < y < h - 1:
                    if canvas[y - 1][x] == "P" and canvas[y + 1][x] == "P" and canvas[y][x - 1] == "P" and canvas[y][x + 1] == "P":
                        canvas[y][x] = "l"
            # Subtle cream parchment grain & crisp inner bevel on pages
            elif ch == "C" and ((x * 7 + y * 5) % 17 == 0):
                if 0 < x < w - 1 and 0 < y < h - 1:
                    if canvas[y][x - 1] in ("C", "W") and canvas[y][x + 1] in ("C", "W"):
                        canvas[y][x] = "c"
            # Top-left gold bevel glint
            elif ch == "G" and ((x + y) % 5 == 0):
                if y > 0 and canvas[y - 1][x] in ("k", "d", "g"):
                    canvas[y][x] = "y"
            # BookModel UV gem crisp specular pixel
            elif is_book_uv and ch == "M":
                if y > 0 and x > 0 and canvas[y - 1][x] == "m" and canvas[y][x - 1] == "m":
                    canvas[y][x] = "w"


def _detail_book_2x(grid: list[str]) -> list[str]:
    """2x crisp BookModel UV texture (128x64) with leather grain, gold glints, and parchment texture."""
    # Keep exact straight UV boundaries for covers/pages while smoothing organic gems
    doubled = [list(r) for r in _nearest_2x(grid)]
    _add_leather_and_parchment_detail(doubled, is_book_uv=True)
    # Sharpen spine stitching lines (UV x=24..27 in 128x64 space corresponds to 12..13 in 64x32)
    return ["".join(r) for r in doubled]


def _detail_spell_rune_2x(art: list[str]) -> list[str]:
    """Upscale a 5x8 spell glyph to 10x16 with crisp EPX corners and inner highlight nuance."""
    up = [list(r) for r in _epx_2x(art)]
    h = len(up)
    w = len(up[0]) if h else 0
    for y in range(h):
        for x in range(w):
            # Subtle bright pixel on upper-left edges of core strokes for faceted pixel sheen
            if up[y][x] == "2" and y > 0 and x > 0 and up[y - 1][x] == "." and up[y][x - 1] == "." and (x + y) % 2 == 0:
                up[y][x] = "3"
            elif up[y][x] == "1" and y < h - 1 and x < w - 1 and up[y + 1][x] == "." and up[y][x + 1] == "." and (x + y) % 3 == 0:
                up[y][x] = "4"
    return ["".join(r) for r in up]


def _detail_item_2x(grid: list[str]) -> list[str]:
    up = [list(r) for r in _epx_2x(grid)]
    _add_leather_and_parchment_detail(up, is_book_uv=False)
    return ["".join(r) for r in up]


def _detail_particle_2x(grid: list[str], shrink: float = 0.78) -> list[str]:
    up = _epx_2x(grid)
    return _shrink_centered(up, shrink)


def _detail_mana_bg_2x(grid: list[str]) -> list[str]:
    up = [list(r) for r in _nearest_2x(grid)]
    h = len(up)
    w = len(up[0]) if h else 0
    # Crisp 1px gold inner corner glints + bevelled trough edge
    for x in (2, w - 3):
        if 0 < x < w:
            up[1][x] = "G"
    for y in range(2, h - 2):
        for x in range(2, w - 2):
            if up[y][x] == "t" and y == 3:
                up[y][x] = "T"
            elif up[y][x] == "k" and ((x + y) % 9 == 0) and y == 0:
                up[y][x] = "s"
    return ["".join(r) for r in up]


def _detail_mana_fill_2x(grid: list[str]) -> list[str]:
    up = [list(r) for r in _nearest_2x(grid)]
    h = len(up)
    w = len(up[0]) if h else 0
    for y in range(h):
        for x in range(w):
            ch = up[y][x]
            if ch == "c" and y == 0 and (x % 6 == 1):
                up[y][x] = "C"
            elif ch == "b" and y == h - 1 and (x % 8 == 3):
                up[y][x] = "B"
    return ["".join(r) for r in up]


def _detail_mic_2x(grid: list[str]) -> list[str]:
    up = [list(r) for r in _epx_2x(grid)]
    h = len(up)
    w = len(up[0]) if h else 0
    for y in range(h):
        for x in range(w):
            # Subtle specular highlight dot on left side of mic capsule
            if up[y][x] == "l" and y > 0 and up[y - 1][x] == "k" and x < w // 2:
                up[y][x] = "w"
    return ["".join(r) for r in up]


def build_spell_book_page(spell_id: str) -> tuple[list[str], dict[str, str]]:
    """Build a 128x64 BookModel texture with detailed 2x spell-specific pixel art on both pages + tinted gem."""
    spec = SPELL_PAGE_DEFS[spell_id]
    pal = dict(BOOK_PALETTE)
    pal["1"] = spec["c1"]
    pal["2"] = spec["c2"]
    pal["3"] = spec["c3"]
    pal["4"] = spec["c4"]
    pal["m"] = spec["c1"]
    pal["M"] = spec["c2"]
    pal["w"] = spec["c3"]

    canvas = [list(row) for row in _detail_book_2x(build_spell_book_3d())]
    right_art = _detail_spell_rune_2x(spec["right"])
    left_art = _detail_spell_rune_2x(spec["left"])

    def overlay_page(x0: int, y0: int, art: list[str]) -> None:
        for dy, row in enumerate(art):
            for dx, ch in enumerate(row):
                if ch != ".":
                    canvas[y0 + dy][x0 + dx] = ch

    # Exact 2x vanilla BookModel open book visible inner page faces (128x64):
    #   right_pages front [2..11, 22..37]  (back [14..23, 22..37])
    #   left_pages  front [26..35, 22..37] (back [38..47, 22..37])
    #   flip_page1/2      [48..57, 20..35] and [58..67, 20..35]
    overlay_page(2, 22, right_art)
    overlay_page(14, 22, right_art)
    overlay_page(26, 22, left_art)
    overlay_page(38, 22, left_art)
    overlay_page(48, 20, right_art)
    overlay_page(58, 20, left_art)

    return ["".join(row) for row in canvas], pal


def all_sprites() -> list[dict]:
    """Ordered manifest of every 2x sprite written by tools/art/generate_art.py."""
    entries: list[dict] = []

    def add(name: str, rel_path: str, width: int, height: int, grid: list[str],
            palette: dict[str, str], description: str, group: str) -> None:
        _check_grid(name, grid, width, height, palette)
        entries.append({
            "name": name,
            "path": rel_path,
            "width": width,
            "height": height,
            "grid": grid,
            "palette": palette,
            "description": description,
            "group": group,
        })

    # Book textures (2x resolution)
    add("spell_book_item", "textures/item/spell_book.png", 32, 32,
        _detail_item_2x(ITEM_SPELL_BOOK), BOOK_PALETTE,
        "Spell Book inventory icon (32x32 2x MC pixel art, purple leather, gold trim, gem, cream pages).", "Book")
    add("spell_book_3d", "textures/entity/spell_book_3d.png", 128, 64,
        _detail_book_2x(build_spell_book_3d()), BOOK_PALETTE,
        "Open 3D Spell Book entity texture (128x64 2x vanilla BookModel UV layout).", "Book")
    for sid in SPELL_PAGE_DEFS:
        grid, pal = build_spell_book_page(sid)
        add(f"spell_book_page_{sid}", f"textures/entity/spell_book_page_{sid}.png", 128, 64,
            grid, pal,
            f"Illustrated open Spell Book pages for {sid} (128x64 2x BookModel UV, custom rune + tinted gem).",
            "Spell Pages")

    # Particle sequences (32x32 individual frames with tighter footprint for clearer visibility)
    for group_name, base_name, frames, palette, desc, shrink in [
        ("Magic Missile", "magic_missile", MAGIC_MISSILE_FRAMES, MISSILE_PALETTE,
         "Magic Missile projectile core (32x32, dark purple outer aura, bright pulsing white core).", 0.78),
        ("Magic Missile", "magic_missile_trail", MAGIC_MISSILE_TRAIL_FRAMES, MISSILE_PALETTE,
         "Magic Missile trailing wisp fading into dark purple flecks (32x32).", 0.72),
        ("Particles", "ring", RING_FRAMES, RING_PALETTE,
         "Expanding arcane ring emitter sprite (32x32, crisp thin rim).", 0.86),
        ("Particles", "glow", GLOW_FRAMES, GLOW_PALETTE,
         "Stepped-palette book/cast bloom glow sprite (32x32, 2 pulsing frames).", 0.74),
        ("Particles", "spark", SPARK_FRAMES, SPARK_PALETTE,
         "Crisp cross/diamond arcane spark twinkling to a pinpoint (32x32).", 0.76),
        ("Particles", "smoke", SMOKE_FRAMES, SMOKE_PALETTE,
         "Classic blocky Minecraft smoke puff dissipating (32x32, compact).", 0.72),
        ("Particles", "paper_fleck", PAPER_FLECK_FRAMES, PAPER_PALETTE,
         "Fluttering parchment page scrap with faint ink dash (32x32).", 0.76),
        ("Particles", "frost", FROST_FRAMES, FROST_PALETTE,
         "Icy blue pixel frost crystal (32x32, Freeze palette preview).", 0.76),
        ("Particles", "ember", EMBER_FRAMES, EMBER_PALETTE,
         "Glowing orange/gold ember speck flickering upward (32x32, Fire palette preview).", 0.74),
        ("Magic Missile", "hit_puff", HIT_PUFF_FRAMES, HIT_PUFF_PALETTE,
         "Small non-damaging violet/white starburst hit puff (32x32, no blast).", 0.74),
        ("Fire Ball", "fire_ball_core", FIRE_BALL_CORE_FRAMES, FIRE_BALL_CORE_PALETTE,
         "Fire Ball blazing core orb (32x32, white-hot center, orange shell, crimson rim).", 0.90),
    ]:
        for idx, frame in enumerate(frames):
            add(f"{base_name}_{idx}", f"textures/particle/{base_name}_{idx}.png",
                32, 32, _detail_particle_2x(frame, shrink), palette,
                f"{desc} [frame {idx + 1}/{len(frames)}]", group_name)

    # HUD sprites (2x resolution)
    add("mana_bar_bg", "textures/gui/mana_bar_bg.png", 128, 16,
        _detail_mana_bg_2x(MANA_BAR_BG), MANA_PALETTE,
        "Mana bar ornate stone & gold-corner frame (128x16, draws behind 120x8 fill).", "HUD")
    add("mana_bar_fill", "textures/gui/mana_bar_fill.png", 120, 8,
        _detail_mana_fill_2x(MANA_BAR_FILL), MANA_PALETTE,
        "Mana bar sapphire-to-cyan stepped pixel fill with shimmer notches (120x8).", "HUD")

    for state_name, pal, overlay, desc in [
        ("off", MIC_OFF, None, "Mic HUD icon (32x32): voice off (slate grey)."),
        ("listening", MIC_LISTENING, MIC_WAVES_LISTEN, "Mic HUD icon (32x32): listening (emerald green + quiet wave ticks)."),
        ("hearing", MIC_HEARING, MIC_WAVES_HEAR, "Mic HUD icon (32x32): hearing speech (gold + active waves)."),
        ("heard", MIC_HEARD, MIC_SPARKLES_HEARD, "Mic HUD icon (32x32): just heard spell (white/cyan flash + sparkles)."),
        ("muted", MIC_MUTED, MIC_SLASH_MUTED, "Mic HUD icon (32x32): muted (grey with red diagonal slash)."),
        ("unavailable", MIC_UNAVAILABLE, MIC_X_UNAVAILABLE, "Mic HUD icon (32x32): unavailable (dark grey with red X badge)."),
    ]:
        grid = _overlay_grid(MIC_BASE, overlay) if overlay else MIC_BASE
        add(f"mic_{state_name}", f"textures/gui/mic_{state_name}.png", 32, 32,
            _detail_mic_2x(grid), pal, desc, "HUD")

    return entries


def particle_definitions() -> dict[str, list[str]]:
    """Particle JSON texture lists matching the generated 32x32 particle frame PNGs."""
    return {
        "magic_missile": [f"mage_arena:magic_missile_{i}" for i in range(len(MAGIC_MISSILE_FRAMES))],
        "magic_missile_trail": [f"mage_arena:magic_missile_trail_{i}" for i in range(len(MAGIC_MISSILE_TRAIL_FRAMES))],
        "ring": [f"mage_arena:ring_{i}" for i in range(len(RING_FRAMES))],
        "glow": [f"mage_arena:glow_{i}" for i in range(len(GLOW_FRAMES))],
        "spark": [f"mage_arena:spark_{i}" for i in range(len(SPARK_FRAMES))],
        "smoke": [f"mage_arena:smoke_{i}" for i in range(len(SMOKE_FRAMES))],
        "paper_fleck": [f"mage_arena:paper_fleck_{i}" for i in range(len(PAPER_FLECK_FRAMES))],
        "frost": [f"mage_arena:frost_{i}" for i in range(len(FROST_FRAMES))],
        "ember": [f"mage_arena:ember_{i}" for i in range(len(EMBER_FRAMES))],
        "hit_puff": [f"mage_arena:hit_puff_{i}" for i in range(len(HIT_PUFF_FRAMES))],
        "fire_ball_core": [f"mage_arena:fire_ball_core_{i}" for i in range(len(FIRE_BALL_CORE_FRAMES))],
    }
