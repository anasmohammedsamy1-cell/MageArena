# S03a checklist: Spell Book (first and third person), dev tuning panel

**Build:** `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` (dev build: `/mage book` and `/mage book tune` are on).
**Read this first:** nothing in S03a has been run in the Minecraft client yet. The book renderer was checked by compiling
and by reading the 26.4 classes, not by looking at it. Your check is the first real look. Write down what you see
even when it looks wrong.

## Step 1: install the jar (no Gradle, no build)

Follow `INSTALL.md` in this folder. Put exactly one Mage Arena jar in `mods/` (the universal one), then start the game
with Fabric Loader 0.20.1+, Fabric API 0.170.0+26.4.1 and Java 25.

## Step 2: get a Spell Book

1. Create or open a singleplayer world (cheats on, or OP).
2. Type `/mage book`. Chat says: `Gave a Spell Book (dev build).`
3. Open the inventory: the item is named **Spell Book** and shows a purple cover.

## Step 3: first person, book held (main hand)

Hold the Spell Book in the main hand, no screen open, F1 off, look at a plain wall.

- [ ] The book floats **in front of your chest**: below the eye line, slightly to the right of centre.
- [ ] It is **tilted toward you** (top edge leans toward you, roughly 15 degrees).
- [ ] It **bobs** slowly up and down (small motion, about one cycle every 2.5 s).
- [ ] It is **bright** (full brightness, reads as glowing). Colour is the default purple. Page colours come in S03b.
- [ ] **Your hand is empty-looking**: the book is not drawn in the hand. Your arm is still visible.
- [ ] The book moves with the camera when you turn your head (it is attached to the view, not the world).
- [ ] Hold a sword or a torch in the **off hand** with the book in the main hand: the other item still draws normally.
- [ ] Swing your arm (left click on a block): the normal arm swing still plays.
- [ ] Drop the book (Q): the floating book disappears.

Record: colour, size, position (left/right, up/down), tilt direction, bob visible or not, anything odd.

## Step 4: tuning panel (dev build only)

1. Type `/mage book tune`. The **Spell Book tuning** panel opens.
2. Each line shows its value on screen, for example `Forward = 0.550`. Values you changed show in gold.
3. Click `+` and `-` on a line. The book moves at once. The panel covers the middle of the screen, so press **Done** to see the book clearly.
4. Try: Forward, Right, Down, Hover height, Tilt, Bob amplitude, Bob period, Scale.
5. Click **Reset to config** to drop your changes.
6. Close with **Done**.

Send the numbers you like (every line's value on screen) to the developer. Values are for this session only and are
not saved. Config values live in `config/mage_arena.json` under `fx.book`.

## Step 5: third person (F5), known gap

- [ ] Press F5 once (back view). **Expected in this build:** the book is **not** floating yet. It appears as an
      ordinary held item in your main hand, drawn by the normal held-item model.
- [ ] Note what you see. The floating third-person book (beside the player, entity-style) is not in S03a.
- [ ] Press F5 again to return to first person.

## Step 6: voice still works with the book

Voice casting needs the mic and consent, as in S02. The listening rule changed from "no screen open" to
"Spell Book held in a hand, and no screen open".

- [ ] With the Spell Book in a hand and no screen open, say "magic missile" (with `/mage learn magic_missile`
      first). The cast works as in S02.
- [ ] Open chat (T) or the inventory (E): voice stops listening, as before.
- [ ] Put the Spell Book away (drop it or switch hands): voice stops listening. This is the new rule. Report it if
      you expected voice to work without the book.
- [ ] `/mage voice` still opens the voice options screen.

## Step 7: general

- [ ] The game runs for 10 minutes with the book in hand. Note any crash, freeze or log error (`logs/latest.log`).
- [ ] Note the FPS with the book shown and not shown (F3 shows FPS).
- [ ] Turn on `reduceMotion` in the config if you use it: the book has no shake in S03a, so nothing should change.

## Not in S03a (do not report as bugs)

- Third-person floating book (Step 5 above).
- Cast animation, page flip, charge, release, camera kick (S03b).
- Per-spell palette, FX framework, `/mage fx`, Magic Missile's final look (S03b).
- Page colour, cooldown dimming, fizzle puff (S03b).

## Round 10 checks (not yet run in game)
- [ ] Book stays in place when turning left/right (yaw only). Expected: no drift on screen.
- [ ] Looking up/down: with PITCH_FOLLOW 0 the book should not move with pitch (report what it does).
- [ ] HAND_ROT X/Y/Z change the hand angle in the order: tilt, X, Y, Z.
- [ ] Hide hand and reset hand buttons on the toggles page.
- [ ] Holding the Spell Book (either hand) and left-clicking a block: no break, no crack, no swing.
- [ ] Right click use and attacking mobs still work with the book.
- [ ] Copy values includes HAND_ROT and YAW/PITCH_FOLLOW.
