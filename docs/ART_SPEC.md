# ART_SPEC.md — Visual Style, Texture Pipeline & Future Custom Sounds

## 1. Art Direction (human decision, S03c)
- **Classic Minecraft pixel art:** hard pixels, nearest-neighbor scaling only, **zero anti-aliasing**, limited stepped palettes per sprite (no smooth gradients).
- **Resolutions (upgraded 2× in S03d, classic hard-pixel Minecraft style preserved):**
  - Items, particles & HUD icons: **`32×32`**
  - Open 3D Spell Book entity textures (base + 16 spell pages): **`128×64`** (2× vanilla `BookModel` UV layout)
  - Mana bar frame: **`128×16`**; mana fill: **`120×8`**
- **Art status (S03 accepted / S04):**
  - **Final (overrideable):** Spell Book item (`32×32`), base 3D book (`128×64`), all 16 illustrated spell pages (`128×64`), mana bar & mic icons, particle sprite sheets (`32×32`).
  - **Placeholder (to replace later):** Layered vanilla `SoundEvents` (custom `.ogg` audio wishlist below), direct `SimpleParticleType` binding for particle PNG sheets (currently rendered via `DustParticleOptions` + vanilla `ParticleTypes`), temporary vanilla-material Spell Book crafting recipe (`Book + Paper + Amethyst Shard`, replaced with Mana Dust in S11).
- **Style anchor:** purple leather grimoire with gold trim & small glowing rune/gem, warm cream pages with faint ink text lines, dark-purple arcane Magic Missile with bright white-magenta core, orange/red glowing rings for Fire Ball, crisp expanding rune rings, and small non-damaging hit puffs for Magic Missile.

## 2. Source-of-Truth Pipeline & Override Rule
- **Pixel maps:** `tools/art/sprites.py` defines every sprite as a named RGBA palette plus an ASCII pixel grid (`.` = transparent).
- **Generator:** `tools/art/generate_art.py` (pure Python stdlib, zero external dependencies) renders:
  - All PNGs under `src/main/resources/assets/mage_arena/textures/{item,entity,particle,gui}/`
  - Matching vanilla particle texture definitions under `src/main/resources/assets/mage_arena/particles/*.json`
  - 8× nearest-neighbor contact sheets under `docs/art-preview/`:
    - `docs/art-preview/contact_sheet_neutral.png` (neutral grey checkerboard)
    - `docs/art-preview/contact_sheet_dark.png` (dark background for checking glow & cores)
    - `docs/art-preview/contact_sheet_spell_pages_8x.png` (all 16 illustrated open Spell Book page spreads cropped to active UV `34×19`, 8× scale)
    - `docs/art-preview/README.md` (sprite list & dimensions)
- **Re-running after edits:** `python3 tools/art/generate_art.py`
- **Override rule:** any texture can be replaced by dropping your own PNG at the exact same path and dimensions (either replacing the committed file or via a resource pack) with **zero code changes**.

## 3. Vanilla `BookModel` 64×32 UV Layout (`textures/entity/spell_book_3d.png`)
Matches `net.minecraft.client.model.object.book.BookModel.createBodyLayer()`:

| Part | `texOffs` | Box (`w×h×d`) | UV Region (`x0..x1, y0..y1`) | Notes |
|---|---|---|---|---|
| `right_lid` | `(0, 0)` | `6×10×0` | `0..11, 0..9` | Outer purple cover w/ gold trim & gem (`0..5`), inner lining (`6..11`) |
| `seam` (spine) | `(12, 0)` | `2×10×0` | `12..15, 0..9` | Outer ribbed gold-banded spine (`12..13`), inner seam (`14..15`) |
| `left_lid` | `(16, 0)` | `6×10×0` | `16..27, 0..9` | Inner lining (`16..21`), outer purple cover w/ gold trim & gem (`22..27`) |
| `right_pages` | `(0, 10)` | `5×8×1` | `0..11, 10..18` | Top/bottom edges (`1..10, 10`), side edges (`0, 6`), cream faces w/ faint ink lines (`1..5`, `7..11`) |
| `left_pages` | `(12, 10)` | `5×8×1` | `12..23, 10..18` | Top/bottom edges (`13..22, 10`), side edges (`12, 18`), cream faces w/ faint ink lines (`13..17`, `19..23`) |
| `flip_page1/2` | `(24, 10)` | `5×8×0` | `24..33, 10..17` | Flipping page front (`24..28`) and back (`29..33`) |

Pixels outside `0..33, 0..18` are left transparent.

