# INSTALL.md — Mage Arena S11 Feedback Fix Pass (fruits/crops identity, eating animation, recipe book, creative tab + catalogue, soup VFX, mini-wiki tooltips, magic ore density)

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` or newer
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Which jar
Install **exactly one** jar. All variants share the same mod id and version, so two of them in `mods/` crash on start.

| Your computer | Jar |
|---|---|
| Any Windows, Linux or Mac (Intel/AMD or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` |
| Windows, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-win-x64.jar` |
| Linux, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` |
| Mac (Intel or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-macos.jar` |
| Windows or Linux on an ARM processor | `mage_arena-0.1.0-dev.2+mc26.4.1-arm-extra.jar` |

## Where to get the jar
This build was produced by GitHub Actions; the jars are attached to that workflow run as artifacts
(the sandbox that made the changes cannot download large files itself, so the jar is not in this folder).

## In-game changes this pass
Work through `S11-FEEDBACK-FIX.md` in this folder. Headline items:

- **7 fruits + crops:** distinct animated sprites/strips (all respect `accessibility.reduceMotion`).
- **Eating:** real ~1.6 s eat animation (`items.fruits.eatConsumeSeconds`); consume/upgrade only on completion; cancel = zero loss; Shift still plants.
- **Recipe Book:** 21 unlock advancements added (soups, bowl, tools, materials). Excalibur intentionally has no unlock (deferred to S21).
- **Creative tab + catalogue:** "Mage Arena" creative tab; Survival inventory "Mage Items" browse-only catalogue screen.
- **Soup VFX:** Rock Soup ×2/×3 violet Fire Ball (orb/ring/traces/impact) + violet Dark Blast beam (visual-only); Frog Soup tongue turns green; Log/Crystal/Mushroom auras (Rock has none by design).
- **Tooltips:** mini-wiki line on every mage_arena item, Shift expands; numbers follow live config.
- **Magic Ore:** count 14 (≈50% of vanilla coal peak density, between iron and coal), Y −64…0.

## Not runtime-tested
CI compiled the mod (common + client), ran the JUnit suite (incl. new `SoupVisualTierTest` + `MagicOreGenerationTest`), ran every GameTest batch (S00–S11, incl. new eat-atomicity and tooltip/recipe coverage tests), and packaged/verified all five variant jars — GitHub run `52718487367` on commit `4492279` (the S08 wisp tick-0 flake needed one `gh run rerun --failed`; green on rerun). Nobody has run this build in a real client yet, so look at these first:

- **Fruit/crop animation strips** in hand, inventory, and planted (frame timing/pivots).
- **Eat animation** feel (1.6 s), cancel paths (item switch, inventory, damage), exact 3/6 cross-stack consumption.
- **Creative tab** layout and the **Survival catalogue** screen (search/scroll/hover tooltip); keyboard page navigation is omitted by design (wheel + scrollbar only).
- **Soup visuals:** violet Fire Ball at Rock ×2/×3 (orb/ring models + particles + impact), Dark Blast violet boost, green Frog Soup tongue, Log/Crystal/Mushroom auras incl. expiry/death/respawn cleanup and other players' views.
- **Magic Ore** density while mining deepslate at Y −20…−60 in fresh chunks.
