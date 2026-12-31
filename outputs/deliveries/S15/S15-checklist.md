# Mage Arena — S15 Manual Test Checklist (Delivery Copy)

See `docs/checklists/S15.md` for the authoritative checklist.

1. Install the jar from `outputs/deliveries/S15/INSTALL.md` (remove older Mage Arena jars first). Create or open a world with cheats enabled.
2. Give yourself all 10 spawn eggs via `/mage give <mob>_spawn_egg` (dev builds) or `/give @p mage_arena:<mob>_spawn_egg`.
3. Spawn and visually inspect all 10 mobs: `shadow_wizard`, `ember_wizard`, `skeleton_army`, `bone_dog`, `boggart`, `frog_warrior`, `thorn_treant`, `sporeling`, `crystal_golem`, `storm_hawk`.
4. Verify Shadow Wizard casts real Fire Ball, Magic Missile, and Freeze, Blinks when approached, and drops Mana Dust.
5. Verify Ember Wizard resists fire/magic_fire without being in `#mage_arena:nether_mobs`.
6. Verify Skeleton Army rallies nearby allies (bounded), Bone Dog circles then leaps, Boggart burrows without breaking blocks, Frog Warrior tongue-lashes and drops Toad, Thorn Treant entangles with Slowness and takes amplified fire damage, Sporeling bursts once with Nausea + Blindness, Crystal Golem shatters once at low HP dropping Amethyst Shards, and Storm Hawk dives with bounded wind push.
7. Verify vanilla `minecraft:frog` retaliates gently only in Swamp / Mangrove Swamp biomes and has no duplicate Toad drops.
8. Verify natural spawning occurs in themed biomes and `/mage reload` reloads `mobs.*` tunables cleanly.
