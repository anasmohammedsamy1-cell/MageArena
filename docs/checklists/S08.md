# S08 Manual Playtest Checklist — Thunderbolt, Dark Blast, Wisp, Rock + Scrolls & Binding Service

> **Step 1:** Install the S08 jar from the GitHub Actions delivery artifacts (remove any old Mage Arena jars from `mods/`). OP commands require cheats enabled in the test world. Do **not** repeat S01–S07 checks — S07 is already FINAL and human-accepted.

---

## Setup
- Create a fresh Creative/Survival test world with cheats ON.
- Give yourself a Spell Book: `/mage book`.
- Learn the 4 spells at any level for direct testing:
  - `/mage learn thunderbolt` (and `/mage level thunderbolt 2` / `3`)
  - `/mage learn dark_blast` (and `/mage level dark_blast 2` / `3`)
  - `/mage learn wisp` (and `/mage level wisp 2` / `3`)
  - `/mage learn rock` (and `/mage level rock 2` / `3`)
- Give yourself Torn Pages:
  - `/give @s mage_arena:torn_page_thunderbolt 8`
  - `/give @s mage_arena:torn_page_dark_blast 8`
  - `/give @s mage_arena:torn_page_wisp 8`
  - `/give @s mage_arena:torn_page_rock 8`

---

## A. Thunderbolt
- [ ] **Open-sky strike:** Aim at open ground / mob and cast `thunderbolt` (or voice `"thunderbolt"` / `"thunder"`). Confirm a real Minecraft lightning bolt strikes, thunder plays, electric cyan/white column FX appear, and a brief screen shake occurs.
- [ ] **Damage:** Hit a full-HP, **unarmoured** Zombie (20 HP) at Level I — it must die in one strike (~20 HP `magic_lightning`, no double vanilla lightning damage). A zombie that spawned with armour may survive with a sliver of health; that is correct.
- [ ] **Vanilla conversions:**
  - [ ] Strike a **Creeper** once — becomes a **Charged Creeper** and survives its first charging strike.
  - [ ] Strike a **Villager** — converts into a **Witch**.
  - [ ] Strike a **Pig** — converts into a **Zombified Piglin**.
- [ ] **Roof blocking:** Stand outside and aim at a spot under a solid stone roof. Confirm cast is rejected with `"Thunderbolt needs open sky above the target."` and does NOT spend mana/cooldown (or consume a scroll page).
- [ ] **Freeze thaw:** Freeze a mob, then strike it with Thunderbolt. Confirm ice cage/frost melts immediately.
- [ ] **Multi-strike:** Cast at Level II (2 strikes) and Level III (3 strikes). Confirm staggered bolts fan out around the target.
- [ ] **PvP:** With `/gamerule pvp false`, verify another player is not damaged.

## B. Dark Blast
- [ ] **Piercing beam:** Line up 2–3 Zombies in front of you and cast `dark_blast`. Confirm an instant dark-violet/obsidian beam shoots straight from the floating Spell Book, pierces all lined-up mobs once each (~30 HP at Level I), and plays deep Warden/boom audio.
- [ ] **Caster recoil:** Confirm casting knocks you backward safely.
- [ ] **Weak block piercing:** With `mobGriefing true`, fire through glass / dirt / planks. Confirm weak blocks break along the beam.
- [ ] **Hard block stopping:** Fire at **obsidian**, **crying obsidian**, and **bedrock**. Confirm those blocks are NEVER broken and the beam stops at them.
- [ ] **`mobGriefing false`:** Set `/gamerule mobGriefing false` and fire through glass. Confirm glass stays intact while mobs behind it still take damage.
- [ ] **Thickness scaling:** Compare Level I vs II vs III beams visually — beam widens noticeably at II and III.

## C. Wisp
- [ ] **Seeking & Glowing:** Cast `wisp` near a hostile mob behind cover or off to the side. Confirm a slow warm golden flame drifts toward the nearest valid living target, deals **zero damage**, and applies **Glowing for 30 s** on arrival.
- [ ] **Multi-target:** Spawn 2–3 mobs and cast at Level II (2 wisps) and Level III (3 wisps). Confirm wisps prefer distinct targets.
- [ ] **Retargeting:** Kill the initial target mid-flight — confirm the wisp acquires another valid target nearby.
- [ ] **No self-target:** Cast with no mobs nearby — confirm the wisp never applies Glowing to you.

## D. Rock
- [ ] **Climbable pillar:** Cast `rock` on open ground. Confirm a **3×3×6 stone pillar** erupts with stone dust/shake/SFX and **climbable ladders on all 4 cardinal faces**. Climb up a ladder to confirm vanilla climbing works cleanly.
- [ ] **Entity lifting:** Cast beneath/around a mob — confirm the mob is lifted cleanly onto the top without suffocating inside stone.
- [ ] **Duration & restoration:** Wait **25 seconds** — confirm the entire pillar (stone + ladders) disappears cleanly and restores prior blocks.
- [ ] **Hit to shatter:** Cast a new pillar and punch/hit its stone blocks repeatedly (works even while holding the Spell Book). Confirm it shatters early with stone-break FX/SFX and restores blocks immediately.
- [ ] **Multi-pillar:** Cast at Level II (2 pillars) and Level III (3 pillars). Confirm pillars fan out side-by-side.
- [ ] **`mobGriefing false`:** Confirm Rock cannot place temporary pillars when `mobGriefing` is disabled.

## E. Torn Pages & Scroll Slot
- [ ] **Distinct icons & names:** Check all 4 items in inventory — crisp distinct icons (`thunderbolt` cyan bolt, `dark_blast` violet beam, `wisp` golden flame, `rock` stone pillar + ladder) and clean English names.
- [ ] **Load & lore:** Hold Spell Book in one hand and right-click with a Torn Page (while unlearned or learned). Confirm 1 page loads into the scroll slot and the Spell Book tooltip updates to `Scroll slot: <Spell>`.
- [ ] **Eject:** Shift + right-click the Spell Book. Confirm the loaded page returns to your inventory and tooltip reads `Scroll slot: Empty`.
- [ ] **Zero-mana Level I scroll cast:** Use a test account/command where you have **NOT** learned `rock` (or `thunderbolt`/`dark_blast`/`wisp`), set mana to `0` (`/mage mana set 0`), load 1 Torn Page, and cast via voice (or dev `/mage cast`). Confirm it casts at **Level I**, consumes **0 mana**, and consumes **exactly 1 page**.
- [ ] **Failed scroll cast:** Load a `thunderbolt` page and cast under a solid roof. Confirm cast fails and the page is **NOT consumed**.
- [ ] **Opposite hand:** Hold Spell Book in main hand and a Torn Page in off-hand (slot empty) and cast. Confirm single-use cast works identically.

## F. Voice
- [ ] Confirm `"thunderbolt"` AND `"thunder"` both trigger Thunderbolt.
- [ ] Confirm `"dark blast"`, `"wisp"`, and `"rock"` trigger cleanly with no regression on `"fire ball"` or other S01–S07 phrases.
- [ ] Check `reduceMotion = true` in `config/mage_arena.json` — confirms all 4 spells remain clearly visible with reduced density and zero screen shake.

## G. Deferred (Not Expected in S08)
- **Binding Table block/GUI:** arrives in **S12** (S08 ships the server-side `BindingService` API only).
- **Mana Dust & Arcane Core items:** arrive in **S11** (until then, Level II/III binding upgrades cleanly return `RESOURCES_UNAVAILABLE` rather than becoming free).
