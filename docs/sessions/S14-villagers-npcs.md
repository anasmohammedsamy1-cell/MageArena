# S14 — Villagers and NPCs
**Read:** spec 09, 08 (soups, Gnome-related), 02 (2.4 pity), 12 (Archmagus announcements).

## Tasks
- Villager professions: **Arcane Wizard** (job block Arcane Altar; upgrade service, limited Mana Dust 3/day at 12 emeralds, books/paper) and **Soup Sweetie** (job block new **Soup Pot**; makes Soups from 1 resource + 1 Empty Bowl, sells Soups for emeralds per the table, Empty Bowls at 2 emeralds).
- **Gnome Peddler** entity: wandering-trader-like behaviour, resident variant for Gnome Village (structure comes in S23), trades non-craftable items / Empty Soup Bowls for random Torn Pages or resources with a 35 s per-player cooldown, pity every 6th trade without a new page type, sells replacement Flag Compass (30 emeralds). Natural spawning rules (not one-time).
- **Goblin Archmagus**: server-wide announcer, flag-capture chat message + distinct sound for everyone (hook the S05 flag capture event).
- **Talking Mirror**: prop with the optional "Mirror, mirror" voice phrase and lore lines (en + ar), usable at dungeon gates and in the Library.
- Translation keys for all dialogue/trade text.

## Acceptance
Trade loops work in survival, pity logic verified by test, Archmagus announces captures, villagers pick professions correctly.
