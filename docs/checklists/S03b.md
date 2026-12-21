# S03b Checklist — Spell Book cast sequence & third-person status

**Build:** `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` (built via GitHub Actions artifact `S03b-delivery-universal`).
**Important:** Read `outputs/deliveries/S03b/INSTALL.md` for what is already wired vs what awaits the 26.4.1 `javap` API probe from GitHub Actions.

## Step 1: install the jar (no Gradle)
Follow `outputs/deliveries/S03b/INSTALL.md`. Put **only** the universal jar in `mods/` (remove older Mage Arena jars). Use MC 26.4.1, Fabric Loader 0.20.1+, Fabric API 0.170.0+26.4.1, Java 25.

## Step 2: first-person cast sequence (spec 04)
1. Enable cheats, run `/mage book` and `/mage learn magic_missile`.
2. Hold the Spell Book in your main hand (keep your tuned Final defaults).
3. Cast via voice ("magic missile") or dev command `/mage cast magic_missile`:
   - [ ] **Flash (0–0.15 s):** bright recognition flash burst at the book.
   - [ ] **Page flip (0.15–0.50 s):** paper page-turn sound plays and small motes flutter around the book.
   - [ ] **Charge (0.50–0.70 s):** energy motes gather at the book and **the hand spin speeds up smoothly** (the hand must NOT dip or translate).
   - [ ] **Release (0.70–0.80 s):** missiles spawn from the **floating book position** (not from your eyes). Camera kicks gently upward and returns to your original aim.
   - [ ] **Recoil & cooldown (0.80 s+):** book tilts back slightly and settles; book dims while on cooldown and smoothly returns to full brightness when ready.
4. Set `/mage level magic_missile 3` and cast again:
   - [ ] Camera kick and recoil are noticeably stronger than level I.
5. Set `"reduceMotion": true` in `config/mage_arena.json`, run `/mage reload`, and cast again:
   - [ ] Camera kick is completely gone; flash particles are reduced.

## Step 3: burnt-edge fizzle (low mana)
1. Run `/mage mana 0` and try casting Magic Missile.
   - [ ] Smoke + ash puff bursts **at the floating book position**, dull extinguish sound plays, book briefly darkens, **no** cooldown dimming starts, and **no** camera kick happens.

## Step 4: hand hard rules
- [ ] Hand's **only** own animation is the smooth spin above the book.
- [ ] Hand never translates, dips, bobs independently, or jumps when spin speeds up during charge.
- [ ] Voice listening still requires the Spell Book held and no screen open.

## Step 5: third person (F5 and other players)
- [ ] **Pending 26.4.1 API probe:** The floating third-person book layer and `AvatarRenderer.extractRenderState` mixin are NOT yet wired into Java until GitHub Actions uploads `api-probe/signatures.txt`. Currently, third person shows the held book item while cast/fizzle particles and sounds still play at the book's world position for both you and nearby players.

## Step 6: report back
Send:
- Screenshots/notes for flash, page flip, charge, release, cooldown dimming, and fizzle.
- Any issues with camera kick returning to your original pitch.
- `logs/latest.log` / `crash-reports/` if anything errors.
