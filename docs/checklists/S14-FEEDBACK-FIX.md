# S14 Feedback Fix — Villager Appearance, Merchant UI, and Crafting Stations

This checklist is for a human tester with a real Minecraft client. It takes about
15 minutes. Work through the steps in order. When a step asks you to confirm
something, only continue when you actually see it.

**The most important check in this whole list:** in steps 5 and 7 you must confirm
that both merchant screens **stay open** after a single right-click — and keep
holding the right mouse button down — instead of flashing shut. If either screen
still closes by itself, this fix has not worked: please report it with
`logs/latest.log` attached.

1. **Install the new jar.** Follow `INSTALL.md` from the delivery folder: remove
   every old `mage_arena-*.jar` from your `mods` folder, then copy in the single
   new jar for your computer. Keep Fabric API `0.170.0+26.4.1`. Start Minecraft
   26.4.1 and confirm the title screen loads with no errors.
2. **Load a fresh test world.** Create a new world with cheats enabled (this
   checklist uses commands). Type `/mage reload` in chat and confirm it runs
   without errors. Give yourself a crafting table with
   `/give @s minecraft:crafting_table 1` and place it.
3. **Check the Arcane Wizard's appearance.** Place an Arcane Altar next to you
   with `/setblock ~ ~ ~ mage_arena:arcane_altar`, then summon an unemployed
   villager beside it:
   `/summon minecraft:villager ~ ~1 ~ {VillagerData:{type:"minecraft:plains",profession:"minecraft:none",level:1}}`
   Wait a few seconds until it takes the job. Confirm it now wears a **purple
   wizard robe with a gold band and a tall pointed hat** — no magenta/black
   patches anywhere. To check other villager types, repeat with
   `type:"minecraft:desert"`, `"minecraft:snow"`, `"minecraft:taiga"`,
   `"minecraft:savanna"`, `"minecraft:jungle"`, or `"minecraft:swamp"` in the
   summon command and confirm the same purple wizard outfit in every type.
4. **Check the Soup Sweetie's appearance.** Place a Soup Pot with
   `/setblock ~ ~ ~ mage_arena:soup_pot`, summon another unemployed villager
   beside it (same summon command as step 3), and wait for it to take the job.
   Confirm it wears a **brown cook's outfit with a big cream apron and a white
   headscarf with a red knot** — again with no magenta/black patches. Repeat the
   type variants from step 3 and confirm the cook outfit in every type.
5. **Open the Arcane Wizard's shop — and keep it open.** Stand empty-handed in
   front of the Arcane Wizard and right-click it **once**. The trading screen
   must open and **stay open**. Leave it open for 30 seconds, then hold the
   right mouse button down for 10 seconds: the screen must not flicker, close,
   or reopen in a loop. Press `Esc` to close it yourself — only your `Esc` (or
   walking far away) may close it.
6. **Buy from the Arcane Wizard.** Give yourself emeralds with
   `/give @s minecraft:emerald 64`. Right-click the Arcane Wizard, put 12
   emeralds in the payment slot, and buy **3 Mana Dust** (one at a time). A 4th
   Mana Dust purchase must be unavailable (greyed out) for the rest of this
   in-game day. Also buy one **Book** (4 emeralds) and one **Paper** (1 emerald)
   and confirm both arrive in your inventory.
7. **Open the Soup Sweetie's shop — and keep it open.** Right-click the Soup
   Sweetie once, empty-handed. The trading screen must open and **stay open**,
   with the same 30-second wait and 10-second held-right-click test as step 5.
   Only `Esc` closes it.
8. **Buy all five soups.** With emeralds from step 6, buy one of each soup from
   the Soup Sweetie — Log Soup (8 emeralds), Rock Soup (8), Mushroom Soup (8),
   Crystal Soup (12), Frog Soup (10) — plus one Empty Soup Bowl (2 emeralds).
   Confirm each item appears in your inventory.
9. **Craft the Arcane Altar by hand.** Give yourself the ingredients:
   `/give @s mage_arena:magic_ore 3`, `/give @s mage_arena:mana_dust 1`,
   `/give @s minecraft:deepslate 5`. Open the crafting table and arrange them
   exactly like this (3×3 grid, top row first):
   - Row 1: empty | Mana Dust | empty
   - Row 2: Magic Ore | Deepslate | Magic Ore
   - Row 3: Magic Ore | Deepslate | Deepslate

   Take the **Arcane Altar** out of the result slot.
10. **Find the Arcane Altar in the Recipe Book.** Close the crafting table and
    open your inventory (the recipe book button is in the top-left of the
    inventory screen). Hold a Magic Ore, a Mana Dust, and a Deepslate in your
    inventory (use the `/give` commands from step 9 if needed), then search
    `arcane altar` in the recipe book. The recipe must appear; click it and
    confirm the grid fills itself with the step-9 pattern.
11. **Craft the Soup Pot by hand.** Give yourself the ingredients:
    `/give @s minecraft:amethyst_shard 1`, `/give @s minecraft:cauldron 1`,
    `/give @s minecraft:oak_planks 6`. In the crafting table arrange them
    exactly like this:
    - Row 1: empty | Amethyst Shard | empty
    - Row 2: Planks | Cauldron | Planks
    - Row 3: Planks | Planks | Planks

    Any wood planks work in the `P` slots. Take the **Soup Pot** out.
12. **Find the Soup Pot in the Recipe Book.** Hold a Cauldron, an Amethyst
    Shard, and any Planks, open the recipe book, and search `soup pot`. The
    recipe must appear and fill the step-11 pattern when clicked.
13. **Inspect the Soup Pot.** Look at the Soup Pot item in your inventory: it
    must show a dark cooking pot on a wooden stand with a bubbling orange soup
    surface — **not** a crafting table. Place it in the world and walk all the
    way around it: iron pot body with side handles, wooden stand underneath,
    soup visible on top from above. Break it and confirm it drops the Soup Pot
    item (not a crafting table).
14. **Cook soup at the Soup Pot.** Give yourself
    `/give @s minecraft:oak_log 1` and `/give @s mage_arena:empty_soup_bowl 1`.
    Hold the log, then right-click the placed Soup Pot. Exactly one log and one
    Empty Soup Bowl must be consumed and one Log Soup must appear in your
    inventory. (The Soup Sweetie herself brews soup the same way.)
15. **Restart and reload.** Run `/reload`, then save, quit, and reopen the
    world. Find both villagers again: their outfits and professions must be
    unchanged. Open both shops once more and confirm both screens stay open
    (steps 5 and 7), the offers are all still there, and the Arcane Wizard's
    Mana Dust daily count was **not** reset by the restart (no free extra
    Mana Dust beyond 3 per in-game day).

## Verification notes

- Automated coverage: JUnit resource tests (Soup Pot model/texture wiring,
  exact recipe patterns, both unlock advancements, both profession textures)
  and the S14 GameTest batch (one right-click opens one merchant screen that
  stays valid, offers never replaced while trading, daily Mana Dust count
  preserved, vanilla villagers unaffected, both recipes loaded with their
  unlock advancements).
- A real client playthrough is still required for what automation cannot see:
  the actual villager outfits, both merchant screens staying open in a real
  client, the Soup Pot's look from every angle, and recipe-book discovery.
  Do not treat GameTests as proof of the real-client UI behaviour — steps 5
  and 7 above are the human confirmation.