## 4. Sprite Inventory
| Asset group | Files | Size | Frames | Purpose |
|---|---|---|---|---|
| Spell Book item | `textures/item/spell_book.png` | `16×16` | 1 | Inventory / flat fallback icon |
| Spell Book 3D (base) | `textures/entity/spell_book_3d.png` | `64×32` | 1 | Floating 1P & 3P `BookModel` default/fallback texture |
| Spell Book 3D (16 spell pages) | `textures/entity/spell_book_page_<spell_id>.png` | `64×32` | 1 each (16 total) | Distinct pixel-art magic rune/illustration drawn on left & right pages + flip pages + spell-tinted cover gem for all 16 spells |
| Magic Missile | `textures/particle/magic_missile_{0..3}.png` | `16×16` | 4 | Dark purple aura + pulsing bright white core |
| Magic Missile Trail | `textures/particle/magic_missile_trail_{0..3}.png` | `16×16` | 4 | Trailing purple-to-white wisp |
| Hit Puff | `textures/particle/hit_puff_{0..3}.png` | `16×16` | 4 | Small non-damaging violet starburst on hit (no blast) |
| Ring | `textures/particle/ring_{0..3}.png` | `16×16` | 4 | Expanding arcane ring breaking into sparkles |
| Glow | `textures/particle/glow_{0..1}.png` | `16×16` | 2 | Pulsing 3-stepped bloom glow (book triple glow) |
| Spark | `textures/particle/spark_{0..3}.png` | `16×16` | 4 | Crisp diamond/cross arcane spark |
| Smoke | `textures/particle/smoke_{0..3}.png` | `16×16` | 4 | Blocky Minecraft fizzle/dark smoke puff |
| Paper Fleck | `textures/particle/paper_fleck_{0..1}.png` | `16×16` | 2 | Fluttering cream page scrap w/ ink mark |
| Frost | `textures/particle/frost_{0..1}.png` | `16×16` | 2 | Icy blue crystal flake (Freeze spell palette) |
| Ember | `textures/particle/ember_{0..3}.png` | `32×32` | 4 | Orange/gold ember speck (Fire Ball spell palette) |
| Fire Ball Core | `textures/particle/fire_ball_core_{0..3}.png` | `32×32` | 4 | Blazing white-hot/orange/crimson Fire Ball orb (resource-pack overrideable; live flight currently renders layered glowing `DustParticleOptions` + `FLAME` synced via `FireBallVisualPayload`) |
| Mana Bar | `textures/gui/mana_bar_{bg,fill}.png` | `128×16`, `120×8` | 1 | Framed stone/gold HUD bar & stepped sapphire fill |
| Mic States | `textures/gui/mic_{off,listening,hearing,heard,muted,unavailable}.png` | `32×32` | 1 | Crisp pixel mic icons (voice behavior unchanged) |

*Note on MC 26.4.1 runtime rendering:* All particle PNGs and `particles/*.json` definitions are shipped in the jar so resource packs can override them immediately. Client-side emitters in S03c/S04 drive colour-accurate `DustParticleOptions(rgb, scale)` + vanilla `ParticleTypes` (`END_ROD`, `ENCHANT`, `WITCH`, `POOF`, `SMOKE`, `ASH`, `SNOWFLAKE`, `FLAME`) scaled by `fx.particleSize` (`0.5`), while Fire Ball's visible core uses `fx.fireballScale` (`1.0`). Custom `SimpleParticleType` registration or `EntityRenderer`/`Display$ItemDisplay` rendering can be wired once verified via CI `javap` output.

## 5. Audio Policy (no audio files in S03c)
Per human decision, **zero `.ogg` audio files are created yet**. All sounds in S03c are layered vanilla `SoundEvents` with pitch and volume variation (see `com.magearena.fx.FxSoundSpec`).

### Future Custom Sounds Wishlist (to record/author later)
| Sound ID (planned) | Phase | Description | Current Vanilla Layering Stand-in |
|---|---|---|---|
| `mage_arena:book.page_flutter` | Cast (page flip) | Fast crisp parchment flutter (0.35 s) | `BOOK_PAGE_TURN` (layered, pitch 1.15–1.45) |
| `mage_arena:book.recognize` | Cast (flash) | Short soft crystalline chime | `AMETHYST_BLOCK_CHIME` (soft, pitch 1.5) |
| `mage_arena:book.fizzle` | Fizzle | Damp burnt-page sizzle + low thud | `FIRE_EXTINGUISH` (0.65 pitch) + `CANDLE_EXTINGUISH` |
| `mage_arena:spell.magic_missile.cast` | Cast (release) | Light airy arcane whistle sweep (II/III fuller) | `WIND_CHARGE_BURST` (soft, high pitch) + `AMETHYST_BLOCK_CHIME` + `BREEZE_IDLE_AIR` whistle |
| `mage_arena:spell.magic_missile.travel` | Travel | Faint whistling hum while helix bolt flies | Subtle high-pitched `AMETHYST_BLOCK_RESONATE` / `ELYTRA_FLYING` tick |
| `mage_arena:spell.magic_missile.impact` | Impact | Crisp glassy pop / light sparkle (no boom) | `AMETHYST_BLOCK_CHIME` (1.55–1.85 pitch) + soft `EXPERIENCE_ORB_PICKUP` shimmer |
| `mage_arena:spell.magic_missile.split` | Level III split | Tight harmonic chime fan when bolt divides | `AMETHYST_CLUSTER_BREAK` (soft) + ascending `AMETHYST_BLOCK_CHIME` |
| `mage_arena:spell.fire_ball.*` | Future (S04+) | Deep whoosh + crackle + punchy burst | `BLAZE_SHOOT` + `FIRE_AMBIENT` + `GENERIC_EXPLODE` |
| `mage_arena:spell.freeze.*` | Future (S04+) | Cold wind hiss + sharp glass chime | `AMETHYST_BLOCK_CHIME` (layered high pitch; `GLASS_BREAK` absent in MC 26.4.1) |
| `mage_arena:spell.worm_hole.*` | Future (S04+) | Resonant void hum + warp snap | `ENDERMAN_TELEPORT` + `PORTAL_AMBIENT` |
| `mage_arena:spell.thunderbolt.*` | Future (S04+) | Electric crack + heavy thunder roll | `LIGHTNING_BOLT_THUNDER` + `LIGHTNING_BOLT_IMPACT` |
| `mage_arena:spell.dark_blast.*` | Future (S04+) | Low abyssal roar + sub bass | `WARDEN_ROAR` + `WITHER_SHOOT` |
| `mage_arena:spell.divine_light.*` | Future (S04+) | Warm soft choir chord | `BEACON_ACTIVATE` + `AMETHYST_BLOCK_RESONATE` |
| `mage_arena:spell.doom.*` | Future (S04+) | Deep heartbeat pulse + space tear | `WARDEN_HEARTBEAT` + `PORTAL_TRAVEL` |
