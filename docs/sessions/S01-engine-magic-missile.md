# S01 — Spell engine, mana, levels, feedback + Magic Missile
**Read:** spec 02, 03 (3.1 chat feedback, dev command), 05 (Magic Missile row), 06, 07 (only the cap rules).

## Goal
The server-side spell engine everything else plugs into, proven by one real spell.

## Tasks
- Spell API: `Spell` interface (id, school, base mana, base cooldown, `cast()`, per-level parameters), registry, learned-spells data with levels I–III, cooldown tracker, mana with regen and max mana from Arcane Rank (spec 02, 08).
- Single entry point `CastService.tryCast(player, spellId, source)` used by voice, dev chat command and scrolls. Validates: learned, mana, cooldown, book active, then runs the spell. Fizzle path on low mana (no cooldown consumed).
- Level multiplier table, global caps (damage x4, explosion 16, cooldown floor x0.5), custom DamageTypes (`magic_fire`, `magic_frost`, `magic_dark`, `magic_light`, `magic_lightning`), respecting the `pvp` game rule and `mobGriefing`.
- Interaction helpers: `isNetherMob`, `isBoss`, **temporary block system** (place frost/ice/rock blocks with restore timers, no drops, per-cast cap, survives chunk unload and server restart safely).
- Chat feedback messages from spec 03.1 with the 1 msg/s per spell throttle (en + ar).
- Dev command `/mage cast <spell>`: any player, **dev builds only**, controlled by the build-time flag `DevBuildFlags.CHAT_CAST` (not a config entry), going through `CastService` with source `DEV_CHAT`. Release builds have no chat-cast command. Debug commands: `/mage learn`, `/mage level`, `/mage mana` (OP only). Voice is the only release casting method (microphone mandatory; voice code is S02).
- HUD mana bar (client) fed by a sync packet.
- Implement exactly ONE real spell end-to-end to prove the pipeline: **Magic Missile** (auto-targeting homing missiles, single-target damage, no aiming, no blast; level II = 5 independent missiles; level III = one fused helix bolt of 7 that splits per valid target; blocked by Throwing Stone later). Simple but non-placeholder VFX (final look comes in S03). Fix pass v2 (human design changes) applied: CONTEXT.md decision 18.

## Acceptance
GameTests for mana/cooldown/levels/caps; manual: learn + cast Magic Missile via `/mage cast`, fizzle at low mana, correct chat messages, bosses/pvp rules respected.

## Out of scope
Voice, book rendering, other spells.
