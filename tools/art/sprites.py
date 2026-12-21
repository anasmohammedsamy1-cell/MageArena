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


def all_sprites() -> list[dict]:
    """Ordered manifest of every sprite written by tools/art/generate_art.py."""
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

    # Book textures
    add("spell_book_item", "textures/item/spell_book.png", 16, 16,
        ITEM_SPELL_BOOK, BOOK_PALETTE,
        "Spell Book inventory icon (purple leather, gold trim, glowing gem, cream pages).", "Book")
    add("spell_book_3d", "textures/entity/spell_book_3d.png", 64, 32,
        build_spell_book_3d(), BOOK_PALETTE,
        "Open 3D Spell Book entity texture (exact vanilla BookModel 64x32 UV layout).", "Book")

    # Particle sequences (16x16 individual frames)
    for group_name, base_name, frames, palette, desc in [
        ("Magic Missile", "magic_missile", MAGIC_MISSILE_FRAMES, MISSILE_PALETTE,
         "Magic Missile projectile core (dark purple outer aura, bright pulsing white core)."),
        ("Magic Missile", "magic_missile_trail", MAGIC_MISSILE_TRAIL_FRAMES, MISSILE_PALETTE,
         "Magic Missile trailing wisp fading into dark purple flecks."),
        ("Particles", "ring", RING_FRAMES, RING_PALETTE,
         "Expanding arcane ring emitter sprite (solid rim breaking into sparkles)."),
        ("Particles", "glow", GLOW_FRAMES, GLOW_PALETTE,
         "Stepped-palette book/cast bloom glow sprite (2 pulsing frames)."),
        ("Particles", "spark", SPARK_FRAMES, SPARK_PALETTE,
         "Crisp cross/diamond arcane spark twinkling to a single pixel."),
        ("Particles", "smoke", SMOKE_FRAMES, SMOKE_PALETTE,
         "Classic blocky Minecraft smoke puff dissipating (fizzle / dark cast)."),
        ("Particles", "paper_fleck", PAPER_FLECK_FRAMES, PAPER_PALETTE,
         "Fluttering parchment page scrap with faint ink dash."),
        ("Particles", "frost", FROST_FRAMES, FROST_PALETTE,
         "Icy blue pixel frost crystal (Freeze palette preview)."),
        ("Particles", "ember", EMBER_FRAMES, EMBER_PALETTE,
         "Glowing orange/gold ember speck flickering upward (Fire palette preview)."),
        ("Magic Missile", "hit_puff", HIT_PUFF_FRAMES, HIT_PUFF_PALETTE,
         "Small non-damaging violet/white starburst hit puff (no blast)."),
    ]:
        for idx, frame in enumerate(frames):
            add(f"{base_name}_{idx}", f"textures/particle/{base_name}_{idx}.png",
                16, 16, frame, palette, f"{desc} [frame {idx + 1}/{len(frames)}]", group_name)

    # HUD sprites
    add("mana_bar_bg", "textures/gui/mana_bar_bg.png", 64, 8,
        MANA_BAR_BG, MANA_PALETTE,
        "Mana bar ornate stone & gold-corner frame (64x8, draws behind 60x4 fill).", "HUD")
    add("mana_bar_fill", "textures/gui/mana_bar_fill.png", 60, 4,
        MANA_BAR_FILL, MANA_PALETTE,
        "Mana bar sapphire-to-cyan stepped pixel fill with shimmer notches (60x4).", "HUD")

    for state_name, pal, overlay, desc in [
        ("off", MIC_OFF, None, "Mic HUD icon: voice off (slate grey)."),
        ("listening", MIC_LISTENING, MIC_WAVES_LISTEN, "Mic HUD icon: listening (emerald green + quiet wave ticks)."),
        ("hearing", MIC_HEARING, MIC_WAVES_HEAR, "Mic HUD icon: hearing speech (gold + active waves)."),
        ("heard", MIC_HEARD, MIC_SPARKLES_HEARD, "Mic HUD icon: just heard spell (white/cyan flash + sparkles)."),
        ("muted", MIC_MUTED, MIC_SLASH_MUTED, "Mic HUD icon: muted (grey with red diagonal slash)."),
        ("unavailable", MIC_UNAVAILABLE, MIC_X_UNAVAILABLE, "Mic HUD icon: unavailable (dark grey with red X badge)."),
    ]:
        grid = _overlay_grid(MIC_BASE, overlay) if overlay else MIC_BASE
        add(f"mic_{state_name}", f"textures/gui/mic_{state_name}.png", 16, 16, grid, pal, desc, "HUD")

    return entries


def particle_definitions() -> dict[str, list[str]]:
    """Particle JSON texture lists matching the generated 16x16 particle frame PNGs."""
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
    }
