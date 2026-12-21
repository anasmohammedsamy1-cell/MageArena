# 00 — Overview, conventions, scope (SPEC v2, authoritative)

Mod for **Minecraft 26.4 (Fabric)** that adds the content of the game *Mage Arena* as a **side story** that never interferes with beating the Ender Dragon. Mage Arena is a PvP game with no quests, so all quests here are invented from its elements.

## Conventions
- Numbers marked 🔧 are proposed values. Every one must live in `config/mage_arena.json` (or datapack JSON) so it can be tuned without code changes.
- HP: 2 HP = 1 heart.
- If a rule here conflicts with a convenient implementation, ask in `CONTEXT.md` (Open Questions) instead of silently deviating.

## In scope
16 spells (8 Book + 8 Torn Page), voice casting, floating spell book presentation, mana, armor "Arcane" tiers I–V, per-spell levels I–III, co-op casting fusion, 5 flag dungeons + loot structures, mobs + companions, villagers/NPCs, soups/economy, compasses, relics, quests/advancements, wizard rank, Mana Storms, lore library.

## Out of scope (do not build)
PvP modes (Capture the Flag, 1v1, King of the Ring, Hot Potato), spell combos between different spells, Warlock raids, a PvE "arena duel", shader packs / Iris / Sodium compatibility (later phase), any dependency other than Fabric API unless a session explicitly approves it.

## Spec file map
| File | Contents |
|---|---|
| 01-platform.md | toolchain, architecture, performance, i18n, accessibility |
| 02-core-systems.md | mana, cooldowns, spell levels, Torn Pages, spell unlock sources |
| 03-voice.md | voice pipeline, natives, keywords, calibration, chat feedback |
| 04-book-presentation.md | floating book, cast animation, VFX/SFX rules |
| 05-spells.md | all 16 spells with per-level behaviour |
| 06-interaction-rules.md | Nether-mob tag, bosses, damage types, griefing rules |
| 07-coop-fusion.md | multiplayer fusion rules |
| 08-items-economy.md | items, materials, soups, tools, armor tiers, relics, compasses |
| 09-npcs.md | villagers, Gnome, Archmagus, Mirror, companions |
| 10-mobs.md | mob roster, boss stats, natural spawning |
| 11-worldgen.md | 5 flags, dungeon flow, loot structures, biome strategy |
| 12-quests-events.md | quests, Ghast quest, rank, Mana Storm |
| 13-balance-assumptions.md | balance rules, assumptions to confirm |
