# S13 — Compasses, loot and unlocks manual checklist

1. Install the jar from `deliveries/S13/INSTALL.md` (no Gradle).
2. Start a fresh Minecraft 26.4.1 Fabric world with cheats enabled. Confirm the title screen and `/mage reload` work.
3. Use `/mage give flag_compass` and `/mage give nether_flag_compass`. Confirm both items appear in the inventory/catalogue with their names and hints.
4. Hold the Flag Compass near Flag 1. Confirm the needle tracks the site. Capture Flag 1 and confirm it moves to Flag 2 without giving a second player's target.
5. Capture Flags 1–3 and remain in the Overworld. Confirm the compass spins and shows “The next flag lies beyond the portal” for Flag 4.
6. Enter the Nether with the Nether Flag Compass. Confirm it targets Flag 4, not Flag 3 when the optional two-Nether-flag layout is enabled. Confirm it spins with the Nether-only hint in the Overworld.
7. Complete a flag dungeon and claim its chest once. Confirm the next-flag compass, one guaranteed Mana Dust plus the configured bonus Mana Dust, Magic Ore, 1–2 Torn Pages, the listed relic and Spell Orb/page reward. Confirm a second claim by the same player is rejected and another player can claim independently.
8. Confirm Flag 3 also gives the Nether Flag Compass; Flag 5 also gives a Flag Compass, which spins with the all-captured hint after completion. DOOM remains a rare final-flag page.
9. Open 200 eligible vanilla chests in a test world (or use the CI loot sample) and record the observed Flag Compass and Nether Compass counts. Check that the rates are plausible and not duplicated.
10. Cast Fire Ball 10 times and confirm the hidden Apprentice reward grants a Magic Missile Spell Orb. Blow up a Creeper with Fire Ball and confirm First Boom grants Mana Dust.
11. Check the reusable unlock tables in a datapack/structure test for Spore Warren, Storm Citadel, Obsidian Fortress vault, Arcane Library, and Shadow Wizard drops. Page spells must be Torn Pages, never Spell Orbs.
12. Confirm the data-only replacement-compass trade costs 30 emeralds; the Gnome Peddler entity and its trade-list integration remain S14 work.

## Verification notes

- Automated coverage: S13 GameTests and the S13 CI batch; the 200-chest sample uses the actual injected vanilla loot table, and the unlock sweep loads/generates all 15 unlock tables with valid chest, advancement, and entity contexts.
- Client needle animation and the manual survival playthrough still require a real client/runtime check. Do not treat compilation alone as visual verification.
