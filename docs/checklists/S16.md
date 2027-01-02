# S16 Manual In-Game Acceptance Checklist — Companions

> **CHECKPOINT 3 GATE:** This checklist completes **S11–S16**. S16 is **NOT** accepted until you manually test the delivered JAR in-game and confirm everything below. Do not begin S17 until CHECKPOINT 3 is accepted.

## 1. Install the Jar (no Gradle needed)
1. Install the compiled Mage Arena jar from `outputs/deliveries/S16/INSTALL.md`.
2. Remove all older Mage Arena jars from your `mods/` folder first.
3. Launch Minecraft **26.4.1** with Fabric Loader **0.20.1**, Fabric API **0.170.0+26.4.1**, and Java **25**.
4. Create a new test world with **Cheats ON** (needed for `/mage` OP commands).

## 2. Exact IDs & Crafting Recipes
- **Golem Charm:** `mage_arena:golem_charm` → summons `mage_arena:golem_companion`
  - Shapeless crafting: `minecraft:cobblestone` + `minecraft:amethyst_shard`
  - Command: `/mage give golem_charm`
- **Mushroom Man Charm:** `mage_arena:mushroom_man_charm` → summons `mage_arena:mushroom_man_companion`
  - Shapeless crafting (all 3 variants work):
    - `minecraft:red_mushroom` + `minecraft:red_mushroom`
    - `minecraft:brown_mushroom` + `minecraft:brown_mushroom`
    - `minecraft:red_mushroom` + `minecraft:brown_mushroom`
  - Command: `/mage give mushroom_man_charm`
- **Dev commands (OP required):**
  - `/mage companion status` — shows rank (`Novice`/`Adept`/`Master`), Roman level (`I`/`II`/`III`), XP, and deployed state for both companions.
  - `/mage companion xp golem <1-500>` — grants XP to your Golem companion.
  - `/mage companion xp mushroom_man <1-500>` — grants XP to your Mushroom Man companion.

## 3. Crafting & Recipe Unlock Checks
- [ ] In Survival, pick up `minecraft:cobblestone` and `minecraft:amethyst_shard` → recipe book unlocks `mage_arena:golem_charm`.
- [ ] Craft `mage_arena:golem_charm` — confirm custom `16×16` charm icon renders properly.
- [ ] Test all 3 mushroom combinations (red+red, brown+brown, red+brown) — each crafts `mage_arena:mushroom_man_charm` with its custom `16×16` icon.

## 4. Summon, Teleport, Recall & Anti-Duplication
- [ ] Right-click `mage_arena:golem_charm` → Golem visibly spawns beside you and **remains in the world** (does not disappear after the summon message; charm is **not** consumed, count stays `1`).
- [ ] Right-click `mage_arena:mushroom_man_charm` → Mushroom Man visibly spawns beside you and **remains in the world** (does not disappear after the summon message; charm is **not** consumed, count stays `1`).
- [ ] Both companions stay alive together beside you simultaneously; `/mage companion status` shows `Deployed: true` for both.
- [ ] Walk 25+ blocks away — both companions follow or teleport near you.
- [ ] Right-click either charm while deployed → teleports the existing companion beside you without creating a duplicate.
- [ ] Sneak + right-click a charm (or sneak + right-click your own companion) → recalls/stores it cleanly; `/mage companion status` shows `Deployed: false` with XP and rank preserved, and charms stay count `1`.
- [ ] Summon again → only **one** Golem and **one** Mushroom Man exist per player, and both stay visibly present.
- [ ] Log out and rejoin (and test entering/leaving Nether or End if convenient) → deployed companions return cleanly without duplicating.

## 5. Two-Player Ownership Isolation (LAN or dedicated server, optional if solo)
- [ ] Player A and Player B each summon a Golem.
- [ ] Player B sneaking + right-clicking Player A's Golem fails with `"That companion belongs to another mage."`.
- [ ] Recalling Player A's Golem leaves Player B's Golem untouched.

## 6. Behavior & Safety Checks
- [ ] **Golem (`mage_arena:golem_companion`):**
  - Follows you and punches nearby hostile mobs (e.g. `/summon minecraft:zombie ~4 ~ ~`).
  - Swings its arms on attack and plays stone/amethyst hit sounds.
  - Never attacks you, villagers, wandering traders, Gnome Peddlers, Iron Golems, or your Mushroom Man.
- [ ] **Mushroom Man (`mage_arena:mushroom_man_companion`):**
  - Follows you and hops cheerfully with soft slime-jump sound and squash/stretch bounce animation.
  - Spawns spore/happy-villager particles (unless `reduceMotion` is enabled) and redirects nearby Zombies to target **it** instead of you.
  - Never performs melee attacks on any mob.
  - Does **not** distract bosses (e.g. Elder Guardian / Wither / Warden).

## 7. Progression, Stat Scaling, FX & Death/Resummon
- [ ] Run `/mage companion status` — both start at `Novice (I)`, `XP: 0`.
- [ ] Have your Golem defeat a hostile Zombie → XP increases once (`+1` by default).
- [ ] While your Mushroom Man is distracting a Zombie, defeat the Zombie yourself (or let your Golem finish it) → Mushroom Man gains XP once (Golem also gains XP once if it got the kill; unrelated kills grant no XP).
- [ ] Level up to **Adept (II)** (`8 XP`, or `/mage companion xp golem 8`) and **Master (III)** (`24 XP`, or `/mage companion xp golem 16`):
  - Chat shows `"<Companion> reached Adept (II)!"` / `"<Companion> reached Master (III)!"`.
  - Level-up chime + totem/happy-villager particles play (or particles suppressed when `reduceMotion` is enabled in `config/mage_arena.json`).
  - Golem grows extra visible amethyst crystal accents at Adept/Master.
  - Golem HP (`42 → 62 → 88`), damage (`6 → 9 → 13`), and armor (`6 → 10 → 14`) increase.
  - Mushroom Man HP (`26 → 38 → 52`), distraction radius (`7.0 → 9.5 → 12.0`), and pulse frequency (`50t → 38t → 28t`) improve.
- [ ] Kill a leveled companion (e.g. `/kill @e[type=mage_arena:golem_companion,limit=1,sort=nearest]`) → chat notes its rank is preserved.
- [ ] Right-click its charm to resummon → returns at the same XP and rank.

## 8. No Natural Spawning Check
- [ ] Confirm neither `mage_arena:golem_companion` nor `mage_arena:mushroom_man_companion` spawns naturally in any biome or dungeon.

## 9. Visual & Audio Checklist (Compare with `docs/previews/s16-companion-comparison.png`)
- [ ] Golem silhouette reads as a sturdy stone guardian with glowing amethyst crystal accents (not stretched, no missing/pink faces, no Z-fighting).
- [ ] Mushroom Man silhouette reads as a cute capped mushroom companion (~1.05m tall) with clear eyes and clean bounce animation.
- [ ] Both charm icons look crisp in hotbar, inventory, and crafting grid.
- [ ] Audio cues (summon chime, Golem punch, Mushroom Man hop, level-up chime) sound balanced and non-spammy.
