# Manual test checklist — S11 Feedback Fix Pass

**Delivery:** `deliveries/S11-feedback-fix/` (in `/home/user/outputs/`). Jar: `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar`. Install steps are in `deliveries/S11-feedback-fix/INSTALL.md`.

This pass responds to human playtest feedback on the shipped S11 session. **S11 is not marked human-accepted by this pass and CHECKPOINT 2 remains deferred** — every box below is yours to tick in-game. You do not need Gradle or the source code. Paths are relative to your game folder (`.minecraft` or your launcher instance folder).

## 1. Install the jar

1. Follow `deliveries/S11-feedback-fix/INSTALL.md` exactly: Java 25, Fabric Loader 0.20.1 for Minecraft 26.4.1, Fabric API 0.170.0+26.4.1, the Mage Arena jar in `mods/`, old Mage Arena jars removed.
2. **Expected:** the launcher starts the Fabric 26.4.1 profile with no "missing dependency" message.

## 2. The 7 fruits and crops look distinct and animate

1. Get one of each fruit: `/give @s mage_arena:ember_berry`, `frostbloom`, `voidcap`, `stormleaf`, `dawnpetal`, `stonebud`, `wildroot`.
2. Hold each in turn and look at the held item; then open the inventory grid.
3. **Expected:** each fruit has its own silhouette and palette (ember berry = red berries, frostbloom = pale-blue crystal flower, voidcap = purple mushroom, stormleaf = teal leaf, dawnpetal = pink petals, stonebud = grey-green bud, wildroot = brown roots) and the held/inventory sprite visibly animates (sparkle/pulse frames).
4. Plant one of each on farmland (**Shift** + right-click). Watch the crops for a few seconds.
5. **Expected:** each crop animates in place with species-specific motion (ember glow flicker, frost sparkle drift, voidcap motes rising, stormleaf sway, dawnpetal shimmer, stonebud slow pulse, wildroot root wiggle) and still grows through 4 stages.
6. **Config:** motion respects `accessibility.reduceMotion` in `config/mage_arena.json` (set `true` + `/mage reload` → animations freeze).

## 3. Eating a fruit plays a real eat animation and consumes exactly

Setup: learn Fire Ball I (Spell Orb / book), stand with 3+ Ember Berries.

1. Right-click with an Ember Berry held.
2. **Expected:** the vanilla eating animation plays (~1.6 s). During the animation you still have all fruit; the upgrade applies only when the animation completes.
3. Hold **Shift** and right-click on farmland instead.
4. **Expected:** it plants (existing behaviour) and never starts eating.
5. Eat with only 2 berries in inventory (I→II needs 3).
6. **Expected:** nothing happens except a chat message saying you need 3; no animation, no consumption.
7. Start eating, then switch item / open inventory / take damage mid-eat (or chase a mob hit).
8. **Expected:** the eat cancels with **zero** fruit consumed and no upgrade.
9. Eat to completion with split stacks (e.g. 2 in hand + 3 in bag, II→III needs 6 is too many — use 3+3 for I→II with 1 spare).
10. **Expected:** exactly 3 fruit are consumed across stacks; Fire Ball becomes Level II exactly once.
11. **Config:** eat duration is `items.fruits.eatConsumeSeconds` (default 1.6); range/validator accepts 0.2–5.0.

## 4. Recipe Book shows the S11 recipes

1. Open the Recipe Book in Survival inventory (the book icon) with an empty-handed new character.
2. Pick up (or `/give`) one ingredient of a known S11 recipe — e.g. a bowl, an ember berry, a stick.
3. **Expected:** the matching recipes now appear and are craftable from the book: Empty Soup Bowl, the 5 soups, the 9 tools, and the fruit-crop / material recipes (21 unlocks added this pass).
4. **Expected (by design):** Excalibur does **not** appear in the Recipe Book — its full identity is deferred to the S21 Mausoleum session (the provisional hilt+blade assembly recipe still works by hand). The Spell Orb / Mana Dust internal items don't appear either.

## 5. Creative tab + Survival catalogue

