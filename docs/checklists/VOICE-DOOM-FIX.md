# Manual Playtest Checklist — Voice Recognition & DOOM VFX Fix Pass

Install the release jar from the GitHub Actions run artifact (`INSTALL.md`). Do not run Gradle locally.

Make sure cheats are enabled in your test world so `/mage` commands work. Remove any older Mage Arena jar from your `mods/` folder before launching.

## Test 1 — Weak-Mic Preprocessing & Baseline

1. Keep your Spell Book in your main hand or offhand, unmuted, with voice consent granted.
2. Verify in `config/mage_arena.json` after launch that `voice.voiceDefaultsVersion` migrated to `2` and the new weak-mic fields appear (`inputGain`, `autoNormalize`, `maxAutoGain`, `noiseFloorRms`, `normalizeTargetPeak`, `normalizeTargetRms`, `removeDcOffset`).
3. Confirm silent room hiss does **not** constantly switch the mic HUD from `Listening` to `Hearing`.
4. Say **"fire ball"** at normal volume and softly. Verify Fire Ball still recognizes reliably (`boost = 1.0`, `threshold = 0.15` unchanged).

## Test 2 — Worm Hole Two-Word Sequence (`"worm"` → `"hole"`)

1. Stand in open ground (not inside a dungeon or protected area) with enough mana (or use `/mage` test setup).
2. Say **"worm"** softly with your weak mic:
   - Verify chat shows: `Worm Hole armed — say "hole" within 5 s.`
   - Verify the mic HUD switches to `Say "hole" (5s)` counting down.
   - Verify NO portal spawns yet.
3. Within 5 seconds, say **"hole"**:
   - Verify a linked portal pair spawns (`ENDER_PEARL` entrance and `ENDER_EYE` exit with swirl particles).
   - Verify the `Say "hole"` HUD indicator clears immediately.
4. Repeat saying **"worm"**, wait **6+ seconds**, then say **"hole"**:
   - Verify chat shows: `Worm Hole window expired — say "worm" again.`
   - Verify NO portal spawns and the window resets cleanly.
5. Repeat `"worm"` → `"hole"` immediately afterward to confirm repeat casting works.

## Test 3 — Pixie Dust Sensitivity

1. Equip Pixie Dust (or load a Pixie Dust Torn Page).
2. Say **"pixie dust"** 5 times at normal and quiet/weak-mic volume.
3. Confirm recognition is noticeably more reliable than the prior build.

## Test 4 — Polymorph Sensitivity

1. Equip Polymorph (or load a Polymorph Torn Page) near a valid mob.
2. Say **"polymorph"** 5 times at normal and quiet/weak-mic volume.
3. Confirm recognition is noticeably more reliable than the prior build.

## Test 5 — DOOM Voice Recognition

1. Equip DOOM (or load a DOOM Torn Page).
2. Say **"doom"** 5 times at normal and quiet/weak-mic volume.
3. Confirm recognition is noticeably more reliable than the prior build without causing excessive false casts during normal silence.

## Test 6 — DOOM Layered Black-and-Crimson Vortex VFX

1. Run `/mage fx doom 1`, `/mage fx doom 2`, and `/mage fx doom 3` (also try `loop` / `slow`) OR cast DOOM directly in-world.
2. Look for:
   - Dense black/obsidian event-horizon core visible clearly from a distance.
   - Pulsing inner crimson corona ring (smooth pulse, no harsh strobe flash).
   - Counter-rotating tilted dark/crimson/witch lensing shells creating a spatial-distortion feel (no shaders).
   - Curved inward-spiraling accretion arms visibly pulling particles inward toward the center.
   - Strong activation shockwave burst when DOOM opens.
   - Inward pull-trail streaks streaming from pulled mobs toward the center.
   - Dramatic implosion/collapse burst (`DOOM_END`) when DOOM expires.
3. Enable `accessibility.reduceMotion: true` in `config/mage_arena.json` and run `/mage reload`:
   - Confirm screen shake is disabled, particle density is calmer, and flashes are subdued while the vortex remains clearly visible.
4. Confirm DOOM gameplay feels identical to S09 (damage, duration `5 s`, radius `6.0 / 8.0 / 10.5`, cooldown `60 s` capped at 50% reduction, pull strength, Bubble immunity, Rock resistance).

## Known Config Knobs (Optional Tuning)

If your mic is still too quiet or picks up background noise, adjust `config/mage_arena.json` and run `/mage reload` (then rejoin world or restart voice):
- `voice.inputGain` (default `1.0`, range `0.25..4.0`)
- `voice.autoNormalize` (default `true`)
- `voice.maxAutoGain` (default `4.0`, range `1.0..8.0`)
- `voice.noiseFloorRms` (default `0.012`, raise slightly if room hiss triggers VAD)
- `voice.spells.<id>.threshold` and `voice.spells.<id>.boost`

## Reporting Feedback

If anything fails, attach `logs/latest.log` (and any crash report) and note which test number failed.
