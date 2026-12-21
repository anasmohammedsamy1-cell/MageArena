# 06 — Interaction rules (apply everywhere)

- **Nether mobs** (entity tag `#mage_arena:nether_mobs`, editable by datapack): Piglin, Piglin Brute, Hoglin, Zoglin, Zombified Piglin, Blaze, Ghast, Magma Cube, Strider, Wither Skeleton. Immune to Fire Ball. **Overworld mobs are never in this tag**, even when spawned in the Nether (e.g. Skeleton). The custom Lava Castle "Ember Wizards" are fire-resistant by their own definition.
- **Bosses** (entity tag `#mage_arena:bosses`): Ender Dragon, Wither, Warden, Elder Guardian, all mod bosses. Immune to Freeze, Polymorph, Worm Hole entry and tongue pulls; take 50% from Fire Ball; otherwise normal.
- All spell damage uses custom `DamageType`s (`mage_arena:magic_fire`, `magic_frost`, `magic_dark`, `magic_light`, `magic_lightning`) so Protection / Fire Protection / Resistance / Absorption apply.
- `mobGriefing` false: explosions hurt but do not break blocks, Fire Ball does not ignite blocks or make glass.
- Spells respect protected areas via the standard block-modification permission hooks.
- Spell block changes are bounded (per-cast block cap 🔧 2000) and temporary blocks are restorable (no silent unlimited edits).
- Freeze on a non-boss mob also works on Raiders and all other non-boss mobs; Nether-mob immunity applies to Fire Ball only.
