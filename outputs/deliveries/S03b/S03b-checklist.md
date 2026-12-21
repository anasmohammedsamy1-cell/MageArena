# S03b Checklist — 3D Spell Book, cast sequence & third person

**Build:** `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` (from GitHub Actions artifact `S03b-delivery-universal`).
**Important:** Read `outputs/deliveries/S03b/INSTALL.md` first.

## Step 1: install the jar (no Gradle)
Follow `outputs/deliveries/S03b/INSTALL.md`. Put **only** the universal jar in `mods/` (remove older Mage Arena jars). Use MC 26.4.1, Fabric Loader 0.20.1+, Fabric API 0.170.0+26.4.1, Java 25.

## Step 2: first-person 3D book & cast sequence (spec 04)
1. Enable cheats, run `/mage book` and `/mage learn magic_missile`.
2. Hold the Spell Book in your main hand (all S03a Final tuned defaults are unchanged).
   - [ ] The book renders as the **3D purple/gold enchanting-table model** (`spell_book_3d.png`), slightly cracked open while idle. Check facing/orientation (spine, covers, pages) and note if a rotation tweak is needed.
3. Cast via voice ("magic missile") or dev command `/mage cast magic_missile`:
   - [ ] **Flash (0–0.15 s):** bright recognition flash burst at the book; book begins opening smoothly and tints slightly toward the spell's colour.
   - [ ] **Page flip (0.15–0.50 s):** book pages **flip rapidly**, paper page-turn sound plays, and small motes flutter around the book.
   - [ ] **Charge (0.50–0.70 s):** book is fully open, energy motes gather, and **the hand spin speeds up smoothly** (the hand must NOT dip or translate).
   - [ ] **Release (0.70–0.80 s):** missiles spawn from the **floating book position** (not from your eyes). Camera kicks gently upward and returns to your original aim.
   - [ ] **Recoil & cooldown (0.80 s+):** book tilts back slightly, closes smoothly, and dims while on cooldown before brightening back to full white/ready.
4. Set `/mage level magic_missile 3` and cast again:
   - [ ] Camera kick and recoil are noticeably stronger than level I.
5. Set `"reduceMotion": true` in `config/mage_arena.json`, run `/mage reload`, and cast again:
   - [ ] Camera kick is completely gone; flash particles are reduced.

## Step 3: burnt-edge fizzle (low mana)
1. Run `/mage mana 0` and try casting Magic Missile.
   - [ ] Book cracks briefly with a **charred warm-dark tint**, smoke + ash puff bursts **at the floating book position**, dull extinguish sound plays, **no** cooldown dimming starts, and **no** camera kick happens.

## Step 4: hand hard rules
- [ ] Hand's **only** own animation is the smooth spin above the book.
- [ ] Hand never translates, dips, bobs independently, or jumps when spin speeds up during charge.
- [ ] Voice listening still requires the Spell Book held and no screen open.

## Step 5: third person (F5 and other players)
1. Press `F5` (back view and front view) while holding the Spell Book:
   - [ ] The **floating 3D purple/gold Spell Book** renders beside the player (on the main-arm side) with gentle bobbing. Note any offset or facing adjustment needed.
   - [ ] Put the Spell Book away: the third-person floating book disappears immediately.
2. While in F5, run `/mage cast magic_missile`:
   - [ ] The third-person book opens, flips pages, glows/tints, recoils, closes, and dims on cooldown, with particles and page-turn sound at the book's world position.
3. While in F5, run `/mage mana 0` and cast:
   - [ ] Burnt-edge tint + smoke/ash puff plays beside the player.
4. (If testing multiplayer) Have a second player watch you hold and cast:
   - [ ] The second player sees the floating 3D book beside you and its cast/fizzle animation.
5. Verify the player's arm stays normal (never detaches or dips on its own).

## Step 6: report back
Send:
- Screenshots/notes for first-person idle, flash, page flip, charge, release, cooldown dimming, and fizzle.
- Screenshots/notes for third-person F5 (back and front) idle and mid-cast, noting exact rotation/offset tweaks if the book faces sideways or sits slightly too high/low/close.
- Any issues with camera kick returning to your original pitch.
- `logs/latest.log` / `crash-reports/` (or GitHub Actions compile error / `api-probe/signatures.txt`) if anything fails.
