# S03c Manual Test Checklist — Art Pass, FX Framework, Magic Missile Final Look & `/mage fx`

## 1. Install
1. Download the `S03c-delivery-universal` artifact from the latest GitHub Actions run of `Build, verify, and package (S03c)`.
2. Follow `outputs/deliveries/S03c/INSTALL.md` to install `mage_arena-0.1.0-dev+mc26.4.1-universal.jar` into your Minecraft 26.4.1 `mods/` folder (remove any older Mage Arena jar first).
3. Create/open a test world with **cheats enabled**.

## 2. Art Review (before or alongside in-game test)
- Open `docs/art-preview/contact_sheet_neutral.png`, `docs/art-preview/contact_sheet_dark.png`, and `docs/art-preview/contact_sheet_spell_pages_8x.png` (8× scale).
- Check `spell_book_item` (`16×16`), `spell_book_3d` (`64×32`), and all 16 `spell_book_page_<spell_id>.png` spreads (purple leather, gold trim, spell-tinted gem, distinct pixel-art rune on both pages).
- Check `magic_missile`, `magic_missile_trail`, `hit_puff`, `ring`, `glow`, `spark`, `smoke`, `paper_fleck`, `frost`, `ember`.
- Check `mana_bar_bg`, `mana_bar_fill`, and all 6 `mic_*` icons in the bottom-left HUD.
- Note any single pixel or colour tweaks you want in `tools/art/sprites.py` (or drop your own PNG at the same path & size to verify the override rule).

## 3. In-Game Spell Book, Pages, Opening Animation & Third-Person Hand
- Run `/mage book` and switch **away** from the Spell Book, then switch **back** to hold it:
  - **Hold-to-open (1P & 3P):** confirm the book smoothly opens from closed (`0.0`) to open (~0.42 s) every time you equip it, and replays whenever you put it away and hold it again.
- **First person:** confirm the 3D open book shows the **active spell's illustrated pixel-art pages** cleanly mapped to the book geometry, with gentle ambient spell-coloured motes & `enchant` particles around the book.
- **Page flip stops on the right page:** cast one spell (e.g. `magic_missile`), then cast/preview another (e.g. `fire_ball`, `freeze`, `thunderbolt`, `doom`): confirm the sliding paper flips smoothly, swaps to the new spell's illustration at mid-flip, and **lands flat on that exact spell's page** with zero snap (and stays there after cast).
- **Per-spell book VFX:** confirm casting or running `/mage fx <spell> <level>` produces visibly distinct patterns and particles around the book for every spell word (flame ring for `fire_ball`, icy sphere for `freeze`, vortex spiral for `worm_hole`, electric arc for `thunderbolt`, void implosion for `dark_blast`/`doom`, triple glow for `magic_missile`, etc.).
- **Third person (`F5`):** confirm the **book floats independently** beside your player while **your arm/hand looks completely normal** (no flat book item stuck in hand, no stiff raised-arm pose, natural idle/walk swing). Holding a different item in your other hand still renders normally!
- Confirm your **S03b tuned book/hand defaults and first-person hand rules** are unchanged (spin only, no hand dip/translation, book stays open after cast).
- Confirm the **mana bar** shows the framed stone/gold pixel bar & stepped blue fill.
- Confirm the **mic icon** displays crisp pixel art across your normal voice states (voice logic itself is untouched).

## 4. Magic Missile Final Look — Levels I, II, III (`reduceMotion: false`)
1. Summon 2–3 test targets (e.g. zombies or ravager/hoglin) inside 24 blocks.
2. Run `/mage learn magic_missile` and `/mage mana 100`.
3. **Level I** (`/mage level magic_missile 1`, `/mage cast magic_missile`):
   - Three glows appear at the book on cast.
   - Dark purple trail with bright core follows each of the 3 missiles.
   - Small non-damaging violet hit puff + light glassy chime on hit (**no explosion, no block damage, no area effect**).
   - No screen shake at Level I.
   - Light whistle-like cast sound (layered vanilla sounds).
4. **Level II** (`/mage level magic_missile 2`, `/mage cast magic_missile`):
   - 5 missiles, extra cast ring, more particles, **light screen shake**.
   - Confirm shake smoothly decays and never permanently drifts your aim.
5. **Level III** (`/mage level magic_missile 3`, `/mage cast magic_missile`):
   - 7 missiles twist as **one unified helix bolt**, split between nearby targets after `splitDistance` (4.0 blocks) with a split ring + harmonic chime.
   - Bigger rings, stronger glow, **stronger screen shake**, widest feel.
   - Damage rules unchanged (`2 HP × level mult` per missile, no blast).
6. **Fizzle:** set `/mage mana 0` and cast `/mage cast magic_missile` — confirm burnt-edge smoke/ash puff and extinguish sound play once (no double sound).

## 5. `reduceMotion: true` Check
- Set `"reduceMotion": true` in `config/mage_arena.json` and run `/mage reload`.
- Cast Magic Missile at **Level I, II, and III** (and try `/mage fx magic_missile 3 loop`).
- Confirm **zero screen shake** (strictly 0) and reduced flash/ring intensity.
- Restore `"reduceMotion": false` and run `/mage reload` when done.

## 6. Dev Preview Command `/mage fx` & Budget Overlay
- Run `/mage fx magic_missile 1`, `/mage fx magic_missile 2`, `/mage fx magic_missile 3`.
- Try slow-motion and looping: `/mage fx magic_missile 3 slow loop`, then `/mage fx stop`.
- Confirm **no mana is spent, no cooldown triggers, no damage happens**.
- Check the top-left **FX budget overlay** shows `FX particles: <active> / <budget> (LOD <factor>)` (300 at level I, 450 at level II, 600 at level III) and never climbs past the budget.
- Try another palette preview such as `/mage fx fire_ball 3`, `/mage fx freeze 2`, `/mage fx divine_light 3`, `/mage fx doom 3`.
- Check FPS stays smooth during `/mage fx magic_missile 3 loop`.
