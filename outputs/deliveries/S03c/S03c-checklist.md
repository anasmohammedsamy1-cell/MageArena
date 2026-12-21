# S03c Manual Test Checklist — Art Pass, FX Framework, Magic Missile Final Look & `/mage fx`

## 1. Install
1. Download the `S03c-delivery-universal` artifact from the latest GitHub Actions run of `Build, verify, and package (S03c)`.
2. Follow `outputs/deliveries/S03c/INSTALL.md` to install `mage_arena-0.1.0-dev+mc26.4.1-universal.jar` into your Minecraft 26.4.1 `mods/` folder (remove any older Mage Arena jar first).
3. Create/open a test world with **cheats enabled**.

## 2. Art Review (before or alongside in-game test)
- Open `docs/art-preview/contact_sheet_neutral.png` and `docs/art-preview/contact_sheet_dark.png` (8× scale).
- Check `spell_book_item` (`16×16`) and `spell_book_3d` (`64×32`, vanilla `BookModel` UV: purple leather, gold trim, gem, horizontal cream ink lines, readable spine).
- Check `magic_missile`, `magic_missile_trail`, `hit_puff`, `ring`, `glow`, `spark`, `smoke`, `paper_fleck`, `frost`, `ember`.
- Check `mana_bar_bg`, `mana_bar_fill`, and all 6 `mic_*` icons in the bottom-left HUD.
- Note any single pixel or colour tweaks you want in `tools/art/sprites.py` (or drop your own PNG at the same path & size to verify the override rule).

## 3. In-Game Spell Book & HUD (First & Third Person)
- Run `/mage book` and hold the Spell Book.
- **First person:** confirm the 3D open book shows the **new** purple leather, gold trim, gem, spine, and horizontal page lines cleanly mapped to the book geometry (no stretched covers or misaligned pages!).
- **Third person (`F5`):** confirm the floating book beside your player shows the same crisp texture and opens/flips cleanly on cast.
- Confirm your **S03b tuned book/hand defaults and hand rules** are unchanged (spin only, no hand dip/translation, book stays open after cast).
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
