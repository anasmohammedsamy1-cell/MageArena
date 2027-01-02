# SESSIONS INDEX

## How to run a session
Open a fresh agent conversation in the repo and paste (replace the session id):

```
Read AGENTS.md and CONTEXT.md. Then execute docs/sessions/S04-fireball.md exactly. Read only the spec files that session lists.
```

After each session: build the mod, play it, fill `docs/FEEDBACK_TEMPLATE.md` if anything is off, and only then start the next session. Sessions marked **CHECKPOINT** require a human playtest before continuing.

## Strategy: vertical slice first
The highest risks are voice recognition, the floating-book rendering and world generation/dungeons. So the first six sessions build **one complete thin path** (say a spell by voice -> book animation -> Fire Ball with full levels -> a small test dungeon with boss, flag, chest, compass hook). Only after that do we widen to all spells, items, mobs and the five real dungeons.

## Order and dependencies

| ID | Title | Depends on | Notes |
|---|---|---|---|
| S00 | Bootstrap and architecture | — | toolchain verification |
| S01 | Spell engine + Magic Missile | S00 | |
| S02 | Voice recognition | S01 | natives from the GitHub Releases |
| S03 | Spell Book presentation + FX framework | S01 | |
| S04 | Fire Ball (hero spell, levels I–III) | S01, S03 | |
| S05 | World foundation + dungeon engine + test dungeon | S01, S04 | vertical-slice dungeon, placeholders allowed |
| **CHECKPOINT 1** | Vertical slice playtest | S00–S05 | voice -> book -> Fire Ball -> test dungeon -> flag -> chest |
| S06 | Freeze, Worm Hole, Sticky Tongue | S04 | |
| S07 | Dragon's Breath, Pixie Dust, Polymorph | S04 | |
| S08 | Thunderbolt, Dark Blast, Wisp, Rock | S04 | scroll/bind service |
| S09 | Divine Light, Blink, DOOM, Bubble | S08 | |
| S10 | Co-op fusion | S04–S09 | |
| **CHECKPOINT 2** | All 16 spells playtest | S06–S10 | |
| S11 | Materials, ore, fruits, soups, crafted tools | S01 | |
| S12 | Arcane armor, spell-level upgrades, relics | S11 | |
| S13 | Compasses, loot injection, unlock tables | S05, S12 | |
| S14 | Villagers and NPCs | S11 | |
| S15 | Regular mobs + natural spawning | S01 | |
| S16 | Companions | S15 | Human-accepted (2027-01-02, Build #240) |
| **CHECKPOINT 3** | Progression systems playtest | S11–S16 | Human-accepted (2027-01-02, Build #240) |
| S17 | Dungeon 1: Hollow Titan Oak | S05, S15 | + Ancient Treant — implemented, pending CI/playtest |
| S18 | Dungeon 2: Sunken Toad Temple | S17 | + Toad King |
| S19 | Dungeon 3: Crystal Cathedral | S18 | + Prism Guardian |
| S20 | Dungeon 4: Lava Castle (Nether) | S19 | + Ember Warlock |
| S21 | Dungeon 5: Mausoleum & Catacombs | S20 | + Lich, Dead Forest |
| **CHECKPOINT 4** | Full flag chain playtest | S17–S21 | |
| S22 | Spore Warren + Storm Citadel | S05, S15 | |
| S23 | Obsidian Fortress + Gnome Village | S14, S15 | |
| S24 | Training Grounds, Soup Shack, Arcane Library | S02, S14 | |
| S25 | Quests, Ghast quest, rank, Mana Storms | S17–S24 | |
| S26 | Balance, QA, performance, release | all | |

Dependencies are minimums; do not reorder sessions inside a block without a reason recorded in CONTEXT.md.
