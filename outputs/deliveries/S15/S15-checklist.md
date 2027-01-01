# Mage Arena — S15 Post-Playtest Rework Manual Checklist

> **Status:** Not yet manually accepted. Install the jar built by GitHub Actions (`build.yml`) and run every check below before accepting S15.

1. **Install the jar:** Follow `outputs/deliveries/S15/INSTALL.md` (remove any older Mage Arena jars first). Create or open a test world with cheats enabled.
2. **Visual size ladder & silhouettes** (compare next to a `1.80m` player and `docs/previews/s15-mob-comparison.png`):
   - Summon all 10 mobs in a flat open row using `/summon mage_arena:<id>` or spawn eggs:
     - `sporeling` (`0.62×0.85`), `bone_dog` (`0.75×0.90`), `storm_hawk` (`1.10×0.90`, `2.85m` wingspan), `boggart` (`0.85×1.15`), `frog_warrior` (`0.90×1.45`), `skeleton_army` (`0.65×1.99`), `shadow_wizard` (`0.65×2.15`), `ember_wizard` (`0.70×2.20`), `thorn_treant` (`1.35×3.25`), `crystal_golem` (`2.20×3.75`).
   - Confirm each texture looks crisp, directional, and shaded with no missing/garbled pixels or stretched faces.
   - Confirm **Shadow Wizard** (crooked wizard hat, void orb staff, indigo robe) and **Ember Wizard** (horned brass crown, split cinder coat, brazier halberd) have completely distinct silhouettes — not a recolor.
3. **Combat threat tiers — wooden sword vs higher gear / spells:**
   - Test fighting a **Sporeling** (`16 HP`) and **Skeleton Army** (`24 HP`, armor `4`) with a wooden sword (manageable early-game fight).
   - Hit a **Thorn Treant** (`95 HP`, armor `6`) and **Crystal Golem** (`130 HP`, armor `14`, toughness `4`) with a wooden sword, then with iron/diamond gear or spells.
   - Confirm the Crystal Golem feels like a towering, heavily armored brute that punishes weak gear while stronger weapons/spells make clear progress.
4. **Shadow Wizard (`52 HP`, armor `4`) & Ember Wizard (`72 HP`, armor `6`):**
   - In Survival, verify both cast real **Fire Ball**, **Magic Missile**, and **Freeze** and **Blink** away when you close in.
   - Confirm **Ember Wizard** resists fire / Fire Ball and extinguishes itself, and both drop Mana Dust.
5. **Skeleton Army (`24 HP`, armor `4`):**
   - Spawn 4–6 in Survival; hit one and verify nearby allies rally around you (bounded, no infinite spawning).
6. **Bone Dog (`32 HP`, armor `2`):**
   - In Survival, watch it **circle/strafe** first, then perform a **visibly arcing ballistic leap** toward your position (including slight height differences) — never gliding flat or teleporting.
7. **Boggart (`38 HP`, armor `4`):**
   - Approach in Survival; confirm it triggers its **telegraph shake**, **sinks smoothly into the ground** with mud/smoke particles and sound, stays hidden/burrowed (cannot melee you while buried; still takes reduced damage if hit), then **emerges** back up without breaking or placing any blocks.
8. **Frog Warrior (`44 HP`, armor `4`):**
   - Stand 4–8 blocks away in Survival; confirm a **coral-pink articulated tongue extends straight out of its mouth** toward you as it pulls you forward and deals tongue damage, then retracts cleanly with no stretched UVs.
   - Kill it and confirm it drops **Toad** (`mage_arena:toad`).
9. **Thorn Treant (`95 HP`, armor `6`):**
   - Verify it towers clearly above the player (`3.25m`), moves slowly, applies **Slowness** root entangle, and takes **amplified fire damage** (`2.2×`).
10. **Sporeling (`16 HP`):**
    - Let it rush you in Survival; confirm it bursts **once** into spores applying **Nausea + Blindness** with no block destruction.
11. **Crystal Golem (`130 HP`, armor `14`, toughness `4`):**
    - Verify it reads noticeably **larger and wider than the player** (`2.20×3.75m`) with angled outward shoulder crystal clusters.
    - Damage it below ~35% HP (~45 HP); confirm it **shatters once** (strong AoE blast + sound, drops up to `6` Amethyst Shards, hides shoulder/back/forearm crystals) and does not shatter again.
12. **Storm Hawk (`42 HP`, armor `4`, `2.85m` wingspan):**
    - Confirm it flies continuously in **true 3D** above ground (flapping wings, banking/pitching, never walking around like a ground mob).
    - Stand beneath it in Survival; confirm it **dives** toward you and delivers a **strong, noticeable wind push** with upward lift (bounded so it does not launch you into the void).
13. **Swamp Frog Hazard (vanilla `minecraft:frog`):**
    - In Swamp / Mangrove Swamp, punch a vanilla frog in Survival (retaliates mildly). In Plains, verify vanilla frogs stay completely passive.
14. **Spawn eggs (vanilla-equivalent pipeline):**
    - Obtain all 10 eggs via `/mage give <mob>_spawn_egg` (or `/give @p mage_arena:<mob>_spawn_egg`).
    - Verify right-click ground placement, right-click **water surface** placement, **Survival consumes 1 egg**, **Creative does NOT consume**, and loading an egg into a **Dispenser** spawns the mob cleanly.
    - Try spawning a **Crystal Golem** inside a tight 1×2 wall recess; confirm it refuses to spawn suffocating inside solid blocks.
15. **Natural spawning & `/mage reload`:**
    - Check biome encounters feel natural (not flooding every chunk like Zombies/Creepers):
      - Forests (`#minecraft:is_forest`): Shadow Wizard (`w=12`), Thorn Treant (`w=10`).
      - Dark Forest / Pale Garden: Skeleton Army (`w=42`), Bone Dog (`w=35`), Sporeling (`w=45`), Boggart (`w=24`).
      - Swamp / Mangrove Swamp: Sporeling (`w=45`), Frog Warrior (`w=28`), Boggart (`w=24`).
      - Dripstone Caves / Lush Caves: Crystal Golem (`w=5`), Sporeling (`w=45`). *(Note: vanilla Deep Dark disables normal hostile spawns — only Warden spawns there.)*
      - Nether Wastes / Basalt Deltas / Crimson Forest: Ember Wizard (`w=14`).
      - Overworld surface/sky: Storm Hawk (`w=6`).
    - Edit `config/mage_arena.json` (`mobs.*`), run `/mage reload`, and confirm clean reload with zero errors.