1. Open Creative inventory.
2. **Expected:** a new "Mage Arena" tab (top row, spell-book icon) listing all 52 mage_arena items grouped: Spells, Materials, Fruits, Soups, Tools, World. Craftable items show a small hint in their tooltip.
3. Switch to Survival inventory.
4. **Expected:** a "Mage Items" button sits top-left of the inventory screen. Clicking it opens a searchable, scrollable catalogue of the same items (search box filters by name; mouse wheel / scrollbar scrolls; ESC or the button closes back). This is a browse-only screen — no item taking.
5. **Known limitation:** keyboard PageUp/PageDown navigation in the catalogue was intentionally omitted (26.4 SDL3 input differences); wheel and scrollbar work.

## 6. Soup-responsive spell visuals

Setup: drink soups from the Soup set (recipes in §4), then cast.

1. Drink **Rock Soup ×1**, cast Fire Ball.
2. **Expected:** normal orange fireball.
3. Drink Rock Soup to **×2**, cast Fire Ball.
4. **Expected:** the orb/ring turn violet-tinted (pink-violet ember trail); impact burst is violet-shifted.
5. Drink Rock Soup to **×3**, cast Fire Ball.
6. **Expected:** fully violet fireball — violet orb + ring models, violet flame/ember/lava particles, violet meteor trail at Level III, violet impact burst.
7. With Rock Soup ×2/×3, cast Dark Blast.
8. **Expected:** the beam's violet sheath is brighter/wider with stronger afterglow pulses — **no** damage, range, or width change (visual only).
9. Drink **Frog Soup**, then use the Frog Soup tongue strike (right-click leap/strike while active — the soup's own tongue).
10. **Expected:** the tongue renders **green** with a green burst where it lands, instead of the spell's usual pink. (The Sticky Tongue *spell* itself stays pink.)
11. Drink Log / Crystal / Mushroom soups and move around.
12. **Expected:** a subtle aura around you (and around other players who drank): Log = warm ember motes, Crystal = cyan sparkles, Mushroom = soft green spores + a burst on landing from a fall. Rock Soup intentionally has **no** ambient aura (its feedback is on the spells). Auras disappear when the soup expires, on death/respawn, and when you rejoin (they resync automatically).
13. **Config:** `accessibility.reduceMotion` suppresses aura particles.

## 7. Mini-wiki tooltips on every item

1. Hover every Mage Arena item (Creative tab / catalogue / inventory).
2. **Expected:** every item shows a one-line description; hovering with **Shift** held expands a second line with details. Numbers (fruit costs 3/6, soup duration 5 min, effects, Frog range 8 / cooldown 45 s) come from the live config — edit `config/mage_arena.json`, run `/mage reload`, and re-hover.
3. Internal visual items (violet orb/ring) also have names/tooltips but cannot be obtained in Survival.

## 8. Magic Ore frequency

1. Create a fresh world (or explore unloaded chunks — already-generated chunks keep the old sparse ore).
2. Mine deepslate around Y −20…−60.
3. **Expected:** Magic Ore veins (size ~5) are now roughly as common as coal at depth — about half of coal's peak density, noticeably more than iron in the same band. Config: `worldGen.magicOreVeinsPerChunk` (default 14; JSON `placed_feature/magic_ore.json` count 14), Y range −64…0 unchanged, plus the existing biome-bonus feature.

## 9. Regression spot-checks

1. Cast Fire Ball / Dark Blast / Sticky Tongue with **no** soups active.
2. **Expected:** identical to pre-pass behaviour (orange fireball, pink tongue, standard dark beam).
3. Drink a soup, let it expire.
4. **Expected:** "soup expired" message, aura gone, spell visuals back to normal.
5. Die with soups active, respawn.
6. **Expected:** soups cleared, no leftover auras on other players' screens.

## Explicitly deferred (not in this pass)

- **Excalibur redesign/signature → S21** (Mausoleum session). Provisional hand-assembly recipe kept; no Recipe Book unlock.
- **Soup Pot / Soup Sweetie obtainability → S14.** Temporary soup crafting bridge stays.
- **Arcane Altar / Arcane Core crafting-table recipe → S12.** Station-only as before.
- **S12 itself is not started by this pass.** S11 remains non-human-accepted pending this checklist; CHECKPOINT 2 remains deferred.
