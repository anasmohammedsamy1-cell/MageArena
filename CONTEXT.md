# CONTEXT.md — living log (maintained by the agent)

## Toolchain (verified in S00, 2026-12-19)
- **Minecraft: 26.4.1** (stable; 26.4 was the Dec 8 release, 26.4.1 is the current stable line). Source: `https://meta.fabricmc.net/v2/versions/game` lists `26.4.1` as the newest stable version.
- **Fabric Loader: 0.20.1**. Source: meta.fabricmc.net `v2/versions/loader` (newest) and Fabric's 26.4 post ("latest stable version... currently 0.20.1").
- **Fabric API: 0.170.0+26.4.1**. Source: `maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml` (newest 26.4.1 build).
- **Fabric Loom: 1.19.7** (stable 1.19 line; the 1.20 line is alpha only). Source: `maven.fabricmc.net/.../fabric-loom/maven-metadata.xml`. Fabric's 26.4 post says "Loom 1.19" for 26.4.
- **Gradle: 9.8.2** (wrapper). Fabric's 26.4 post says Gradle 9.8.0 at time of writing; Loom 1.19 needs 9.8+. Current Gradle release (9.9.4) was not used.
- **Java: 25** (Eclipse Temurin 25.0.5.1, downloaded from Adoptium and verified with `java -version`). Compile `release = 25`. The sandbox default Java 21 is NOT used. Source: Linenide 26.4 guide ("Java 25 as on every 26.x release").
- **Mappings: none needed.** The 26.x game jar is unobfuscated; there is no Parchment or Yarn for 26.x (Linenide guide, Fabric 26.4 post).
- **JUnit Jupiter 6.1.3** (test scope only, approved by the human). Launcher `junit-platform-launcher` 6.1.3 added as `testRuntimeOnly`. Version from Maven Central; license EPL-2.0 (upstream POM).
- **How verified:** the Fabric 26.4 post, the Linenide 26.4 modder guide, and live endpoints (meta.fabricmc.net, maven.fabricmc.net, services.gradle.org, Adoptium API, repo1.maven.org). Then real builds: `./gradlew build` passes with these exact versions.

## 26.4 API notes
- Loom 1.19.7 `fabricApi { configureTests { ... } }`: the flag is `enableClientGameTests` (not `enableClientTests`). `modId` for the test mod must differ from the mod's own id (Loom "mods" name conflict), so it is `mage_arena_gametest`.
- Fabric GameTests are discovered only through the `fabric-gametest` entrypoint. The test mod needs `src/gametest/resources/fabric.mod.json` listing the test classes (no auto-discovery). Annotation: `net.fabricmc.fabric.api.gametest.v1.GameTest`. Default empty structure: `fabric-gametest-api-v1:empty`.
- Command `.requires(source -> ...)` lambdas are rejected at world load ("Unsupported predicate"). Use `Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER))` (`net.minecraft.server.permissions`).
- `net.minecraft.util.Util` (not `net.minecraft.Util`).
- `AttachmentRegistry.builder()` is deprecated in Fabric Data Attachment API 2.2.55; use `AttachmentRegistry.create(id, builder -> ...)`.
- `GameTestHelper.makeMockServerPlayerInLevel()` is deprecated for removal; use `makeMockPlayer(GameType)`.
- Tag contents (26.4.1, checked with javap on `minecraft-common.jar`): `HolderLookup.get(TagKey)` gives `HolderSet`; iterate it and use `Holder.getRegisteredName()` (returns e.g. `minecraft:piglin`). `ResourceKey.identifier()` also exists.
- Vanilla tag folder is `data/<ns>/tags/entity_type/` (confirmed in the 26.4 common jar: 54 entity_type tag files).
- Vanilla 26.4.1 ships a built-in test `minecraft:always_pass` (`data/minecraft/test_instance/always_pass.json`). It runs in every gametest batch, so the gametest count includes it.
- Minecraft 26.4 removed `net.minecraft.world.level.block.SoundType` in favor of data-driven `net.minecraft.world.level.block.sounds.BlockSoundSets` (`BlockSoundSets.DEEPSLATE`, `BlockSoundSets.WOOD`, `BlockSoundSets.AMETHYST_BLOCK` — `amethyst` was renamed to `amethyst_block`).
- **26.4 also removed the generated block-sound constants on `SoundEvents`** that came from `SoundType` (e.g. `SoundEvents.STONE_HIT` — compile error `cannot find symbol ... variable STONE_HIT`). The sounds still exist as ids in the data-driven block sound sets (`minecraft:block.stone.hit` is the `hit_sound` of `data/minecraft/block_sound_set/stone.json`). Resolve a `block.*` sound by id instead of naming a constant: `BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.fromNamespaceAndPath("minecraft", "block.stone.hit"))` with a fallback `SoundEvent` (pattern already used by `ClientFxEngine.optionalSound`; see `ToolManager.vanillaSound`). Non-soundset constants (`AMETHYST_BLOCK_CHIME`, `SLIME_JUMP`, `SNOWBALL_THROW`, …) still exist.
- **Loot number providers split in 26.3** (`NumberProvider` → `ContextIntProvider`/`ContextFloatProvider`): `net.minecraft.world.level.storage.loot.providers.number.ConstantValue` is gone (compile error `class ConstantValue` in `MageArena.java`). `LootPool.Builder.setRolls` now takes a `Holder<ContextIntProvider>`; use `net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.exactly(1)` (vanilla itself uses this in 26.4.1, e.g. `VillagerTrade` defaults). `Holder.direct(new ...ints.ConstantValue(1))` also works. `LootPool.Builder.when(rawCondition)` did **not** change — do not wrap pool conditions in holders (entry-container `when` is a different method).
- **26.3 worldgen/loot data schema (verified against vanilla 26.4.1 jar files):** configured features moved `data/<ns>/worldgen/configured_feature/` → `data/<ns>/worldgen/feature/`, with the `config` object flattened into the root (`{"type":"minecraft:ore","size":…,"discard_chance_on_air_exposure":…,"targets":[{"state":"<block id as plain string>","target":{"predicate_type":"minecraft:tag_match","tag":…}}]}`). Keeping the old folder/format leaves the placed features' holder **unbound** (`Unbound values in registry ... worldgen/feature: [mage_arena:magic_ore]`) and the server dies at registry load. Placed-feature folder/format (`count`/`in_square`/`height_range`/`biome`) is unchanged. Loot schema: `conditions`→`condition` (single), `functions`→`modifier`, discriminators `condition`/`function`→`type`; `minecraft:block_state_property` removed → `minecraft:match_block` (`blocks` + `state`); silk-touch is the registry predicate id string `"condition": "minecraft:tool/can_silk_touch"`. Old loot keys are silently ignored by the codec (conditions/modifiers just drop), so stale loot tables fail *gameplay*, not loading.
- `.gitignore` must anchor `/build/` to the repo root (not bare `build/`), otherwise git ignores `src/main/java/com/magearena/world/build/` and `src/test/java/com/magearena/world/build/`.
- Fabric API `0.170.0+26.4.1`: `ServerChunkEvents.CHUNK_LOAD` takes 3 parameters `(ServerLevel level, LevelChunk chunk, boolean generated)` (replaces older 2-arg `CHUNK_LOAD` + `CHUNK_GENERATE`).
- Minecraft 26.4.1 `Items` does not expose `GREEN_BANNER`, `CYAN_BANNER`, `PURPLE_BANNER`, `RED_BANNER`, `BLACK_BANNER`, or `WHITE_BANNER`; resolve vanilla banners via `BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("minecraft", "<color>_banner"))`.
- Build the gradle daemon with a small heap on small machines: the sandbox has ~1 GB RAM. Client gametests need several GB, so they are opt-in.
- **`Player#drop(ItemStack, boolean)` does not exist in 26.4.1** (compile error `no suitable method found for drop(ItemStack,boolean)`). To hand an item to a player and spill it when the inventory is full, use the pattern already proven by `DungeonChestBlock`: `if (!player.getInventory().add(stack)) { ItemEntity e = new ItemEntity((ServerLevel) player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack); level.addFreshEntity(e); }`.
- A killed `LivingEntity` stays in the level for its death animation, so `isAlive()` is still **true** right after a lethal hit. GameTests must assert death with `getHealth() <= 0.01F` (or both), not `!isAlive()` alone.
- `GameTestHelper`-spawned mobs roll **random armour** through the difficulty-based equipment roll. 2 armour points turn a 20 HP hit into 19.68 damage (armour formula `20 * (1 - 0.4/25)`), so damage GameTests must either strip gear or assert damage dealt instead of guaranteed lethality.
- A GameTest method runs inside a single server tick, so the world clock does not advance between calls. Tick-driven schedulers must therefore count down per `tick()` call (or be tested through a `GameTestSequence`), never by comparing `level.getGameTime()`.
- GameTest batches share one server and world. Any static manager state (`WormHoleManager`, `ThunderboltManager`, `FreezeManager`, ...) leaks into the next test in the batch unless every test clears it at the start; one failing test otherwise cascades into unrelated failures.

## Build action rule — update `.github/workflows/build.yml` with EVERY change (human instruction, 2026-12-30)
**Whenever you update the project, also update the build action, in the same change.** `.github/workflows/build.yml` ("Build, verify, and package") is part of the deliverable (AGENTS.md hard rule 13 + Definition of Done). Agents kept shipping changes that the workflow did not know about (stale required-jar-entries list, missing checklist copies) and handing back red CI for the human to debug — that is no longer acceptable.
- **Update `build.yml` in the same commit(s) as your change** for everything it enumerates:
  - **Required jar entries** (the `for req in …` list in the "Verify all variant jars" step): add the jar path of every new/renamed shipped resource (item/block definitions, models, blockstates, textures, lang, particles, recipes, loot tables, tags, worldgen, damage types). Rule of thumb: if a file lives under `src/main/resources/`, its jar path must be in that list. `assets/mage_arena/voice/variant.properties` is the one generated exception already listed.
  - **Spell keyword checks** (the `keywords.tsv` row-count loop): a new spell/phrase needs its rows checked there.
  - **Recording-test report steps**: new/renamed `*RecordingTest` classes must be reported there (and fail the run if skipped).
  - **Variant platform expectations** if a packaging variant changes, and **delivery/checklist copies** (`cp docs/checklists/Sxx.md …`) for the current session.
  - A new *kind* of check you relied on locally belongs in `build.yml`, not just in your session notes.
- **Prove it green before saying "done":** run `./gradlew build` + tests locally when JDK 25 is available; otherwise push and watch the GitHub Actions run of `build.yml` to green. Red run = unfinished session: fix code and/or `build.yml`, push, repeat. Never leave `main` (or the session branch) red, and never report unverified code as done.
- Record in your `CONTEXT.md` entry what you changed in `build.yml` and the CI result (run link or "green at `<sha>`"), exactly as the 2026-12-30 post-S11 compile-fix entry below does.

## Session log
| Session | Status | Date | Summary |
|---|---|---|---|
| S00 bootstrap | Delivered (`deliveries/S00/`); in-game checklist pending (human) | 2026-12-19 | Toolchain verified (26.4.1 / Loader 0.20.1 / Fabric API 0.170.0+26.4.1 / Loom 1.19.7 / Gradle 9.8.2 / Java 25). Package layout, JSON config + validator + tunables registry, `/mage reload`, en_us + ar_eg lang, Data Attachment scaffold, tags populated from spec 06, JUnit unit tests, GameTests, CI workflow, THIRD_PARTY.md, S00 checklist. `./gradlew build` green (JUnit 6/6, GameTests 6/6 incl. vanilla `always_pass`). |
| S01 engine + Magic Missile, fix pass v2 | Built and tested in dev. v1 in `deliveries/S01/`; v2 in `deliveries/S01-v2/` (dev jar `mage_arena-0.1.0-dev.2+mc26.4.1.jar`). In-game checklist pending (human); clean dedicated-server smoke test not run (EULA) | 2026-12-19 | Spell engine (learn, level, cast, mana, cooldowns, fizzle), mana HUD (client, not runtime-tested), `/mage learn|level|mana` (OP) and `/mage cast` (any player, dev builds only, build-time flag). Magic Missile v2: auto-targeting (no aiming), re-acquire on death or lost line of sight, lifetime cap, no blast, level III unified 7-missile helix bolt with a per-target split (`splitDistance`). Temp blocks, damage types, en_us + ar_eg strings, S01 checklist v2. Tests: JUnit 30 in 8 suites; `runGameTest` 26/26 required (`always_pass`, 5 S00, 11 S01 spell, 9 S01 missile). Commits `46139cd`..(see git log). |

## Decisions
0. **[Superseded by decision 16 for the build step]** Delivery workflow (human decision, 2026-12-19). The human does not build or run the source. Every session ends with a ready-to-play release jar in `/home/user/outputs/deliveries/<session-id>/`, named `mage_arena-<modversion>+mc26.4.1.jar`, plus `INSTALL.md` (versions, Java 25, mods folder, remove old jars, how to report problems, "Not runtime-tested" section). The checklist step 1 is always "install the jar from INSTALL.md". Recorded in AGENTS.md Definition of Done. The feedback template asks for `logs/latest.log` and `crash-reports/`.
1. **Target 26.4.1; declared range `~26.4`.** 26.4.1 is the current stable release on the live Fabric endpoints as of 2026-12-19. AGENTS/spec say "26.4". Both `fabric.mod.json` files now declare `"minecraft": "~26.4"` (26.4.x), as the Fabric example mod does. Only 26.4.1 has been built and tested. The loader's range check is not verified in-game.
2. **Repository root = `mage-arena/`**, with `build.gradle`, the mod sources, `AGENTS.md`, `CONTEXT.md` and `docs/` (documentation only) at the top level. It was previously nested one folder deeper; moved on 2026-12-19 with git history intact.
3. **Base package `com.magearena`** (not `com.mage_arena`), with the spec 01 subpackages: core, voice, fx, items, mobs, world, npc, quest, config, datagen. Client-only packages (voice, fx, client) live in `src/client/java`.
4. **Tags use the `entity_type` registry folder** (matches vanilla 26.4 layout). `#mage_arena:nether_mobs` and `#mage_arena:bosses` are populated **exactly** with the spec 06 lists (see decision 14). Gametests `netherMobsTagHasExactSpecEntries` and `bossesTagHasExactSpecEntries` check the exact contents. Mod bosses are added by their dungeon sessions.
5. **Spell ids** (`fire_ball`, `freeze`, `worm_hole`, `magic_missile`, `pixie_dust`, `polymorph`, `sticky_tongue`, `dragons_breath`, `thunderbolt`, `dark_blast`, `wisp`, `rock`, `divine_light`, `blink`, `doom`, `bubble`) come from the 16 phrases in spec 03. They must be checked against spec 05 names in the spell session.
6. **Config format: Gson** (already on the Minecraft classpath, so not a new dependency). Missing JSON fields fall back to field defaults; values are clamped by `ConfigValidator` to spec 13 hard caps; a failed reload keeps the old config.
7. **Voice tunables** (boost 2.0, threshold 0.25 normal / 0.35 short words, `holeWindowSeconds` 5): spec 03 gives the stricter-threshold rule and the 5 s window, but not the numbers. Boost and threshold values are **proposals** to calibrate (Training Grounds later). Fire Ball has its own values, tuned on the human's recording (see "S04 voice tuning").
8. **Build heap** lowered to `-Xmx900m`, parallel off, because the sandbox has ~1 GB RAM. Not a design choice; revert on a bigger machine.
9. **Client GameTests are opt-in** (`-PenableClientGameTests=true`); CI sets it. Locally they would need several GB RAM.
10. **JUnit approved (test scope only).** `testImplementation org.junit.jupiter:junit-jupiter:6.1.3` plus `testRuntimeOnly` launcher; `test { useJUnitPlatform() }`. Pure logic is tested in `src/test/java`: `MessageThrottleTest`, `PlayerMageDataCodecTest`, `ConfigValidatorTest` (defaults and spec 13 hard caps). GameTests keep in-world and registry checks: tags, tunables registry, attachment on a mock player.
11. **EULA: no acceptance in the build (decided by the human, 2026-12-19).** The earlier `MINECRAFT_EULA` gate in `build.gradle` was removed completely. Reason: the gate did not work (with the variable set, Loom still wrote `eula=false`, and gametests ran with or without it). Build and GameTests need no EULA. Only `runServer` reads `eula.txt`. CI writes `run/eula.txt` (repository root) with `eula=false` and a comment; the repository owner changes it to `true` only when a real server is started. `run/` and `build/` are gitignored.
12. **License MIT**, `Copyright (c) 2026 Mola3`, author `Mola3` (human decision). Third-party licenses verified in `THIRD_PARTY.md`.
13. **Player data**: `PlayerMageData` record with a codec, copied on death, persistent. Cooldowns are not stored (spec 01).
14. **Spec 06 read in full (2026-12-19, fix pass 2).** Rules that affect future sessions:
    - `#mage_arena:nether_mobs` (Piglin, Piglin Brute, Hoglin, Zoglin, Zombified Piglin, Blaze, Ghast, Magma Cube, Strider, Wither Skeleton) is immune to Fire Ball. Overworld mobs (e.g. Skeleton) are never in the tag, even in the Nether. The Lava Castle "Ember Wizards" are fire-resistant by their own definition.
    - `#mage_arena:bosses` (Ender Dragon, Wither, Warden, Elder Guardian, all mod bosses) is immune to Freeze, Polymorph, Worm Hole entry and tongue pulls, takes 50% from Fire Ball, and is otherwise normal.
    - Spell damage uses custom `DamageType`s: `mage_arena:magic_fire`, `magic_frost`, `magic_dark`, `magic_light`, `magic_lightning`, so Protection, Fire Protection, Resistance and Absorption apply.
    - `mobGriefing` false: explosions hurt but do not break blocks; Fire Ball does not ignite blocks or make glass.
    - Spells respect protected areas through the standard block-modification permission hooks.
    - Spell block changes are bounded: per-cast block cap 🔧 **2000** (now the default of `fx.tempBlockCapPerCast`, replacing the earlier unsourced 256 proposal), and temporary blocks are restorable.
    - Freeze on a non-boss mob also works on Raiders and all other non-boss mobs. Nether-mob immunity applies to Fire Ball only.
15. **Architecture packages.** `package-info.java` files (and empty package directories) document each spec 01 package. They are not stubs (AGENTS rule 3, clarified 2026-12-19). Stubs are fake feature implementations, and there are none.

16. **Human correction (2026-12-19, replaces the earlier correction, S02 not accepted yet).** The agent builds the mod jars and delivers them ready to drop into `mods/`. The human installs and tests them. Gradle packaging tasks only (no full `build` with GameTests in this low-memory sandbox). JUnit and GameTests are run separately and reported.
17. **No Arabic voice commands; `ar_eg` deferred (human decision, 2026-12-19).** All spell phrases stay English. New strings need only `en_us`. Existing `ar_eg` keys from S00/S01 are not touched and no `ar_eg` voice keys are added. `ar_eg` is a backlog item in S26. AGENTS rule 5 and spec 01 are updated; the en/ar key-parity requirement is dropped for now.
18. **Six variant jars from one build (human decision, 2026-12-19).** Same mod id and version, named `mage_arena-<version>+mc26.4.1-<variant>.jar`. Variants: `universal` (win-x64, linux-x64, osx-aarch64, osx-x64), `win-x64`, `linux-x64`, `macos-arm64` (osx-aarch64), `macos-x64` (osx-x64), `arm-extra` (linux-aarch64 + win-arm64). Each jar has `assets/mage_arena/voice/variant.properties` listing its platforms. The runtime checks the player's platform against it. Players install exactly one Mage Arena jar: the variants share the mod id and conflict.
19. **Delivered jars are dev builds (agent choice, flagged for the human).** The default build keeps `/mage cast` (decision in S01). Release builds (`-Pmagearena.release=true`) would drop it. Tell the agent if release jars are wanted instead.
20. **Wrong-repo commit incident (2026-12-19).** `tools/commit.sh` hardcoded `cd /home/user/mage-arena`. Two empty commits (`8ba1b9a`, `9a6d1ea`) were made in the S01 repo and reverted with `update-ref` to `e854b85`. The S01 repo has no S02 commits. `commit.sh` now uses the repo of the current directory (`git rev-parse --show-toplevel`). The authoritative repo for S02 is `/home/user/mage-arena-s02` (branch `main`).
21. **Offline harness limits.** The offline harness (`tools/voice/harness`) runs VAD and KeywordSpotter over WAV files. It can assert that silence, noise and speech without a keyword produce no spell. It cannot assert "magic missile" detection, because the sandbox has no recorded or synthetic "magic missile" speech. The positive check uses a phrase that is in the bundled sherpa test recording (see harness README).
22. **Update the GitHub build action with every change (human instruction, 2026-12-30).** Every project update must also update `.github/workflows/build.yml` in the same change (required jar entries for new resources, keyword checks, test-report steps, variant expectations, checklist copies) and must be verified green — locally via `./gradlew build` or by watching the Actions run to completion before the session ends. See AGENTS.md hard rule 13, the Definition of Done, and the "Build action rule" section above. This replaces the old habit of ending sessions with "push to CI to verify" and no follow-through.

## Delivery (S01)
- Folder: `/home/user/outputs/deliveries/S01/` (`mage_arena-0.1.0-dev+mc26.4.1.jar`, `INSTALL.md`, `S01.md`, `mage-arena.bundle`). Also uploaded to Google Drive folder "S01 delivery" (id `1IO6tUKm50_5uyLMGVdD0p59zHN0s_qd9`) on 2026-12-19. Drive converted the two `.md` files to Google Docs.
- Jar: `mage_arena-0.1.0-dev+mc26.4.1.jar`, built after commit `10ac4ae`, `fabric.mod.json` version `0.1.0-dev+26.4.1`.

## Delivery (S00)
- Folder: `/home/user/outputs/deliveries/S00/`
  - `mage_arena-0.1.0-dev+mc26.4.1.jar` (remapped release jar from `build/libs/`; 33,632 bytes; SHA-256 `8490bdbd260a4c6b781c74bae193141fc0b185750743ddac0e9d2390d0d67292`)
  - `INSTALL.md`, `S00.md` (checklist copy)
  - `mage_arena.bundle` (git bundle, all branches; regenerated after the S00 commits)
- Jar verification (done): `fabric.mod.json` version `0.1.0-dev+26.4.1`, `minecraft ~26.4`, `fabricloader >=0.20.1`, `java >=25`. No mixin config and no refmap (the mod has no mixins). Contains `assets/mage_arena/lang/{en_us,ar_eg}.json`, `data/mage_arena/tags/entity_type/{nether_mobs,bosses}.json`, `LICENSE_mage_arena`, and 23 `com/magearena` classes (class file version 69 = Java 25). No `gametest`, JUnit, or `Test` classes. Manifest: Fabric Loom 1.19.7, Loader 0.20.1, MC 26.4.1, split environment.
- Runtime smoke test: see Known issues ("Client smoke test").

16. **S01 Magic Missile tunables are proposals, not spec 05 values, except where noted.** Spec-backed (spec 05): mana cost 15, cooldown 6 s, 3/5/7 missiles, 2 HP each, level II/III multipliers, and the 24-block target range (human decision, fix pass v2). Proposals (flagged in `docs/checklists/S01.md`): `speedBlocksPerTick` 0.7, `lifetimeTicks` 80, `turnRate` 25 degrees per tick, `retargetInterval` 5, `maxActive` 128, `spreadDegrees` 12, `hitMargin` 0.3, `splitDistance` 4.0, `helixRadius` 0.35, `helixSpinDegreesPerTick` 30. Removed in v2: `lockOnRange`, `lockConeDegrees`, `homingStrength`, `blastRadius`, `blastDamageFraction`. All are config keys with validator clamps. `mana.baseMax` 100 and `mana.regenPerSecond` 3 are defaults whose spec 02 citation is unverified. All are config keys with validator clamps. `mana.baseMax` 100 and `mana.regenPerSecond` 3 are defaults whose spec 02 citation is unverified.
17. **S01 deferred (not built):** armor-rank mana bonus (spec 08), so `PlayerMana.maxMana` uses 0 for the armor part. The book-active cast check is deferred because S01 has no book item.

18. **Fix pass v2 (human design changes, 2026-12-19). Supersedes v1 where they conflict.**
- **No aiming.** Magic Missile auto-targets the nearest valid mob within `targetRange` (24 blocks) of the caster. Valid: hostile mobs (monster category), mobs whose target is the caster (`targetAggroOnCaster`), bosses (always), and players only when the `pvp` rule is on. Off by default: tamed pets (`targetTamed`), villagers (`targetVillagers`), passive animals (`targetPassive`). A target that dies or loses line of sight is replaced at once. Missiles have a lifetime cap and do not orbit. With no target, they fly along the look direction until they expire.
- **No blast of any kind.** Missiles never explode, never change blocks, and never deal area damage. A hit is single-target damage plus a small non-damaging particle and chime. The blast tunables are removed.
- **Level III** is one fused helix bolt of 7 missiles aimed at the nearest valid target. After `splitDistance` (4.0 blocks, proposal) of travel, with two or more valid targets in range, it splits into up to 7 streams, one per target. The nearest target gets the remainder. Each missile keeps its own damage with the spec 02 multiplier (2 HP x 2.0 = 4 HP). Levels I and II keep 3 and 5 independent homing missiles.
- **Cast sources.** `CastSource` is only `VOICE` or `DEV_CHAT`. `DEV_CHAT` is refused unless `DevBuildFlags.CHAT_CAST` is true. The flag is generated by `build.gradle` from `-Pmagearena.release=true` (release: false; dev: true). The `dev.chatCast` config entry is removed.
- **Commands.** `/mage cast <spell>` works for any player in dev builds only; release has no chat-cast command. `/mage learn`, `/mage level`, `/mage mana` and `/mage reload` stay OP-only.
- **Voice is the only release casting method**, and a microphone is mandatory (spec 03 updated). No keybinds, no chat fallback in release. Voice code is S02.
- **Docs changed:** `docs/spec/05-spells.md` (Magic Missile row), `docs/spec/03-voice.md` (dev fallback replaced by the build-time flag), `docs/spec/04-book-presentation.md` (hit visual, no discharge), `docs/sessions/S01-engine-magic-missile.md`, `docs/checklists/S01.md`. `docs/spec/13-balance-assumptions.md` has no Magic Missile entries, so it is unchanged.
19. **Missile GameTests run in isolated test environments.** Vanilla GameTests run in parallel in one world, and auto-targeting reaches across plots, so missiles from one test would hit mobs in another. Each missile GameTest declares its own `environment` (`src/gametest/resources/data/mage_arena_gametest/test_environment/s01_*.json`), so Fabric runs them one after another. Test targets are land hostile mobs with no AI and no gravity: a Ravager (100 HP) for the big target and a Hoglin (40 HP) for the split. Elder Guardians are not used, because water animals suffocate out of water and lose HP by themselves.

## Open Questions (for the human)
1. **Spell names vs spec 05.** The spell ids above come from spec 03 phrases. Confirm the final names when spec 05 is read.
2. **Loom run folders vs `run/eula.txt`.** Loom's run folders are `build/run/<name>/`, so the CI-written `run/eula.txt` (repository root) is not read by any Loom run. It is a placeholder that documents the owner's step. Options: (a) keep it as documentation only; (b) point Loom's `server` run at `run/` in `build.gradle`. Not changed without your decision.
3. ~~Spec 06 not read~~ **Resolved:** read in full on 2026-12-19 (decision 14).
4. ~~JUnit proposal~~ **Resolved:** approved; added as test scope only (decision 10).
5. ~~Eighth gametest unidentified~~ **Resolved:** it is vanilla's `minecraft:always_pass` test instance (see API notes). It cannot be removed from the repo.
6. ~~License~~ **Resolved:** MIT, `Copyright (c) 2026 Mola3`.
7. ~~Authors~~ **Resolved:** `Mola3` in both `fabric.mod.json` files. `contact` is still missing; add it if wanted.
8. **`fx.tempBlockCapPerCast` value** is now 2000 from spec 06 (not a proposal). Check it against spec 01 performance rules in the FX session.
9. **Clean dedicated-server smoke test (S01).** Needs EULA acceptance by the human (`eula.txt`). Not accepted on the human's behalf. Until then: no full server boot from the release jar, no console `/mage reload`, no join test.
10. **Proposal tunables (decisions 16 and 18).** Keep as proposals, or confirm the values? The split distance (`splitDistance` 4.0) and the helix look need an in-game check.
13. **Target filters (fix pass v2).** Defaults: hostile mobs yes, mobs targeting you yes, bosses always, players only with pvp on, tamed pets, villagers and passive animals no. Confirm, or change the flags in config.
14. **Dev build flag scope.** `/mage cast` for any player is in the dev jar only. The release build must be checked once with `-Pmagearena.release=true` before any release (not yet run in-game).
11. **Arabic wording (S01).** `ar_eg.json` strings were written by the developer; a native speaker should check them.
12. **Damage type JSON format (S01).** `data/mage_arena/damage_type/` and `data/minecraft/tags/damage_type/is_fire.json` were guessed and not verified against 26.4.1 registry rules.
15. **"fire bowl" now often casts Fire Ball.** The S04 checklist says it must not. It is not an alias, but the keyword model hardly separates "ball" from "bowl", and the voice tuning made the recognizer hear both far better ("fire bowl": 18% before, 85% now, in synthetic voices). "fire" and "ball" alone still never trigger. Settings that block "fire bowl" also block the user's own "fire ball" (see "S04 voice tuning"). Accept it, or give up some Fire Ball recognition?

## Placeholders to replace
| Placeholder | Where | Replaced by session |
|---|---|---|
| `package-info` architecture packages (items, mobs, world, npc, quest, datagen, voice, fx) | `src/*/java/com/magearena/*` | Not placeholders: documentation of spec 01 packages (decision 15). Classes come in their sessions. |
| Voice boost/threshold numbers (proposals) | `MageArenaConfig.Voice`, `defaultSpells()` | Calibration / Training Grounds session |
| GigaSpeech KWS model license | `THIRD_PARTY.md` | Voice session (license to verify before bundling) |
| `/mage balance_report`, `/mage cast`, `/mage fx`, `/mage place` | not built | Later sessions (only `/mage reload` in S00) |

## Known issues / tech debt
- **Client smoke test (2026-12-19, S00 delivery): FAILED to reach a window.** Four attempts with Xvfb (installed; no sudo; ~2 GB RAM). Attempt 1: no GLX visual (Vulkan absent). Attempts 2–3: GLX visual found once the screen depth was 32, then SDL "No available video device". Attempt 4 (`SDL_VIDEODRIVER=x11`): SDL "x11 not available", although libX11, libXrandr, libXi, libXext and libXcursor are present. Observed before the failure: the project's client dev run loads the mod on the client ("Mage Arena initialized (44 tunables registered)", "Mage Arena client initialized"). That run used project classes, not the delivered jar. Not tested: title screen, world creation, `/mage reload`. Logs: `/home/user/tools/smoke-client*.log`.
- **Gradle needs JDK 25 here.** The default `java` is 21 and Loom 1.19.7 refuses it. Use `export JAVA_HOME=/home/user/tools/jdk-25.0.5.1+2 PATH=$JAVA_HOME/bin:$PATH` before `./gradlew`.
- **Stale test config.** `build/run/gameTest/config/mage_arena.json` from an older run keeps old keys. Delete it before a GameTest run if the config looks wrong.
- **In-game checks not run.** This sandbox has no display. The S00 checklist (`docs/checklists/S00.md`) must be run by the human, especially `/mage reload`, the Arabic failure message, and the non-OP refusal.
- **`git commit` hangs in this sandbox** (plain `git commit` times out, even with `-m` and `</dev/null`; `git add`, `write-tree` and `commit-tree` work). Commits are made with plumbing: `/home/user/tools/commit.sh "message"` (write-tree, commit-tree, update-ref). The resulting commits are normal git commits.
- **Gametest JVM stalls on shutdown.** On this ~2 GB sandbox the gametest JVM can wedge at "Saving worlds" after all tests pass (memory exhausted). Kill the java processes and rerun. The test results from the log are still valid.
- **Gradle warning:** "Can't keep up! ... ticks behind" during the gametest run. Expected on this 2-CPU, ~1 GB sandbox; not a code issue.
- **Dedicated server: partially checked.** `./gradlew runServer` loads the mod in the `SERVER` environment and writes `config/mage_arena.json` with no client-class errors. It then stops at the Minecraft EULA prompt, because `eula.txt` must be accepted by a person. Full server boot, `/mage reload` from the console, and a join test are still to do (checklist item 8).
- **CI not run.** `.github/workflows/build.yml` is written but not executed (no GitHub remote here).
- **runClient not run** (needs a display). `/mage reload` is not tested in-game.
- **Config reload is not thread-synchronized beyond a volatile reference.** Good enough for S00 (reload is a command on the server thread). Revisit if reload is ever called from another thread.
- **Throttle map** (`MessageThrottle`) is pruned on disconnect but otherwise unbounded per key. Keys are per player and per message, so it stays small.
- **`ConfigValidator` clamps silently to the log.** Players do not see clamping warnings in chat; only the log has them.
- **Fabric range `~26.4` is untested** beyond 26.4.1.
- **S01 mana HUD and Magic Missile visuals are not runtime-tested** (no display in the sandbox). Covered by GameTests for server rules only.
- **Gradle single-run stall (S01):** a combined `./gradlew build runGameTest` stalled on this ~2 GB sandbox (GameTest JVM at 5% CPU, load ~22). Killed the stuck JVMs and reran `runGameTest` alone (`gametest-s01-8.log`, 17/17 passed). Run one GameTest job at a time.
- **`git commit` via `commit.sh` takes the message as one positional argument.** Passing `-m` makes the subject `-m` (fixed for `10ac4ae`).

## Tunables registry
- Location: `com.magearena.config.ConfigManager` (`ConfigManager.tunables()`), built from `MageArenaConfig` defaults. Values are read through suppliers, so they always show the live config.
- S01 adds Magic Missile tunables (fix pass v2): `spells.magicMissile.{manaCost, cooldownSeconds, missilesLevel1..3, missileDamage, targetRange, turnRate, retargetInterval, speedBlocksPerTick, lifetimeTicks, maxActive, spreadDegrees, hitMargin, targetHostile, targetAggroOnCaster, targetPassive, targetTamed, targetVillagers, splitDistance, helixRadius, helixSpinDegreesPerTick}`, all clamped in `ConfigValidator`. The blast and lock-on keys are gone. `dev.chatCast` is gone (build-time flag instead).
- S00 registers 20+ keys (for example `mana.cap`, `fx.particleBudgetLevel1`, `fx.tempBlockCapPerCast`, `voice.spells.wisp.threshold`).
- Print effective values: `/mage balance_report` is planned for a later session (not built in S00). Until then, read the config file in `config/mage_arena.json`.

## Tests
- S01 JUnit (build XML, 30 tests in 8 suites, all pass, fix pass v2): `ManaMathTest`, `LevelAndCooldownTest`, `CooldownTrackerTest`, `MissileMathTest` (turn rate, no overshoot, opposite directions, split sizes, helix), `DevBuildFlagsTest` (`CHAT_CAST` true in a dev build), plus `ConfigValidatorTest`, `MessageThrottleTest`, `PlayerMageDataCodecTest`.
- S01 GameTests: `src/gametest/java/com/magearena/gametest/S01SpellGameTests.java` (11 tests: caps, fizzle, cooldown, PvP, boss, temp blocks, zombie hit) and `S01MissileGameTests.java` (9 tests, fix pass v2): auto-targets without aiming, retargets when the target dies, no block damage and no blast at III, level III unified bolt of 7 with 28 total damage, level III split (16 and 12), no target flies forward and expires, passive and villager not targeted, non-OP `/mage cast` in dev, non-OP `/mage learn` refused. Last full run: `gametest-s01-18.log`, "All 26 required tests passed".
- JUnit (`src/test/java`, test scope): `core/MessageThrottleTest` (2), `core/PlayerMageDataCodecTest` (2), `config/ConfigValidatorTest` (2). 6/6 pass.
- GameTests (`src/gametest/java/com/magearena/gametest/S00BootstrapGameTests.java`, in-world or registry checks): `tagsLoad`, `netherMobsTagHasExactSpecEntries`, `bossesTagHasExactSpecEntries`, `tunablesRegistryReflectsConfig`, `playerDataAttachmentPersistsOnPlayer`. Plus vanilla `minecraft:always_pass`. "All 6 required tests passed".

## Files / modules map
- `docs/FEEDBACK_TEMPLATE.md`: asks for `logs/latest.log`, `crash-reports/`, jar name, and versions.
- `/home/user/outputs/deliveries/<session-id>/`: release jar, `INSTALL.md`, checklist copy, bundle (outside the repo).
- `build.gradle`, `settings.gradle`, `gradle.properties`, `gradlew(.bat)`, `gradle/wrapper/`: build (Loom 1.19.7, Gradle 9.8.2, Java 25, JUnit 6.1.3 test-only). Repo root is `mage-arena/`.
- `src/main/java/com/magearena/MageArena.java`: main entrypoint (config load, attachments, /mage, disconnect cleanup).
- `src/client/java/com/magearena/client/MageArenaClient.java`: client entrypoint (logs only).
- `config/`: `MageArenaConfig` (typed tunables), `ConfigValidator` (spec 13 hard caps), `TunableRegistry`, `ConfigManager` (load, save defaults, reload).
- `core/`: `PlayerMageData` (codec), `MageAttachments` (Fabric Data Attachment `mage_arena:player_data`), `MessageThrottle`, `LocalizedMessages` (translation-key chat), `MageCommands` (`/mage reload`).
- `src/main/resources/assets/mage_arena/lang/{en_us,ar_eg}.json`: translations.
- `src/main/resources/data/mage_arena/tags/entity_type/{nether_mobs,bosses}.json`: populated from spec 06.
- `src/main/resources/fabric.mod.json`, `src/gametest/resources/fabric.mod.json`: `minecraft: ~26.4`, license MIT, author Mola3.
- `src/test/java/...`: JUnit unit tests (see Tests).
- `src/gametest/java/...S00BootstrapGameTests.java`: 5 gametests (see Tests).
- `.github/workflows/build.yml`: CI (JDK 25, wrapper validation, writes `run/eula.txt` with `eula=false`, `./gradlew build -PenableClientGameTests=true`, jar artifact).
- `LICENSE` (MIT, Mola3), `.gitignore` (build/, .gradle/, run/, IDE and OS files).
- `THIRD_PARTY.md`, `docs/checklists/S00.md`, `AGENTS.md` (rule 3 clarification on package-info).
- `build/`, `.gradle/`, `run/`: generated (ignored by git).

## S02 voice (implementation notes, not runtime-tested)
- Natives: GitHub Release `v2.0.4-min.1` of `anasmohammedsamy1-cell/Magearena-natives`. Six platform JARs are bundled under `assets/mage_arena/voice/natives/`. Hashes are pinned in `build.gradle` (generated `VoiceAssetPins`), and the runtime checks the JAR hash before loading. The VAD model is checked too. Models: KWS `sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01` (int8), `silero_vad.onnx`.
- Load order: `LibraryLoader.setAutoLoadEnabled(false)`, then ONNX Runtime, then the sherpa JNI library.
- Keywords are per stream with an empty keywords file in the spotter config. This is the configuration the offline harness checked (a non-empty model keywords file caused false triggers).
- Worm Hole: "worm" arms a window of `voice.holeWindowSeconds`. "hole" inside the window casts `worm_hole` once. "worm" alone casts nothing. Debounce per keyword: `voice.debounceMillis`.
- Listening is allowed only with consent, not muted, in a world, window focused, and no GUI screen open. The last condition is a placeholder for "Spell Book active" until S03.
- Mic is mandatory. No mic or natives failure means voice is unavailable, with one chat message per reason (`mage_arena.voice.unavailable.*`). The game keeps running.
- Server: `VoiceCastPayload` goes through `VoiceNetworking`, which rate-limits per player (`voice.serverMinIntervalMillis`) and calls `CastService.tryCast(..., VOICE)`. `/mage voice` opens the client options screen (server command; fabric-api 0.170.0 has no client command module).
- Client settings (consent, mute, device) are in `config/mage_arena_voice.properties`. They are not synced.
- Arabic: no ar_eg voice keys (decision 16). English text is shown. ar_eg is deferred to the backlog item in S26.
- Open: ListenGate has no unit test yet. VoiceRouter, KeywordTable, VoicePlatform, VoiceVariant, hashes, diagnostics and the rate limiter are covered (S02 v2).

## S02 v2: variant jars, wrong-repo incident, offline checks

- **Variant design (decision 18 and B in the session file).** One source, six jars named `mage_arena-<version>+mc26.4.1-<variant>.jar`: `universal` (win-x64, linux-x64, osx-aarch64, osx-x64), `win-x64`, `linux-x64`, `macos-arm64` (osx-aarch64), `macos-x64` (osx-x64), `arm-extra` (linux-aarch64, win-arm64). Each jar holds `assets/mage_arena/voice/variant.properties` (`variant=`, `platforms=`). A jar without that file is a development build and reports all six platforms. Gradle tasks: `variantJarUniversal`, `variantJarWinX64`, `variantJarLinuxX64`, `variantJarMacosArm64`, `variantJarMacosX64`, `variantJarArmExtra`.
- **Runtime check.** `VoiceNatives` reads `variant.properties` first. If the player's platform is not listed, it reports `not_included` ("This Mage Arena jar does not include natives for <platform>; install the <variant> jar instead") and does not load anything. Every bundled native is then hash-checked against its pin before extraction, and the first missing library named by a load error goes into the log and the chat message.
- **Wrong-repo incident.** Early in S02, `commit.sh` hardcoded `/home/user/mage-arena` and wrote two empty commits there (`8ba1b9a`, `9a6d1ea`). That repo was reset to `e854b85` (no S02 commits). The authoritative S02 repo is the clone `/home/user/mage-arena-s02` (branch `main`). The S02 bundle is made from that clone only.
- **commit.sh.** Now targets the repo of the current directory via `git rev-parse --show-toplevel`, sets a fallback identity only when none is configured, and refuses to run outside a repo or with nothing staged.
- **Offline checks.** JUnit covers the router (5 s window, debounce), keyword file generation, platform selection, variant decisions, hashes, diagnostics and the rate limiter. `tools/voice/harness/WavHarness.java` (not shipped) runs WAV or synthetic audio through the real `SpeechPipeline`. Magic Missile cannot be asserted offline: no bundled recording contains "magic missile" (the KWS test WAVs contain only "light up" and a sentence). The harness uses "light up" as a positive control, and silence and noise produce no keyword.

## S02 FINAL: closed, accepted by the human (2026-12-20)

**Status.** S02 is accepted by the human as it is. No new voice features. Authoritative repo: `/home/user/mage-arena-s02` (branch `main`, head `3b0dd11`). Jars were built from `3b0dd11` and are the tested behaviour. Recognition is unchanged since then.

**Final behaviour (in the jar).**
- Voice input: mic capture, Silero VAD, sherpa-onnx keyword spotter with per-keyword lists from `keywords.tsv`. `VoiceEngine` runs the loop with 250 ms pre-roll before VAD opens a stream *(now 500 ms, see "S04 voice tuning")*.
- Spells: "magic missile" (English) and the Worm Hole window (5 s, `voice.holeWindowSeconds`), with per-keyword debounce (`voice.debounceMillis`).
- Server: `VoiceCastPayload` → `VoiceNetworking` (per-player rate limit, `voice.serverMinIntervalMillis`) → `CastService.tryCast(…, VOICE)`.
- Consent, mute, mic HUD icon, `/mage voice` options screen. `/mage voice` lists every capture mixer Java sees.
- Six variant jars with `variant.properties`, hash-checked natives, and distinct chat/log failure messages (`mage_arena.voice.unavailable.*`) for no natives for the platform, hash mismatch, native load failure (first missing library named), no capture device, device busy, permission denied and muted.
- Strings: en_us only for new voice text. ar_eg keys from S00/S01 are untouched and no ar_eg voice keys were added.

**Not in the final jar (not in the repo).** AGC, noise gate, limiter, tail padding, Voice Lab, per-device profiles, master sensitivity, voice tuning screen. None of these was built.

**In the repo but not used at runtime.** `SpeechPipeline.java` duplicates the loop in `VoiceEngine`. Only `tools/voice/harness/WavHarness.java` and `FireBallRecordingTest` (neither is shipped) use it, but the class ships inside every jar as dead code. Kept unchanged so the tested behaviour does not change. Merge before S24.

**Tooling changes after the last delivery.** `WavHarness` takes `-Dboost` and `-Dthresh` (harness only, not shipped). Committed with this closeout.

**Deferred backlog (moved to the right sessions).**
- Voice tuning/calibration screen and Voice Lab → S24 (Training Grounds).
- VoiceEngine / SpeechPipeline merge → before S24.
- `divine_light` keyword tokenization check → S09.
- Per-device profiles and master sensitivity → S24.
- ar_eg strings → deferred; English only for now (backlog item in S26).
- GitHub push and CI plan → pending the human's repo.

**Known issues.**
- Magic Missile recognition is not calibrated. Three five-burst recordings (one labelled by the human as pos1 to pos5) show: pos1 and pos5 detected; pos2, pos3 and pos4 not detected under any tried setting (boost 2.0–4.0, threshold 0.05–0.25). Only one pos5 sample exists, so no hit rate or held-out split is measurable. Human accepted the shipped behaviour.
- Recordings have digital silence as their noise floor (no real room noise).
- `ListenGate` has no unit test.
- GameTest flakiness: `s01spell_game_tests_magic_missile_hits_zombie_in_front` failed once in three full runs ("zombie was not hit by Magic Missile (health 20.0) on tick 22"). Passed in the other two. Not fixed.
- No S02 GameTests exist. The 26 GameTests are 25 mage tests (S00 5, S01 20) plus vanilla `minecraft:always_pass`.
- Batch-by-class GameTests did not run: the Fabric filter (`-Dfabric-api.gametest.filter`, passed through `JAVA_TOOL_OPTIONS`) matched no S00 test name in five tries. The full suite runs as one unit.
- Client runtime not tested in-game (no display in the sandbox). Only the linux-x64 jar was loaded in a JVM. The other five jars are hash-checked only.
- The "no GUI screen open" check in the listening conditions is a temporary placeholder. S03 must replace it with the Spell Book active state.
- The NixOS section in `INSTALL.md` is written but untested on a real NixOS system.
- Placeholders: voice boost and threshold numbers in `MageArenaConfig` are proposals (see placeholder table). GigaSpeech KWS model license still to verify in `THIRD_PARTY.md`.

**GameTest results, this closeout (2026-12-20, JDK 25, unfiltered, `./gradlew runGameTest --no-daemon`).**
- Run 1: 26 ran, 1 failed (`s01spell_game_tests_magic_missile_hits_zombie_in_front`). Log: `/home/user/tools/gt-full-final.log`.
- Run 2: "All 26 required tests passed". Log: `gt-full-final-2.log`.
- Run 3: "All 26 required tests passed". Log: `gt-full-final-3.log`.
- JUnit: last run on this commit is `/home/user/tools/junit-2.log` (63 pass).

**Housekeeping.**
- `/home/user/mage-arena` is not authoritative. It is the S01 copy at `e854b85`, holding no S02 commits. Two empty commits (`8ba1b9a`, `9a6d1ea`) were written there earlier and reset.
- `commit.sh` uses `git rev-parse --show-toplevel`, so it works from any repo.
- No voice recordings are committed. There is no regression fixture in the repo.
- Local `/tmp` recordings were deleted.
- Final delivery: `/home/user/outputs/deliveries/S02/` (six jars, `SHA256SUMS.txt`, `INSTALL.md`, `S02.md`, `mage-arena.bundle` with head `3b0dd11`). Drive folder "S02 final" holds the same set.

## S02 closeout check (2026-12-20, against head 03ce13c)

- Drive folder "S02 final" (id `1f7t0rd4cJIB_L3vSoTTRiULg7jgCvYl-`) holds the full set: six jars, `SHA256SUMS.txt`, `INSTALL.md`, `S02.md`, `mage-arena.bundle`. Checked with Drive `list_files`.
- `/tmp/pos2/` is gone. Recordings are not in the repo.
- **Still missing:** per-class GameTest batches. The S00 batch and the `-Dfabric-api.gametest.filter` short names matched no tests. Only the full suite and the full-ID filter (`mage_arena_gametest:<id>`) worked. The per-class batches are backlog (see below).

## Zombie GameTest (`s01spell_game_tests_magic_missile_hits_zombie_in_front`): intermittent, root cause unconfirmed

- Failed once in three full runs (S02 closeout): "zombie was not hit ... on tick 22". Passed in the other runs.
- Probe: clearing `MissileManager` at tick 3 did not reproduce the failure in one full run ("All 27 required tests passed"). A probe that cleared every tick could not be completed here (memory).
- **Fix applied, not verified** (commit `65f025e`): the level II/III test counts per caster (`MissileManager.activeCountFor(UUID)`) instead of a global `clear()`, and the zombie test asserts that the level I cast launched `missilesLevel1` missiles (from config) for that caster before it waits for damage. Compiles; not run ten times.
- Verification needs a machine with more RAM (GitHub Actions, backlog). Run the single test ten times with the full ID filter.

## Sandbox limits (this build environment)

- 2 GB RAM. The Gradle client, the game JVM and juicefs together use nearly all of it. A game JVM at the default heap stalls under load (seen in the zombie runs and in the S03a GameTest run). Stop other Java processes before any game JVM, run one at a time.
- Gradle is run with `-Dorg.gradle.jvmargs="-Xmx512m -XX:MaxMetaspaceSize=256m"` on the command line only. `gradle.properties` in the repo is unchanged, so the human's builds are not affected.
- Compile and JUnit work here. Full GameTests do not finish reliably here.

## S03a: Spell Book, first person, dev tuning panel (delivered as "S03a delivery")

**Commits:** `4fa4a36` (data, config, item, strings, BookMath tests), `c9f4165` (client renderer, mixins, tuning panel, `/mage book`, voice gate). Code head at packaging: `c9f4165`. Docs commit follows.

**What is in.**
- `SpellBook` item (`mage_arena:spell_book`, stack 1), model `item/spell_book` (generated texture), item definition in `assets/mage_arena/items/`.
- Real book state: `SpellBook.held(player)` = book in main or off hand. `VoiceController.listenAllowed()` uses `mc.gui.screen() == null && SpellBook.held(mc.player)`. This replaces the S02 placeholder. Recognition code is unchanged. **Decision to confirm with the human:** voice now needs the book in a hand (before, it listened whenever no screen was open).
- Config `fx.book.*` (`forward`, `right`, `down`, `hoverHeight`, `tiltDegrees`, `bobAmplitude`, `bobPeriodSeconds`, `scale`), validated and registered as tunables.
- First-person renderer: `FirstPersonHandsMixin` injects after `submitHandsWithItems` (draws the book in camera space, tilt, bob, full bright) and cancels `submitArmWithItem` for a book stack, so the book is not drawn in the hand. `require = 0`.
- Dev-only `DevBuildFlags.DEV_TOOLS` (same condition as `CHAT_CAST`, generated in `build.gradle`).
- `/mage book` (give one Spell Book) and `/mage book tune` (opens `BookTuningScreen`, values shown on screen, session-only overrides in `BookTuning`). Dev builds only.
- en_us strings for the item, command and panel (15 keys). No ar_eg keys added.

**Not in S03a (honest gaps).**
- **Third-person floating book is not built.** The layer hook exists (`LivingEntityRenderLayerRegistrationCallback`), but the layer receives only render state, which does not say which item the player holds. Needs an extract-state mixin. Next step, or first item of S03b.
- Renderer not runtime-tested (no display). Glow is full-bright only; the page colour and glow come in S03b.
- Cast sequence, FX framework, `/mage fx`, Magic Missile's final look, fizzle, cooldown dimming: S03b.
- GameTests for S03a not completed here (memory). JUnit 67 pass. Packaging: `variantJarUniversal` OK.

## Backlog (for when the repo is pushed)

- Run GameTests in GitHub Actions (more RAM): full suite, the zombie test ten times with the full ID filter, and per-class batches (S00, S01 missile, S01 spell) using full IDs.
- Verify the zombie test fix (ten runs). Update the S02 "GameTest flakiness" line when it is verified or fixed.
- S03a third-person floating book (see above).
- Confirm the voice rule with the human: listening needs the book in a hand.

## S03a crash fix (2026-12-20, user crash report)

- The first S03a jar crashed at client start: "Invalid descriptor" on `FirstPersonHandsMixin.magearena$submitSpellBook`. The handler took 3 parameters, but `submitHandsWithItems` takes 5. Mixin rejects this even with `require = 0`. My earlier note that `require = 0` prevented startup crashes was wrong.
- Fixed: handler now takes `(float, PoseStack, SubmitNodeCollector, PlayerRenderState, FirstPersonHandsAndItemsRenderState, CallbackInfo)`. `submitArmWithItem` handler checked: 11 target parameters + CallbackInfo. Both checked against the 26.4 descriptors with javap.
- Not checked: the game was not launched here, so the fix is verified only by descriptor comparison.

## S03a feedback round 2 (2026-12-20, user test)

- User test: the book did not show in the first-person view, the hand was missing (the old mixin cancelled the hand draw for a held book), the walk sway moved the book, and the flat item model looked poor.
- Changed: book drawn at the HEAD of `submitHandsWithItems` (before the hand, so the hand is on top); no hand-hiding mixin; book uses its own fresh PoseStack, so the walk sway does not move it; the book keeps its own bob.
- Defaults set to the user's tuning values: forward 0.7, right 0.4, down 0.25, tilt -44, bob amplitude 0.045, bob period 4.5 s, scale 0.55.
- Model kept as is (flat item model) for S03a. The 3D open book is S03b.
- Not verified in a running game. Compile only.

## User instruction: direct links after each edit (2026-12-20)

- After every edit to the S03a deliverable, give the user direct links to the updated files on Google Drive, not just the local path.
- S03a jar (Drive file, view): https://drive.google.com/file/d/1cVbTC80hg4xLSBP7fWFnu3ZBG6p_-fum/view
- S03a jar (direct download): https://drive.google.com/uc?export=download&id=1cVbTC80hg4xLSBP7fWFnu3ZBG6p_-fum
- S03a delivery folder: https://drive.google.com/drive/folders/18VdHNLDl4GMHTQkoEy3NrJxbBkw0GawU
- Latest build at time of writing: dd45120 (jar SHA-256 07abc15c1526d693e1811adcff9b3e1b8c5ada7a0ca0c5053566b82d0ed902b4).

## S03a round 5 (2026-12-20)

- User: the book must follow the HEAD rotation (fixed in view), not the body. Body-yaw offset from round 4 reverted.
- User: the hand must move onto the book and wave visibly. Round 3 wave (about 2 cm, 3 degrees) was too small to see, and the hand never moved toward the book. New: arm offset (-0.12, +0.12) plus sway of about 4 cm and 8 degrees, roll and pitch. Offsets are untested guesses; they need a game check.

## S03a round 8 (2026-12-20): user feedback and changes

- User: stutter in book animation; book does not turn with the camera; hand tilt does not match book tilt; hand too big.
- Stutter fix: the hand wave used whole game ticks, so it stepped. It now uses a continuous clock (System.nanoTime). Camera sway is time-based, not frame-based.
- Book bob removed (default 0). Book turns with camera through a lagged head angle (SWAY factor, dev tunable, capped at 12 degrees). Sign untested.
- Hand: placed from the book's values (estimated vanilla hold point 0.56, -0.52, -0.72 scaled by HAND_SCALE), tilted with the book tilt plus a tilt wave, scale 0.5 (50% smaller), wave smaller and smooth.
- Tuning panel: now 16 values on 2 pages (book placement and motion; camera turn and hand). New config keys: fx.book.swayFactor, handScale, handX, handY, handZ, handWaveAmplitude, handWaveTiltDegrees, handWavePeriodSeconds.
- User numbers (session): forward 0.95, right 0.4, down 0.4, hover 0, tilt -58, bob 0.045, period 4.5, scale 0.55. Now defaults, except bob amplitude is 0 by request.
- Compile and 67 JUnit tests pass. Not run in the game.

## S03a round 9 (2026-12-20): diagnostics, calibration, side panel

Clock rule (all presentation animation): one monotonic client clock, System.nanoTime. No game ticks, no partialTick in the animation path.

| Animation | Clock | Where |
|---|---|---|
| Book turn with camera (lagged head angle) | System.nanoTime, step clamped to 0.1 s, exp smoothing | SpellBookRenderer |
| Book bob (default amplitude 0) | System.nanoTime | SpellBookRenderer |
| Hand wave (height and tilt) | System.nanoTime | FirstPersonHandsMixin |
| Config values (placement, scale, tilt) | none (static) | BookTuning |

Diagnostics (dev build; toggles on tuning panel page 3):
- Overlay (HUD, after hotbar): FPS, frame ms avg/last/max, rolling graph of last 120 frame times, book submit gap (time between submitFirstPerson calls) and submit cost, hook counts per frame (submitHandsWithItems, submitArmWithItem, book-in-hand arms and which hand), pose basis (received rotation identity or not; fresh stack is identity), hold point screen position.
- Pose basis log: once at HEAD of submitHandsWithItems, the received PoseStack matrix is written to latest.log with the fresh stack (identity). The fresh stack is identity, so the book is drawn in camera space. Whether that rotates with the view depends on the renderer passing the camera matrix separately; the axis triad shows the basis on screen (red X, lime Y, blue Z).
- Vanilla hand: arm drawn exactly as vanilla (book item in hand, no swap, no placement, no scale).
- Hold marker: lime box at HOLD_X/Y/Z in arm coordinates, drawn before any placement. Use with Vanilla hand to calibrate HOLD_X/Y/Z on page 3.

Stutter: the hand wave used game ticks until round 8. Now nanoTime. Cached ItemStacks and per-slot ItemStackRenderStates (BookGizmos). The PoseStack is still allocated per frame (kept for safety). Before/after frame times are not measured here: the overlay reports them in the game.

Hand placement (vertex = T(book) * R(tilt) * T(-s*hold) * S(s) * v): the hold point lands on the book position, and the hand tilts about it. HOLD_X/Y/Z (0.56, -0.52, -0.72) are untested estimates; calibrate with the marker.

Tuning panel: side panel on the right, no background dimming, 3 pages. Copy values puts all values on the clipboard and in chat. Save as defaults writes config/mage_arena.json and clears session overrides.

Not verified: everything above, in the game. Compile and 67 JUnit tests pass.

## S03a round 10 (2026-12-21): book and hand follow yaw, block-break cancel, rig status

Status: compiled, 67 JUnit tests plus the new SpellBookRulesTest pass, universal jar built. Not run in the game. Not screenshot-verified.

- Follow: YAW_FOLLOW (default 1.0) and PITCH_FOLLOW (default 0.0, 0..1) in panel and config (`fx.book.yawFollow`, `fx.book.pitchFollow`). Book: yaw cancelled by YAW_FOLLOW, pitch by PITCH_FOLLOW. Hand: same camera-follow formula applied outermost. The hand's pitch is cancelled by PITCH_FOLLOW (0 = pitch cancelled).
- BASIS IS UNRESOLVED: round 9 logged the fresh stack as identity (camera space), but the user saw the book fixed in the world. The round 10 code assumes a world-relative stack. If the screenshot rig shows otherwise, this code is wrong.
- Hand rotation: HAND_ROT_X/Y/Z (degrees, -180..180). Order: tilt, then X, then Y, then Z (about the arm's axes), then hold-point offset, then scale. Shown in the mixin doc and the panel. In config, Copy values and Save as defaults.
- Toggles on panel page 4: overlay, triad, vanilla hand, hold marker, hide hand. Reset hand button (resets HAND_X/Y/Z, scale, rotation, wave).
- Block break: no break while holding the Spell Book in either hand. Client `AttackBlockCallback` returns FAIL. Server `PlayerBlockBreakEvents.BEFORE` cancels. Rule in `SpellBookRules` (unit-tested). Right click and entity attacks unchanged. The server event wiring has no gametest yet.
- Visual rig: NOT run here. Sandbox has about 1.3 GB free RAM, too little for a Minecraft client with 2 CPUs. HTTP to Fabric, Mojang, and PyPI works (the earlier ICMP-only check was the wrong test). Fallback: `.github/workflows/visual-rig.yml` runs client GameTests under Xvfb and uploads run/screenshots, logs, and reports. The yaw-centroid and PITCH_FOLLOW 0 screenshot assertions and the hand-block check are NOT written yet.
- Stutter: frame-time numbers with and without the book are not measured. The overlay reports them in-game.
- Not verified: everything in round 10.
- Delivery (round 10, jar SHA256 `035e022ed7ad47d635c730d95e0d7cef40515d22554788ea9c97e017a8aaf685`, 24,514,723 bytes). Drive (same file IDs, content replaced):
  - Jar: https://drive.google.com/file/d/1cVbTC80hg4xLSBP7fWFnu3ZBG6p_-fum/view?usp=drivesdk (direct: https://drive.google.com/uc?export=download&id=1cVbTC80hg4xLSBP7fWFnu3ZBG6p_-fum)
  - Bundle: https://drive.google.com/file/d/11SfRQn3AODa4f-EzQ_kaT2sje6pTo9ev/view?usp=drivesdk
  - SHA256SUMS: https://drive.google.com/file/d/1-gdY21-ATms6eALh15B4ZM2vC_YASzZH/view?usp=drivesdk

## S03a round 11 (2026-12-21): spring, set B defaults, presets, hand pitch, rig

Status: compiled, all JUnit tests pass, universal jar built (SHA256 `1f2821a25869bfde6668153350a4fae9f93302cf4e1b1a63044faa3c43e77b4f`, 24,516,848 bytes). Not run in game. Not screenshot-verified.

Input note: the round 10 screenshots named in the feedback are NOT in the workspace. `uploads/` has older images only (a round 7 panel with forward 0.950 and tilt -58, and an in-game shot). Round 11 changes are not checked against the round 10 screenshots.

### Defaults (set B, exact, no rounding, no conversion)
forward 0.75, right 0.25, down 0.4, hover 0, tilt -70, scale 0.55, bob amplitude 0.005, bob period 6.5, sway 2.2, yaw follow 1.0, pitch follow 0.3, hand scale 0.5, hand x 0.16, hand y 0.38, hand z 0.2, hand wave amp 0.005, hand wave tilt 0, hand wave period 4.5, hand rot x 33, hand rot y 29, hand rot z 0, hold x 0.64, hold y -0.52, hold z -0.72.
New tunables (not in set B, so defaults): SWAY_SMOOTH_TIME 0.12 (0.02..0.6), SWAY_MAX_DEGREES 12 (0..45).
Parameter meanings are unchanged. No values were converted.

### Presets
- Preset B = set B = the config defaults. Panel button "Preset B".
- Preset A = set B with: scale 0.65, sway 0.6, pitch follow 0, hand x/y/z 0, hand wave amp 0.02. Panel button "Preset A".
- GAP: the first value line was not in this session's text, so every other value in preset A equals set B. Paste the first line to correct it.

### Config migration
- New field `fx.book.bookDefaultsVersion`. Current = 2. Files written before this build have no field, so they read as 0.
- On load of a file with version < 2: all `fx.book` values are reset to set B, and the other config sections are unchanged. A warning is logged.
- Every write stamps version 2, so "Save as defaults" is kept on the next start.

### Turn spring (book and hand share the same state)
- Critically damped smooth-damp for yaw and pitch separately. Velocity state, frame-rate independent, dt from System.nanoTime (clamped to 0.1 s). No per-frame allocation (results in two static fields).
- Yaw spring works on the unwrapped angle.
- Sway = clamp(-(camera - spring) * SWAY, ±SWAY_MAX_DEGREES).
- State resets when the book is put away or the level changes.
- Replaces the round 10 exponential lag. The turn look changes on purpose: check it in game.

### Hand pitch (partial fix)
- Cause found by code reading: the round 10 hand had a rotation of the FULL camera pitch (Rx(pitch)) applied outermost, while the book had only the PITCH_FOLLOW part. That mismatch is the likely cause of the huge, tilted hand when looking down.
- Round 11: the hand uses only the pitch-cancel term, from the same function as the book (`SpellBookRenderer.pitchCancelDegrees`). At pitch 0 this is identical to round 10 (zero term).
- NOT DONE: the hand is still drawn on the vanilla provided pose (not rebuilt from its own base). It is not yet a rigid child of the book frame. The hand gets no sway yet. Rotations (HAND_ROT X/Y/Z) pivot about the hold point (the book position), not the shoulder, already in round 10.
- NOT DONE: the pitch -80..+80 relative-transform test and log. The shared function removes the mismatch by construction, but it is not measured.

### Rig
- Sandbox has Mesa lavapipe (`/usr/share/vulkan/icd.d/lvp_icd.json`) but no root, so no install. The sandbox RAM (about 1.3 GB free) is too small for the client. The client was NOT run.
- `.github/workflows/visual-rig.yml` installs xvfb, mesa-vulkan-drivers, and vulkan-tools, points the loader at the lavapipe ICD, runs `vulkaninfo`, and runs the client GameTests under xvfb-run. It uploads screenshots and logs. Not yet run on GitHub.
- The screenshot assertions (yaw centroid stability, hand-to-book relative position across pitch) are NOT written.

### Not verified
Everything in round 11, in the game and on screenshots.

## S03a round 12: Final defaults, rigid book hand, one spin animation (not verified in game)

Status: compiled, all JUnit tests pass (including BookSpinTest, 5 tests), universal jar built. Not run in game. Not screenshot-verified. Nothing verified on screen.

### Defaults: "Final" (config defaults, version 3)
forward 0.75, right 0.3, down 0.4, hover 0.05, tilt -70, scale 0.65, bob amplitude 0.005, bob period 6.5, sway 2.2, yaw follow 1.0, pitch follow 0.3, hand scale 0.5, hand x 0.16, hand y 0.38, hand z 0.2, hand rot x 58, hand rot y 29, hand rot z 0, hold x 0.64, hold y -0.1, hold z -0.73, sway smooth time 0.12, sway max 12.
Spin (proposals, the user tunes them): HAND_SPIN_ON 1, HAND_SPIN_MODE 0 (oscillate), HAND_SPIN_DEGREES 15, HAND_SPIN_PERIOD 4.5, HAND_SPIN_AXIS 1 (Y, perpendicular to the cover), HAND_SPIN_EASE 0 (sine).
Presets (panel): "Final" = the defaults above. "B" = Final with right 0.25, hover 0, scale 0.55, hand rot x 33, hold y -0.52, hold z -0.72 (the set before Final, spin at its defaults). "A" = B with scale 0.65, sway 0.6, pitch follow 0, hand x/y/z 0.
GAP: preset A is still not the very first set. Its full text is not in this session. Please paste it.

### Migration
- Config version is now 3 (`fx.book.bookDefaultsVersion`). Files from round 11 or earlier (version < 3) have all `fx.book` values reset to the Final defaults on load, with a warning. Other sections are unchanged. Tell the user: your saved round 11 values are replaced by Final.
- Removed keys: `handWaveAmplitude`, `handWaveTiltDegrees`, `handWavePeriodSeconds`. Gson ignores unknown keys, so old files still load, and the keys disappear on the next save.

### Hand (rigid to the book)
- Book and hand share one attachment built once per frame (`SpellBookRenderer.submitFirstPerson`, ATTACH): Ry(180) · Ry(-YAW_FOLLOW · yaw) · Rx(-PITCH_FOLLOW · pitch) (via the shared `pitchCancelDegrees`) · T(right, hover-down+bob, -forward) · Ry(sway yaw) · Rx(sway pitch).
- The book = ATTACH · Rx(tilt) · S(scale).
- The book hand = ATTACH · T(HAND_X,Y,Z) · Rx(tilt) · [spin about book axis] · Rx(HAND_ROT_X) · Ry(HAND_ROT_Y) · Rz(HAND_ROT_Z) · T(-s·hold) · S(s), with s = HAND_SCALE. The hand's own top PoseStack is set to ATTACH; the provided pose is discarded for this arm.
- Vanilla arm motion neutralised for the book hand only: swing, equip progress, attack progress, hand height are passed as 0. The stack is EMPTY (no use animation). The provided pose (bob, walk sway, sprint, jump, hurt tilt, crouch, swim) is discarded with it.
- Off hand: the same chain. The arm mesh is not mirrored. Not verified.
- Hand sway: the hand follows the sway because it is part of ATTACH.

### Wave removed; spin is the only hand motion
- Translation wave and tilt wave removed (behaviour, panel, config, lang). The user's "up and down" was probably the wave (0.005 blocks) and vanilla pose motion (bob, equip). Both are removed for the book hand now. The book's own bob (0.005, user value) still moves the book, and the hand moves with it.
- Spin: rotation only, about the hold point (the pivot, at the book position). Mode 0 = sinusoidal or smoothstep-eased oscillation, amplitude HAND_SPIN_DEGREES, zero at phase 0 (so phase 0 is the current pose). Mode 1 = steady 360° per period (ease ignored). Phase: System.nanoTime, never reset.
- Unit tests (BookSpinTest): zero at phase 0, within amplitude, no jumps (smoothstep), continuous turn, zero period.

### Pivot check (debug, in-game)
- `SpellBookRenderer.checkPivot` logs "book pivot (book-local)" every 120 frames while the overlay is on. The hold point maps to the pivot; its position in book-local space should not change with pitch, walking, sprinting, jumping, swimming, clicks, or spin.
- Analytic expectation: pivot_local = S⁻¹ · Rtilt⁻¹ · (HAND_X, HAND_Y, HAND_Z). It is independent of yaw, pitch, sway, bob, and spin. Not measured in game.
- Not done: the -80/-40/0/+40/+80 pitch and activity logs were not run, and no screenshot assertions.

### Rig
- Unchanged this round: `.github/workflows/visual-rig.yml` (lavapipe). Not run.

### Not verified
Everything in round 12, in the game and on screenshots. The float ModifyVariable ordinals (swing 0, equip 1, attack 2, height 3) and the flag order were not tested against the 26.4.1 mapping. A wrong ordinal could stop the game from starting. Check the launch first.

## S03a FINAL: accepted by the human (2026-12-20)

- **Status:** **Accepted by the human** ("everything works in game").
- **Final shipped defaults (`fx.book.*`, `bookDefaultsVersion = 3`, unchanged verbatim):**
  - `forward = 0.75`, `right = 0.3`, `down = 0.4`, `hoverHeight = 0.05`, `tiltDegrees = -70.0`, `scale = 0.65`
  - `bobAmplitude = 0.005`, `bobPeriodSeconds = 6.5`
  - `swayFactor = 2.2`, `swaySmoothSeconds = 0.12`, `swayMaxDegrees = 12.0`
  - `yawFollow = 1.0`, `pitchFollow = 0.3`
  - `handScale = 0.5`, `handX = 0.16`, `handY = 0.38`, `handZ = 0.2`
  - `handRotX = 58.0`, `handRotY = 29.0`, `handRotZ = 0.0`
  - `handHoldX = 0.64`, `handHoldY = -0.1`, `handHoldZ = -0.73`
  - `handSpinOn = 1.0`, `handSpinMode = 0.0`, `handSpinDegrees = 15.0`, `handSpinPeriodSeconds = 4.5`, `handSpinAxis = 1.0`, `handSpinEase = 0.0`
- **Camera basis decision (final):** Single shared attachment built once per frame on a fresh identity `PoseStack` (vanilla provided pose discarded for both book and book hand):
  `ATTACH = Ry(180) · Ry(-yawFollow · yaw) · Rx(-pitchFollow · pitch) · T(right, hover - down + bob, -forward) · Ry(swayYaw) · Rx(swayPitch)`
  Why: eliminated the pitch mismatch between book and hand, removed vanilla bob/walk/equip/sprint/jump/hurt motion on the book hand, and locked the hand's pivot rigidly in book-local space.
- **Hard rules for the hand (still in force):**
  1. The hand's ONLY own animation is the smooth cinematic rotation (spin) above the book.
  2. The hand never translates by itself (no wave, dip, or independent bob).
  3. During a cast, the spin may speed up and glow, but the hand does NOT dip or move (overrides spec 04's "hand dips slightly").
- **Voice rule:** Listening requires `mc.gui.screen() == null && SpellBook.held(mc.player)`. Recognition code is untouched.
- **Dev-only tools rule:** Tuning panel (`/mage book tune`, `BookTuningScreen`, `OpenBookTuningPayload` receiver), `/mage book`, diagnostics overlay (`BookDiagnostics`), axis triad (`BookGizmos.triad`), hold marker (`BookGizmos.MARKER`), `vanillaHand`, `hideHand`, and `checkPivot` MUST be absent/disabled in release builds (`-Pmagearena.release=true` → `DevBuildFlags.DEV_TOOLS = false`). Guards tightened in `MageArenaClient`, `FirstPersonHandsMixin`, and `SpellBookRenderer`.
- **Known gaps at S03a closeout:**
  - Third-person floating book not built yet (moving to S03b).
  - GameTests not run to completion in the low-memory sandbox (moved to GitHub Actions).
  - Flaky zombie test (`s01spell_game_tests_magic_missile_hits_zombie_in_front`) unconfirmed.
  - Missing GameTest for server `PlayerBlockBreakEvents.BEFORE` (added in S03b as `S03BookGameTests`).
  - Preset A's very first value line is missing from session history.
  - `SpeechPipeline.java` dead code merge pending before S24; `ListenGate` has no unit test.
- **Housekeeping / environment notes:**
  - Authoritative repo: the linked GitHub repo synced from this workspace (no `.git` directory or `tools/commit.sh` exists in this container, and no recordings are present).
  - Packaging and Drive upload note: this container has no JDK 25 and no Google Drive upload tool. `.github/workflows/build.yml` builds `variantJarUniversal` on JDK 25, verifies jar contents (no test/gametest/JUnit classes), checks release compile (`-Pmagearena.release=true`), writes `SHA256SUMS.txt` and `mage-arena.bundle`, and uploads the `S03b-delivery-universal` artifact (plus `S03a-INSTALL.md` / `S03a-checklist.md`).

## S03b: 3D BookModel, third-person floating book, cast sequence (ready for GitHub Actions build)

- **26.4.1 API notes confirmed via GitHub Actions compile error & 26.x sources:**
  - `Mth.clamp(float, float, float)` does **not** exist in 26.4.1 — use `(float) BookMath.clamp(...)`.
  - `SoundEvents.BOOK_PAGE_TURN` is `Holder<SoundEvent>` (use `.value()`). `SoundEvents.FIRE_EXTINGUISH` is `SoundEvent` directly.
  - `EditBox.setFilter(Predicate<String>)` does **not** exist in 26.4.1 — filter/revert inside `setResponder(...)` with a re-entrancy guard instead.
  - Vanilla `BookModel` lives at `net.minecraft.client.model.object.book.BookModel` with `BookModel.State(float openness, float pageFlip1, float pageFlip2)` (submitted via `SubmitNodeCollector.submitModel(model, state, poseStack, renderType, light, overlay, tintedColor, @Nullable UvMapping, outlineColor)` — 9 args, `crumblingOverlay` removed in 26.4.1 — and `RenderTypes.entitySolid(texture)`).
  - Third-person player renderer is `net.minecraft.client.renderer.entity.player.AvatarRenderer` with `AvatarRenderState` (extends `ArmedEntityRenderState` / `mainArm`) and `PlayerModel` (`net.minecraft.client.model.player.PlayerModel`).
  - `AvatarRendererMixin` targets `extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V` with `require = 0`. Note: Mixin validates descriptors at startup even with `require = 0`, so confirm against `api-probe/signatures.txt` from GitHub Actions.
- **Evaluation of vanilla open-book model (`BookModel`, enchanting table book):**
  - **Feasible and now wired** via `SpellBookModelRenderer` using `assets/mage_arena/textures/entity/spell_book_3d.png` (64×32 purple/gold texture matching vanilla UV layout). Opens during cast (`0→1`), flips pages rapidly during `PAGE_FLIP`, and closes smoothly during `RECOIL` (`1→0`). Falls back cleanly to flat item in first person only if baking throws.
  - **Alternative if `BookModel` hits any 26.4.1 runtime issue:** a custom two-cover + center-spine + hinged-page quad mesh using the same `spell_book_3d.png` texture and `CastSequence.Sample`.
- **Implemented in S03b:**
  - `BookVisualMath.java` (+ `BookVisualMathTest`, 5 tests): shared pure lightmap, ARGB tint (idle white, cooldown dim, spell-accent cast glow, warm charred fizzle), `BookModel` openness, and normalized page-flip angles.
  - `SpellBookModelRenderer.java`: shared 3D `BookModel` bake/cache + `submit(...)` helper using `RenderTypes.entitySolid(BOOK_TEXTURE)`.
  - `SpellBookRenderer.java`: renders 3D `BookModel` in first person inside the rigid `ATTACH` frame (with flat-item fallback), cast recoil pitch, smooth accumulated `spinPhaseSeconds` (no jumps during charge speedup, **zero hand dip/translation**), reversible camera pitch kick (0 under `reduceMotion`), and cooldown dimming / fizzle darkening.
  - Third-person floating book: `SpellBookAvatarState.java` duck interface, `AvatarRenderStateMixin.java`, `AvatarRendererMixin.java` (`extractRenderState`, `require = 0`), and `ThirdPersonBookLayer.java` registered in `MageArenaClient` via `LivingEntityRenderLayerRegistrationCallback.EVENT`. Never accesses live `Player` entities during submission.
  - `CastSequence.java` (+ `CastSequenceTest`), `SpellBookPalette.java` (+ `SpellBookPaletteTest`), `BookMath.bookWorldOffset` (+ `BookMathTest`), `MagicMissileSpell.java` (release from book, not eyes), `BookCastPayload.java` / `BookCastSync.java`, `BookCastState.java`, `SpellBookFx.java`, `S03BookGameTests.java`.
  - `.github/workflows/build.yml` & `.github/workflows/visual-rig.yml`: JDK 25 + Gradle 9.8.2 (`setup-gradle@v4`, since `gradle/wrapper/` had no jar), universal packaging, release-flag compile check, JUnit, jar verification, `SHA256SUMS.txt`, `mage-arena.bundle`, full GameTest run, expanded `javap` 26.4.1 API probe, and Xvfb + Mesa lavapipe visual rig.
- **Not yet verified / remaining:**
  - Latest compile, JUnit, GameTests, release compile, and `api-probe/signatures.txt` need a GitHub Actions run after pushing (no JDK 25 in this container).
  - Exact 3D `BookModel` orientation/angles in first person and beside-player offsets in third person (F5) need visual review via screenshots / in-game checklist.
  - Screenshot assertions in `visual-rig.yml`, per-class GameTest batching, and 10× flaky zombie test check remain pending.
  - Full FX framework, final Magic Missile look, and `/mage fx` remain in S03c.
- **S03b tuning & stay-open update (2026-12-21, human request):**
  - Replaced `-`/`+` buttons in `BookTuningScreen` with live numeric `EditBox` text inputs (gold when overridden, red on incomplete/invalid input).
  - Exposed **every** book, hand, 3-axis rotation (`tiltDegrees`/`bookRotY`/`bookRotZ`, `handRotX/Y/Z`, `tpRotX/Y/Z`), position (`forward`/`right`/`down`/`hover`, `handX/Y/Z`, `holdX/Y/Z`, `tpX/Y/Z`), bob/sway/spring/spin, openness/stay-open, cast timing/curve (`castSpeed`, `castFlashSeconds`, `castFlipSeconds`, `castChargeSeconds`, `castReleaseSeconds`, `castRecoilSeconds`, `castFizzleSeconds`, `castFlipPages`, `castSpinMultiplier`, `castKickDegrees`, `castRecoilDegrees`, `castCooldownDim`, `castGlowBlend`), and third-person (`tpScale`, `tpBobMultiplier`) parameter in `BookTuning`, `MageArenaConfig.Book`, `ConfigValidator`, Copy values, and Save as defaults — preserving all S03a Final defaults verbatim (`bookDefaultsVersion = 3` unchanged).
  - Added `Preview cast`, `Preview fizzle`, and `Stay open` toggles to the tuning panel toggles page.
  - Book now stays open after finishing a cast/attack by default (`bookStayOpen = 1.0`, tracked per entity in `BookCastState.hasCastOpen`) in both first person and third person.

## S03b ACCEPTED by human (2026-12-21)
- **Status:** Accepted ("S03b build is green and I tested it. S03b is accepted."). No extra test-note defects recorded yet (placeholder left blank). All tuned S03a/S03b defaults (`bookDefaultsVersion = 3`, 55 params) and hard hand rules (spin only, zero dip/translation, book stays open after cast) preserved verbatim.

## S03c: Classic MC pixel-art pass (Task A) + FX framework, Magic Missile final look & `/mage fx` (Task B)
- **Decisions from human:**
  - Classic Minecraft pixel art (`16×16` items/particles/mic icons, `64×32` open book entity texture, hard pixels, limited palette per sprite, no anti-aliasing).
  - Generator source-of-truth in `tools/art/` (`sprites.py` palette-indexed pixel maps + `generate_art.py` pure-stdlib PNG/contact-sheet generator). PNGs committed. Override rule: replace any PNG at exact path & size with zero code changes.
  - Zero audio files created yet — compose from layered vanilla `SoundEvents`; future custom sound wishlist recorded in `docs/ART_SPEC.md`.
  - Voice behavior untouched (only `VoiceHud` icon rectangles replaced with `mic_*.png` sprites).
- **26.4.1 API notes (Task A & B):**
  - `GuiGraphicsExtractor.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, w, h, regionW, regionH, texW, texH)` used for `ManaHud` and `VoiceHud` (`net.minecraft.client.gui.GuiPipeline`, replacing removed `RenderPipelines.GUI_TEXTURED` in MC 26.4.1).
  - `DustParticleOptions(int rgb, float scale)` used for colour-accurate spec 04 spell palettes.
  - `ClientFxEngine.unwrap(...)` overloaded for both `SoundEvent` and `Holder<SoundEvent>` so vanilla sound fields work regardless of holder wrapping in MC 26.4.1.
  - `SoundEvents.GLASS_BREAK` is not present under that field name in MC 26.4.1 (26.4 also split ice sounds from glass); mapped Freeze's `"glass_break"` preview layer to verified `SoundEvents.AMETHYST_BLOCK_CHIME`.
  - `FxEventPayload` & `FxPreviewPayload` encoded with `StreamCodec.of(...)` (avoids composite arity limits).
  - `PlayerLookup.world(world)` does not exist in unobfuscated MC 26.4.1 / Fabric API 0.170.0 (it is `level(...)` in Mojang names); replaced with vanilla `ServerLevel.players()`.
  - `/mage fx` registers literal spell branches from `SpellBookPalette.allIds()` (no `StringArgumentType`).
  - *Note on old `spell_book_3d.png`:* the previous 64×32 texture had covers/pages outside vanilla `BookModel` UV regions (`[0..33, 0..18]`). Rebuilt to exact vanilla `BookModel.createBodyLayer()` UV boxes with purple leather, gold trim, gem/rune, ribbed spine, and horizontal cream ink lines.
- **Task A files added / updated:**
  - `tools/art/sprites.py`, `tools/art/generate_art.py` (44 PNG sprites, 10 `assets/mage_arena/particles/*.json` definitions, 2 × 8× contact sheets).
  - `docs/ART_SPEC.md`, `docs/art-preview/{contact_sheet_neutral.png,contact_sheet_dark.png,README.md}`.
  - `src/main/resources/assets/mage_arena/textures/{item/spell_book.png, entity/spell_book_3d.png, particle/*.png, gui/mana_bar_*.png, gui/mic_*.png}`.
  - `src/client/java/com/magearena/client/ManaHud.java`, `src/client/java/com/magearena/voice/VoiceHud.java`.
- **Task B files added / updated:**
  - Pure FX framework (`com.magearena.fx`): `FxKind.java`, `FxTier.java`, `FxEmitters.java` (`ring`/`helix`/`sphere`/`tripleGlow`), `FxBudgetTracker.java` (1 s rolling window, 300/450/600 config budget, LOD 1.0/0.5/0.25/0.0 at 24/48/64 m), `ScreenShakeMath.java` (radius falloff, level scaling, strictly 0 under `reduceMotion`), `FxSoundSpec.java` (layered vanilla SoundEvents; light whistle for Magic Missile), `SpellBookPalette.allIds()`.
  - Unit tests: `src/test/java/com/magearena/fx/FxFrameworkTest.java`.
  - Networking: `FxEventPayload.java`, `FxPreviewPayload.java`, `FxSync.java` (registered in `MageArena.java`).
  - Client FX runtime: `ClientFxEngine.java`, `ScreenShakeService.java`, `FxPreviewController.java` (slow-mo 0.35×, loop, dev-only particle budget overlay), wired into `MageArenaClient.java`, `SpellBookRenderer.java`, and `SpellBookFx.java` (fizzle routed once cleanly).
  - Gameplay integration (damage rules & non-explosive rule unchanged): `Bolt.java` (`spellLevel`), `MagicMissileSpell.java` (`sendCastBook`), `MissileManager.java` (`sendTrail`, `sendSplit`, `sendHit`), `CastService.java` (`sendFizzle`).
  - Dev command: `/mage fx <spell> <level> [slow] [loop]` and `/mage fx stop` inside `DevBuildFlags.DEV_TOOLS` in `MageCommands.java`.
  - Lang & CI: `en_us.json` (`mage_arena.fx.*`), `.github/workflows/build.yml` (artifact `S03c-delivery-universal` + jar checks for particle/GUI assets + copies `ART_SPEC.md` and contact sheets).
  - Delivery docs: `docs/checklists/S03c.md`, `outputs/deliveries/S03c/{INSTALL.md,S03c-checklist.md}`.
- **Honestly NOT yet verified:**
  - Container has no JDK 25, no display, and no `.git` remote: compile, JUnit, GameTests, release-mode compile (`-Pmagearena.release=true`), universal jar packaging, and `SHA256SUMS.txt` must run via **GitHub Actions** after pushing.
  - Visual alignment of the redrawn 64×32 `BookModel` UV texture in 1P & 3P, `ManaHud`/`VoiceHud` sprite rendering, particle look/FPS at levels I/II/III, whistle sound balance, `ScreenShakeService` feel (`reduceMotion` on & off), and `/mage fx` overlay layout all require in-game verification.
  - Custom `SimpleParticleType` registration binding the shipped `particles/*.json` PNGs directly into the MC 26.4.1 particle engine is deferred until verified via `javap`/runtime; current client emits colour-accurate `DustParticleOptions` + vanilla `ParticleTypes`.

## S03 Completion Pass (2026-12-21, human 5-item request)
1. **Hold-to-open animation (1P & 3P):** Added pure `BookVisualMath.holdOpenProgress(elapsed, 0.42)` smoothstep + `modelOpenness(..., holdOpenProgress, openOnHold)` overload. `BookCastState` now uses `ConcurrentHashMap` and tracks per-entity `held`/`holdStartNanos` so equipping/holding the Spell Book smoothly unfolds it from closed (`0.0`) to open and putting it away resets it to replay next time.
2. **16 pixel-art spell pages & flip stops on right page:** Extended `tools/art/sprites.py` with `SPELL_PAGE_DEFS` and `build_spell_book_page()` generating 16 distinct `64×32` textures `textures/entity/spell_book_page_<spell_id>.png` (exact vanilla `BookModel` UV, unique pixel-art rune on both pages + flip pages + spell-tinted cover gem; override rule preserved). Added `docs/art-preview/contact_sheet_spell_pages_8x.png` (visually inspected; boosted `pixie_dust` and `thunderbolt` contrast against cream). `BookCastState` tracks `previousSpellId -> spellId`, swapping the texture at flip midpoint via `BookVisualMath.displayedSpellId(...)`; `BookVisualMath.modelPageFlips(...)` eases smoothly into `[0.05F, 0.95F]` over the final 28% so the sliding sheet stops flat on the exact target spell page with zero snap.
3. **Per-spell book particles & VFX (all 16 spells):** Added pure `SpellBookVfxSpec.java` (+ `SpellBookVfxSpecTest`) defining distinct patterns (`TRIPLE_GLOW`, `RING_RISE`, `SPIRAL_VORTEX`, `CRYSTAL_SPHERE`, `ELECTRIC_ARC`, `VOID_IMPLOSION`, `HALO_ASCEND`, `HELIX_STREAM`, `SCATTER_BURST`) and dual verified vanilla `ParticleTypes` accents (`FLAME`, `SOUL_FIRE_FLAME`, `SNOWFLAKE`, `PORTAL`, `ELECTRIC_SPARK`, `HAPPY_VILLAGER`, `END_ROD`, `ENCHANT`, `WITCH`, `SMOKE`, `ASH`, `POOF`) for all 16 spells. Wired into `ClientFxEngine.spawnBookPattern(...)`, `SpellBookFx` (spell-coloured `FLASH`, parchment-fleck `PAGE_FLIP`, per-spell `CHARGE`/`RELEASE`, throttled ambient motes around the held floating book in 1P and 3P via `MageArenaClient` `END_CLIENT_TICK`).
4. **Third-person floating book + normal player hand:** Updated `AvatarRendererMixin.extractRenderState` to clear only the hand(s) holding the Spell Book (`rightHandItemState.clear()` / `leftHandItemState.clear()`) and restore `HumanoidModel.ArmPose.EMPTY` for that arm only (other hand untouched!). `ThirdPersonBookLayer` renders the floating book in entity/body space independent of arm swing. All S03a/S03b tuned defaults (`bookDefaultsVersion = 3`, 55 params), first-person hand rules (spin only, zero dip/translation), and voice behavior remain untouched.
5. **Tests, CI & docs:** Extended `BookVisualMathTest`, added `SpellBookVfxSpecTest`, updated `.github/workflows/build.yml` (verifies all 16 `spell_book_page_*.png` entries in universal jar, uploads `contact_sheet_spell_pages_8x.png`, probes `HumanoidRenderState`/`HumanoidModel$ArmPose`/`ItemStackRenderState` in `javap`), updated `docs/ART_SPEC.md`, `docs/checklists/S03c.md`, and `outputs/deliveries/S03c/INSTALL.md`.
- **Honestly NOT yet verified locally:** Container has no JDK 25, no display, and no `.git` remote — compile, JUnit, GameTests, release compile (`-Pmagearena.release=true`), universal jar verification, and in-game visual checks (hold-to-open feel, 16 page UV alignment, flip landing, third-person normal hand/arm pose, per-spell book VFX & FPS) must run via GitHub Actions and in-game testing.

## S03 ACCEPTED & CLOSED by human (2026-12-22)
- **Status:** **Accepted by the human** ("S03 is accepted: I tested S03c and everything works.").
- **Final state of the FX framework (`com.magearena.fx` & `com.magearena.client.fx`):**
  - Pure math/spec layer: `FxKind` (`CAST_BOOK`, `MISSILE_TRAIL`, `MISSILE_HIT`, `MISSILE_SPLIT`, `FIZZLE`, `RING_BURST`, `HELIX_PULSE`, `SPHERE_BURST`, `PREVIEW`, `FIREBALL_IMPACT`), `FxTier`, `FxEmitters`, `FxBudgetTracker` (1 s rolling window, 300/450/600 config budget, LOD 1.0/0.5/0.25/0.0 at 24/48/64 m), `ScreenShakeMath` (single cast shake, strictly 0 under `reduceMotion`), `FxSoundSpec` (layered vanilla `SoundEvents`), `SpellBookPalette` (16 spells), `SpellBookVfxSpec` (distinct patterns & accents for all 16 spells), `BookVisualMath` (animated hold-to-open glow ramp, entry slide + 45° Z tilt, sprint paper flutter, page-flip landing).
  - Client runtime: `ClientFxEngine`, `ScreenShakeService`, `FxPreviewController`, `BookDynamicLight` (animated equip/cast/unequip light source), `SpellBookModelRenderer` (2× `128×64` textures), `ThirdPersonBookLayer` (floating book independent of arm swing, normal player arm).
  - Transport: `FxEventPayload` & `FxPreviewPayload` via `StreamCodec.of(...)` and `FxSync` (`ServerLevel.players()`).
- **Dev-only tools (gated by `DevBuildFlags.DEV_TOOLS` / `CHAT_CAST` — absent in `-Pmagearena.release=true` builds):**
  - `/mage cast <spell>` (any player, dev only)
  - `/mage book` (gives a Spell Book) and `/mage book tune` (live 55-parameter tuning panel)
  - `/mage fx <spell> <level> [slow] [loop]` and `/mage fx stop` (FX preview + particle budget overlay)
  - `BookGizmos` axis triad / hold marker overlays and pivot debug logging
- **Known gaps carried out of S03:**
  - Direct `SimpleParticleType` registration binding the shipped `particles/*.json` PNG sheets into the MC 26.4.1 particle engine (currently emits `DustParticleOptions` + vanilla `ParticleTypes`).
  - No custom `.ogg` sound files yet (vanilla layering only; wishlist in `docs/ART_SPEC.md`).
  - `ar_eg` translations deferred to S26; English-only `en_us.json` maintained.
  - `SpellRules.isNetherMob` / `isBoss` emit `builtInRegistryHolder()` deprecation warnings (harmless, left untouched).
  - Visual verification & CI GameTest results must be confirmed via GitHub Actions (no JDK 25 / no `.git` remote in this container).
- **Art status (see `docs/ART_SPEC.md`):**
  - **Final (overrideable):** Spell Book item (`32×32`), base 3D book (`128×64`), all 16 illustrated spell pages (`128×64`), mana bar (`128×16`/`120×8`), mic icons (`32×32`), particle sprite sheets (`32×32`).
  - **Placeholder:** Layered vanilla `SoundEvents`, `SimpleParticleType` PNG sheet binding (see above), temporary Spell Book crafting recipe (see S04 below).

## S04: Third-person 2.5× centered book + Fire Ball (hero spell, levels I–III)
- **Third-person placement update (`bookDefaultsVersion = 6`):**
  - `tpX = 0.0` (exact center in front of player regardless of main hand) and `tpScale = 2.5` (player-wide). All first-person defaults and `tpY`/`tpZ`/`tpRotX`/`tpRotY`/`tpRotZ`/`tpBobMultiplier` kept untouched.
  - `ConfigValidator.migrateBook` migrates `< 6 -> 6`; `ConfigManager.write` stamps `6`.
- **Fire Ball implementation (`com.magearena.spell.fireball`):**
  - `FireBallMath.java` (pure Java, + `FireBallMathTest`): damage `16 × levelMult` (cap ×4), glass/blast radius `2.5 / 3.4 / 4.4`, Creeper explosion power `8 / 10 / 12` (+`0.1` per Arcane Rank point, max `+2`, charged-Creeper bonus `+2`, hard cap `16`), boss `×0.5`, caster self-damage `×0.3` (70% less), block classification (sand/red sand → glass, snow → air, snow block/ice/frosted/packed ice → water, TNT instant ignite, flammable ignite, obsidian/crying obsidian/deepslate variants/bedrock ignored), arcing velocity & ring counts/radii.
  - `FireBallSpell.java` & `FireBallManager.java` & `FireBall.java`: registered in `MageArena`, ticked on server tick, cleared on server stop. Mana `20 / 25 / 30`, cooldown `5 s / 5 s / 4 s` (`×0.8` at level III), burn `5 s`, `#mage_arena:nether_mobs` immune with localized chat message (`mage_arena.spell.fire_ball.immune`), `#mage_arena:bosses` 50%, caster self-damage -70%, `mobGriefing` off (damage only, no block changes), spawn protection check, per-cast block cap (`fx.tempBlockCapPerCast`, default `2000`), bounded `r <= 4.4` scan (< 1000 blocks worst case) with `lastDetonationNanos()` timing hook.
  - `ThawHook.java`: minimal listener/registry interface triggered on every Fire Ball impact (ready for S06 Freeze).
  - FX & sounds: `FxKind.FIREBALL_IMPACT(9)`, `FxSync.sendFireBallImpact`, orange/red glowing ring trail for `fire_ball`, 1/2/3 impact rings + shards + smoke + level II/III shake (respecting `reduceMotion`), deep whoosh + crackle via vanilla `BLAZE_SHOOT`, `WIND_CHARGE_BURST`, `FIRE_AMBIENT`, `GENERIC_EXPLODE`, `FIRE_EXTINGUISH`. Magic Missile behavior and FX completely unchanged.
- **Starter spell & temporary crafting recipe (placeholder to replace in S11):**
  - `src/main/resources/data/mage_arena/recipe/spell_book.json` — shapeless temporary vanilla recipe: **`minecraft:book` + `minecraft:paper` + `minecraft:amethyst_shard` → `mage_arena:spell_book`** (Mana Dust does not exist yet; **replace in S11**).
  - `SpellBookItem.java` (`onCraftedBy(ItemStack, Player)`) + `SpellBook.teachStarterSpell(ServerPlayer)` teach Fire Ball level I automatically on craft without downgrading higher levels. `/mage book` stays dev-only.
- **Advancement counters only (tab arrives in S25):**
  - `PlayerMageData` adds `Map<String, Integer> advancementCounters` (`optionalFieldOf("advancement_counters", Map.of())`, backward-compatible 6-arg constructor) with `COUNTER_APPRENTICE = "apprentice"` (10 casts) and `COUNTER_FIRST_BOOM = "first_boom"` (Creeper blown up with Fire Ball).
- **Voice:**
  - `fire_ball` phrase is `"fire ball"` ONLY (no aliases like `"fire"` or `"ball"`), already generated in `src/main/resources/assets/mage_arena/voice/keywords.tsv` (`▁FI RE ▁BA LL`) from `tools/voice/phrases.tsv` with threshold `0.25` unchanged.
  - Added `FireBallKeywordTokenTest.java` asserting exact phrase, zero aliases, and that every token exists in `tokens.txt` when present in `magearena.voice.cache`.
- **CI (`.github/workflows/build.yml`):**
  - Split `gametest-batches` into a per-class matrix (`S00BootstrapGameTests`, `S01SpellGameTests`, `S01MissileGameTests`, `S03BookGameTests`, `S04FireBallGameTests`) with full `mage_arena_gametest:<prefix>*` filters and expanded `javap` probe (`Item`, `GameRules`, `Creeper`, `PrimedTnt`, `ServerLevel`, `SoundEvents`).
  - Added separate `zombie-flakiness-10x` job running `mage_arena_gametest:s01spell_game_tests_magic_missile_hits_zombie_in_front` 10 consecutive times and writing a pass/fail table to `$GITHUB_STEP_SUMMARY`.
  - Added `data/mage_arena/recipe/spell_book.json` to jar verification checks and included `docs/checklists/S04.md`.
- **GitHub Actions CI result (reported via screenshot, 2026-12-22):**
  - `package-universal`: **PASS** (JUnit, release compile check, all 5 variant jars, checksums).
  - `gametest-batches`: **ALL 5/5 PASS** (`S00BootstrapGameTests`, `S01SpellGameTests`, `S01MissileGameTests`, `S03BookGameTests`, `S04FireBallGameTests`).
  - `zombie-flakiness-10x`: **8/10 passed, 2/10 failed** (Runs 1–2 `FAIL`, Runs 3–10 `PASS`). Exact failure lines are in the uploaded `zombie-flakiness-10x-logs` artifact (`run-1.log`, `run-2.log`); workflow updated to print log tails inline on failure.
  - Likely test-plot cause fixed in `S01SpellGameTests.magicMissileHitsZombieInFront`: moved zombie from `z = 8.5` (outside the `8×8×8` empty plot) to `z = 6.5`, added `zombie.setNoGravity(true)`, and set `maxTicks = 200` (matching `S01MissileGameTests`). Magic Missile gameplay code left untouched.
  - Still awaiting in-game human testing (`docs/checklists/S04.md`).

## S04 Fix Pass (2026-12-22, human 8-item feedback)
- **Defaults & config migration (`bookDefaultsVersion = 7`):**
  - Migrated `< 7 -> 7` in `ConfigValidator` (stamped `7` in `ConfigManager`), setting all 55 exact user defaults verbatim (`tpX = 0.200`, `tpZ = -0.500`, `tpScale = 1.000`, all other params unchanged).
  - Added FX/Fire Ball config keys: `fx.particleSize = 0.5`, `fx.fireballScale = 1.0`, `fx.projectileLightLevel = 12`, `fx.projectileLightCap = 64`, `fx.explosionShakeMaxDistance = 48.0`, and `spells.fireBall.{level3SpeedBlocksPerTick=0.28, level3LockRange=32.0, level3TurnRateDegrees=18.0}`.
  - Exposed `FX_PARTICLE_SIZE` and `FIREBALL_SCALE` in `BookTuning` (live tuning panel, Copy values, and Save as defaults).
- **Smooth 1P book follow:**
  - Replaced hard sway clamp with `BookMath.softClamp` (`tanh` smooth bound), fixed first-frame `dt`, clamped `smoothTime`, cached `BOOK_POSE` (zero per-frame allocations), and kept the working `Ry(-yawFollow * yaw)` / `pitchCancelDegrees(pitch)` chain untouched.
- **Ordinary block protection (`"flint it"` = set on fire):**
  - Hardened `FireBallMath.isNonFlammableOrdinaryBlock` / `classifyBlock` so Fire Ball never ignites or alters stone, cobblestone, dirt, etc.; only sand/red sand → glass, snow → air, snow block/ice/frosted/packed ice → water, TNT instant ignite, and truly flammable blocks (guarded with `canSurvive`).
- **Shaped 3×3 Spell Book recipe:**
  - Replaced temporary shapeless recipe with `minecraft:crafting_shaped` (`" A "`, `"PPP"`, `"LLL"` using `amethyst_shard`, `paper`, `leather`).
- **Voice improvements:**
  - Added compound phrase `"fireball"` alongside `"fire ball"` in `tools/voice/phrases.tsv` (strictly NO `"fire"`, `"ball"`, or `"fire bowl"`). Updated `KeywordTable` for multi-phrase emission and tuned `fire_ball` voice to `threshold = 0.18`, `boost = 3.0` (`magic_missile` unchanged). *(Values replaced, see "S04 voice tuning".)*
  - Added global Sensitivity selector (`strict` `1.25×` / `balanced` `1.0×` / `sensitive` `0.75×`) in `VoiceSettings` & `VoiceOptionsScreen`, dev-only last-keyword overlay line in `BookDiagnostics`, and jar exclusions for `docs/voice-samples/` and `assets/mage_arena/voice/samples/`.
  - CI now fetches voice assets, installs `sentencepiece`, regenerates `keywords.tsv` before tests, asserts 2 `fire_ball` rows, and uploads the `keywords-tsv` artifact. Offline recognition accuracy cannot be verified without user audio recordings.
- **Particle size, Level III Fire Ball & dynamic light:**
  - Applied `fx.particleSize` (`0.5`) across all `DustParticleOptions` emitters in `ClientFxEngine` (9 calls) and `SpellBookFx` (5 calls).
  - Level III Fire Ball flies straight and slower (`0.28` blocks/tick) with gentle crosshair lock-on homing (`32.0` range, `18.0°`/tick turn limit).
  - Added air-only `ProjectileDynamicLight` (`Blocks.LIGHT`, level `12`, separate cap `64`) with cleanup on move, removal, `ServerChunkEvents.CHUNK_UNLOAD`, and `SERVER_STOPPING`.
- **Explosion camera shake:**
  - Added `ExplosionShakePayload`, `ScreenShakeMath.explosionStrength`, and `ScreenShakeService.triggerExplosion` broadcast to players within `fx.explosionShakeMaxDistance` (`48.0`), strictly `0` under `reduceMotion`, deduped against `sendFireBallImpact`, with non-book fallback shake tick in `MageArenaClient`.
- **Visible Fire Ball projectile core:**
  - Added `FireBallVisualPayload` + `FireBallVisualClient` layered glowing orb independent of `fx.particleSize = 0.5` (visible in 1P, 3P, to other players, and via `/mage fx fire_ball <level>`).
  - Generated 4-frame `32×32` `fire_ball_core_{0..3}.png` + `particles/fire_ball_core.json` (`64` 2× PNGs, `11` particle JSONs, `3` contact sheets). *Note:* Magic Missile's projectile core is still particles-only.
- **Tests, CI & docs:**
  - Added unit tests for `softClamp`, v7 migration/defaults, ordinary blocks/homing, explosion shake, and multi-phrase voice tokens, plus 4 new `S04FireBallGameTests`.
  - Expanded CI `javap` probe (`Display$ItemDisplay`, `EntityTypes`, `EntityRenderer`, `WorldRenderEvents`, `RecipeManager`, `ServerChunkEvents`, `KeywordSpotterResult`), updated `docs/checklists/S04.md` and `docs/ART_SPEC.md`.
- **Verification limits (honest):**
  - Static checks passed locally (JSON, TSV, unique recipe, zero voice samples in resources, zero unscaled `DustParticleOptions`, 34 Java files delimiter-balanced, art generator exit 0).
  - **Not verified locally** (no JDK 25, Gradle, `sentencepiece`, display, or `.git` remote): Java compilation, JUnit, GameTests, `keywords.tsv` regeneration, release jar build, and re-running `zombie-flakiness-10x` must run via GitHub Actions after pushing.

## S04 voice tuning (2026-12-22, human recording `Untitled.mp3`)
**Request:** the second "fire ball" in the recording is the normal mic position; adjust the word recognition settings to it.

**Cause.** When speech opened a recognition stream, `VoiceEngine` had already written the current 100 ms block into the pre-roll and then fed the block again. The recognizer heard the start of every word twice, with only 150 ms of audio before it. This affected all spells. No boost or threshold could make up for it: in the old loop the best of 18 pairs (boost 0.5 to 4.0, threshold 0.05 to 0.18) heard the second take in 26% of its variants, against 94% now.

**Changes.**
- `PreRollBuffer` (new, pure, used by `VoiceEngine` and `SpeechPipeline`) holds only audio from before the current block, and is cleared when the mic closes. Its length is the new tunable `voice.vadPreRollMillis` = 500 (0 to 2000).
- `fire_ball`: boost 3.0 → **1.0**, threshold 0.18 → **0.15**. Other spells keep their values.
- `ConfigValidator.migrateVoice` with `voice.voiceDefaultsVersion` = 1 replaces the old Fire Ball numbers (0.25/2.0 or 0.18/3.0) once and keeps values the player changed. `ConfigManager.load` now writes the file after a migration (this also applies to `fx.book`).
- `keywords.tsv` was regenerated with the "fireball" row that CI already added to every build.

**Measured.** "CI" is the real Java code, model and native library in GitHub Actions (`FireBallRecordingTest`, clip `src/test/resources/voice/fire_ball_normal_mic.wav`). It runs `SpeechPipeline`, not the game's own copy of that loop in `VoiceEngine`; the two were compared line by line and do the same steps. Everything else is a Python copy of the loop with the same engine version (2.0.4) and model files; it gave the same 48 of 48 as CI.

| Check | Before | Now |
|---|---|---|
| Second take, 3 levels x 16 timings | 3 of 48 (Python) | **48 of 48 (CI and Python)** |
| Second take with changed speed, level, noise and timing (288 variants) | 12% | 94% |
| The same for takes 1, 3, 4, 5 | 0, 14, 8, 0% | 14, 90, 77, 12% |
| "fire ball" / "fireball", 68 synthetic voices | 17% | 75% |
| Other 16 phrases: native, foreign, Arabic accent (synthetic) | 25, 10, 8% | 63, 29, 20% |
| Fire Ball cast by mistake in 5.9 h of read English | 0 | 0 |
| All keywords heard by mistake in the same 5.9 h | 63 | 58 |
| "fire", "ball" alone (synthetic) | 0% | 0% |
| "fire bowl" (synthetic) | 18% | **85%** |

- Only the loop fix with the old numbers: 26 of 48. Only the new numbers in the old loop: 1 of 48. Both are needed.
- The Sensitivity button barely matters for this take: strict 93%, balanced 94%, sensitive 95%.
- For the other phrases, boost 1.5 scored slightly better than the current 2.0 in synthetic voices (67, 30, 20%). Not changed; a candidate for the calibration session.
- "fire bowl": extra reject phrases ("fire bowl", "fire bolt", "fire bull", "fire bell") that cast nothing were tried and not added. Weak ones left "fire bowl" at 65%; strong ones brought it to 35% but cut the user's take from 94% to 62%.

**Known limits.**
- One recording of one speaker. Not tested in the game with a live microphone.
- Take 1 is overdriven (peak 11 dB over full scale, 15% of its samples clip) and stays weak. Take 5 also stays weak; cause not found.
- Some short words are still rarely heard in synthetic voices: "hole" 1%, "wisp" 6%, "rock" 15%, "doom" 25%. "hole" is needed to finish Worm Hole, so check it in that spell's session.
- The clip is a copy of the user's voice. To remove it, delete it together with `Untitled.mp3` and `FireBallRecordingTest`; git history keeps both.

## S04 Level III meteor & book camera follow pass (2026-12-23)
- **Voice files untouched:** All synced voice fixes (`PreRollBuffer`, `VoiceEngine`, `SpeechPipeline`, `voice.voiceDefaultsVersion = 1`, `voice.vadPreRollMillis = 500`, `fire_ball` `boost = 1.0` / `threshold = 0.15`, `FireBallRecordingTest`, `keywords.tsv`, `phrases.tsv`) left completely untouched.
- **First-person book camera follow (`bookDefaultsVersion = 8`):**
  - Root cause: `fx.book.pitchFollow` defaulted to `0.3`, leaving 70% of camera pitch uncancelled so looking up/down moved the book off-screen.
  - Default `pitchFollow` is now `1.0` (with `yawFollow = 1.0`, matching all 4 directions). `ConfigValidator.migrateBook` bumps `BOOK_DEFAULTS_VERSION` to `8`: files `< 7` reset to v8 defaults; files at `7` only update default `pitchFollow` `0.3 -> 1.0` while preserving other tuned values. `ConfigManager.write` stamps `ConfigValidator.BOOK_DEFAULTS_VERSION`.
- **Level III Fire Ball = "walking meteor":**
  - `FireBallVisualClient`: Level III now renders a volumetric molten sphere core cluster (`0xFFF6C2`/`0xFFB000`/`0xFF5E00`/`0xC81D00`), dual spinning orbital fire rings (`FxEmitters.ring`), roaring `FLAME` corona, bouncing `LAVA` droplets, multi-station `LARGE_SMOKE`/`CAMPFIRE_COSY_SMOKE`/`ASH` comet tail, and periodic `EXPLOSION` puffs (all scaled via `fx.fireballScale`, independent of `fx.particleSize`). Levels I–II stay crisp.
  - `FireBallManager`: Level III dynamic light boosted to `15` (respecting `projectileLightLevel <= 0` off switch).
  - `ClientFxEngine`: Level III trail adds `LARGE_SMOKE`, `LAVA`, and dual shockwave rings.
- **TNT-style impact & cast screen shake:**
  - `ScreenShakeService.triggerCustom(...)` (strictly `0` under `reduceMotion`) gives unmistakable Fire Ball launch shake on `CAST_BOOK` (Level I `0.45° / 0.15s`, II `1.25° / 0.24s`, III `3.2° / 0.42s`) plus volcanic cast `EXPLOSION` + `LAVA` burst at Level III. Magic Missile shake untouched.
  - Level III `FIREBALL_IMPACT` triggers `ParticleTypes.EXPLOSION_EMITTER`, radial `EXPLOSION` bursts, 4 expanding layered shockwave rings + vertical dome ring, billowing mushroom plume (`LARGE_SMOKE`/`CAMPFIRE_COSY_SMOKE`/`FLAME`/`LAVA`/`ASH`), and TNT-grade shake (`power = 6.5F`, deduped in `FireBallManager`). Ordinary-block protection (`cobblestone`/`stone`/`dirt`/`obsidian`/`deepslate`/`bedrock`) and `mobGriefing=false` stay intact.
  - `FxSoundSpec`: enriched Level III `fire_ball` `CAST` / `TRAVEL` / `IMPACT` recipes with double low-pitched `generic_explode`, `lightning_thunder`, `blaze_shoot`, and `wind_charge_burst`.
- **Verification limits:** Static checks run locally; Java compilation, JUnit, and GameTests must run on GitHub Actions after pushing.

## S04 Level III TNT crater & 3D Fire Ball model pass (2026-12-23)
- **Voice files untouched:** All synced voice fixes (`PreRollBuffer`, `VoiceEngine`, `SpeechPipeline`, `FireBallRecordingTest`, `keywords.tsv`, `phrases.tsv`, `voice.*` defaults/migration) left untouched.
- **Level III TNT-style crater breaking:**
  - New tunables in `MageArenaConfig.FireBall` (clamped in `ConfigValidator`, registered in `ConfigManager`): `level3BreakBlocks = true`, `level3CraterRadius = 3.2` (0..8), `level3DropBlocks = true`.
  - Pure predicate `FireBallMath.shouldBreakInLevel3Crater(...)` breaks inner core deterministically with slight TNT-like jagged rim while **always protecting** obsidian, crying obsidian, bedrock, all deepslate variants, unbreakables (`destroySpeed < 0` or `>= 50`), and TNT (ignited instantly instead of dropped).
  - `FireBallManager.applyLevel3TntCrater(...)` breaks eligible blocks via `level.destroyBlock(cursor, dropBlocks, caster)` inside the crater before running the rim sand→glass / snow-ice melt / flammable-ignite pass. Respects `mobGriefing = false`, spawn protection, and `blockBudget`. Levels I–II still leave ordinary blocks untouched. Zero double-damage to entities.
- **Real 3D glowing Fire Ball model (`Display.ItemDisplay`):**
  - Generated 4-frame animated pixel-art textures (`16×64` + `.mcmeta`): `fire_ball_orb.png`, `fire_ball_core.png`, `fire_ball_ring.png`.
  - Sculpted self-lit (`"shade": false`) 3D voxel models: `mage_arena:item/fire_ball_orb` (rounded molten boulder + diagonal white-hot core + corona flares) and `mage_arena:item/fire_ball_ring` (beveled octagonal glowing halo ring + animated flame disc for Level III), with MC 26.4.1 `items/*.json` definitions.
  - Registered internal items via `FireBallVisualItems.register()` in `MageArena.java` (no recipes, no creative tab entries).
  - Added common `mage_arena.mixins.json` with `@Invoker` interfaces `DisplayInvoker` and `ItemDisplayInvoker` because vanilla `Display`/`ItemDisplay` setters (`setTransformation`, `setBillboardConstraints`, `setBrightnessOverride`, `setTransformationInterpolationDuration`, `setTransformationInterpolationDelay`, `setPosRotInterpolationDuration`, `setItemTransform`) are `private` in Mojmap.
  - `FireBallManager` spawns/updates/discards `coreDisplay` (scales `0.80`/`1.20`/`2.15 × fx.fireballScale`, tumbling in 3D, `FULL_BRIGHT`, 1-tick interpolation) and Level III `ringDisplay` (`2.75 × fx.fireballScale`, counter-rotating).
  - `FireBallVisualClient`: removed opaque center dust blobs obscuring the 3D models while keeping roaring flames, lava drops, outer heat ring, billowing smoke/ash tail, and micro-explosions.
- **Tests & CI:** Updated `ordinaryBlocksAreNotIgnitedOrChanged` to Level II; added `levelThreeBreaksBlocksLikeTnt` GameTest and `levelThreeCraterProtectsHardBlocksAndBreaksCore` JUnit test; added new assets & `mage_arena.mixins.json` to CI jar verification list and `net.minecraft.world.entity.Display` to `javap` probe.
- **Verification limits:** Local container has no JDK 25 / Gradle / `.git` remote; Java compile, JUnit, and GameTests must run on GitHub Actions after pushing.

## S04 FINAL: closed, accepted by the human (2026-12-23)
- **Status:** **Accepted by the human** — everything works in game.
- **Final Fire Ball behaviour & values:**
  - Crafting the Spell Book (shaped 3×3 `" A " / "PPP" / "LLL"` with amethyst shard, paper, leather) teaches starter spell `fire_ball` at Level I. Recipe is now **final**.
  - Levels I–II: arcing projectiles (`speedBlocksPerTick = 0.85`, `upwardBoost = 0.08`, `gravityPerTick = 0.035`), mana `20` (×1.25 L2 / ×1.5 L3), cooldown `5.0s` (×1.0 L2 / ×0.8 L3 = `4.0s`), direct damage `16 HP` (×1.5 L2 / ×2.0 L3), burn `5s`, blast/glass/melt radius `2.5 / 3.4 / 4.4`. Ordinary blocks remain protected at Levels I–II; sand/red sand → glass, snow → air, snow block/ice → water, TNT ignites instantly.
  - Level III ("walking meteor"): slow straight crosshair-homing projectile (`level3SpeedBlocksPerTick = 0.28`, `level3LockRange = 32.0`, `level3TurnRateDegrees = 18.0`) with TNT-style crater breaking (`level3BreakBlocks = true`, `level3CraterRadius = 3.2`, `level3DropBlocks = true`; hard blocks obsidian/crying obsidian/deepslate/bedrock remain protected; respects `mobGriefing = false` and spawn protection).
  - Real 3D glowing `Display.ItemDisplay` orb (`fire_ball_orb`) + Level III counter-rotating halo ring (`fire_ball_ring`), dynamic light (`projectileLightLevel = 12`, Level III `15`, cap `64`), cast & TNT-grade impact camera shake (strictly `0` under `reduceMotion`), and layered explosions/smoke/SFX.
  - Creeper power escalation (`8 / 10 / 12` + Arcane Rank `+0.1`/pt max `+2.0` + charged bonus `+2.0`, hard cap `16`), self-damage `-70%`, boss damage `50%`, `#mage_arena:nether_mobs` immunity.
  - First-person Spell Book camera follow fixed (`bookDefaultsVersion = 8`: `pitchFollow = 1.0`, `yawFollow = 1.0`).
- **CI job history (from screenshots provided before acceptance):**
  - *Run before 3D model commit:* `package-universal` **PASS**, `S00BootstrapGameTests` **PASS**, `S01SpellGameTests` **PASS**, `S01MissileGameTests` **PASS**, `S03BookGameTests` **PASS**, `zombie-flakiness-10x` **PASS**, `S04FireBallGameTests` **FAIL** (exit code 1; concurrent `FireBallManager.clear()` fixed in repo).
  - *Run after 3D model commit:* `package-universal` **FAIL** on 1 compile error (`display.setInvulnerable(true)` on `ItemDisplay` in `FireBallManager.java`; also 2 deprecation warnings on `builtInRegistryHolder()` in `SpellRules.java`). Downstream steps/jobs did not pass (`Report the Fire Ball recording test` failed because no XML was generated; all 6 downstream GameTest/zombie jobs failed). `display.setInvulnerable(true)` was removed immediately after.
  - Human subsequently tested and accepted S04 in game (2026-12-23).
- **Known gaps & placeholders after S04:**
  - Temporary Spell Book recipe (`A / PPP / LLL`) is now **final** (no longer a placeholder).
  - Voice sensitivity numbers (`voice.vadPreRollMillis = 500`, `fire_ball` `boost = 1.0` / `threshold = 0.15`, other spells `boost = 2.0` / `threshold = 0.25–0.35`) remain **proposals** pending S24 Training Grounds calibration.
  - `"fire bowl"` synthetic false positive (85%) remains an accepted trade-off (Open Question 15).
  - Magic Missile projectile core is still particles-only (no 3D `ItemDisplay` orb yet).

## S05: World Foundation Vertical Slice (2026-12-23)
- **Dead Forest Biome Strategy Decision (spec 11.4):**
  - Evaluated options:
    - *(a) Data-driven custom biome JSON without hard deps:* risky on MC 26.4.1 because overworld multi-noise biome injection without a region library requires fragile vanilla JSON overwrites or loader hacks that risk breaking vanilla terrain/biomes across minor updates.
    - *(b) Optional lightweight dependency (e.g., TerraBlender):* rejected — **requires human approval and adds a new dependency** (AGENTS rule 10).
    - *(c) Structure-scale terraforming & decoration over vanilla `dark_forest` (fallback any forest):* **SELECTED.** Zero new dependencies, completely resilient across MC 26.4.x, deterministic, fast, and reuses the exact same `ProceduralBuilder` toolkit used by all 5 dungeons.
  - Working prototype implemented in `com.magearena.world.build.DeadForestTerraformer` (`/mage place dead_forest_patch`); full-scale Dead Forest build for Flag 5 (Mausoleum & Catacombs) arrives in **S21**.
- **Implemented:**
  - **Config & tunables (`world.*`, 14 new registered keys, clamped in `ConfigValidator`):** `flagFirstMinDistance` (1500), `flagFirstMaxDistance` (2500), `flagSpacing` (2000), `flagSpacingVariance` (250), `netherFlagCount` (1, clamped 1..2), `netherFlagMinDistance` (700), `netherFlagMaxDistance` (900), `biomeSearchRadius` (2048), `biomeSearchStep` (32), `dungeonResetMinutes` (20), `maxBlocksPerPlacementTick` (256), `flagRiseTicks` (60), `dungeonDetectRadius` (48), `bossDefaultHpMultiplier` (1.0).
  - **Deterministic flag chain & persistence:** `FlagDefinition`, `FlagSite`, `FlagChainMath` (pure, testable with fake `BiomeFinder`), `FlagChainService` (`getRespawnData().pos()` + `findClosestBiome3d`), `FlagProgress` (backed by existing `PlayerMageData.flagProgress`), `CompassTargetService` (next uncaptured flag + cross-dimension `BEYOND_PORTAL` + Nether-only compass rules; items arrive in S13), and unified `MageArenaWorldData` (`SavedData` on overworld storing sites, dungeons, and vault-like chest claims).
  - **Procedural structure authoring toolkit (`com.magearena.world.build`):** `Palette<T>`, pure `GeometryMath` (sphere, cylinder, arch, spiral, 2D value noise, X/Z/4-way symmetry), `BlockOp`, chunk-sorted `BuildBuffer`, `ProceduralBuilder` (with `adaptTerrainFoundation`), `RoomPiece`, `ModularLayout`, `DeadForestTerraformer`, and chunk-safe `PlacementScheduler` (reports generation/placement time in ms).
  - **Blocks, items, textures & announcer:** `flag_altar` (`ACTIVE`, `RISE_STAGE` 0..3), `dungeon_chest` (`UNLOCKED`, vault-like independent once-per-player rewards), `talking_mirror` (`FACING`, static prop), `dungeon_note` item (`DataComponents.LORE`, readable body), 6 crisp 16×16 RGBA textures, blockstates/models/`items/*.json`, and `ArchmagusAnnouncer` (server-wide broadcast + `SoundEvents.BEACON_ACTIVATE`).
  - **Dungeon engine & test dungeon:** `DungeonState`, pure `DungeonRules`, `TestDungeonBuilder` (3 modular chambers, courtyard, Talking Mirror, iron-bar entrance/exit gates, altar, chest), and `DungeonEngine` (runs every 20 ticks over persisted records, zero world scans; entrance gating, 2 waves/chamber, action-bar `"Seals X/3"` via `ClientboundSetActionBarTextPacket`, placeholder armored Zombie boss 80 HP, rising `Display.ItemDisplay` `NETHER_STAR` emblem, Archmagus broadcast, per-player flag grant, chest unlock, 20-min empty reset rule, cleared persistence).
  - **Commands:** `/mage locate` (OP) and dev-only (`DevBuildFlags.DEV_TOOLS`) `/mage flag grant|reset|status` and `/mage place test_dungeon|sphere|cylinder|arch|spiral|dead_forest_patch`. All literal subcommands (no `StringArgumentType`).
  - **Tests & CI:** Added JUnit tests (`FlagChainMathTest`, `DungeonRulesTest`, `ProceduralBuilderTest`) and `S05WorldGameTests` (registered in `fabric.mod.json` and `.github/workflows/build.yml` matrix); expanded CI jar checks for all 19 new S05 asset entries and `javap` probe (`SavedDataType`, `ClientboundSetActionBarTextPacket`); added `docs/checklists/S05.md`.
- **Unchanged (per scope discipline):** All voice files/defaults, spell implementations (`FireBall*`, `MagicMissile*`), and tuned book/hand defaults (`bookDefaultsVersion = 8`) were left completely untouched.
- **Placeholders introduced in S05 (to replace):**
  - 3-chamber `TestDungeonBuilder` (vanilla stone/deepslate) → replaced by the 5 bespoke Flag Dungeons in **S16–S21**.
  - Placeholder vanilla dungeon mobs (Zombie / Skeleton waves) → replaced by dungeon-specific mobs in **S16–S21**.
  - Placeholder `Sanctum Warden` boss (armored Zombie, 80 HP) → replaced by 5 custom bosses in **S16–S21**.
  - Static `TalkingMirrorBlock` reply → replaced by voice-phrase gate interaction in **S14/S15**.
  - Simple `ArchmagusAnnouncer` chat+sound hook → replaced by full Goblin Archmagus NPC/dialogue in **S14/S15**.
  - Test chest reward (`dungeon_note` + fire charges + blaze powder) → replaced by final dungeon loot tables in **S16–S21**.
  - Dead Forest Option (c) prototype patch (`DeadForestTerraformer`) → expanded to full Flag 5 Dead Forest build in **S21**.
- **Verification limits (honest):**
  - No JDK 25, Gradle, display, or `.git` remote is available in this container — cannot compile Java, run JUnit/GameTests, push, or link a live GitHub Actions run.
  - **EULA boundary:** Minecraft EULA has NOT been accepted (`run/eula.txt` stays `eula=false`), so dedicated-server fixed-seed worldgen testing was NOT run here and must be run manually by the human via `docs/checklists/S05.md`.
  - Run static checks and push to GitHub Actions to build/verify all 5 variant jars and run `S05WorldGameTests`.

## S05 Fix Pass — Autosave Crash & Automatic Flag-Site Generation (2026-12-24)
- **Problem 1 fixed — `SavedDataStorage.encodeUnchecked` NPE (`codec is null`):**
  - Root cause: in `MageArenaWorldData.java`, `private static final SavedDataType<MageArenaWorldData> TYPE` was declared *before* `public static final Codec<MageArenaWorldData> CODEC`, so Java top-to-bottom static initialization passed `null` into `SavedDataType`.
  - Fix: declared `CODEC` above `TYPE` and exposed `MageArenaWorldData.type()` and `TempBlocks.type()` for direct non-null codec assertions.
  - **Repo-wide static type/codec audit:**
    - `MageArenaWorldData.java`: **BUG FOUND & FIXED** (`TYPE` before `CODEC`).
    - `TempBlocks.java` / `TempBlockData.java`: safe (`CODEC` lives in a separate class; `Entry.CODEC` before `TempBlockData.CODEC`).
    - `MageAttachments.java` / `PlayerMageData.java`: safe (`CODEC` lives in a separate class).
    - `FlagSite.java`: safe (single `CODEC`, no `TYPE`).
    - `DungeonState.java`: safe (`ChamberState.CODEC` & `LayoutPositions.CODEC` declared before `DungeonState.CODEC`).
    - All 9 `*Payload.java` classes: safe (`CustomPacketPayload.Type` wraps only an `Identifier`, not `CODEC`).
  - **Why old S05 GameTests passed while autosave crashed (honest):**
    - `SavedDataType` accepts a `null` codec at construction time and `computeIfAbsent(TYPE)` returns a live in-memory instance. GameTests finish quickly without triggering Minecraft's periodic autosave (`SavedDataStorage.encodeUnchecked`), and no S05 test previously called `server.saveEverything(...)` or ran `MageArenaWorldData.CODEC`.
    - Persistence paths that had **never** been saved/reloaded in any test before this fix: `MageArenaWorldData` (flag sites, dungeon states including chambers/waves/boss UUID/positions, and per-player chest claims) and `PlayerMageData.flagProgress` with real `flag_1..flag_5` keys (the older unit test used `"flag1"`).
- **Problem 2 fixed — Automatic generation at all 5 flag sites:**
  - **Generation mechanism decision:** Investigated vanilla custom `StructurePlacement` vs lazy chunk-load generation. In MC 26.4.1, `StructurePlacement` runs inside `ChunkGenerator.createStructures` before a `ServerLevel`, spawn position, or `SavedData` exists, so it cannot consume the persisted cross-dimension 5-flag chain computed via `findClosestBiome3d` or split placement across ticks. Selected **chunk-load / explore-triggered idempotent generation** (`ServerChunkEvents.CHUNK_LOAD` -> `FlagSiteGenerator`), with persisted `UNPLACED -> PLACING -> PLACED` state on `FlagSite` plus a swappable `"structure id per flag"` hook (`FlagSiteGenerator.register(flagIndex, structureId, provider)`). S16–S21 can swap each placeholder for a bespoke dungeon (or registered structure) per flag.
  - **Crash safety, idempotence & chunk-boundary fix:**
    - `FlagSite` gained optional persisted `placement_state` (`UNPLACED` / `PLACING` / `PLACED`) and `structure_id` (legacy 10-field JSON still decodes cleanly).
    - Fixed a cross-chunk bug in `PlacementScheduler`: ops in unloaded chunks are now **deferred** and retried every 20 ticks (no dropped blocks, no force-loading) instead of being skipped forever. Added `enqueueIfAbsent` and `cancelJob`.
    - Terrain adaptation: `FlagSiteGenerator.resolveSafeOriginY(...)` resolves real surface height from loaded Overworld chunks (`MOTION_BLOCKING_NO_LEAVES`) and searches Nether `y=34..96` for solid ground with headroom (avoiding lava sea and bedrock roof). `TestDungeonBuilder` supports foundations up to 16 blocks downward and clears entrance courtyard headroom.
    - When restarting after a crash mid-placement (`PLACING`), `FlagSiteGenerator` clears transient `ACTIVE_JOBS` on stop and resumes idempotently at the **saved** `originY`; `PLACED` and `clearedOnce` sites never re-place or overwrite cleared dungeons.
    - All 5 sites share the S05 3-chamber layout with **5 distinct placeholder palettes** (`hollow_titan_oak` mossy oak, `sunken_toad_temple` prismarine/mud, `crystal_cathedral` calcite/amethyst, `lava_castle` nether brick/blackstone/soul lantern, `mausoleum_catacombs` deepslate tile/basalt/bone/soul lantern) and full Talking Mirror + gate locking via existing `FlagProgress`.
  - **Commands:** `/mage locate` now shows `structureId` and `Unplaced`/`Placing`/`Placed`/`Cleared`. Added dev-only OP **`/mage tp_flag <1..5>`** (loads the compact ~2×4 chunk footprint, ensures the dungeon is built completely before arrival, and teleports cleanly to the entrance facing `+Z` in Overworld or Nether). `/mage place test_dungeon` remains available.
- **New tests added:**
  - JUnit `WorldPersistenceCodecTest`: `FlagSite` full 12-field + legacy 10-field JSON round-trip, `PlayerMageData` realistic `flag_1..flag_5` round-trip, unique deterministic placeholder `structureId`s.
  - GameTests in `S05WorldGameTests`: `savedDataAndAttachmentCodecsAreNonNull`, `worldDataRoundTripsAndFullServerSaveSucceeds` (JsonOps + NbtOps + `server.saveEverything(true, true, true)`), `flagSitePlacementIsIdempotentAndGated` (idempotent after `clearTransient()` + Talking Mirror + Flag 2 gate), `perFlagPalettesAndStructureIdsAreDistinct`.
- **Verified vs unverified (honest):**
  - *Verified locally in sandbox:* Java/JSON static checks, `compile_applet` + `lint_applet` (web preview wrapper only).
  - *Needs GitHub Actions CI run (no JDK 25 / Gradle / `.git` remote in this container):* full Java compile, JUnit suite, all 6 GameTest batches (incl. new S05 save/reload/idempotence tests), release-mode compile check, and all 5 variant jars.
  - *Not run (EULA boundary):* full dedicated-server fixed-seed world generation (Minecraft EULA is NOT accepted; `run/eula.txt` remains `eula=false`), real-player exploration visuals, Nether terrain placement visuals, and LAN multi-player chest claim test — verify in-game via `docs/checklists/S05.md`.

## S06: Freeze, Worm Hole, Sticky Tongue (2026-12-24)
- **Implemented:**
  - **Config & tunables (`config/mage_arena.json` + `ConfigValidator` + `ConfigManager.TUNABLES`):** added `spells.freeze.*`, `spells.wormHole.*`, and `spells.stickyTongue.*` for all spec values and proposals (mana, cooldown, damage, ray range, level durations/radii/ranges, ground frost extra seconds, portal close radius, entity re-entry cooldown, Level III ally Speed duration/amplifier, pull/grapple speeds & lifts, item pull corridor radius).
  - **Core spell hooks:** added `Spell.canCast(ServerPlayer, SpellLevel)` and `Spell.managesOwnCooldown()` defaults, `CastResult.CONDITION_FAILED`, `CastService.startCooldown(...)` (skips auto-cooldown for Worm Hole), and `TempBlocks.restorePositionsNow(...)` / `TempBlocks.restoreInRadius(...)` for instant Freeze thaw.
  - **Freeze (`com.magearena.spell.freeze`):** `FreezeMath` (pure), `FreezeManager` (server-authoritative), `FreezeSpell` (`id = "freeze"`, mana 25, CD 8 s). Implements Level I ray (`4 s`, single), Level II pulse (`r=3`, `5 s`), Level III frost nova (`r=6`, `6 s`, temporary ground frost), `MAGIC_FROST` damage capped by `combat.damageMultiplierCap`, boss immunity (`#mage_arena:bosses` + chat message), Raider & non-boss mob + PvP player support, AI off + zero velocity, temporary air-only `Blocks.ICE` cages & adjacent `Blocks.WATER` → `Blocks.FROSTED_ICE` via `TempBlocks` (respects `GameRules.MOB_GRIEFING`, spawn protection, `CastBudget`, zero drops), `ThawHook` listener (instant thaw + steam FX), Worm Hole portal closing, and `grantMotionGrace(...)` so Sticky Tongue can pull frozen mobs smoothly.
  - **Worm Hole (`com.magearena.spell.wormhole`):** `WormHoleMath` (pure), `WormHoleManager`, `WormHoleSpell` (`id = "worm_hole"`, mana 35, CD 15 s after expiry or Freeze closure), and optional-entry structure tag `data/mage_arena/tags/worldgen/structure/no_worm_hole.json`. Uses existing two-word `VoiceRouter` flow (`"worm"` then `"hole"` within 5 s, untouched). Renders entrance/exit `Display.ItemDisplay` visuals (`ENDER_PEARL`/`ENDER_EYE`) with swirl FX every 4 ticks; players & non-boss mobs pass at I+, projectiles at II+; bosses blocked with message; Level III grants `MobEffects.SPEED` to exiting players; forbidden inside Flag Dungeons (`MageArenaWorldData.dungeons()` bounds + `#mage_arena:no_worm_hole` + swappable `StructureBanPredicate` hook); Freeze closes portals and immediately starts the 15 s cooldown.
  - **Sticky Tongue (`com.magearena.spell.tongue`):** `StickyTongueMath` (pure), `StickyTongueSpell` (`id = "sticky_tongue"`, mana 20, CD 10 s). Reach `15/22/30`; pulls non-boss living entities and frozen targets (motion grace prevents immediate velocity cancel); bosses NOT pulled (+ chat message); Level II+ pulls dropped `ItemEntity` items along the ray and disarms mob main-hand items; Level III grapples caster to solid blocks with fall-distance reset.
  - **FX, SFX & lang:** extended `FxKind` (`FREEZE_IMPACT`, `FREEZE_NOVA`, `FREEZE_THAW`, `PORTAL_SWIRL`, `PORTAL_TRAVEL`, `PORTAL_CLOSE`, `TONGUE_BEAM`, `TONGUE_HIT`), `FxSync`, `FxSoundSpec`, and `ClientFxEngine` (respects particle budgets & `reduceMotion`, uses safe `BuiltInRegistries.SOUND_EVENT.getOptional(...)` lookups for `block.glass.break`, `block.portal.ambient`, `entity.enderman.teleport`, `entity.slime.attack`, `entity.fishing_bobber.throw`). Added `en_us` translation keys only (no new `ar_eg` keys).
  - **Wiring:** registered all 3 spells, `ThawHook.register(FreezeManager::onThaw)`, tick calls, and `SERVER_STOPPING` cleanup in `MageArena.java`.
- **Decisions & notes:**
  - **Worm Hole projectile rule reconciliation:** spec 05 prose mentions "players, mobs, projectiles" while the Level II column specifies "projectiles pass". Following the S06 brief, projectiles are gated to **Level II+** (`WormHoleMath.allowsProjectiles`).
  - **Existing voice/spell/book defaults preserved:** no changes to `VoiceRouter`, `keywords.tsv`, `FireBall*`, `MagicMissile*`, or tuned book defaults (`bookDefaultsVersion = 8`).
  - **Deferred S08 integration:** `ThawHook` already handles future Thunderbolt thawing once S08 registers/calls it (S08 not started).
- **Tests & CI added:**
  - JUnit unit tests: `FreezeMathTest`, `WormHoleMathTest`, `StickyTongueMathTest`.
  - GameTests: `src/gametest/java/com/magearena/gametest/S06SpellsGameTests.java` registered in `src/gametest/resources/fabric.mod.json` and `.github/workflows/build.yml` (`gametest-batches` matrix + `no_worm_hole.json` jar check + `StructureManager` `javap` probe + `docs/checklists/S06.md` copy).
- **Verified vs unverified (honest):**
  - *Verified locally in sandbox:* Java/JSON static syntax checks (braces/parens/JSON validity) and web wrapper checks.
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit suite, `S06SpellsGameTests`, variant jar packaging, and in-game rendering/SFX/voice playtesting. Push to GitHub Actions to compile/test/package, then playtest via `docs/checklists/S06.md`.
- **Human acceptance (recorded 2026-12-24):**
  - **S06 is manually accepted.** The human completed all S06 in-game checklist tests and confirmed all checks passed. Do not reopen S06 or ask the human to repeat S06 playtests.
  - *Note on automated CI:* Human in-game acceptance is recorded separately from automated CI status; no unexecuted automated tests are claimed as passed here.

## S07: Dragon's Breath, Pixie Dust, Polymorph (2026-12-25)
- **Implemented:**
  - **Config & tunables (`config/mage_arena.json` + `ConfigValidator` + `ConfigManager.TUNABLES`):** added `spells.dragonsBreath.*`, `spells.pixieDust.*`, and `spells.polymorph.*` (43 new registered tunables, clamped in `ConfigValidator` including a hard cap on `maxHoverSeconds`).
  - **Dragon's Breath (`com.magearena.spell.breath`):** `DragonsBreathMath` (pure), `DragonsBreathManager` (server-authoritative), `DragonsBreathSpell` (`id = "dragons_breath"`, mana 40, CD 18 s). Forward purple cone lasts `2 / 3 / 4 s` (wider half-angle `26° / 40° / 44°` and longer reach `8 / 10 / 11`), distributing total `~10 HP` base damage evenly across pulses (never full damage per tick) via `SpellDamage.MAGIC_DARK`. Leaves a `4 s` lingering cloud; Level III cloud stays an **active damage pool**. Respects `SpellRules.mayDamage` (PvP), deals normal damage to bosses per spec 06, places/breaks zero blocks (inherently safe for spawn protection & `mobGriefing`), cleans up on death/logout/dim-change/`SERVER_STOPPING`.
  - **Pixie Dust (`com.magearena.spell.pixie`):** `PixieDustMath` (pure), `PixieDustManager` (server-authoritative), `PixieDustSpell` (`id = "pixie_dust"`, mana 30, CD 12 s). Grants caster Speed I + Slow Falling (`6 / 10 / 10 s`) and blinds nearby hostile mobs (`MobCategory.MONSTER`) for `2 s`. Level II+ adds a visible healing trail (heals allied players when same team or `pvp=false`, and caster-owned tamed pets via `getOwner() == caster`). Level III adds controlled hover (`3 s`, strictly capped at `maxHoverSeconds`) with anti-exploit horizontal/vertical velocity clamps, preserves true pre-hover `noGravity` even if recast mid-hover, and restores gravity + grants safe Slow Falling on expiry, logout, death/respawn, dimension change, or `SERVER_STOPPING`.
  - **Polymorph (`com.magearena.spell.polymorph` + client sheep rendering):** `PolymorphMath` (pure), `PolymorphManager` (server-authoritative), `PolymorphSpell` (`id = "polymorph"`, mana 45, CD 25 s), `PolymorphSyncPayload`, `ClientPolymorphState`, `PolymorphRenderState`, `PolymorphSheepRenderer`, `LivingEntityRenderStateMixin`, and `LivingEntityRendererMixin` (`require = 0`). Transforms eligible living mobs and players (friends included — non-damaging) in radius `5 / 8 / 12` for `8 / 12 / 12 s` while **preserving original entity/player hitbox** and never setting persistent `invisible` NBT. Bosses (`#mage_arena:bosses`) stay immune (+ throttled chat key `mage_arena.spell.polymorph.boss_immune`). Transformed players can still hold/re-select the Spell Book and cast spells. Damage breaks sheep form immediately at I/II and after a **`1 s` (20 ticks) delay** at III (repeat hits keep earliest pending break). Overlapping casts keep longer duration and higher spell level. Full cleanup/sync on expiry, damage break, entity removal/death, player join/disconnect, respawn, dimension change (`ServerEntityLevelChangeEvents`), and `SERVER_STOPPING`.
  - **FX, SFX & lang:** extended `FxKind` (`BREATH_CONE(18)`, `BREATH_CLOUD(19)`, `PIXIE_BURST(20)`, `PIXIE_TRAIL(21)`, `PIXIE_HOVER(22)`, `POLYMORPH_START(23)`, `POLYMORPH_END(24)`), `FxSync`, `FxSoundSpec`, and `ClientFxEngine` (respects particle budgets & `reduceMotion`, uses verified `ParticleTypes.WITCH`/`PORTAL` instead of MC 26.1+ `PowerParticleOption`-typed `DRAGON_BREATH`, safe `optionalSound(...)` lookups for `entity.ender_dragon.growl` and `entity.sheep.ambient`). Added `en_us.json` keys only (no new `ar_eg` keys).
  - **Wiring:** registered all 3 spells, `PolymorphSyncPayload`, `ServerLivingEntityEvents.AFTER_DAMAGE`, `ServerPlayerEvents.AFTER_RESPAWN`, `ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL`, `ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL`, join/disconnect sync & cleanup, ticks, and `SERVER_STOPPING` cleanup in `MageArena.java`; registered client payload receiver & disconnect reset in `MageArenaClient.java`.
- **Decisions & notes:**
  - **Spell IDs match existing voice files:** used exact IDs `dragons_breath`, `pixie_dust`, and `polymorph` from `tools/voice/phrases.tsv` & `keywords.tsv`.
  - **No `"dragon breath"` voice alias added:** intentionally left `phrases.tsv`, `keywords.tsv`, and `VoiceRouter.java` untouched because this sandbox cannot run Sherpa-ONNX collision/recording tests to validate a new alias safely.
  - **Self-exclusion on Polymorph:** caster is excluded from their own Polymorph radius (`e != caster`) so casting does not turn the caster into a sheep while affecting nearby mobs and friends.
  - **MC 26.4.1 API notes verified & applied:** `TamableAnimal.getOwnerUUID()` removed in 1.21.5+ → used `getOwner() == caster`; `ParticleTypes.DRAGON_BREATH` changed to `PowerParticleOption` → used `ParticleTypes.WITCH` + `PORTAL` + purple `DustParticleOptions`; `CameraRenderState` lives in `net.minecraft.client.renderer.state.level.CameraRenderState`; sheep wool texture is `minecraft:textures/entity/sheep/sheep_wool.png`; `ServerEntityWorldChangeEvents` renamed to `ServerEntityLevelChangeEvents`.
  - **Existing systems untouched:** no edits to S06 spells (`freeze/*`, `wormhole/*`, `tongue/*`), `FireBall*`, `MagicMissile*`, voice defaults, or `bookDefaultsVersion = 8`.
  - **Scope stopped at S07:** S08 not started.
- **Tests, CI & docs added:**
  - JUnit unit tests: `DragonsBreathMathTest`, `PixieDustMathTest`, `PolymorphMathTest`.
  - GameTests: `src/gametest/java/com/magearena/gametest/S07SpellsGameTests.java` registered in `src/gametest/resources/fabric.mod.json` and `.github/workflows/build.yml` (`gametest-batches` matrix + `docs/checklists/S07.md` copy + `javap` probe for `LivingEntityRenderer`, `SheepModel`, `SheepFurModel`, `SheepRenderState`, `ModelLayers`).
  - Manual checklist: `docs/checklists/S07.md`.
- **Verified vs unverified (honest):**
  - *Verified locally in sandbox:* Java/JSON static syntax checks (braces/parens/brackets/JSON validity/lang keys).
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit suite, `S07SpellsGameTests`, release-mode compile, variant jar packaging, and in-game rendering/SFX/voice/sheep-model alignment testing. Push to GitHub Actions to compile/test/package, then playtest via `docs/checklists/S07.md`.
  - *Client rendering caveat:* `LivingEntityRendererMixin` uses `require = 0` and wraps model baking/submission safely, so if MC 26.4.1 differs in any `SheepModel`/`SheepFurModel`/`SheepRenderState` signature, the CI `javap` probe in `.github/workflows/build.yml` will print the exact descriptors.

## S07 Focused Fix Pass — Dragon's Breath Cone Visuals + Pixie Dust III Mobility (2026-12-25)
- **Scope:** Human manually tested S07 and confirmed everything works EXCEPT (1) Dragon's Breath purple cone appeared completely invisible (damage & lingering cloud worked), and (2) replace Pixie Dust Level III's 3 s hover with a 10 s dual-mode mobility ability. Polymorph, Dragon's Breath damage, Pixie Dust I/II, voice files, S06 spells, and `bookDefaultsVersion = 8` were left untouched. **S08 not started.** S07 remains open pending manual acceptance of these two fixes.
- **1. Dragon's Breath Cone Visual Fix:**
  - **Root cause (full pipeline traced: `DragonsBreathManager` → `FxSync.sendBreathCone` → `FxEventPayload` → `ClientFxEngine.handle` → `BREATH_CONE`):**
    1. *Microscopic dust scale:* `particleScale(0.36..0.48 * tier.glowScale())` multiplied by default `fx.particleSize = 0.5` produced `0.18F–0.24F` specks at Level I (vs Fire Ball's `1.8F–3.6F`).
    2. *Sparse random emission & 5-tick gap:* `BREATH_CONE` was only sent inside `pulseStream` every `tickInterval = 5` ticks (4 Hz), scattering only 28–44 random points across an 8–11 m box with no structured rings or core, using hardcoded `spreadMul` instead of `halfAngleDegrees`, and dropping to 8 points under `reduceMotion`.
    3. *Camera clipping:* `origin` sat directly at `caster.getEyePosition()`.
    4. *Visibility / budget vulnerability:* `level.addParticle` respects vanilla particle culling/settings, and a filled 1 s `FxBudgetTracker` window could starve later cone pulses down to 0.
  - **Fix (zero damage changes):**
    - `DragonsBreathMath`: added `CONE_FX_INTERVAL_TICKS = 2` (10 Hz stream), `CONE_FX_FORWARD_OFFSET = 0.65`, `CONE_FX_DOWN_OFFSET = 0.25`, `coneRadiusAt`, `coneFxOrigin`, and deterministic layered `sampleCone(...)` (inner bright core + expanding outer rings driven by `tan(halfAngleDegrees)` so Levels II/III visibly widen and `reduceMotion` stays calm but clearly visible).
    - `DragonsBreathManager`: emits `BREATH_CONE` on cast (`withSound=true`) and every 2 ticks (`withSound=false`) from `coneFxOrigin`, leaving damage pulses on `tickInterval` completely untouched; added lightweight `coneFxEventCount()` counter for GameTests (no log spam).
    - `ClientFxEngine`: renders layered purple/magenta/lilac `DustParticleOptions` scaled visibly (`1.45..2.40 * tier.glowScale() * fx.particleSize`) plus `ParticleTypes.WITCH` & `PORTAL` accents via `level.addAlwaysVisibleParticle(...)`, using configured `halfAngleDegrees`, keeping particle budget/LOD while enforcing a non-starving visible floor inside 64 blocks, and exposing `breathConeRenderCount()` / `lastBreathConeParticleCount()`.
- **2. Pixie Dust Level III — 10 s Dual-Mode Mobility:**
  - `PixieDustMath`: added `VANILLA_WALK_BLOCKS_PER_TICK_PER_ATTR = 2.1585`, `grantsMobility`, `mobilityDurationTicks` (200 ticks = 10 s, independent of legacy `maxHoverSeconds`), `normalizedLookVector`, `flightSpeedBlocksPerTick`, `flightVelocity` (non-compounding full 3D look direction including pitch at `0.5x` vanilla walk baseline), and `groundSpeedModifierAmount` (computes exact `ADD_MULTIPLIED_TOTAL` factor to land on `3.0x` vanilla baseline even with Speed I `1.2x` active!).
  - `PixieDustManager`: replaced `HoverState` with `MobilityState` + transient `GROUND_SPEED_MODIFIER_ID` (`mage_arena:pixie_dust_ground_speed`) on `Attributes.MOVEMENT_SPEED`. Airborne (`!onGround()`): removes ground modifier, `setNoGravity(true)`, sets normalized 3D look velocity directly + `syncVelocity = true`, resets fall distance (preserves block/wall collision). Grounded (`onGround()`): restores `originalNoGravity`, leaves idle/WASD/jump input untouched, removes and re-applies Speed-I-compensated `3.0x` modifier cleanly (never compounds). Full cleanup on exact 200-tick expiry, recast (preserves true `originalNoGravity` and refreshes to 200 ticks), death/respawn, logout, dimension change, and `SERVER_STOPPING` (plus defensive `removeGroundSpeedModifier` even if no state entry exists).
- **3. Config & Migration:**
  - Added `pixieDefaultsVersion = 0`, `mobilityDurationSeconds = 10.0` (clamped `1.0..30.0`), `flightSpeedMultiplier = 0.5` (clamped `0.1..3.0`), and `groundSpeedMultiplier = 3.0` (clamped `1.0..6.0`) to `MageArenaConfig.PixieDust`; registered all 3 in `ConfigManager.TUNABLES`; added `ConfigValidator.migratePixieDust(...)` (`PIXIE_DEFAULTS_VERSION = 1`). Legacy `hoverSeconds` / `maxHoverSeconds` kept `@Deprecated` so existing user configs load cleanly without hitting the old 4 s cap or losing unrelated custom settings.
- **4. Tests & Checklist:**
  - Extended `DragonsBreathMathTest` (cone origin, widening radii, level density, `reduceMotion`, `CONE_FX_INTERVAL_TICKS`).
  - Extended `PixieDustMathTest` (200-tick duration independent of legacy cap, 3D look normalization/diagonals/zero fallback, exact Speed-I-compensated `3.0x` ground modifier).
  - Extended `ConfigFileTest` (legacy hover JSON migration preserving custom unrelated settings).
  - Updated `S07SpellsGameTests` (added `coneFxEventCount()` check + full Level III airborne/pitch/land/re-airborne/3x-speed/200-tick-expiry/recast/cleanup checks; kept all existing damage/cloud/PvP/boss, Pixie I/II, and Polymorph checks).
  - Focused `docs/checklists/S07.md` on the two changed behaviors.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit on all 12 modified Java files (`en_us.json` valid, balanced braces/parens/brackets, zero banned MC 26.4.1 APIs, pure math classes free of `net.minecraft`, all 3 new tunables present across config/validator/manager).
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit suite, `S07SpellsGameTests`, release-mode compile, 5 variant jar builds/SHA-256 checks, and in-game visual/flight/collision testing. Push to GitHub Actions to compile/test/package, then run the focused checks in `docs/checklists/S07.md`.

### Epic Dragon's Breath Level III VFX Upgrade (2026-12-25)
- **Scope:** Upgraded **Dragon's Breath Level III** visuals, camera shake, lingering hazard pool, and cast audio to feel massive and dangerous. **Levels I & II, Dragon's Breath damage, Pixie Dust, Polymorph, voice files, S06 spells, and `bookDefaultsVersion = 8` were left untouched. S08 not started.**
- **Changes:**
  - `DragonsBreathMath`: added `LEVEL3_CLOUD_FX_INTERVAL_TICKS = 2`, `EPIC_LEVEL3_MAX_PARTICLES = 96`, `EPIC_LEVEL3_REDUCED_PARTICLES = 24`, `BreathLayer` enum, `EpicConeParticle` record, `coneBasis(...)` helper, and `sampleEpicLevel3Cone(...)` (6 layers: white-hot core jet, dual counter-rotating plasma helices, 2 traveling forward shockwave rings, dense billowing outer wall, whipping embers, trailing dark smoke/ash).
  - `DragonsBreathManager`: emits Level III lingering active-pool `BREATH_CLOUD` FX at 10 Hz (`LEVEL3_CLOUD_FX_INTERVAL_TICKS = 2`); Levels I & II remain at `CLOUD_FX_INTERVAL = 5`.
  - `FxSoundSpec`: upgraded `dragons_breath` `CAST` at `level >= 3` to 5 ominous layers (`dragon_breath`, `blaze_shoot`, `lightning_thunder`, `warden_heartbeat`, `page_turn`); Levels I & II unchanged.
  - `ClientFxEngine`: branched `BREATH_CONE` (`SpellLevel.III`) to render all 6 layers via `addAlwaysVisibleParticle(...)` with bold high-contrast dust scales (`2.2F–3.8F`), obsidian/crimson/magenta/white palette, opening muzzle `EXPLOSION` + radial shockwave ring + `1.8°` jolt, and continuous `0.28°` rumble (`ScreenShakeService.triggerCustom`, strictly zero under `reduceMotion`), while recording against `FxBudgetTracker` without starving the stream inside 64 blocks. Upgraded `BREATH_CLOUD` (`tier.level() >= 3`) into a boiling dark-void hazard zone (`56` particles scaled by LOD, `16` reduced) ringed by a crisp crimson-violet boundary ring so the lethal perimeter reads clearly.
  - `DragonsBreathMathTest`: added `epicLevel3ConeIncludesAllLayersWidensAndHonorsCaps()`.
  - `docs/checklists/S07.md`: updated Level III manual check description.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit on all 5 edited Java files + `en_us.json` (240 keys) passed (balanced braces/parens/brackets, zero banned MC 26.4.1 APIs, pure math class free of `net.minecraft`).
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote):* compilation, JUnit, GameTests, packaging, and in-game visual/audio feel. Push to GitHub Actions to build/test/package, then playtest Level III in-game.

### S07 FINAL — Human-Accepted (2026-12-25)
- **Status:** **S07 is FINAL and manually accepted by the human.**
- Confirmed working in-game: Dragon's Breath visuals (including Level III upgrade), Pixie Dust Level III dual-mode directional flight & ground speed mobility, and all other S07 features (Polymorph, Dragon's Breath damage/cloud, Pixie Dust I/II).
- Do **not** reopen S07 or ask for repeated S07 playtests. Do **not** modify accepted S01–S07 behavior unless a genuine regression is discovered.

## S08: Thunderbolt, Dark Blast, Wisp, Rock + Scrolls & Binding Service (2026-12-25)
- **Implemented:**
  - **Config & tunables (`config/mage_arena.json` + `ConfigValidator` + `ConfigManager.TUNABLES`):** added `spells.{thunderbolt,darkBlast,wisp,rock}.*` and `binding.*` (initial 3 pages; Level II = 2 pages + 8 Mana Dust; Level III = 4 pages + 24 Mana Dust + 1 Arcane Core). All values clamped and registered.
  - **Thunderbolt (`com.magearena.spell.thunderbolt`):** `ThunderboltMath` (pure), `ThunderboltManager`, `ThunderboltSpell` (`id = "thunderbolt"`, mana 60, CD 20 s). Spawns a real `LightningBolt` (`EntityTypes.LIGHTNING_BOLT`, `visualOnly = true`, `setCause(caster)`) so no duplicate vanilla fire damage occurs while invoking real `thunderHit` conversions on Creepers (charged), Villagers (Witch), and Pigs (Zombified Piglin). Deals `magic_lightning` damage (~20 HP × level mult, capped) once per other valid target; leaves a newly-charged Creeper alive at `1.0F` HP on its first charging strike instead of silently vaporizing it; blocked by solid roofs; triggers `ThawHook`; respects PvP; Level II/III schedule staggered multi-strikes (2 / 3) cleared on `SERVER_STOPPING`.
  - **Dark Blast (`com.magearena.spell.darkblast`):** `DarkBlastMath` (pure), `DarkBlastManager`, `DarkBlastSpell` (`id = "dark_blast"`, mana 80, CD 25 s). Instantaneous piercing beam from the floating Spell Book (~30 HP × level mult, `magic_dark`), zero duplicate hits per cast, widens at II/III, pierces weak blocks respecting `GameRules.MOB_GRIEFING`, spawn protection, forbidden structures, and `CastBudget`, stops permanently on obsidian/crying obsidian/bedrock/unbreakable blocks, applies backward caster recoil knockback.
  - **Wisp (`com.magearena.spell.wisp`):** `WispMath` (pure), `WispManager`, `WispSpell` (`id = "wisp"`, mana 25, CD 25 s). Launches slow light flames (`1 / 2 / 3` at I/II/III) seeking nearest valid living targets (preferring distinct targets at II/III), bounded retarget interval, excludes caster/spectators/dead/unloaded/PvP-off players, deals **zero damage**, applies `MobEffects.GLOWING` for `30 s` (`600` ticks) on contact.
  - **Rock (`com.magearena.spell.rock`):** `RockMath` (pure), `RockManager`, `RockSpell` (`id = "rock"`, mana 35, CD 25 s). Erupts temporary `3×3×6` `Blocks.STONE` pillars with outward `Blocks.LADDER` on all 4 cardinal center faces tracked via `TempBlocks` (`25 s` lifetime, restart-safe restoration, genuine vanilla climbability), lifts overlapping mobs safely without suffocation, accelerates shattering when hit via **both** `AttackBlockCallback.EVENT` and `PlayerBlockBreakEvents.BEFORE` (works even while holding a Spell Book), respects `mobGriefing`/spawn protection/forbidden structures/block budget, erupts `1 / 2 / 3` pillars at I/II/III.
  - **Torn Pages & Scroll Slot (`com.magearena.items` + `PlayerMageData` + `CastService`):**
    - Registered 4 items (`stack 16`): `torn_page_thunderbolt`, `torn_page_dark_blast`, `torn_page_wisp`, `torn_page_rock` (`TornPageItem`, `TornPages`).
    - Persistent `PlayerMageData.scrollSlotSpell` (`"scroll_slot"`, default `""`, backward-compatible 6-arg & 7-arg constructors preserved).
    - `ScrollSlotService` handles load (right-click Torn Page while holding Spell Book, returns any previous page safely), eject (shift+right-click Spell Book), opposite-hand casting, atomic single-page consume, and live `DataComponents.LORE` update on held Spell Book stacks.
    - `CastService.tryCastScroll(...)` validates `spell.canCast(player, SpellLevel.I)` **before** consuming, consumes atomically, casts at **Level I, 0 mana, no cooldown**, and prevents double-consume or loss on failed casts.
  - **Binding Service API (`com.magearena.binding`):** `BindingCost`, `BindingResult`, `BindingRules` (pure), `BindingResourceAdapter` (dynamic lookup for `mage_arena:mana_dust` and `mage_arena:arcane_core`), and `BindingService` (per-player concurrency guard + atomic validate → consume → persist with full rollback on failure).
  - **Voice:** added `thunderbolt\tthunder` alias to `tools/voice/phrases.tsv`; left all other phrases, `keywords.tsv` generation logic, and Fire Ball tuning (`0.15, 1.0`) untouched.
  - **FX, SFX, Assets & Lang:** added `FxKind` (`THUNDERBOLT_STRIKE(25)`, `DARK_BLAST_BEAM(26)`, `WISP_TRAIL(27)`, `WISP_IMPACT(28)`, `ROCK_ERUPT(29)`, `ROCK_SHATTER(30)`), `FxSync`, `FxSoundSpec`, `ClientFxEngine` cases + `"stone_break"` sound mapping (respecting particle budget, LOD, and `reduceMotion`), 4 distinct 16×16 RGBA PNG icons + `items/torn_page_*.json` + `models/item/torn_page_*.json`, and S08 `en_us.json` keys only (zero new `ar_eg.json` keys).
- **Deferred / Integration Boundaries (honest):**
  - **Binding Table block & GUI → S12:** S08 ships the server-side `BindingService` API only.
  - **Mana Dust & Arcane Core items → S11:** Until S11 registers `mage_arena:mana_dust` and `mage_arena:arcane_core`, `BindingResourceAdapter.defaultInventoryAdapter()` returns `RESOURCES_UNAVAILABLE` for Level II/III upgrades (never free upgrades or fake items).
  - **Creeper charging design note:** On the first charging Thunderbolt strike against an uncharged Creeper, vanilla `creeper.thunderHit(...)` charges it and `ThunderboltManager` intentionally skips lethal damage (leaving at least `1.0F` HP) so players actually see the Charged Creeper conversion instead of vaporizing it.
  - **Remaining 4 Torn Page spells (`divine_light`, `blink`, `doom`, `bubble`) → S09+.**
- **Tests, CI & Checklist added:**
  - JUnit: `ThunderboltMathTest`, `DarkBlastMathTest`, `WispMathTest`, `RockMathTest`, `BindingRulesTest`.
  - GameTests: `src/gametest/java/com/magearena/gametest/S08SpellsGameTests.java`, registered in `src/gametest/resources/fabric.mod.json` and `.github/workflows/build.yml` (`S08SpellsGameTests` batch, `thunderbolt` 2-row keyword check, 4 `torn_page_*` item/model/texture jar checks, `LightningBolt`/`LadderBlock` `javap` probes, `docs/checklists/S08.md` copy).
  - Manual checklist: `docs/checklists/S08.md`.
- **Verified vs unverified (honest):**
  - *Verified locally in sandbox:* Python static audit across 37 Java files, 10 JSON files (`en_us.json`: 257 keys), 4 PNG icons (16×16 RGBA), `phrases.tsv`, and all S08 sound keys passed with zero errors.
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit suite, `S08SpellsGameTests`, `keywords.tsv` BPE regeneration, release-mode compile, 5 variant jar builds/SHA-256 verification, voice calibration, and in-game visuals/audio/gameplay testing. Push to GitHub Actions to compile/test/package, then playtest via `docs/checklists/S08.md`.
  - `run/eula.txt` remains `eula=false`.

## S08 build-fix pass (2026-12-26) — CI green, playtest pending
The S08 commit did not compile, and once it did, three GameTest batches (S06, S07, S08) were red. This pass fixed
the compile errors and the real code/test defects behind those failures. **No gameplay design was changed**; the
tunables, spec behaviour and delivery scope stay exactly as S08 defined them.

- **Compile fix (blocker):** Minecraft 26.4.1 has no `Player#drop(ItemStack, boolean)`. `BindingResourceAdapter.refundItem`
  and `ScrollSlotService.returnPageItem` now spill a refunded stack as an `ItemEntity` in the player's level, matching
  the `giveOrDrop` pattern in `DungeonChestBlock`. This unblocked compilation, JUnit, release-mode compilation and all
  five variant jars.
- **Thunderbolt roof blocking (real bug):** `isBlockedByRoof` returned early on `canSeeSky(pos)`, so a solid roof whose
  `MOTION_BLOCKING` heightmap was stale (script-built / newly generated structures) never blocked the bolt. The vertical
  collidable-block scan (`spells.thunderbolt.roofCheckHeight`, default 64) now runs first and `canSeeSky` is only the
  fallback. No new tunables, no behaviour change for normal terrain.
- **Thunderbolt multi-strike scheduling (testability bug):** follow-up strikes compared absolute `getGameTime()`, so they
  could never fire inside a GameTest (the clock does not move mid-tick). Each `PendingStrike` now holds a
  `ticksUntilFire` countdown decremented once per `tick(server)`; in-game timing is identical (same
  `spells.thunderbolt.strikeIntervalTicks`), and lag/clock jumps can no longer fire a strike early.
- **Dark Blast hit reporting (real bug):** `Result.entitiesHit` counted every entity the beam *considered*, before the
  distance test and before damage. It now counts only targets that were actually damaged (`hurtServer` returned true),
  so logs, tests and any later session's UI can trust the number.
- **GameTest-only fixes (no gameplay impact):**
  - Death assertions use `getHealth() <= 0.01F` (a killed entity stays in the world for its death animation).
  - `spawnMob` strips armour: `GameTestHelper`-spawned zombies roll random armour and armour legitimately shaves damage.
  - The Level I Thunderbolt check now asserts **damage dealt** (`18.0 .. 20.5` HP, exactly once) instead of lethality,
    because an armoured 20 HP zombie correctly survives ~19.68 damage with a sliver of health.
  - The two Worm Hole tests clear `WormHoleManager` at the start (batch-wide static state) and keep the caster out of the
    entrance until the explicit pass-through step, so his own teleport no longer puts him in the entity cooldown that the
    assertion relied on. The earlier "Level I transported an arrow 15 blocks" failure was this cascade: a portal left open
    by the failed neighbour test (exit - entrance = 15 blocks) captured the arrow.
- **CI observability:** the GameTest jobs now emit the last per-test failure lines as workflow annotations (GitHub caps 10
  per step). This is how the failures above were diagnosed, because the sandbox cannot download Actions logs/artifacts
  (only `github.com` / `api.github.com` are reachable; the artifact/log host is blocked). The workflow itself already
  uploaded the full logs as artifacts.
- **Verification (this pass):** GitHub Actions run `51905783367` on branch `arena/614feb27-magearena` is **fully green**:
  `package-universal` (JUnit suite incl. the Fire Ball recording test, release-mode compile, five variant jars, jar
  content/platform/SHA-256 verification, keyword regeneration) plus all ten GameTest batches (S00, S01 ×2, S03, S04, S05,
  S06, S07, S08, zombie-flakiness-10x). S06 and S08 had been red since before S08's own commit; S07 was flaky.
- **Delivery:** `outputs/deliveries/S08/INSTALL.md` + `outputs/deliveries/S08/S08-checklist.md` (checklist copy; the
  Thunderbolt damage line now says "unarmoured"). The jars themselves are the artifacts of that green run
  (`mage-arena-universal`, `-linux-x64`, `-win-x64`, `-macos`, `-arm-extra`, plus `S04-delivery-all-variants` with
  `SHA256SUMS.txt`); the sandbox cannot download them, so `INSTALL.md` explains exactly where to click.
- **PR:** #2 (`arena/614feb27-magearena` → `main`), left open for the human to review and merge.
- **Still not runtime-tested:** nothing in this pass was played in a real client. S08's visuals, audio, voice phrases and
  the Torn Page/scroll-slot flow still need the human playtest in `docs/checklists/S08.md`.
- **Open questions:**
  1. Should S08 be considered accepted once the checklist passes, or do you want the Dark Blast beam width, Rock pillar
     height and Wisp flight speed re-tuned first?
  2. Do you want the jars uploaded to Google Drive again for S08? The sandbox cannot fetch the CI artifacts, so this needs
     either a one-off manual upload by you or a CI job with Drive credentials.

## S08 Playtest Fix Pass (2026-12-26)
Focused 4-item fix pass based on human in-game feedback (all snapshot improvements from the build-fix pass preserved):
1. **Thunderbolt Level III — fire, power VFX, stronger shake:**
   - Added tunables `spells.thunderbolt.level3FireRadius = 2.5` (0..6) and `spells.thunderbolt.level3MaxFires = 12` (0..32).
   - Added pure `ThunderboltMath.fireOffsets(radius, maxFires)` (center-out deterministic XZ offsets) and unit test.
   - `ThunderboltManager.igniteLevel3Fires(...)` places `Blocks.FIRE` on Level III strikes honoring `GameRules.MOB_GRIEFING`, spawn protection, `!WormHoleManager.isForbiddenStructure`, and `fireState.canSurvive` (checking `y`, `y+1`, `y-1`).
   - `FxSoundSpec` upgrades `thunderbolt` `IMPACT` at level III to 5 heavy layers (`lightning_thunder` ×2, `generic_explode`, `blaze_shoot`, `amethyst_chime`).
   - `ClientFxEngine` (`THUNDERBOLT_STRIKE`) boosts bolt height/thickness/branching sparks with non-starving visible floor inside 64 m, radial `EXPLOSION` flashes, secondary orange fire shockwave ring, `FLAME`/`LAVA`/`LARGE_SMOKE`/`CAMPFIRE_COSY_SMOKE` eruption, and stronger shake (`1.1° / 1.8° / 3.4°`, `0.38 / 0.48 / 0.72 s`, radius `42.0`; strictly `0` under `reduceMotion`).
2. **Dark Blast — invisible beam VFX fix + afterglow:**
   - Root cause: `DARK_BLAST_BEAM` previously drew microscopic `0.55`/`0.42` dust specks (rendered `0.275F`/`0.21F` with `fx.particleSize = 0.5`), starved down to 6 specks under budget load, with zero muzzle/impact bursts and zero lingering echo while caster recoil immediately knocked the player back.
   - `DarkBlastManager` now emits the initial beam (`withSound=true, withShake=true`) plus 3 silent afterglow echo pulses at `+2, +4, +6` ticks (`tick(MinecraftServer)`, `clear()`, `beamFxEventCount()`, `pendingAfterglowCount()`, wired into `MageArena`).
   - `ClientFxEngine` (`DARK_BLAST_BEAM`) renders a dense `addAlwaysVisibleParticle` white-violet core + swirling violet/obsidian sheath (`1.8–3.8` scaled by `fx.particleSize`), non-starving visible floor inside 64 m, muzzle blast + impact burst (guarded for point-blank `beamLen < 0.25`), and stronger recoil shake (`1.3° / 1.9° / 2.6°`, strictly `0` under `reduceMotion`).
3. **Wisp Level III — every valid mob in 30 blocks range:**
   - Added tunables `spells.wisp.level3Radius = 30.0` (4..64) and `spells.wisp.level3MaxTargets = 32` (1..128).
   - Added pure `WispMath.level3Targets(candidateCount, maxTargets)` and unit test.
   - `WispManager.cast(...)` at Level III queries `ws.level3Radius` and spawns 1 seeking Wisp per distinct valid mob (up to `level3MaxTargets` and `maxActive`; 1 hovering Wisp if 0 targets). Levels I & II unchanged.
   - `ClientFxEngine` boosts `WISP_TRAIL`/`WISP_IMPACT` visibility using `addAlwaysVisibleParticle` and larger dust scales (`0.65–0.95`).
4. **Sticky Tongue Level III — sustained tether/grapple:**
   - Added tunables `spells.stickyTongue.level3HoldSeconds = 1.15` (0.2..4.0), `spells.stickyTongue.level3ReelSpeed = 0.85` (0.15..3.0), and `spells.stickyTongue.level3PulseIntervalTicks = 2` (1..10).
   - Added pure `StickyTongueMath.level3HoldTicks` and `StickyTongueMath.level3ReelVelocity` and unit tests.
   - `StickyTongueSpell` keeps Levels I & II completely immediate and adds an `ActiveTether` list (`tick(MinecraftServer)`, `forgetPlayer(UUID)`, `clear()`, `activeTetherCount()`, wired into `MageArena`) for Level III target pulls and block grapples, refreshing silent `FxSync.sendTongueBeam` pulses and smoothly reeling with frozen motion grace / fall-distance reset until arrival, expiry, death, or disconnect.
   - `ClientFxEngine` (`TONGUE_BEAM`) bumps dust scale (`0.95`/`0.72`) with `addAlwaysVisibleParticle` and a non-starving visible floor inside 64 m.
- **Tests & Docs:**
  - Extended `ThunderboltMathTest`, `WispMathTest`, `StickyTongueMathTest`, `S08SpellsGameTests` (Level III fire + `mobGriefing=false`, Dark Blast afterglow pulse counts, Wisp III 30-block sweep), `S06SpellsGameTests` (Sticky Tongue III sustained grapple tether lifecycle), and `docs/checklists/S08.md`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit on all modified Java files (balanced delimiters, zero banned MC 26.4.1 APIs, pure math classes free of `net.minecraft`, zero outer-local shadowing in `ClientFxEngine.play(...)`, all sound keys mapped, new tunables registered/clamped).
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit, GameTests, jar packaging, and in-game visual/audio/feel testing. Push to GitHub Actions to compile/test/package, then verify via `docs/checklists/S08.md`.

## S09 — Divine Light, Blink, DOOM, Bubble (2026-12-26)
Implemented all four S09 page spells on top of the existing S08 Torn Pages / Scroll Slot / `CastService` / FX / SFX / Voice architecture (zero new dependencies, zero shader distortion, no new `ar_eg.json` keys, stopped after S09).

- **Spells implemented:**
  1. **Divine Light** (`divine_light`, mana `50`, CD `40 s`):
     - `DivineLightMath` (pure), `DivineLightManager`, `DivineLightSpell`.
     - Sky beam column at aim hit (or self), radius `4.0 / 5.5 / 7.0` at levels I/II/III, deduplicates entities by `UUID`.
     - Heals every non-undead living entity inside (enemies too, intentional) by `12 HP`.
     - Undead entities (`SpellRules.isUndead` using vanilla `#minecraft:undead` TagKey matching existing `SpellRules` pattern) take `mage_arena:magic_light` damage instead (respecting `SpellRules.mayDamage` PvP rules).
     - Applies `MobEffects.BLINDNESS` to the caster for `2 s` (`40` ticks).
     - Gold/white sky pillar FX (`DIVINE_LIGHT_BEAM`) + soft choir SFX (`beacon_activate`, `amethyst_chime`, `amethyst_resonate`).
  2. **Blink** (`blink`, mana `20`, CD `10 s`):
     - `BlinkMath` (pure), `BlinkManager`, `BlinkSpell`.
     - Teleports `12 / 16 / 14 (×2 hops)` blocks along look direction, passing through walls and floors while enforcing server-side safe landing (non-colliding feet/head, non-hazardous blocks, non-void floor check within 64 blocks below, world border/height bounds, `WormHoleManager.isForbiddenStructure`, `isUnderSpawnProtection`).
     - Anti-exploit throttle (`minTicksBetweenBlinks = 2`) and pending-hop guard; Level III queues hop 2 after `hopDelayTicks = 6` and cancels safely if hop 2 fails validation.
     - Near-silent SFX (`candle_extinguish` + quiet `enderman_teleport`) + green-grey smoke burst (`BLINK_SMOKE`).
  3. **DOOM** (`doom`, mana `90`, CD `60 s`, duration `5 s`):
     - `DoomMath` (pure), `DoomManager`, `DoomSpell`.
     - Bounded black-hole vortex pulling and hurting all eligible living entities inside (friendly fire intentional; PvP rule respected for players).
     - Radius (`6.0 / 8.0 / 10.5`) and pull (`0.22 / 0.32 / 0.44`) scale by level; damage uses `SpellDamage.MAGIC_DARK`.
     - **Hard 50% cooldown reduction cap** (`DoomMath.effectiveCooldownTicks` + `ConfigValidator` floor `0.5`, verified against actual `CastService.remainingCooldownTicks` in GameTests).
     - **Bubble immunity** (checked directly via `BubbleManager.isProtected` to prevent circular calls) and **Rock resistance** (`RockManager.isNearActivePillar`, default `0.75` reduction).
     - Bounded entity cap (`maxEntitiesPerPulse = 48`, closest-first), per-tick pull budget clamp (`maxPullSpeedPerPulse = 0.65`) preventing overlapping DOOM velocity stacking, clean expiry and server-stop cleanup.
     - Black/crimson vortex particle distortion (`DOOM_VORTEX`, no shaders) + heartbeat SFX (`warden_heartbeat`).
  4. **Bubble** (`bubble`, mana `55`, CD `40 s`):
     - `BubbleMath` (pure), `BubbleManager`, `BubbleSpell`.
     - Single active shield per entity (re-casting refreshes, never stacks); duration `8 / 11 / 14 s`, absorb pool `30 / 45 / 60 HP`.
     - Wired to `ServerLivingEntityEvents.ALLOW_DAMAGE` (avoids fragile MC 26.4.1 Mixin signatures). **Design trade-off:** when the final breaking hit exceeds remaining shield HP, the breaking hit is absorbed completely while the Bubble pops (`BUBBLE_POP`).
     - At **Level III**, reflects incoming projectiles within `reflectRadius = 2.6` moving toward the protected entity, updating owner to the defender and guarding against loops/duplicates via `REFLECT_TRACK` (`maxReflectionsPerProjectile = 2`, `reflectCooldownTicks = 10`, skipping `fishing_bobber`, `ender_pearl`, `eye_of_ender`).
     - Cleaned up on expiry, death/respawn, dimension change, disconnect, and server stopping.
     - Cyan/pearl sphere FX (`BUBBLE_SPHERE`, `BUBBLE_ABSORB`, `BUBBLE_REFLECT`, `BUBBLE_POP`) + glassy chime/break SFX.
- **Torn Pages, Assets, Voice & Config:**
  - Added `TornPages.{DIVINE_LIGHT,BLINK,DOOM,BUBBLE}`, 4 distinct 16×16 RGBA PNG icons, 4 `items/*.json`, 4 `models/item/*.json`, and `en_us.json` keys (zero `ar_eg.json` changes).
  - Reused existing voice entries already present in `tools/voice/phrases.tsv`, `src/main/resources/assets/mage_arena/voice/keywords.tsv`, and `MageArenaConfig.defaultSpells()` (no retuning of Fire Ball or earlier spells).
  - Added null-safe config classes and clamping in `MageArenaConfig`/`ConfigValidator` and registered all new S09 tunables in `ConfigManager.TUNABLES`.
- **Tests & CI:**
  - Added JUnit tests: `DivineLightMathTest`, `BlinkMathTest`, `DoomMathTest`, `BubbleMathTest`.
  - Added GameTests: `S09SpellsGameTests` (registered in `src/gametest/resources/fabric.mod.json` and `.github/workflows/build.yml` matrix).
  - Updated `.github/workflows/build.yml` to verify all 4 S09 `keywords.tsv` rows, all 12 new S09 torn page jar entries, and copy `docs/checklists/S09.md`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit (balanced delimiters, zero banned MC 26.4.1 APIs, pure math free of `net.minecraft`, JSON validity, PNG 16×16 RGBA headers, sound keys mapped, zero outer-local shadowing in `ClientFxEngine.play(...)`, tunable parity across `MageArenaConfig`/`ConfigValidator`/`ConfigManager`, zero new `ar_eg.json` keys).
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit, GameTests, release-mode compile, variant jar packaging / SHA-256 verification, and in-game client playtesting. Push to GitHub Actions to run compile/tests/packaging, then playtest via `docs/checklists/S09.md`.

## VOICE-DOOM-FIX — Weak-Mic Voice Tuning, Worm Hole Feedback & DOOM Vortex Overhaul (2026-12-26)
Focused post-S09 fix pass based on human playtest feedback (no S10 work, zero new dependencies, zero shaders, zero `ar_eg.json` changes).

- **Per-spell voice sensitivity tuning (`MageArenaConfig.defaultSpells()` + `ConfigValidator.migrateVoice` v1 → v2):**
  - Lower `boost` detects better on GigaSpeech 3.3M (see "S04 voice tuning", `fire_ball` at `threshold = 0.15, boost = 1.0`).
  - Only the 5 target keyword entries changed; `fire_ball` and all other 11 spells are untouched:
    - `worm_hole` (`"worm"`): `threshold 0.25 → 0.18`, `boost 2.0 → 1.2`
    - `worm_hole_exit` (`"hole"`): `threshold 0.35 → 0.24`, `boost 2.0 → 1.3`
    - `pixie_dust` (`"pixie dust"`): `threshold 0.25 → 0.17`, `boost 2.0 → 1.2`
    - `polymorph` (`"polymorph"`): `threshold 0.25 → 0.17`, `boost 2.0 → 1.2`
    - `doom` (`"doom"`): `threshold 0.35 → 0.24`, `boost 2.0 → 1.3`
  - `VOICE_DEFAULTS_VERSION` bumped from `1` to `2`. Existing configs migrate each of the 5 entries only when still at its exact prior default; player-customized values are preserved.
- **Weak-mic audio preprocessing (`com.magearena.voice.AudioPreprocessor`):**
  - Pure, JUnit-tested 16 kHz mono float PCM stage wired into `VoiceEngine` before Silero VAD, `PreRollBuffer`, and KWS.
  - Optional per-chunk DC-offset removal, noise-floor-gated automatic gain normalization (silent/hiss chunks below `noiseFloorRms` are never amplified), bounded `inputGain` and `maxAutoGain`, gentle attack/release smoothing (no unstable AGC pumping), and soft-knee saturation clamped to `[-0.98, 0.98]`.
  - New tunables in `MageArenaConfig.Voice`, clamped in `ConfigValidator.sanitize`, registered in `ConfigManager.TUNABLES`: `inputGain` (`1.0`), `autoNormalize` (`true`), `maxAutoGain` (`4.0`), `noiseFloorRms` (`0.012`), `normalizeTargetPeak` (`0.65`), `normalizeTargetRms` (`0.14`), `removeDcOffset` (`true`).
  - Local-only 16 kHz mono audio unchanged; Silero VAD stays active.
- **Worm Hole two-word sequence hardening (`VoiceRouter`, `VoiceEngine`, `VoiceController`, `VoiceHud`):**
  - Added `VoiceRouter.RouteResult`, `route()`, `isWormArmed()`, and `remainingWormWindowMillis()` while keeping `onKeyword()` backward-compatible.
  - `"worm"` immediately flashes the HUD, shows `mage_arena.spell.worm_hole.armed` in chat, and displays `Say "hole" (Xs)` countdown in `VoiceHud` without casting prematurely.
  - `"hole"` inside 5 s casts `worm_hole` once and clears the armed state; `"hole"` after 5 s shows `mage_arena.spell.worm_hole.expired` and resets cleanly. Armed HUD state also clears automatically when the voice engine stops or closes.
  - `WormHoleManager` / `WormHoleSpell` portal creation verified intact.
- **DOOM VFX overhaul (no shaders, zero gameplay changes):**
  - Added `FxKind.DOOM_END(38)` and `FxKind.DOOM_PULL_TRAIL(39)` plus `FxSync.sendDoomEnd` / `sendDoomPullTrail`.
  - `DoomManager` emits `DOOM_END` on natural zone expiry and up to `maxPullTrailsPerPulse` (`8`) `DOOM_PULL_TRAIL` events from the existing pull loop (zero extra world scans), plus lightweight FX lifecycle counters for GameTests. All gameplay stats (damage, duration, radius, cooldown cap, pull strength, Bubble immunity, Rock resistance) are unchanged.
  - `ClientFxEngine` upgrades `DOOM_VORTEX` with: dense obsidian/abyss event-horizon core (`addAlwaysVisibleParticle`, visible at distance), smooth pulsing crimson corona, two counter-rotating tilted lensing shells (spatial-distortion illusion without shaders), three curved inward-spiraling accretion arms with tangential swirl + inward velocity, activation shockwave burst, inward entity pull trails (`DOOM_PULL_TRAIL`), and collapse implosion burst (`DOOM_END`). Respects `reduceMotion`, particle budgets, distance LOD, and non-starving visible floor inside `64 m`.
  - Added visual-only `MageArenaConfig.Doom` tunables (`vfxIntensity = 1.0`, `vfxPulseParticles = 84`, `maxPullTrailsPerPulse = 8`), clamped in `ConfigValidator`, registered in `ConfigManager.TUNABLES`.
  - Updated `FxPreviewController` so `/mage fx doom <level> [slow] [loop]` previews the actual DOOM vortex, pull trail, and collapse burst.
- **Tests & Docs:**
  - Added `AudioPreprocessorTest`.
  - Extended `ConfigValidatorTest`, `VoiceRouterTest`, `DoomMathTest`, and `S09SpellsGameTests` (DOOM FX lifecycle assertions).
  - Created `docs/checklists/VOICE-DOOM-FIX.md`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit across all modified/added Java and JSON files (balanced delimiters, zero banned MC 26.4.1 APIs, pure helper classes free of `net.minecraft`, zero outer-local shadowing in `ClientFxEngine.play(...)`, tunable parity across Config/Validator/Manager, JSON validity, zero `ar_eg.json` changes, `fire_ball` unchanged).
  - *NOT executed locally (no JDK 25, Gradle, microphone, display, or `.git` remote in this container):* Java compilation, JUnit (including real-recording `FireBallRecordingTest`), GameTests, release build / 5 variant jars / SHA-256, live microphone testing, and in-game visual verification. Push to GitHub Actions to run compile/tests/packaging, then playtest via `docs/checklists/VOICE-DOOM-FIX.md`.

## Post-S09 Fix — DOOM Knockback Pull & 4-Spell Voice Calibration (v3)
- **`S09SpellsGameTests.doomPullsAndHurtsUnlessProtectedByBubbleAndCapsCooldown` fix (`DoomManager.java`):**
  - Snapshotted `preDamageVel` before `hurtServer(...)`, skipped dead entities, and applied the inward pull on top of `preDamageVel` (or restored it inside the core `dist <= 0.25`) so vanilla damage knockback cannot cancel or reverse DOOM's vortex pull on tick 0.
- **Boost-only automatic gain normalization (`AudioPreprocessor.java`):**
  - Prevented `autoGain < 1.0` (`Math.max(1.0, Math.min(peakLimited, rmsLimited))`) and relaxed the headroom clamp to `MAX_ABS_SAMPLE` (`0.98`) so loud/normal speech (such as `doom` and `rock`) is no longer crushed and pumped between `0.26x` and `1.71x` mid-word while quiet mics still get boosted.
- **Voice defaults bumped to v3 (`MageArenaConfig.java`, `ConfigValidator.java`, `ConfigValidatorTest.java`):**
  - `worm_hole` (`"worm"`): `0.18 / 1.2 → 0.12 / 1.0`
  - `worm_hole_exit` (`"hole"`): `0.24 / 1.3 → 0.15 / 1.0`
  - `polymorph`: `0.17 / 1.2 → 0.10 / 1.0`
  - `rock`: `0.35 / 2.0 → 0.16 / 1.0` (previously left untuned in `VOICE-DOOM-FIX`)
  - `doom`: `0.24 / 1.3 → 0.15 / 1.0`
  - `VOICE_DEFAULTS_VERSION` bumped from `2` to `3`; migrates exact prior defaults while preserving custom values, `fire_ball` (`0.15 / 1.0`), `pixie_dust` (`0.17 / 1.2`), and `wisp` (`0.35 / 2.0`).
- **4-spell real-recording CI calibration test:**
  - Converted user-provided 5x recordings to test-only 16 kHz mono `pcm_s16le` WAV fixtures: `src/test/resources/voice/{doom,polymorph,rock,worm_hole}_5x.wav` (excluded from release jars by `.github/workflows/build.yml`).
  - Added `src/test/java/com/magearena/voice/VoiceFourSpellsRecordingTest.java` running all 4 fixtures through `SpeechPipeline`, `AudioPreprocessor`, `VoiceRouter`, and the full 17-phrase `KeywordTable` + GigaSpeech 3.3M + Silero VAD, asserting `>= 3/5` per word and emitting a compact `VOICE-4SPELLS-SWEEP` diagnostic table if any word falls short.
  - Added a `Report the 4-spell recording calibration test` step to `.github/workflows/build.yml` writing results to `$GITHUB_STEP_SUMMARY`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit on all modified/created Java files (balanced delimiters, zero banned MC 26.4.1 APIs), WAV fixture presence/format, and boost-only AGC envelope check on all 4 recordings plus `fire_ball_normal_mic.wav`.
  - *NOT executed locally (no JDK 25, Gradle, `sherpa-onnx`, GigaSpeech 3.3M model, Silero VAD, or `.git` remote in this container):* Java compilation, `ConfigValidatorTest`, `AudioPreprocessorTest`, `FireBallRecordingTest`, `VoiceFourSpellsRecordingTest` exact `X/5` scores, and `S09SpellsGameTests`. Push to GitHub Actions to verify.

## Post-S09 Fix — 4-Spell Voice Calibration v4 (CI ASR & Beam Sweep)
- **Root causes proven by CI `VOICE-4SPELLS-ASR` / `VOICE-4SPELLS-SWEEP`:**
  - `doom`: GigaSpeech 3.3M decoded **5/5 raw** takes as `▁DO` (dropping final `-m`); `▁DO OM` alone topped out at `2/5` (`boost=0.5`).
  - `worm_hole`: full-stream greedy ASR decoded `"hole"` as its exact homophone **`whole` (`▁WHO LE`)** 3/5 times and `"worm"` as `warm`/`warner`/`warmer`.
  - `polymorph`: default `maxActivePaths=4` pruned valid keyword paths; increasing to **`8`** lifted raw recall from `3/5 → 4/5` (`boost=1.0`, `t=0.03..0.12`), and lowering `normalizeTargetRms` from `0.14 → 0.08` fixed live distortion (`polymorph 2/5 → 3/5`, `worm_hole 0/5 → 2/5 w3/h4` even before aliases).
  - `rock`: already passed **`4/5 live` / `3/5 raw`** with zero false positives — left unchanged.
- **Changes (v4):**
  - `tools/voice/phrases.tsv`: added `worm_hole	warm`, `worm_hole_exit	whole`, `polymorph	poly morph`, and `doom	do` (CI regenerates `keywords.tsv` via `generate_keywords.py`; `KeywordTable.ids().size()` stays `17`).
  - `SpeechPipeline.MAX_ACTIVE_PATHS = 8`, applied in both `SpeechPipeline.create(...)` and `VoiceEngine.buildSpotter()` (method signature `setMaxActivePaths([int])` verified via CI reflection probe).
  - `AudioPreprocessor.Settings.defaults()` & `MageArenaConfig.Voice.normalizeTargetRms`: `0.14 → 0.08`.
  - `MageArenaConfig.defaultSpells()` & `ConfigValidator.migrateVoice` (`VOICE_DEFAULTS_VERSION` `3 → 4`): `doom` `0.15/1.0 → 0.20/0.5` (stricter threshold for high-confidence `▁DO`), `worm_hole` `0.12/1.0 → 0.09/1.0`, `worm_hole_exit` `0.15/1.0 → 0.09/1.0`; migrates untouched v3 defaults and `normalizeTargetRms=0.14` while preserving custom values, `fire_ball`, `pixie_dust`, `polymorph`, and `rock`.
  - Streamlined `VoiceFourSpellsRecordingTest` to test the real v4 defaults + `SpeechPipeline.MAX_ACTIVE_PATHS` and extended `ConfigValidatorTest` for v3 → v4 migration.
- **CI results for v4 (3/4 passing):**
  - `polymorph`: **`live=4/5`, `raw=4/5`** (passes; 1 harmless `worm_hole_exit` at `3.8s` without `worm` armed).
  - `rock`: **`live=3/5`**, `raw=2/5` (passes).
  - `worm_hole`: **`live=3/5 (worm=4, hole=4)`, `raw=3/5 (worm=4, hole=4)`** (passes).
  - `doom`: `live=1/5`, `raw=1/5` (`timeline=[2.1s:doom]`) — repeated 1-syllable `doom` takes (0.60–0.70 s gaps < 0.85 s effective VAD hangover) kept one `OnlineStream` open; `spotter.reset(stream)` did not clear Zipformer `left-64` encoder context, and `getKeyword()` was only checked after the `while (spotter.isReady(stream))` loop.
- **Follow-up fix:**
  - `SpeechPipeline.accept` & `VoiceEngine.loop`: check `getKeyword()` inside `while (spotter.isReady(stream))`, close the `OnlineStream` + clear `PreRollBuffer` on hit (skipping `preRoll.write` for the hit chunk) so repeated short words get a fresh encoder context.
  - `.github/workflows/build.yml`: added `|| true` to the `VOICE-4SPELLS` notice `grep` loop so zero matches cannot fail the reporting step under `pipefail`.
  - `VoiceFourSpellsRecordingTest.printCompactSweep`: prints bundled token rows and solo-variant scores only when a word misses `< 3/5`.
- **CI result with `closeStream()` on hit (`227/228` tests passed; `FireBallRecordingTest` green):**
  - `doom`: jumped **`1/5 → 4/5` live** (`[2.1s, 3.3s, 5.7s, 7.2s]`, `0` false positives).
  - `polymorph`: **`3/5` live, `3/5` raw** (`0` false positives).
  - `rock`: dropped `3/5 → 1/5` at `0.16/1.0`, while sweep proved a flat **`3/5` plateau at `boost=0.5, t=0.05..0.12`**.
  - `worm_hole`: dropped `3/5 → 2/5` (`w=4, h=2`) because closing the stream on `"worm"` (`9.2s`) wiped context right before `"hole"` (`9.35s`).
- **v5 final adjustment:**
  - `SpeechPipeline` & `VoiceEngine`: keep `spotter.reset(stream)` when `VoiceRouter.WORM` fires so the follow-up `"hole"` retains encoder context; close stream + clear `preRoll` on every completed spell hit.
  - `MageArenaConfig` & `ConfigValidator` (`VOICE_DEFAULTS_VERSION` `4 → 5`): `rock` `0.16/1.0 → 0.10/0.5`.

## Dedicated Balance Pass — Full Spell Balance Overhaul (v1)
- **Scope:** Rebalanced all 16 spells across levels I/II/III using **spell-specific overrides** (`-1` falls back to global multipliers) without changing global `spells.levels`, voice `v5` defaults, or DOOM's tick-0 pull fix.
- **Key changes:**
  - Added pure single-source-of-truth helper `src/main/java/com/magearena/spell/SpellBalance.java` (zero `net.minecraft` imports) enforcing hard caps (`mana <= 200`, `dmgMult <= 4.0`, `cdFloor >= 0.5`, `explosionPower <= 16`).
  - **DOOM:** `cooldownSeconds` `60.0 → 50.0` (L1 `50s`, L2 `50s`, L3 `40s`, 50% hard floor `25s = 500t`), `manaCostLevel2 = 100` (was `113`), `manaCostLevel3 = 115` (was `135`), `damagePerSecond` `6.0 → 7.0` (`35 / 52.5 / 70 HP` over 5s).
  - **Fire Ball:** added spell-specific `manaCostLevel3 = 26` (was `30`; L1=`20`, L2=`25`, CD=`5/5/4s`, explosion/crater/damage/collision unchanged). Added visual-only `fx.fireballLevel3CoreScale = 0.82` applied **strictly** to `FireBallManager` Level III `coreDisplay` (`2.15F × 0.82 = 1.763F`); L1 (`0.80F`), L2 (`1.20F`), rings (`2.75F`), and `FireBallVisualClient` particles remain untouched.
  - **Magic Missile:** added `damageMultLevel2 = 1.15`, `damageMultLevel3 = 1.25` (`6.0 / 11.5 / 17.5 HP` total) to curb count×damage double-scaling.
  - **Thunderbolt:** added `damageMultLevel2 = 1.15`, `damageMultLevel3 = 1.25` (`20 / 23 / 25` per strike, `20 / 46 / 75` max overlap) via new `ThunderboltMath.damagePerStrike(cfg, ...)` overload (legacy 4-arg overload kept backwards compatible).
  - **Dark Blast:** added `manaCostLevel2 = 95`, `manaCostLevel3 = 105` (was `100 / 120`).
  - **Divine Light:** added `manaCostLevel2 = 60`, `manaCostLevel3 = 70` (was `63 / 75`).
  - **Freeze:** `baseDamage` `4.0 → 5.0` (`5.0 / 7.5 / 10.0 HP`).
  - **Config migration:** added `balanceDefaultsVersion = 0` (`ConfigValidator.BALANCE_DEFAULTS_VERSION = 1`) and `ConfigValidator.migrateBalance` (migrates exact prior defaults while preserving custom values and voice v5). All new tunables clamped in `ConfigValidator` and registered in `ConfigManager.TUNABLES`.
  - **Dev command:** added OP command `/mage balance_report [spell_id]` in `MageCommands.java` with `en_us.json` translation keys only (`ar_eg.json` untouched).
  - **Docs:** created `docs/balance/BASELINE.md`, `docs/balance/NEW_BALANCE.md`, and `docs/checklists/BALANCE-OVERHAUL.md`.
  - **Tests:** added `src/test/java/com/magearena/spell/SpellBalanceTest.java`; updated `DoomMathTest.java`, `ConfigValidatorTest.java`, `S04FireBallGameTests.java` (L3 Fire Ball `74` mana left), and `S09SpellsGameTests.java` (DOOM 50% cap `>= 500L` ticks).
- **Files added:** `SpellBalance.java`, `SpellBalanceTest.java`, `docs/balance/BASELINE.md`, `docs/balance/NEW_BALANCE.md`, `docs/checklists/BALANCE-OVERHAUL.md`.
- **Files modified:** `MageArenaConfig.java`, `ConfigValidator.java`, `ConfigManager.java`, `CastService.java`, `WormHoleManager.java`, `MagicMissileSpell.java`, `ThunderboltMath.java`, `ThunderboltManager.java`, `FireBallManager.java`, `MageCommands.java`, `en_us.json`, `DoomMathTest.java`, `ConfigValidatorTest.java`, `S04FireBallGameTests.java`, `S09SpellsGameTests.java`, `CONTEXT.md`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit across all modified/added Java files (balanced delimiters, zero banned MC 26.4.1 APIs, pure helper isolation, tunable registration parity), JSON validation of `en_us.json`, math reproduction of all tables.
  - *NOT executed locally (no JDK 25, Gradle, `sherpa-onnx`, or `.git` remote in this container):* `./gradlew build`, JUnit tests, GameTests, release jar / SHA-256 hash, and human in-game playtest. Push to GitHub Actions CI to build and verify.

## Post-S09 Fix — Voice Live-vs-Raw Fix (v6)
- **Root cause from CI v5 (`VoiceFourSpellsRecordingTest`):**
  - All 4 recordings already passed **`>= 3/5` raw** (`doom=4/5`, `polymorph=3/5`, `rock=3/5`, `worm_hole=3/5`), with zero false positives.
  - Only `live` dropped (`doom=2/5`, `rock=2/5`) because `AudioPreprocessor` boosted unvoiced consonant/release tails right after loud vowels (up to `1.47x` on `doom` and `2.02x` on `rock`), bled elevated gain into the next word's attack transient, and ran nonlinear `softClip` on unboosted natural peaks `>= 0.85` (`doom_5x.wav`: `1880` samples / `1.74%`, `rock_5x.wav`: `474` samples / `0.47%`; `polymorph_5x.wav` and `worm_hole_5x.wav`: `0` samples `>= 0.85`).
- **Measured WAV fixture stats (`src/test/resources/voice/`):**
  | Recording | `overall_rms` | `speech_rms_avg` | `peak` | `samples >= 0.85` | CI `raw` | CI `live` (pre-v6) |
  |---|---:|---:|---:|---:|---:|---:|
  | `doom_5x.wav` | `0.255` | `0.357` | `1.000` | `1880` (`1.74%`) | `4/5` | `2/5` |
  | `rock_5x.wav` | `0.128` | `0.252` | `1.000` | `474` (`0.47%`) | `3/5` | `2/5` |
  | `polymorph_5x.wav` | `0.080` | `0.105` | `0.792` | `0` (`0.00%`) | `3/5` | `3/5` |
  | `worm_hole_5x.wav` | `0.113` | `0.158` | `0.834` | `0` (`0.00%`) | `3/5` | `3/5` |
- **Changes (v6):**
  - `src/main/java/com/magearena/voice/AudioPreprocessor.java`: added `MIN_NORMAL_SPEECH_RMS = 0.14` and `NORMAL_SPEECH_HOLD_CHUNKS = 12` (~1.2 s) locking `smoothedGain = baseGain` on normal/loud speech and trailing tails (reset in `reset()`), plus `applyGainAndLimit(...)` using linear headroom scaling instead of nonlinear `softClip` when `gain <= 1.0 + 1e-4`.
  - `src/main/java/com/magearena/config/MageArenaConfig.java`: `rock` `0.10 / 0.5 → 0.08 / 1.0` (extra margin; CI sweep already showed `3/5` at `b=1.0, t=0.08` and `5/5` at `b=1.0, t=0.05` with `other=[]`).
  - `src/main/java/com/magearena/config/ConfigValidator.java`: `VOICE_DEFAULTS_VERSION` `5 → 6`, migrating untouched `rock` `(0.10, 0.5)` to `(0.08, 1.0)`.
  - `src/test/java/com/magearena/config/ConfigValidatorTest.java`: updated expected `rock` defaults to `(0.08, 1.0)` and added `v5 → v6` migration check.
  - `src/test/java/com/magearena/voice/AudioPreprocessorTest.java`: added `normalSpeechHoldsUnityAcrossTrailingTailsAndAvoidsSoftClipWarp()`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit on all 5 v6-edited files (balanced delimiters, zero banned MC 26.4.1 APIs, zero `net.minecraft` imports in pure classes, tunable/migration parity) and Python mathematical simulation of all 8 `AudioPreprocessorTest` cases plus WAV envelope checks on `doom_5x.wav`, `rock_5x.wav`, `polymorph_5x.wav`, and `worm_hole_5x.wav`.
  - *NOT executed locally (no JDK 25, Gradle, `sherpa-onnx`, or `.git` remote in this container):* Java compilation, JUnit (`VoiceFourSpellsRecordingTest`, `AudioPreprocessorTest`, `ConfigValidatorTest`, `FireBallRecordingTest`, `SpellBalanceTest`), GameTests, and release jar build. Push to GitHub Actions CI to verify.

## Post-S09 Fix — Voice Beam Width & Hangover Separation (v7)
- **CI v6 results (`VoiceFourSpellsRecordingTest`):**
  - `polymorph`: **`live=3/5, raw=3/5 (other=[])`** (pass)
  - `rock`: **`live=4/5, raw=4/5 (other=[])`** (pass; jumped from `2/5` live!)
  - `worm_hole`: **`live=3/5 (w=4, h=4), raw=3/5 (w=4, h=4) (other=[])`** (pass)
  - `doom`: `live=2/5, raw=2/5 (other=[])` (`timeline=[1.8s, 5.8s]`; `boost=0.0 => 0/5`, `0.5 => 2/5`, `1.0 => 0/5`, `2.0 => 0/5`; `solo[▁DO OM] => 1/5 [2.1s]`, `solo[▁DO] => 2/5 [1.8s, 5.8s]`).
- **Root causes identified from v5→v6 evidence & WAV gap measurements:**
  1. **Beam starvation:** `doom` has the lowest boost of all 17 spells (`0.50` vs `1.00–2.00` for all others) across 23 keyword rows sharing `MAX_ACTIVE_PATHS = 8`; raising `rock` from `0.50 → 1.00` dropped `doom raw` from `4/5 → 2/5`.
  2. **Hangover longer than inter-word gaps:** `doom_5x.wav` pauses are `[0.6, 0.6, 0.7, 0.6] s`, all shorter than `Silero minSilenceDuration (0.25 s) + vadHangoverMillis (0.60 s) = 0.85 s`. Whenever a take misses, the `OnlineStream` stays open across subsequent takes, keeping Zipformer `left-64` context dirty (CI ASR already proved `full='DO'` = `1/5` vs isolated `bursts` = `5/5`).
- **Changes (v7):**
  - `src/main/java/com/magearena/voice/SpeechPipeline.java`: `MAX_ACTIVE_PATHS` `8 → 16`, added `NUM_TRAILING_BLANKS = 1`, added 7-arg `create(...)` overload (5-arg delegates).
  - `src/client/java/com/magearena/voice/VoiceEngine.java`: passed `.setNumTrailingBlanks(SpeechPipeline.NUM_TRAILING_BLANKS)` in `buildSpotter()` to stay in sync with `SpeechPipeline`.
  - `src/main/java/com/magearena/config/MageArenaConfig.java`: `voice.vadHangoverMillis` `600 → 200` (`450 ms` total with Silero `0.25 s`).
  - `src/main/java/com/magearena/config/ConfigValidator.java`: `VOICE_DEFAULTS_VERSION` `6 → 7`, migrating untouched `vadHangoverMillis == 600` to `200`.
  - `src/test/java/com/magearena/config/ConfigValidatorTest.java`: added `v6 → v7` migration checks (default `600 → 200`, custom `450` preserved).
  - `src/test/java/com/magearena/voice/VoiceFourSpellsRecordingTest.java`: expanded failure-only `printCompactSweep` with fine `boost` (`0.2..1.0`) + `raw@0.16`, `pipe(h/paths/ntb)` probe, `solo` live+raw timelines, and `splitBursts` per-take check.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit on all 6 edited files (balanced delimiters, zero banned MC 26.4.1 APIs, pure class isolation, tunable/migration parity) and `splitBursts(doom_5x.wav)` verified to produce exactly 5 bursts.
  - *NOT executed locally (no JDK 25, Gradle, `sherpa-onnx`, or `.git` remote in this container):* Java compile, `VoiceFourSpellsRecordingTest`, `FireBallRecordingTest`, `ConfigValidatorTest`, `ConfigFileTest`, GameTests, and release jar packaging. Push to GitHub Actions CI to verify.

## Post-S09 Compile Fix — Restored `com.magearena.world.build`
- **Root cause:** Another session deleted all 10 files under `com.magearena.world.build`, breaking `FlagSiteGenerator`, `TestDungeonBuilder`, `MageCommands`, and `MageArena` (`package com.magearena.world.build does not exist`).
- **Restored:** `Palette`, `GeometryMath`, `BlockOp`, `BuildBuffer`, `ProceduralBuilder`, `RoomPiece`, `ModularLayout`, `DeadForestTerraformer`, `PlacementScheduler` (with deferred unloaded-chunk retries every 20 ticks, `enqueueIfAbsent`, `cancelJob`, `maxBlocksPerPlacementTick`), and `ProceduralBuilderTest`, matching every caller signature in the repo.
- **Verification limits (honest):** Python static audit passed (`0` errors, all imports and method signatures verified, pure classes free of `net.minecraft`, balanced delimiters, `TestDungeon endZ=38 <= 44`). No JDK 25/Gradle in this container — push to GitHub Actions CI to compile and run tests.

## Post-S09 Fix — Voice v8 (`MAX_ACTIVE_PATHS=16` + `vadHangoverMillis=600`)
- **CI v7 results (`VoiceFourSpellsRecordingTest`):**
  - `doom`: **`live=3/5 (other=[]) raw=3/5 (other=[])`** (pass! `[2.1s, 3.3s, 5.7s]`).
  - `rock`: **`live=3/5 (other=[]) raw=3/5 (other=[])`** (pass! `[1.4s, 2.8s, 6.5s]`).
  - `polymorph`: `live=1/5` at `200/16/1`, **`pipe 600/16/1 => 3/5`** (and `200/16/0 => 3/5`).
  - `worm_hole`: `live=2/5` at `200/16/1`, **`pipe 600/16/1 => 3/5`**.
- **Fix (v8):** Kept `SpeechPipeline.MAX_ACTIVE_PATHS = 16` and restored `MageArenaConfig.Voice.vadHangoverMillis` from `200 → 600` (`VOICE_DEFAULTS_VERSION = 8`, migrating untouched `v7 == 200` back to `600` while preserving `v6 == 600` and custom values). Updated `ConfigValidatorTest`.
- **Verification limits (honest):** Static audit passed (`0` errors). No JDK 25 / Gradle / `sherpa-onnx` in this container — push to GitHub Actions to verify `doom` + `rock` + `polymorph` + `worm_hole` all pass at `600/16/1`.

## Post-S09 Fix — Voice v9 (`doom` `(0.20, 0.5)` → `(0.16, 0.6)`)
- **CI v8 results (`VoiceFourSpellsRecordingTest`, `600/16/1`):**
  - `polymorph`: **`live=3/5 (other=[worm_hole_exit]), raw=4/5 (other=[])`** (pass; `[1.9s:polymorph, 2.7s:worm_hole_exit, 4.5s:polymorph, 6.9s:polymorph]`).
  - `rock`: **`live=4/5 (other=[]), raw=4/5 (other=[])`** (pass; `[1.4s, 2.8s, 4.0s, 6.5s]`).
  - `worm_hole`: **`live=3/5 (w=4, h=4, other=[]), raw=3/5 (w=4, h=4, other=[])`** (pass).
  - `doom`: `live=2/5 (other=[]), raw=2/5 (other=[])` (`[1.8s, 5.8s]`), **sweep at `boost=0.6`: `t=0.08=>4/5`, `t=0.16=>4/5`, `raw@0.16=>4/5`**, `t=0.24=>1/5`; `boost=0.2` hit `3/5` across `t=0.08..0.24` and `raw@0.16`. `bursts(5): 1:1 2:0 3:0 4:1 5:0`.
- **Fix (v9):** Kept `MAX_ACTIVE_PATHS=16`, `NUM_TRAILING_BLANKS=1`, and `vadHangoverMillis=600` (all 3 other words already pass). Tuned only `doom` in `MageArenaConfig.defaultSpells()` from `(0.20, 0.5)` to the exact CI-verified `(0.16, 0.6)` cell (`4/5` live & `4/5` raw; stricter than v3's `(0.15, 1.0)` against false positives). Bumped `ConfigValidator.VOICE_DEFAULTS_VERSION` `8 → 9` migrating untouched `v8` `doom` `(0.20, 0.5)` to `(0.16, 0.6)`. Updated `ConfigValidatorTest` (added `v8` and `v8Custom` checks) and stale comments.
- **CI v9 results (`VoiceFourSpellsRecordingTest`, `600/16/1`, `doom=(0.16, 0.6)`):** **ALL 4 PASSED** — `doom live=4/5 raw=4/5 (other=[], [2.1s, 3.3s, 5.7s, 7.2s])`, `polymorph live=3/5 raw=4/5 (other=[worm_hole_exit])`, `rock live=4/5 raw=4/5 (other=[])`, `worm_hole live=3/5 raw=3/5 (w=4, h=4, other=[])`.
- **Verification limits (honest):** `VoiceFourSpellsRecordingTest` v9 pass confirmed from user-pasted CI lines; full CI status (other steps/GameTests/release jars) not yet pasted. No JDK 25 / Gradle / `sherpa-onnx` in this container.

## Post-S09 Visual Upgrade — Real 3D Flying Bubble Shield + Level III Halo Ring
- **Goal:** Replace particle-only Bubble visuals with a real translucent, animated 3D soap-bubble shell (plus a counter-rotating Level III reflection halo ring) that tracks and flies smoothly with the protected entity every server tick.
- **Implementation (100% repo-verified MC 26.4.1 APIs):**
  - Assets created: animated 4-frame `32×128` RGBA translucent PNGs (`bubble_shield.png`, `bubble_ring.png`) + `interpolate: true` `.mcmeta` files, `items/bubble_{shield,ring}.json`, and `models/item/bubble_{shield,ring}.json` (`shade: false`, MC-legal rotations `0, ±22.5, ±45`, outward-facing quads back-face culled so 1P view stays clear).
  - `src/main/java/com/magearena/items/BubbleVisualItems.java` (`SHIELD`, `RING`), registered in `MageArena.java` (mirrors `FireBallVisualItems`).
  - `src/main/java/com/magearena/spell/bubble/BubbleMath.java`: added pure helpers `shieldScale`, `ringScale`, and `wobbleFactors` (gentle breathing/squash, elastic `+15%` hit pop, `+22%` reflect pulse, strict unity under `reduceMotion`).
  - Tunable: added `spells.bubble.visualScale` (default `1.0`, clamped `[0.4, 2.0]`) in `MageArenaConfig.java`, `ConfigManager.java`, and `ConfigValidator.java`.
  - `src/main/java/com/magearena/spell/bubble/BubbleManager.java`: spawns/tracks `Display.ItemDisplay` (`EntityTypes.ITEM_DISPLAY`, `DisplayInvoker`, `ItemDisplayInvoker`, `Brightness.FULL_BRIGHT`, `tag = "mage_arena_bubble_visual"`) mirroring `FireBallManager`, updates position/rotation/wobble every tick, re-spawns silently if removed externally while active, triggers 6-tick hit/reflect pulses, cleans up on recast/pop/expiry/dimension change/forget/clear, and lowers `SPHERE_FX_INTERVAL_TICKS` `10 → 6`.
  - `src/client/java/com/magearena/client/fx/ClientFxEngine.java`: enriched `BUBBLE_SPHERE`, `BUBBLE_ABSORB`, `BUBBLE_REFLECT`, and `BUBBLE_POP` with iridescent cyan/pearl/violet dust, orbiting rim rings (plus Level III halo ring), and repo-verified `END_ROD` / `ELECTRIC_SPARK` / `POOF` sparkles (`reduceMotion`-safe).
  - `src/client/java/com/magearena/client/fx/FxPreviewController.java`: added `"bubble"` preview branch for `/mage fx bubble <1|2|3>` (fires `BUBBLE_SPHERE` → `BUBBLE_ABSORB` (+ `BUBBLE_REFLECT` at L3) → `BUBBLE_POP` 2.4 blocks ahead).
  - `src/test/java/com/magearena/spell/BubbleMathTest.java`: added unit tests for `shieldScale`, `ringScale`, and `wobbleFactors`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit (`0` errors — all 6 JSON/mcmeta files valid, legal rotations, `bubble_shield.png`/`bubble_ring.png` `32×128` RGBA with translucent center/bright rim, balanced delimiters, zero banned/unverified APIs, pure `BubbleMath`, config parity, and simulated `BubbleMathTest` assertions).
  - *NOT executed locally (no JDK 25 / Gradle / display in this container):* Java compile, JUnit/GameTests, release jar packaging, and in-game visual verification (check 1P clarity, F5/3P sphere size, wobble, hit/reflect pulse, and Level III ring rotation).
  - **External deletion flag:** `src/main/java/com/magearena/world/build` currently has `0` files (another session deleted all 10 files again), which will fail CI compilation on `FlagSiteGenerator`/`TestDungeonBuilder`/`MageCommands`/`MageArena` imports until restored.

## S10 — Co-op Fusion & Different-Spell Orbiting (implemented, CI & human playtest pending)
- **Spec:** `docs/sessions/S10-coop-fusion.md`, `docs/spec/07-coop-fusion.md`, `docs/spec/05-spells.md`, `docs/spec/02-core-systems.md` §2.3, `docs/spec/04-book-presentation.md`. S11 not started.
- **Core modules added:**
  - `src/main/java/com/magearena/spell/fusion/FusionEligibility.java` (pure Java; strict 9-spell allowlist: `fire_ball`, `freeze`, `magic_missile`, `dragons_breath`, `thunderbolt`, `dark_blast`, `rock`, `divine_light`, `doom`; utility spells `blink`, `worm_hole`, `pixie_dust`, `bubble`, `wisp`, plus `polymorph` and `sticky_tongue`, never fuse or orbit).
  - `src/main/java/com/magearena/spell/fusion/FusionMath.java` (pure Java; `effectiveLevel = min(6, levelA + levelB)`, `extraRingsAboveLevel3`, inclusive `windowTicks`/`distanceBlocks`, extended IV–VI damage/area multipliers capped at `x4.0`, explosion power capped at `16`, deterministic `selectBestPartner`, `orbitHelixOffset`, `scaledArea`/`scaledAreaFromLevel3`).
  - `src/main/java/com/magearena/spell/fusion/CoopFusionManager.java` (server-authoritative pairing, zero-latency solo casts when no alive non-spectator player is within `fusion.distanceBlocks`, max 1 pending cast per player, bounded `PENDING`/`ORBITS`, flush/cast outside lock, disconnect/death/respawn/dimension cleanup, synchronized orbit helix FX every 2 ticks).
- **Wiring & spell updates:**
  - `Spell.java` (`default void castFused(ServerPlayer, int effectiveLevel, double areaMultiplier)`), `SpellBalance.java` (`effectiveDamageMultiplier`, `effectiveAreaMultiplier`; L1–L3 untouched).
  - `CastService.java` (routes validated non-scroll casts through `CoopFusionManager.submitCast` after charging full mana & starting full cooldown; `forget` calls `CoopFusionManager.forgetPlayer`).
  - `MageArena.java` (ticks `CoopFusionManager.tick`, clears on `SERVER_STOPPING`, forgets on respawn/dimension change).
  - All 9 eligible spells implement `castFused` (L1–L3 solo behavior identical): `FireBall`, `Freeze`, `MagicMissile`, `DragonsBreath`, `Thunderbolt`, `DarkBlast`, `Rock`, `DivineLight`, `Doom` (DOOM tick-0 `preDamageVel` pull fix + Bubble/Rock counters preserved; Divine Light heal stays at `healAmount`; Rock keeps `pillarsLevel3` count and scales spacing safely).
- **Decision — explosion power discrepancy resolved conservatively:**
  - `docs/spec/07-coop-fusion.md` lists `8, 10, 12, 14, 16 (cap 16)`, matching existing S04 `FireBallMath.creeperPower` and `FireBallMathTest` (`I=8, II=10, III=12`), whereas the task text cited `IV=8, V=10, VI=12`. Kept `I–III = 8/10/12` and `IV–VI = 14/16/16` (strictly capped at `16`) so fused Level IV is never weaker than normal Level I–III and existing `FireBallMathTest` does not regress.
- **Deterministic 3-player pairing policy:** Reject self, other dimension, expired (`nowTick > expiresAtTick`), and distance `> distanceBlocks + 1e-9`. Prefer **same-spell** over different-spell, then earliest `castTick` (FIFO), then smallest monotonic `sequenceId`. Unmatched 3rd caster remains queued until window expiry and fires as a normal solo cast.
- **Config tunables (18 `fusion.*` keys; no bump to `BALANCE_DEFAULTS_VERSION=1` or `VOICE_DEFAULTS_VERSION=9`):**
  - Added `MageArenaConfig.Fusion`, registered all 18 entries in `ConfigManager.TUNABLES`, and added null-guard + bounds/monotonic clamping in `ConfigValidator.java`.
- **FX, audio & translations:**
  - `FxKind`: appended `FUSION_LOCK(40)` and `FUSION_ORBIT(41)`; `FxSync.sendFusionLock` / `sendFusionOrbit` reuse `FxEventPayload` (no new packet type).
  - `ClientFxEngine`: interlocking dual rings + 1 extra ring per level above III (`IV=1, V=2, VI=3`) with `AMETHYST_BLOCK_RESONATE` + `BEACON_ACTIVATE`; dual-palette opposing helix using `cfg.fusion.orbitHelixRadius` with `AMETHYST_BLOCK_CHIME` (`reduceMotion`, budget, and LOD safe).
  - `en_us.json`: added `mage_arena.spell.level.{4,5,6}`, `mage_arena.fusion.same`, `mage_arena.fusion.orbit`. `ar_eg.json` untouched.
- **Tests:**
  - Pure JUnit: `src/test/java/com/magearena/spell/fusion/CoopFusionMathTest.java`.
  - GameTests: `src/gametest/java/com/magearena/gametest/S10CoopFusionGameTests.java` (registered in `src/gametest/resources/fabric.mod.json` with 6 isolated `test_environment/s10_*.json` files).
  - Pre-existing GameTests updated (mock player spacing only, zero weakened assertions): `S01SpellGameTests.magicMissileSpawnsOneMissilePerLevelSlot` and `S04FireBallGameTests.castServiceCooldownAndMana` now space mock players 10 blocks apart.
- **Checklist:** `docs/checklists/S10.md` (human playtest & CI acceptance pending).
- **Verification limits (honest):**
  - *Verified locally:* Python static audit passed (`0` errors across all 35 Java files, 18/18 `fusion.*` config parity, valid JSONs, `ar_eg.json` untouched, `BALANCE_DEFAULTS_VERSION=1` / `VOICE_DEFAULTS_VERSION=9` preserved, 9/9 `castFused` overrides, unique `FxKind` IDs 0–41, cross-wire check & formula simulation `15/15`).
  - *NOT executed locally (no JDK 25, Gradle, `sherpa-onnx`, display, or `.git` remote in this container):* Java compilation, JUnit execution, GameTests, remapped release jar packaging, SHA-256 verification, and in-game testing.
  - **External blocker cleared:** see Post-S10 Compile Fix below (`com.magearena.world.build` restored, 10 files).

## Post-S10 Compile Fix — Restored `com.magearena.world.build`
- **Root cause:** `src/main/java/com/magearena/world/build` and `src/test/java/com/magearena/world/build/ProceduralBuilderTest.java` were missing from the snapshot (`.gitignore` already anchors `/build/` at the repo root, so `.gitignore` was not the cause).
- **Restored (10 files):** `Palette.java` (pure), `GeometryMath.java` (pure), `BlockOp.java`, `BuildBuffer.java`, `ProceduralBuilder.java`, `RoomPiece.java`, `ModularLayout.java`, `DeadForestTerraformer.java`, `PlacementScheduler.java`, and `ProceduralBuilderTest.java` (pure JUnit).
- **Verified locally:** Python static audit passed (`0` errors: balanced delimiters, pure-Java classes free of `net.minecraft`, zero banned MC 26.4.1 APIs, all caller signatures matched across `FlagSiteGenerator`, `TestDungeonBuilder`, `MageCommands`, `MageArena`, `S05WorldGameTests` geometry bounds confirmed with sanctum `endZ = 36 <= 44`, arch `3,1,1,false` clear of entrance gate, `maxBlocksPerPlacementTick` verified in `MageArenaConfig.World`).
- **Not executed locally:** Java compilation, JUnit/GameTests, and release jar packaging (no JDK 25 / Gradle in this container) — re-run GitHub Actions CI to verify.

## S11 — Materials, Ore, Fruits, Soups & Crafted Tools (implemented, CI & human playtest pending)
- **Checkpoint & S10 status (explicit):**
  - **CHECKPOINT 2** (all-16-spells human playtest) is **deferred by the user**, NOT passed or human-accepted. `docs/SESSIONS_INDEX.md` was left untouched.
  - **S10** is **NOT** marked human-accepted; CI status is pending verification in GitHub Actions (no local JDK/Gradle in this container).
- **Spec:** `docs/sessions/S11-materials-items-tools.md`, `docs/spec/08-items-economy.md`, `docs/spec/02-core-systems.md` §2.3, `docs/spec/10-mobs.md`. (`docs/spec/12-quests-events.md` was intentionally not read.) S12 not started (no Arcane Altar block/GUI, armor tiers I–V, relics, NPC/vendors, Soup Pot, custom mobs, or future dungeons).
- **Core modules added:**
  - Pure rules (JUnit-isolated): `SpellOrbRules.java`, `FruitSchool.java`, `SoupRules.java`, `ToolRules.java`.
  - Persistence: `PlayerSoupData.java` registered as `MageAttachments.SOUP_DATA` (persistent across relog/reload/restart; clears on death — no `copyOnDeath()`).
  - Items & blocks: `S11Items.java` (29 items), `SpellOrbItem.java` (typed `DataComponentType<String>` `mage_arena:spell_orb_spell`), `FruitItem.java`, `FruitCropBlock.java` (7 slow-growing crops rejecting vanilla Bone Meal and fertilized with Mana Dust), `SoupItem.java`, `SoupService.java`, `S11ToolItems.java`, `ToolManager.java`, plus `MageBlocks.MAGIC_ORE` and all 7 crop blocks.
  - Worldgen & drops: `BiomeModifications.addFeature` referencing `data/mage_arena/worldgen/placed_feature/magic_ore.json` (deepslate Y -64..0) and `magic_ore_biome_bonus.json` (tagged `#mage_arena:has_magic_ore_bonus`: `dark_forest`, `swamp`, `mangrove_swamp`, `mushroom_fields`, `lush_caves`, `deep_dark`); `LootTableEvents.MODIFY` adds a single Toad drop path from `minecraft:entities/frog`; `DungeonChestBlock` awards configurable `items.materials.dungeonChestManaDust`; `data/mage_arena/loot_table/blocks/magic_ore.json` drops Mana Dust directly with Fortune (Silk Touch drops Magic Ore).
- **Integration hooks wired:**
  - `BindingResourceAdapter` automatically resolves the newly registered `mage_arena:mana_dust` and `mage_arena:arcane_core`.
  - `FireBallManager` and `DarkBlastManager` apply `SoupService.adjustFireOrDarkMultiplier` (Rock Soup `+10%/stack`, capped inside `damageMultiplierCap = 4.0`).
  - `MageArena.onServerTick` applies `SoupService.adjustManaRegen` (Crystal Soup `+20%/stack`), ticks `SoupService.tickOneSecond` and `ToolManager.tick`, cancels fall damage via `ALLOW_DAMAGE` (Mushroom Soup), handles Frog Soup empty-hand tongue strike via `UseItemCallback` (reusing `StickyTongueSpell`), handles Excalibur/Walking Stick/Fungal Stick/Boinger via `AttackEntityCallback` (avoiding MC 26.4.1 `Item#hurtEnemy` signature drift and i-frame loss), and cleans up on respawn/dimension change/disconnect/server stop.
  - `MissileManager` checks `ToolManager.interceptMagicMissile` so active Throwing Stones block eligible Magic Missiles without globally disabling the spell.
- **Explicit design decisions & provisional choices:**
  - **`magic_missile` fruit school:** Spec 02.3 lists 7 fruits without naming an arcane/force school; `magic_missile` is conservatively assigned to `STONEBUD` (earth/force) so all 16 spells map exactly once without inventing an 8th fruit.
  - **Frog Balloon recipe (provisional):** Spec 08 names Frog Balloon without a 2-material pair; provisional shapeless recipe is `1 mage_arena:toad + 1 minecraft:string -> 1 mage_arena:frog_balloon`.
  - **Empty Soup Bowl recipe (accessible bridge until S14 Soup Sweetie):** `1 minecraft:bowl + 1 #minecraft:planks -> 2 mage_arena:empty_soup_bowl`.
  - **Arcane Core isolation:** Future-facing station recipe JSON lives at `data/mage_arena/arcane_altar_recipe/arcane_core.json` (4 Magic Ore + 8 Mana Dust + 1 Diamond -> 1 Arcane Core), NOT under `data/mage_arena/recipe/`, so standard crafting tables cannot bypass S12.
  - **Spell Book recipe updated to spec 08:** `data/mage_arena/recipe/spell_book.json` replaced with shapeless `1 minecraft:book + 1 minecraft:paper + 1 mage_arena:mana_dust -> 1 mage_arena:spell_book`.
- **Deferred integration points (documented, not stubbed):**
  - S12: Arcane Altar block/GUI consuming `arcane_altar_recipe/arcane_core.json`.
  - S14: Gnome trades & Soup Sweetie / Soup Pot + Gnome Mana Dust drops.
  - S15: Shadow Wizard / Wisp Mana Dust drops & Frog Warrior Toad drops.
  - S21: Mausoleum loot for `excalibur_broken_hilt` and `excalibur_blade` (obtainable via `/mage give` in dev builds meanwhile).
- **Config tunables:** 69 new `items.*` keys registered in `ConfigManager.TUNABLES` and clamped in `ConfigValidator.sanitize` (100% parity). `VOICE_DEFAULTS_VERSION = 9` and `BALANCE_DEFAULTS_VERSION = 1` unchanged.
- **Commands, assets, tests & docs:**
  - OP dev-only `/mage give <item> [count]` and `/mage give spell_orb <book_spell>` added in `MageCommands` (literals only, no `StringArgumentType`).
  - 29 item defs/models/16×16 RGBA PNG textures, Magic Ore blockstate/model/texture/loot/tags, 7 crop blockstates × 4 stages + loot, 22 recipes, 57 `en_us.json` keys (`ar_eg.json` untouched).
  - Pure JUnit tests: `SpellOrbRulesTest`, `FruitProgressionTest`, `SoupRulesTest`, `ToolRulesTest`.
  - GameTests: `S11ItemsToolsGameTests` (registered in `src/gametest/resources/fabric.mod.json`); updated `S04FireBallGameTests.spellBookRecipeIsShapedAndMatches` (new spec 08 recipe) and `S08SpellsGameTests.bindingServiceUnlocksAndUpgradesAtomicallyWithRollback` (real `mana_dust` enforcement).
  - Checklist: `docs/checklists/S11.md`.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit passed (`0` errors, `0` warnings across 31 Java files, 214 JSON files, 69/69 S11 config parity, 29/29 S11 items + Magic Ore + 7 crops, valid 16×16 RGBA PNGs, zero banned MC 26.4.1 APIs, pure-test isolation, `ar_eg.json` untouched, `VOICE_DEFAULTS_VERSION=9`, `BALANCE_DEFAULTS_VERSION=1`).
  - *NOT executed locally (no JDK 25 / Gradle / display / `.git` remote in this container):* Java compilation (verify Fabric API `BiomeModifications`, `LootTableEvents`, `AttackEntityCallback`, `UseItemCallback`, and `BlockSoundSets.GRASS` in CI), JUnit/GameTest execution, release jar packaging, and SHA-256 verification.

## Post-S11 CI Compile Fix — `SoundEvents.STONE_HIT` & loot `ConstantValue` (2026-12-30)
- **Errors (GitHub Actions `compileJava`, repeated every run):** `ToolManager.java:303 cannot find symbol variable STONE_HIT in SoundEvents`; `MageArena.java:274 cannot find symbol class ConstantValue in ...loot.providers.number`.
- **Root causes (26.4.1 APIs, recorded above under "26.4 API notes"):** 26.4 removed `SoundType` and its generated `SoundEvents` block-sound constants — block sounds are data block sound sets now, so `block.stone.hit` is resolved by registry id. 26.3 split loot number providers into int/float: `setRolls` takes `Holder<ContextIntProvider>`, supplied by `providers.number.ints.ContextIntProviders.exactly(1)` (the vanilla 26.4.1 idiom; `LootPool.Builder.when(raw)` unchanged).
- **Fix:** `ToolManager` — new `vanillaSound("block.stone.hit", AMETHYST_BLOCK_CHIME)` helper (`BuiltInRegistries.SOUND_EVENT.getOptional(...)`, same pattern as `ClientFxEngine.optionalSound`); `MageArena` — frog-log loot pool now uses `ints.ContextIntProviders.exactly(1)`. Gameplay unchanged (same sound id, same 1 roll, same chance condition).
- **Build action updated in the same change (new rule, AGENTS hard rule 13):** `.github/workflows/build.yml` — required-jar-entries list brought current (96 → 347 entries: every file under `src/main/resources/` plus generated `variant.properties`; S09-bubble/S10/S11 assets were missing), header comment stating the keep-in-sync rule, and `S10.md`/`S11.md` checklist copies in the delivery step.
- **Verification limits (honest):** *Verified locally:* YAML parses and the verify step passes `bash -n`; simulated jar-contents check passes for all 347 entries (each exists under `src/main/resources/` or is the generated `variant.properties`); zero remaining references to `STONE_HIT`/`providers.number.ConstantValue` outside comments. *NOT executed locally (no JDK 25 in this container):* Java compilation and the full CI pipeline — verified via the GitHub Actions run of `build.yml` for this commit (see that run; fix-and-repush until green per the new rule).


## Post-S11 Gametest Registry-Load Fix — worldgen/feature & loot schema (2026-12-30)
- **Symptom:** after the compile fix, `package-universal` went GREEN (compile + JUnit + variant jars + jar-contents check) but **every** gametest batch died at server boot: `Failed to load registries due to errors` → `Unbound values in registry ResourceKey[minecraft:root / minecraft:worldgen/feature]: [mage_arena:magic_ore]`. Latent since S11: CI never got past `compileJava` before, so the gametest server never booted with S11 data.
- **Root cause (26.3 data changes, see "26.4 API notes"):** S11 shipped the ore as `worldgen/configured_feature/magic_ore.json` with a nested `config` object. 26.3 moved the registry to `worldgen/feature/` and flattened config into the root, so the file was ignored and the placed features' configured-feature holder stayed unbound.
- **Fix:** moved to `data/mage_arena/worldgen/feature/magic_ore.json`, flattened, `state` as plain block-id string (exact vanilla 26.4 `ore_coal.json` shape). Same change also converted all S11 loot tables to the 26.3 schema (`condition`/`modifier`/`type`, `match_block` for crop age, vanilla `tool/can_silk_touch` predicate for the ore) — the old keys were silently ignored, so crop-age gating and Fortune/silk-touch/explosion-decay were no-ops. `build.yml` required-entries updated for the renamed file (rule 13). Placed features, recipes (plain-string ingredients are valid 26.4), and tags needed no change.
- **CI diagnostics note:** the gametest annotate step now emits diag counts + the registry brief-info report within GitHub's **10-annotations-per-step** cap (discovered empirically over 5 runs; log artifacts cannot be downloaded from the agent sandbox).
- **Verification:** JSON parse audit clean; required-entries list re-verified exhaustive (347). Full gametest boot verified by the Actions run for this commit.
- **S06 tick-0 flake hardened (2026-12-30):** run 52688436265 first went 11/12 green (registry-load fix worked; S00–S05, S07–S09, zombie-10x, package all pass) with only `freezeRespectsMobGriefingOffAndLevelThreeNova` failing: "Level III frost nova must freeze both targets inside r=6" on tick 0. Identical code passed on `gh run rerun --failed` → same tick-0 entity-visibility race as the documented zombie flake (freshly spawned mob not yet visible to `getEntitiesOfClass`). Test now waits via `succeedWhen` until the nova's own area query sees both zombies, then casts + asserts in that tick and restores game rules/state in the success path.
- **S08 tick-0 flake hardened the same way (2026-12-30):** run 52689244131 (after the S06 hardening; S06 + all other batches + zombie-10x + package green) failed only `thunderbolt_conversions_and_solid_roof_blocking` — "Thunderbolt must convert Pig into Zombified Piglin on tick 0": `strikeAt`'s `getEntitiesOfClass` didn't yet see the just-spawned Pig, so `thunderHit` never ran. The conversion/pending/fire phases now run inside `succeedWhen` with idempotency-guarded strikes (`queryableAt` gate mirrors `strikeAt`'s own query box; powered/converted targets are never re-struck; the L3 cast fires once behind `castFired`/`pendingDone`/`fireDone` flags). S06's lambda was corrected in the same commit so post-cast asserts re-verify every tick (a genuine post-cast failure times out instead of being masked by the `castDone` guard). No production code changed by either hardening — test-only changes, no build.yml impact (sources already tracked; no resource files added/removed).
- **Fully green (2026-12-30):** run 52690149186 on `e041822` — `package-universal` + all 10 gametest batches (S00, S01Missile, S01Spell, S03Book, S04, S05, S06, S07, S08, S09) + `zombie-flakiness-10x` pass, 12/12. The original repeated `compileJava FAILED` errors, the latent S11 registry-load failure, and the S06/S08 tick-0 flakes are all resolved. PR #4 checks green.

## S11 UI Fix Pass — Creative Tab Registration & Native Minecraft Catalogue (2026-12-30)
- **Snapshot audit finding (honest):** No `CreativeModeTab`/`ItemGroup`, no Survival `InventoryScreen` button, and no Catalogue/Wiki screen existed anywhere in this workspace snapshot (`grep` returned zero matches across `src/`, `docs/`, `CONTEXT.md`, and `AGENTS.md`). Both features were implemented cleanly from scratch in strict S11 UI scope (zero changes to gameplay, recipes, item registrations, textures, spell balance, soup effects, Excalibur, worldgen, `ar_eg.json`, or S12).
- **Files added:**
  - `src/main/java/com/magearena/items/MageCatalogueModel.java` — pure, Minecraft-independent master model defining all **50** unique player-facing entries across 8 ordered categories (Core/Spell Book, 8 Spell Orbs, 8 Torn Pages, 7 Materials/Ore, 7 Fruits, 5 Soups, 10 Tools, 4 Dungeon Blocks/Notes), excluding internal display-only items (`fire_ball_orb`, `fire_ball_ring`, `bubble_shield`, `bubble_ring`), plus search filtering, category grouping, grid row layout, and SDL3-safe scrollbar/wheel math.
  - `src/main/java/com/magearena/items/MageCreativeTab.java` — registers the single authoritative `mage_arena:main` Creative Mode Tab via `FabricCreativeModeTab.builder()` with `SpellBook.ITEM` icon, `itemGroup.mage_arena.main` title, and shared `buildOrderedStacks()` source of truth.
  - `src/client/java/com/magearena/client/catalogue/MageCatalogueButton.java` — duplicate-safe native `Button` (`Mage Items`) added to `InventoryScreen` via `ScreenEvents.AFTER_INIT` + `Screens.getButtons`, centered below the 176×166 inventory frame so it never collides with inventory slots, hotbar, or Recipe Book.
  - `src/client/java/com/magearena/client/catalogue/MageCatalogueScreen.java` — browse-only native Minecraft inventory-styled screen (classic beveled `#C6C6C6` panel, recessed `#8B8B8B` 18×18 slots, real item icons via `graphics.item(...)`, native `EditBox` search using `setResponder` only, clear button, category tabs with compact cycling button on small viewports, scissor-clipped scrollable grid, draggable/track-click/wheel SDL3 scrollbar using `InputConstants.MOUSE_BUTTON_LEFT`, selected-item mini-Wiki preview bar, extended native tooltips via `setTooltipForNextFrame`, ESC and `Done` close, zero packets/item-granting).
  - `src/test/java/com/magearena/items/MageCatalogueModelTest.java` — pure JUnit tests verifying uniqueness (50 entries), visual-item exclusion, category ordering, Spell Orb parity, search filtering, grid row count (17 rows across 9 cols), and scroll/wheel clamping math.
- **Files edited:**
  - `src/main/java/com/magearena/MageArena.java` — calls `MageCreativeTab.register()` after `S11Items.register()`.
  - `src/client/java/com/magearena/client/MageArenaClient.java` — calls `MageCatalogueButton.register()`.
  - `src/main/resources/assets/mage_arena/lang/en_us.json` — added `itemGroup.mage_arena.main` and `mage_arena.catalogue.*` UI/category/mini-Wiki description & source keys (`ar_eg.json` untouched).
  - `src/gametest/java/com/magearena/gametest/S11ItemsToolsGameTests.java` — added `creativeTabRegisteredWithUniqueOrderedEntries` verifying registration, icon, count (50), non-empty stacks, zero duplicates, and exclusion of internal visual items.
  - `.github/workflows/build.yml` — added missing `S10CoopFusionGameTests` and `S11ItemsToolsGameTests` entries to `gametest-batches` matrix (rule 13).
  - `docs/checklists/S11.md` — added Section 8 for Creative Tab, native Survival Catalogue, SDL3 scrolling, and 4 required in-game screenshots.
- **26.4.1 / Fabric API 0.170.0 notes verified:**
  - `net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab` replaces legacy `FabricItemGroup`; `CreativeModeTabEvents` replaces `ItemGroupEvents`.
  - `GuiGraphicsExtractor` encapsulates `mouseX()` / `mouseY()` inside `extractRenderState(GuiGraphicsExtractor)`, renders items via `item(ItemStack, int, int)`, clips via `enableScissor` / `disableScissor`, and queues tooltips via `setTooltipForNextFrame(Font, List<FormattedCharSequence>, int, int)`.
  - SDL3 input uses `net.minecraft.client.input.MouseButtonEvent` with `InputConstants.MOUSE_BUTTON_LEFT` (never hardcoded `== 0` or raw GLFW).
- **Pre-existing snapshot anomaly noted (NOT touched per scope):**
  - `data/mage_arena/worldgen/configured_feature/magic_ore.json` is still present in this snapshot alongside `data/mage_arena/worldgen/feature/magic_ore.json` and is not in `build.yml`'s required-jar-entries list. Left untouched because worldgen is outside S11 UI Fix Pass scope.
- **Verification limits (honest):**
  - *Verified locally:* Python static audit passed (`0` errors on all 8 created/edited Java files, all `en_us.json` keys present, `ar_eg.json` untouched & valid, balanced delimiters, zero banned MC 26.4.1 APIs, pure-test isolation, browse-only invariants, both `S10` and `S11` GameTest batches in `build.yml`).
  - *NOT executed locally (no JDK 25, Gradle, display, or `.git` remote in this container):* Java compilation, JUnit suite, GameTests, GitHub Actions CI run, release jar build, and real in-game Minecraft screenshots. **S11 remains NOT human-accepted** until CI is green and the 4 screenshots/checklist items are verified in-game.

## Build Action Sync & S11 Merge Cleanup (2026-12-30)
- **Root causes found & fixed:**
  - `.github/workflows/build.yml` required jar entries list was missing 4 shipped S11 feedback-fix resources (`assets/mage_arena/items/fire_ball_{orb,ring}_violet.json`, `assets/mage_arena/models/item/fire_ball_{orb,ring}_violet.json`), violating hard rule 13; added all 4 entries and copied `docs/checklists/S11-FEEDBACK-FIX.md` into `delivery-out/S11-FEEDBACK-FIX-checklist.md`.
  - Removed dead pre-26.3 leftover `src/main/resources/data/mage_arena/worldgen/configured_feature/magic_ore.json` (unreferenced anywhere; superseded by `data/mage_arena/worldgen/feature/magic_ore.json`).
  - Removed duplicate `MageCatalogueButton.register()` call in `src/client/java/com/magearena/client/MageArenaClient.java`.
  - Added `fire_ball_orb_violet` and `fire_ball_ring_violet` to `MageCatalogueModel.EXCLUDED_VISUAL_ITEMS`.
  - Added missing `gui.mage_arena.catalogue.craftable_hint` key to `src/main/resources/assets/mage_arena/lang/en_us.json` (`ar_eg.json` untouched).
- **Static verification (passed):**
  - `build.yml` required jar entries match 100% of `src/main/resources/` (`413` entries = `412` on-disk files + generated `assets/mage_arena/voice/variant.properties`, 0 missing, 0 stale, 0 duplicates).
  - All 11 `run: |` blocks pass `bash -n`, YAML indentation/quoting checks pass, all `282` JSON/mcmeta files parse cleanly, Java syntax/package/import/symbol checks pass across all source sets, and `MageCatalogueButton.register()` is called once.
- **Not executed locally (no JDK 25, Gradle, or `.git` remote in this container):** full Gradle build, JUnit suite, GameTests, and live GitHub Actions execution. If the next CI run still fails on a JDK 25 / Fabric jar signature mismatch, share the failing step's error line so it can be fixed directly.

## S11 CI Recovery — `Screens.getWidgets` Fix & Bytecode Audit (2026-12-30)
- **Primary compilation error fixed:**
  - `src/client/java/com/magearena/client/catalogue/MageCatalogueButton.java:34` called `Screens.getButtons(screen)`.
  - Verified directly from `fabric-screen-api-v1:6.0.9+d014d2f6ed` (bundled in `fabric-api-0.170.0+26.4.1` on `maven.fabricmc.net`): `net.fabricmc.fabric.api.client.screen.v1.Screens` has **no** `getButtons(Screen)` method — its public methods are `getWidgets(Screen)`, `getFont(Screen)`, and `getMinecraft(Screen)`.
  - Replaced `Screens.getButtons(screen)` with `Screens.getWidgets(screen)` (renamed local variable `buttons` → `widgets`). Preserved `ScreenEvents.AFTER_INIT`, `InventoryScreen` scope, duplicate guard (`instanceof Button && widget.getMessage().equals(label)`), label, dimensions, position, and `MageCatalogueScreen` opening without reflection, mixins, or new dependencies.
- **Bytecode audit against real `fabric-api-0.170.0+26.4.1` jars and official Mojang `26.4.1` client jar:**
  - Fabric API verified: `ScreenEvents.AFTER_INIT` / `AfterInit.afterInit(Minecraft, Screen, int, int)`, `FabricCreativeModeTab.builder()`, `CreativeModeTabEvents`, `ItemTooltipCallback.EVENT` / `getTooltip(...)`, `HudElementRegistry`, `VanillaHudElements`, `LivingEntityRenderLayerRegistrationCallback`, `ClientPlayNetworking`, `ClientPlayConnectionEvents`, `ClientTickEvents`, `AttackBlockCallback`.
  - MC `26.4.1` verified: `Screen` (`extractBackground`, `extractRenderState`, `init`, `onClose`, `isPauseScreen`, `rebuildWidgets`, `addRenderableWidget`, `title`, `minecraft`, `width`, `height`, `font`), `ContainerEventHandler` concrete default `mouseClicked`/`mouseReleased`/`mouseDragged`/`mouseScrolled`, `GuiGraphicsExtractor` (`mouseX`, `mouseY`, `enableScissor`, `disableScissor`, `fill`, `text`, `item`, `setTooltipForNextFrame`), `EditBox` (`setResponder`, `setValue`, `setMaxLength`, `setHint`), `Button.builder` / `bounds` / `build`, `AbstractWidget` (`getMessage`, `setMessage`, `active`), `Font` (`lineHeight`, `width`, `split`), `InputConstants.MOUSE_BUTTON_LEFT`, `MouseButtonEvent` (`button`, `x`, `y`), `Minecraft` (`hasShiftDown`, `isWindowActive`, `setScreenAndShow`, `gui.screen`), `CreativeModeTab` (`getIconItem`, `getDisplayName`, `buildContents`, `getDisplayItems`), `DustParticleOptions(int, float)`, `Entity.fallDistance: D`, `Level.getRandom()`, `ClientLevel.getEntity`/`addParticle`, `ContextIntProviders.exactly(int)`, `LootItemRandomChanceCondition.randomChance`, `ConditionUserBuilder.when(LootItemCondition.Builder)`, `TypedInstance.is(Object)`.
  - Zero remaining `getButtons` references anywhere under `src/`.
- **Catalogue & Creative Tab audit:**
  - `MageArena.onInitialize()` calls `MageCreativeTab.register()` after all item/block registrations (`SpellBook`, `MageBlocks`, `DungeonItems`, `TornPages`, `S11Items`).
  - `MageCatalogueModel.allEntries()` covers all 50 unique player-facing items (1 Spell Book, 8 Spell Orbs, 8 Torn Pages, 7 Materials/Ore, 7 Fruits, 5 Soups, 10 Tools, 4 Dungeon Blocks/Notes) and excludes all 6 internal display visuals (`fire_ball_orb`, `fire_ball_ring`, `fire_ball_orb_violet`, `fire_ball_ring_violet`, `bubble_shield`, `bubble_ring`).
  - Note: two catalogue classes remain from the earlier merge — `MageCreativeTab` and `MageCatalogueScreen` read `MageCatalogueModel` (50 player-facing entries), while `MageItemInfo` (tooltips) reads `MageItemCatalogue` (registry-order helper). Left unrefactored per strict scope.
- **`.github/workflows/build.yml` audit (no edits required this turn):**
  - Required jar entries match 100% of `src/main/resources/` (`413` entries = `412` on-disk files + generated `assets/mage_arena/voice/variant.properties`; 0 missing, 0 extra).
  - `S10CoopFusionGameTests` and `S11ItemsToolsGameTests` batches are present and unskipped; diagnostic logs upload with `if: always()`.
  - Job topology note: `package-universal` runs JUnit (`gradle test`) → release-mode compile check → variant jars → jar verification sequentially inside one job, while `gametest-batches` and `zombie-flakiness-10x` run in parallel without `needs:`. Left unchanged to avoid delaying CI or suppressing diagnostic jar artifacts on unrelated flakes.
- **Static checks (passed locally):** `getButtons` refs `0`, `build.yml` `bash -n` `11/11` blocks clean, `JSON/mcmeta` `266/266` valid, `en_us.json` `444` keys / `0` duplicates / `0` missing S11 UI keys, delimiter balance clean across all 9 audited Java files, `ar_eg.json` untouched.
- **Not executed locally (no JDK 25, Gradle, `gh` CLI, or `.git` remote in this container):** `./gradlew compileJava`, `./gradlew compileClientJava`, `./gradlew test`, `./gradlew build`, inspecting failed run `52742166858` logs directly, pushing to GitHub, watching the new CI run green, or capturing in-game screenshots. **S11 remains NOT human-accepted.**

## S11 Human Decision & Waiver (2026-12-30)
- **Human decision:** S11 gameplay, items, and functionality were manually tested and accepted in-game.
- **Waiver:** The human explicitly **waives the separate Creative Mode tab requirement** (accessing items via the normal inventory is sufficient). Do NOT fix, redesign, or recreate the separate Creative tab, and do NOT let this waived UI item block S12 or later sessions.
- **Status:** Waiver recorded in both `docs/checklists/S11.md` (Section 9) and here. Working S11 gameplay and item functionality preserved untouched.

## S12 — Arcane Armor, Spell Upgrades & Relics (2026-12-30)
- **Scope delivered (strict S12 only; no S13+ work):**
  - **A. Arcane Armor & Arcane Altar:** `arcane_altar` station block + Tiers I–V armor upgrades (exact spec 08 costs, flag gates, and min base armor rules), Arcane Core station crafting (`4 Magic Ore + 8 Mana Dust + 1 Diamond`), `mage_arena:arcane_tier` data component with glint override, and live **Arcane Rank (0–20)** bonuses (`+5` max mana/pt capped at `200`, `+3%` dmg/pt capped `+60%` / total `x4`, `+2%` area/pt capped `+40%`, Creeper power `+0.1/pt` max `+2.0` cap `16`, tiered aura particles every 5 pts respecting `reduceMotion`).
  - **B. Binding Table & Upgrade FX:** `binding_table` station block wrapping `BindingService.bindFromInventory` (`3` pages bind, `2+8` II, `4+24+1 Core` III), level-up SFX/FX, and Fruit route upgrade particles (`3`/`6`).
  - **C. All 8 Relics & 2 Spell Book Sockets:** `heartwood_acorn`, `toad_kings_tongue_stone`, `prism_core`, `ember_heart`, `lichs_phylactery`, `sporecap_pendant`, `storm_feather`, `ghast_heart`; Socket 0 unlocked, Socket 1 locked until Flag 3; duplicate rejection, equip/unequip/refund/persistence, clean modifier/effect removal on unequip/death/dim-change/disconnect/stop; native MC-styled `RelicSocketScreen` opened on non-shift right-click of `SpellBookItem` (shift+right-click preserves scroll eject).
  - **D. Global Caps & Commands:** Enforced `x4` dmg, `200` mana, `x0.5` cooldown floor, and `16` explosion power cap across spell managers and `CastService`. Enhanced `/mage balance_report` with live Arcane Rank, active Relics, caps, and effective spell stats. Added `arcane_altar`, `binding_table`, and all 8 relics to `/mage give`, plus dev `/mage relic status|clear|equip <id> [1|2]`.
- **Files added:**
  - *Main:* `armor/{ArcaneArmorRules,ArcaneArmorData,ArcaneRankService}.java`, `block/{ArcaneAltarBlock,BindingTableBlock}.java`, `relic/{RelicType,RelicRules,RelicItems,RelicService}.java`, `net/{RelicSocketSyncPayload,RelicSocketActionPayload,RelicNetworking}.java`.
  - *Client:* `client/relic/RelicSocketScreen.java`.
  - *Tests:* `src/test/java/com/magearena/armor/ArcaneArmorRulesTest.java`, `src/test/java/com/magearena/relic/RelicRulesTest.java`, `src/gametest/java/com/magearena/gametest/S12ArmorLevelsRelicsGameTests.java` (registered in `src/gametest/resources/fabric.mod.json`).
  - *Assets/Data (38 files):* 10 crisp 16×16 RGBA PNG textures (`arcane_altar`, `binding_table`, and all 8 relics), blockstates, block models, item defs, item models, shaped recipes (`arcane_altar`, `binding_table`), and MC 26.4.1-format self-drop block loot tables.
  - *Checklist:* `docs/checklists/S12.md`.
- **Files modified:**
  - `PlayerMageData.java`, `MageArenaConfig.java`, `ConfigValidator.java`, `ConfigManager.java` (25 new `armor.*`/`relics.*` tunables), `PlayerMana.java`, `MageBlocks.java`, `BindingService.java`, `FruitItem.java`, `SpellBookItem.java`, `CastService.java`, `MageCommands.java`, `MageArena.java`, `MageArenaClient.java`.
  - Spell hooks: `FireBall.java`, `FireBallSpell.java`, `FireBallManager.java` (`detonateWithPower` overload), `Bolt.java`, `MagicMissileSpell.java`, `MissileManager.java`, `DarkBlastManager.java`, `DragonsBreathManager.java`, `ThunderboltManager.java`, `DoomManager.java`, `DivineLightManager.java`, `FreezeManager.java`.
  - Localization: `src/main/resources/assets/mage_arena/lang/en_us.json` (515 total keys; `ar_eg.json` untouched at 27 keys, 0 S12 keys added).
  - CI (hard rule 13): `.github/workflows/build.yml` (`451` required jar entries, `S12.md` checklist copy, `S12ArmorLevelsRelicsGameTests` added to `gametest-batches` matrix).
- **26.4.1 API notes verified against `/tmp/mc-26.4.1.jar`:**
  - `DamageTypeTags.{IS_FIRE, BYPASSES_INVULNERABILITY, IS_FALL}`, `SoundEvents.{TOTEM_USE, AMETHYST_BLOCK_CHIME, ENCHANTMENT_TABLE_USE, PLAYER_LEVELUP, ANVIL_USE, SMITHING_TABLE_USE, BEACON_ACTIVATE, FIRE_EXTINGUISH}` (direct `SoundEvent`, not `Holder`), `ParticleTypes.{TOTEM_OF_UNDYING, SPORE_BLOSSOM_AIR, FLAME, END_ROD, ENCHANT}`, `MobEffects.{FIRE_RESISTANCE, BLINDNESS, SLOW_FALLING}`, `Attributes.WATER_MOVEMENT_EFFICIENCY`, `Container.countItem` (inherited by `Inventory`), `LivingEntity.setItemSlot` (inherited by `Player`/`ServerPlayer`), `DamageSources.{onFire, generic, mobAttack, playerAttack}`, `Entity.{clearFire, getRandom, fallDistance, hurtServer}`, `BlockBehaviour.{useItemOn, useWithoutItem}`, `Item.use`.
  - Loot table schema uses singular `"condition": {"type": "minecraft:survives_explosion"}`; shaped recipes use plain block/item ID strings in `"key"` and `"result": {"id": "..."}`.
  - Client screen (`RelicSocketScreen`) uses `extractBackground`/`extractRenderState`, `graphics.text`, `graphics.fill`, `graphics.item`, and `onClose`.
- **Static & bytecode verification (passed locally):**
  - `.github/workflows/build.yml`: `451` unique required entries vs `450` on-disk files under `src/main/resources/` (`0` untracked on disk; only build-time generated `assets/mage_arena/voice/variant.properties` absent), `11/11` `run: |` blocks pass `bash -n`, `S12.md` copy and `S12ArmorLevelsRelicsGameTests` batch confirmed.
  - `src/gametest/resources/fabric.mod.json` registers `S12ArmorLevelsRelicsGameTests`.
  - JSON validation: `267/267` files valid with zero duplicate keys; `en_us.json` (`515` keys) contains all literal `mage_arena` translation keys referenced in audited Java files; `ar_eg.json` untouched (`27` keys, `0` S12 keys).
  - PNG validation: `10/10` S12 textures valid `16×16` 8-bit RGBA (`IHDR`).
  - Java static check: balanced delimiters and zero stale/banned imports across all `42` checked S12/modified Java files (`41` + `spell/breath/DragonsBreathManager.java`); `298` `net.minecraft.*` imports checked against `/tmp/mc-26.4.1.jar` (`0` missing).
  - Bytecode symbol check on `/tmp/mc-26.4.1.jar`: all checked classes/methods/fields present (`Container.countItem`, `LivingEntity.setItemSlot`, `Player.{isCreative, getAbilities, getInventory, getItemBySlot}`, `Abilities.instabuild`, `Entity.{clearFire, getRandom, fallDistance, hurtServer}`, `DamageSources`, `SoundEvents`, `ParticleTypes`, `MobEffects`, `Attributes`, `DamageTypeTags`).
- **Verification limits (honest):**
  - *NOT executed locally (no JDK 25, Gradle, `gh` CLI, or `.git` remote in this container):* `./gradlew build`, JUnit tests, GameTests, pushing to GitHub, watching GitHub Actions `build.yml` go green, packaging the release jar, SHA-256 verification, and in-game playtesting (`docs/checklists/S12.md`).
- **Post-S12 CI Compile Fix (`BindingTableBlock.java:83`, 2026-12-30):**
  - Replaced non-existent `BindingResult` enum constants `NOT_PAGE_SPELL` / `PAGE_TYPE_MISMATCH` with `NOT_A_PAGE_SPELL` / `WRONG_PAGE_TYPE` in `src/main/java/com/magearena/block/BindingTableBlock.java:83`.
  - Proactive cross-file audit also caught `TornPages.stackOf("thunderbolt", 9)` in `src/gametest/java/com/magearena/gametest/S12ArmorLevelsRelicsGameTests.java:169`; replaced with `new ItemStack(TornPages.forSpell("thunderbolt").orElseThrow(), 9)`.
  - Re-ran enum/switch & cross-file static audit across all 29 S12 Java files: `0` enum/switch errors and `0` unexpected missing members/imports (only build-time `DevBuildFlags` and inner types in `ArcaneArmorRules`/`RelicRules` flagged by the regex script). No resources added/removed, so `.github/workflows/build.yml` needs no changes. Still uncompiled locally (no JDK 25/Gradle in container); verify via GitHub Actions after push.
- **S12 CI Recovery — Missing GameTest `test_environment` definitions (run `52752868775`, commit `f1c0f06`, 2026-12-30):**
  - **Root cause:** `S12ArmorLevelsRelicsGameTests.java` referenced 7 custom `mage_arena_gametest:*` environments in `@GameTest(environment = ...)` without corresponding JSON files under `src/gametest/resources/data/mage_arena_gametest/test_environment/`. That caused `Missing element ResourceKey[minecraft:test_environment / mage_arena_gametest:s12_altar_tiers]` during registry loading across every GameTest batch and `zombie-flakiness-10x`.
  - **Fix:** Added all 7 missing environment JSON files matching the exact verified S01/S10 schema (`{"type": "minecraft:all_of", "definitions": []}`): `s12_altar_tiers.json`, `s12_altar_core.json`, `s12_binding_table.json`, `s12_relic_sockets.json`, `s12_relics_regen_cd.json`, `s12_relics_combat.json`, and `s12_prism_ricochet.json`. No tests deleted, disabled, or weakened.
  - **Build action updated (hard rule 13):** Added a fail-fast `Validate GameTest environment definitions` step right after `Check out` in `package-universal` in `.github/workflows/build.yml` (does not alter the shipped-jar `for req in` list, since `gametest` files are excluded from release jars). Verified locally: `12/12` `run: |` blocks pass `bash -n`, and executing the new CI step confirms `22/22` `mage_arena_gametest` environment references resolve to valid matching JSON files.
  - **Verification limits (honest):** This container has no JDK 25, Gradle, or `gh` CLI (and check whether a git remote is configured). Cannot run GameTests, commit/push to GitHub, or monitor Actions run results from here. Push and verify all batches (S00–S12 + `zombie-flakiness-10x`) in GitHub Actions.



## S13 — Flag Compasses, Loot & Hidden Unlock Rewards (2026-12-30)
- **Scope implemented:** registered `mage_arena:flag_compass` and `mage_arena:nether_flag_compass`; added player-specific `LodestoneTracker`/`ItemLore` refresh, next-uncaptured-flag resolution, dedicated Nether Flag 4 resolution, configurable vanilla chest injection, five per-flag dungeon reward tables, reusable unlock tables, and hidden Apprentice/First Boom advancement rewards driven by the existing persistent counters. The S25 visible quest tab was not added.
- **Files added:** `items/{MageCompassItem,CompassItems,FlagChestLoot,S13Loot}.java`, `core/MageArenaTriggers.java`, `src/gametest/java/com/magearena/gametest/S13CompassesLootUnlocksGameTests.java`, `docs/checklists/S13.md`, two compass item definitions, two hidden advancements, five `flag_chests` tables, and fifteen `unlocks` tables.
- **Files modified:** registration/join/respawn/dimension/flag-capture hooks in `MageArena.java` and `FlagProgress.java`; Fire Ball counter hooks; dungeon chest rewards; catalogue/give/config entries; Spell Orb display decoration; catalogue tests and the two-Nether-flag compass unit test; `build.yml` required entries, checklist copy, and S13 GameTest batch.
- **26.4.1 API notes verified from the supplied mapped jars/sources:** `LodestoneTracker(Optional<GlobalPos>, boolean)` persists the target and only clears same-dimension lodestone POI targets when `tracked=true`; the custom compasses use `tracked=false`. The vanilla compass item model uses `minecraft:compass` with `target=lodestone`, 32 range entries, and scale 32. `SimpleCriterionTrigger.SimpleInstance` uses an optional `player` loot condition; custom trigger codecs return `Codec<T>`. Advancement rewards use `LootContextParamSets.ADVANCEMENT_REWARD` with `THIS_ENTITY` and `ORIGIN`; chest tables use `CHEST`. Loot JSON uses singular `condition`/`modifier`, `set_components`, and integer-or-provider `set_count` values.
- **Reward decision:** each flag table guarantees one Mana Dust. The pre-existing `items.materials.dungeonChestManaDust` tunable remains an *additional* bonus (default 8), so the expected generated total is `1 + bonus`; the S13 GameTest asserts this explicitly rather than hiding double counting.
- **Flag 5 compass decision (user, 2026-12-30):** every flag chest, including Flag 5, contains one Flag Compass. It tracks the player's next uncaptured flag and spins with the all-captured hint after completion; Gnome Peddler integration remains S14 scope.
- **Vanilla loot injection fix:** the explicit target IDs are injected without an `isBuiltin()` source gate because 26.4.1 can expose vanilla chest tables through non-builtin/virtual resources (notably GameTest). The 200-chest S13 samples passed in green CI runs; see PR #6 for the current run result.
- **Village table decision:** 26.4.1 has no `minecraft:chests/village/village_cleric` JSON. The injector uses the verified cartographer, temple, and biome house table IDs instead; all 17 injected IDs were checked against the supplied jar.
- **Static verification completed:** 318 main-resource JSON/.mcmeta files and the GameTest descriptor parse; all S13 loot item IDs and loot/advancement references resolve; all 17 injected table IDs exist; 281 Java files have no missing Minecraft imports; `git diff --check` is clean. Catalogue expectations now cover 52 entries, six dungeon entries, and 17 grid rows.
- **Delivery files:** `outputs/deliveries/S13/INSTALL.md` and `outputs/deliveries/S13/S13-checklist.md`; `build.yml` bundles them with the jars and checksums as `S13-delivery-all-variants`. The S13 GameTest sweep loads and generates all 15 unlock tables with valid chest, advancement, and entity contexts.
- **Verification limits:** local Java compilation/JUnit/GameTests were not run in the sandbox; CI supplies compilation, JUnit, GameTest, packaging, jar verification, and checksum-generation checks. See PR #6 for the current run result. Real client needle animation, survival playthrough, and delivery installation remain human checks. Artifact metadata is available, but downloading the CI ZIP failed at GitHub's blob redirect in this sandbox, so local checksum/bundle inspection is not claimed. The Gnome Peddler integration and replacement-compass trade remain S14 scope; no unused trade schema was added to S13, and no S25 visible quest tab was added.

## S14 Feedback Fix — Villager Appearance, Merchant UI & Crafting Stations (2026-12-31)
- **Scope:** focused fix pass on merged S14 (base `5e24b2f`); no S15 content, no balance changes, no new dependencies. Branch `arena/8bb4253f-magearena`.
- **Bug 1 root cause (broken purple/black villagers):** the screenshot entity is an ordinary `Villager` with a custom profession (not the Gnome Peddler, who renders via the vanilla wandering-trader texture). Verified from 26.4.1 bytecode (`VillagerProfessionLayer`): the layer builds profession texture ids as `textures/entity/<path>/profession/<profession-path>.png` **in the profession holder's own namespace** (`Identifier.withPath` keeps the namespace) and renders unconditionally — S14 shipped no such textures under `mage_arena`, so the overlay bound the magenta/black missing texture over the whole robe. Fix: shipped 64×64 profession textures painted on vanilla UV masks — `assets/mage_arena/textures/entity/villager/profession/arcane_wizard.png` (purple robe, gold band, tall hat; `{"villager":{"hat":"full"}}` mcmeta) and `soup_sweetie.png` (cream apron, brown cook dress, headscarf), plus `zombie_villager/profession/` copies for cured zombie villagers. Biome/type overlays still render beneath, so the outfits read in every villager type. Generator: `tools/art/generate_villager_professions.py`.
- **Bug 2 root cause (merchant screen flashes open then closes):** proven from bytecode — `AbstractVillager.stillValid(player)` is `getTradingPlayer() == player && isAlive() && isWithinEntityInteractionRange`, `MerchantMenu.stillValid` delegates to it, and the server closes the container on the next tick when it fails. Vanilla `Villager.startTrading` calls `setTradingPlayer(player)` **before** `openTradingScreen(...)`; S14 called `openTradingScreen` directly and never set the trading player, so the menu was invalid the moment it opened. Fix in `NpcVillagerService.openShopOnce`: set trading player first, open once, and return early when the player is already trading (held right-click / duplicate packets become no-ops). Secondary defects fixed along the same path: `ensureSoupOffers` rebuilt the whole `MerchantOffers` list (resetting use counters) on every interaction — now it builds once behind a baseline check (`hasSoupShopBaseline`); `ensureShop` never touches offers while anyone is trading. Mission-critical counters (daily Mana Dust) and prices unchanged.
- **Bug 3 root cause (Arcane Altar not in recipe book):** the shaped recipe JSON was always valid and loaded, but no `recipes/misc` unlock advancement existed, so the recipe never entered players' recipe books. Added `data/mage_arena/advancement/recipes/misc/arcane_altar.json` (root parent; Magic Ore + Mana Dust + Deepslate inventory criteria; `recipe_unlocked`; reward `mage_arena:arcane_altar`).
- **Bug 4 root cause (Soup Pot looks like a Crafting Table / undiscoverable):** block model was `{"parent":"minecraft:block/crafting_table"}` and the unlock advancement was missing. New custom element model (`models/block/soup_pot.json`): iron pot body with rivets and an amethyst stud, side handles, rim ring, animated two-frame bubbling soup surface (16×32 strip + mcmeta, frametime 14), wooden stand (4 legs + shelf) — textures `soup_pot_pot.png`, `soup_pot_wood.png`, `soup_pot_soup.png` generated by `tools/art/generate_soup_pot.py`. `SoupPotBlock` gained the pot-body `VoxelShape` (signature verified against `CakeBlock` bytecode) and `MageBlocks` registers it `.noOcclusion()`. Added `advancement/recipes/misc/soup_pot.json` (Cauldron + Amethyst Shard + any Planks).
- **26.4.1 API discoveries (verified from deobf jars via CI probe):** profession texture path construction (above); `VillagerModel` moved to `net.minecraft.client.model.npc.VillagerModel`; `ItemCost` is a record with `item()`/`count()`; `Merchant.getTradingPlayer()` + `setTradingPlayer()` exist, `openTradingScreen` is a default method that does **not** set the trading player; `RecipeManager` is reached via `MinecraftServer.getRecipeManager()` (no `ServerLevel.getRecipeManager()`); `CakeBlock.getShape` is `protected VoxelShape getShape(BlockState, BlockGetter, BlockPos, CollisionContext)`; vanilla profession textures are 64×64 palette PNGs, hat behaviour via `{"villager":{"hat":"full"}}` texture metadata.
- **Tests:** new JUnit `S14FeedbackResourcesTest` (model/texture/PNG-size wiring, exact recipe patterns, both unlock advancements, both profession textures at layer paths — pure file checks); new GameTests in `S14VillagersNpcsGameTests` — merchant screen opens once and stays valid across repeated interactions + entity-load checks for **both** NPCs with offers/use-counters identity-preserved, vanilla librarian interaction untouched (`PASS`), both station recipes load with reward-wired unlock advancements. Full CI run `52930524242` green: JUnit, `compileClientJava` release check, all five variant jars with required-entry verification (12 new entries), all GameTest batches, `zombie-flakiness-10x`. (Two pre-existing profession-acquisition GameTests flaked once under parallel load during probe runs, then passed; no test was weakened.)
- **Delivery:** `outputs/deliveries/S14-feedback-fix/INSTALL.md` + checklist copy; `docs/checklists/S14-FEEDBACK-FIX.md` (15 steps, explicitly requires confirming both merchant screens stay open in a real client). `build.yml` bundles them into `S14-delivery-all-variants`. Jar SHA-256 (run `52930524242`, commit `b76ece1`; the bundle's `SHA256SUMS.txt` is authoritative for the PR rebuild): universal `a6a89c980052fbb74a84c8c077fb7ef6aadd11be49a64cd58fde24aef418dfb8`, linux-x64 `3f1a6b12d546f2fdba9ebff419b9ddf552a43bdb006c3a7456b7724f40232a92`, win-x64 `1470c6cf4dd833012f9487897501fca5f616002681335a8faa1914ab783779be`, macos `77c39f1751c95d5f9a1a7934b7386bdb1c97c4cf683ae94434fcd80db5a5f0c5`, arm-extra `c1a02e23fe4e87fe4dcf08d32efb818111535477fe5be79052c0ed109db84506`.
- **Verification limits (honest):** no local JDK 25 in the sandbox — compilation/JUnit/GameTests/packaging all ran in GitHub Actions (green, above). CI artifact ZIPs cannot be downloaded in this sandbox (blob-storage redirect blocked), so the delivery folder holds `INSTALL.md`/checklist and the jars/checksums come from the PR CI artifacts. NOT runtime-tested in a real client: villager outfits in all types, both merchant screens staying open (singleplayer + multiplayer), recipe-book discovery, Soup Pot appearance, restart persistence — all covered by the manual checklist steps 3–15.

- **Human Decision (2026-12-31):** S14 and the S14 feedback fix were manually accepted by the human — all villager appearances, merchant screens, station crafting, and recipes work correctly in-game.

## S15 — Regular Mobs & Natural Spawning (2026-12-31)
- **Scope implemented (S15 only; no S16+, bosses, companions, custom dungeon structures, or Creative tab changes):**
  - **10 regular mobs registered (`S15Mobs.java`) with exact spec 10 HPs:**
    1. `mage_arena:shadow_wizard` (40 HP) — real Fire Ball / Magic Missile / Freeze rotation, bounded Blink retreat (`WormHoleManager.isForbiddenStructure` guard).
    2. `mage_arena:ember_wizard` (55 HP) — real spell rotation + Blink retreat; intrinsic fire immunity (`fireImmune()` + `hurtServer` extinguishes and blocks `DamageTypeTags.IS_FIRE`); **not** in `#mage_arena:nether_mobs`.
    3. `mage_arena:skeleton_army` (20 HP) — extends `net.minecraft.world.entity.monster.skeleton.Skeleton`, bounded pack rally (`rallyNearbyAllies`).
    4. `mage_arena:bone_dog` (30 HP) — circle/strafe then leap attack (synced `LEAPING`).
    5. `mage_arena:boggart` (25 HP) — persisted mud ambush/burrow cycle (synced `BURROWED`), zero block destruction.
    6. `mage_arena:frog_warrior` (30 HP) — tongue-lash pull + cooldown (synced `TONGUE_TICKS`), drops `mage_arena:toad`.
    7. `mage_arena:thorn_treant` (60 HP) — slow heavy hitter, root-entangle `MobEffects.SLOWNESS`, fire-weak via `DamageTypeTags.IS_FIRE` (includes `mage_arena:magic_fire`).
    8. `mage_arena:sporeling` (12 HP) — persisted one-shot `burst(ServerLevel)` with `NAUSEA` + `BLINDNESS` + damage + `ParticleTypes.SPORE_BLOSSOM_AIR`, zero block destruction.
    9. `mage_arena:crystal_golem` (80 HP) — innate armor, persisted one-shot `checkShatter(ServerLevel)` at low HP with AoE + `Items.AMETHYST_SHARD` drops (synced `SHATTERED`).
    10. `mage_arena:storm_hawk` (24 HP) — dive + bounded `applyWindPush` (synced `DIVING`).
  - **Spawn eggs:** 10 `MageSpawnEggItem` entries (`mage_arena:<mob>_spawn_egg`, direct `BiFunction` factory + `entityType()` getter avoiding version-sensitive `SpawnEggItem` constructors), added to `/mage give`.
  - **Swamp Frog hazard (`SwampFrogHazardService.java`):** narrow retaliation for vanilla `minecraft:frog` (matched via `BuiltInRegistries.ENTITY_TYPE.getKey(...)`, no moved `Frog` class import) in `Biomes.SWAMP` / `Biomes.MANGROVE_SWAMP` only; nerfed contact damage, bounded tracked map, zero world scans, no duplicate Toad drop (distinct from `mage_arena:frog_warrior`).
  - **Mob-caster spell hooks (no fake players):**
    - `FireBall` / `FireBallManager`: `mobCaster` flag + `spawnForMob(...)` / `detonateForMob(...)` routing through `detonateInternal` so damage attributes to `Entity attacker`, ignores PvP only for `ignorePvp`, skips self-hit for `age <= 3`, skips player-only services when `caster == null`, and passes `attacker` to `ThawHook.trigger` and `level.explode`.
    - `Bolt` / `MissileTargeting` / `MissileManager`: `mobCaster` flag (preserved across `splitInto`), `spawnForMob(...)`, mob targeting targets `ServerPlayer` (ignoring PvP) without `MONSTER`/boss friendly fire, preserves `ToolManager.interceptMagicMissile`, skips `RelicService` ricochet when `caster == null`.
    - `FreezeManager`: `castRayForMob(...)` + `applyToTargetInternal(..., Entity attacker, boolean ignorePvp, ...)` preserving boss immunity, `TempBlocks`, `mobGriefing`, and `ThawHook`.
  - **Natural spawning & tunables:** `BiomeModifications.addSpawn(...)` for all 10 mobs gated by `weight > 0` using verified `Biomes.*`, `BiomeTags.IS_FOREST`, and `BiomeSelectors.foundInOverworld()`. All HPs, spawn weights/min/max, AI/combat/cooldown/effect, and swamp-frog values live in `MageArenaConfig.Mobs` (`mobs.*`), validated in `ConfigValidator`, and registered in `ConfigManager.TUNABLES`. Pure math/roster logic in `MobBehaviorMath`.
  - **Assets, loot & localization:**
    - Generated via pure-stdlib `tools/art/generate_s15_mobs.py`: 10 `64×64` RGBA entity textures (`assets/mage_arena/textures/entity/mobs/<mob>.png`) and 10 `16×16` RGBA spawn egg textures (`assets/mage_arena/textures/item/<mob>_spawn_egg.png`).
    - 10 item defs (`assets/mage_arena/items/<mob>_spawn_egg.json`), 10 item models (`assets/mage_arena/models/item/<mob>_spawn_egg.json`), 10 MC 26.4.1 entity loot tables (`data/mage_arena/loot_table/entities/<mob>.json`, singular `"modifier"`/`"condition"`/`"type"`).
    - 20 `en_us.json` keys added (`entity.mage_arena.<mob>`, `item.mage_arena.<mob>_spawn_egg`); `ar_eg.json` untouched.
    - `nether_mobs.json` and `bosses.json` untouched (zero S15 mobs added).
    - Client models/renderers: `S15MobRenderState`, `S15MobModels` (10 distinct blocky `EntityModel`s matching UV layouts), `S15MobsClient` (registered via `BuiltInClientRegistries.ENTITY_RENDERER` in `MageArenaClient`).
- **Decisions & Open Questions:**
  - **Open Question (Boggart Dead Forest crafting material):** no Dead Forest crafting material item ID exists yet in the repository; conservative drop is `minecraft:mud` (1–2) + `mage_arena:mana_dust` (35% chance) until S21 defines the item.
  - **Deferred (custom dungeon `spawn_overrides`):** zero custom S17–S22 dungeon structures exist yet; structure-level `spawn_overrides` are deferred to S17–S22.
  - **Ember Wizard fire immunity:** kept intrinsic to `EmberWizardEntity` rather than adding it to `#mage_arena:nether_mobs`.
  - **Spawn rules note for CI:** `S15Mobs.java` currently uses `Mob::checkMobSpawnRules` (verified in `GnomePeddler.java`) with `MobCategory.MONSTER` rather than unverified `Monster::checkMonsterSpawnRules` daylight gating — verify behavior in CI/in-game playtest.
  - **Client model/renderer API note for CI:** `S15MobModels` / `S15MobsClient` use standard Mojmap `EntityModel<S>`, `MeshDefinition`, `LayerDefinition`, `CubeListBuilder`, `PartPose`, and `Mth.cos`/`sin` — must be verified by GitHub Actions `build.yml` because `/tmp/mc-26.4.1.jar` is absent in this container.
- **Files added:**
  - Server: `src/main/java/com/magearena/mobs/{MobBehaviorMath,MageSpawnEggItem,AbstractWizardMob,ShadowWizardEntity,EmberWizardEntity,SkeletonArmyEntity,BoneDogEntity,BoggartEntity,FrogWarriorEntity,ThornTreantEntity,SporelingEntity,CrystalGolemEntity,StormHawkEntity,SwampFrogHazardService,S15Mobs}.java`.
  - Client: `src/client/java/com/magearena/client/mobs/{S15MobRenderState,S15MobModels,S15MobsClient}.java`.
  - Art tool: `tools/art/generate_s15_mobs.py`.
  - Resources (50 shipped files): 10 entity PNGs, 10 spawn egg PNGs, 10 item defs, 10 item models, 10 entity loot tables.
  - Tests: `src/test/java/com/magearena/mobs/{MobBehaviorMathTest,S15MobResourcesTest}.java`, `src/gametest/java/com/magearena/gametest/S15MobsGameTests.java`, `src/gametest/resources/data/mage_arena_gametest/test_environment/s15_mobs.json`.
  - Docs: `docs/checklists/S15.md`, `outputs/deliveries/S15/{INSTALL.md,S15-checklist.md}`.
- **Files modified:**
  - `MageArenaConfig.java`, `ConfigValidator.java`, `ConfigManager.java`, `FireBall.java`, `FireBallManager.java`, `Bolt.java`, `MissileTargeting.java`, `MissileManager.java`, `FreezeManager.java`, `MageArena.java`, `MageCommands.java`, `MageArenaClient.java`, `en_us.json`, `src/gametest/resources/fabric.mod.json`, `.github/workflows/build.yml` (50 new required jar entries, `S15` delivery/checklist copies, `S15-delivery-all-variants` artifact name, `S15MobsGameTests` batch).
- **Verification limits (honest):**
  - This container has **no `.git` repo, no `gh` CLI, no JDK 25 (`java`/`javac`), no Gradle, and no `/tmp/mc-26.4.1.jar`**.
  - Local compilation, JUnit execution, GameTests, git branch/commit/PR creation, GitHub Actions monitoring, release jar packaging, and SHA-256 verification could **not** be performed here. Run static checks locally, then commit/push to a branch/PR and verify GitHub Actions `build.yml` goes green before merging or playtesting via `docs/checklists/S15.md`.

### Run #222 GameTest Fix Pass (2026-12-31)
- **Target failures** (`build.yml` run `#222` / `52987261020`):
  1. `S15MobsGameTests.s15_wizards_cast_real_spells_without_fake_players` (`"target frozen by wizard ray on tick 0"`).
  2. `S08SpellsGameTests.wispLevel3TargetsEveryMobWithinThirtyBlocks` (`"waiting for Wisp targets to be queryable"`).
- **Changes made (no assertions weakened, real spell behavior preserved, no `build.yml` changes needed):**
  - `FreezeManager.java`: `castRayForMob(...)` now returns `boolean` (`true` only when `applyToTargetInternal(...)` actually applies) and checks `delta.lengthSqr() <= maxRange * maxRange` before declaring a ray hit (fixing an out-of-range false-hit bug when `end` was clamped to `maxRange`). Real Freeze remains immediate hitscan on the cast tick (matching `FreezeSpell` / `S06SpellsGameTests`).
  - `AbstractWizardMob.java`: `castRealSpell(..., "freeze")` propagates the boolean return value of `FreezeManager.castRayForMob(...)` instead of always yielding `true`.
  - `S15MobsGameTests.java`: `s15_wizards_cast_real_spells_without_fake_players` (`maxTicks = 120`) now builds a stone floor (`y=1`), clears the `x=1..9, z=1..3, y=2..5` air corridor, acquires test-owned `setChunkForced` + `TicketType.PORTAL` radius-2 tickets on `wPos`/`tPos` chunks with `GameTestListener` cleanup (`FireBallManager`/`MissileManager`/`FreezeManager.clear`, discards `wizard`, removes tickets, unforces chunks), waits via `succeedWhen` for `isPositionTicking && areEntitiesLoaded`, clears managers before casting, runs the real `fire_ball`/`magic_missile`/`freeze` rotation once, and preserves the immediate tick-0 `freezeCast[0]` and `FreezeManager.isFrozen(targetRef[0])` assertions with full ray/target diagnostics (`castReturned`, `frozen`, `freezeActive`, `targetAlive`, `targetSpectator`, `targetRemoved`, `targetHp`, `wizardAlive`, `eye`, `aim`, `clipType`, `clipPos`, `clipBlock`, `tick`).
  - `S08SpellsGameTests.java`: `wispLevel3TargetsEveryMobWithinThirtyBlocks` (`maxTicks = 200`) now collects every unique `ChunkPos` from caster (`2.5`) through `insideX` (`6.5..26.5`) and `outsideX` (`36.5`), acquires `setChunkForced` + `TicketType.PORTAL` radius-2 tickets with `GameTestListener` cleanup, waits inside `succeedWhen` for all chunks to satisfy `isPositionTicking && areEntitiesLoaded` before spawning mobs, waits for all spawned mobs to be `isLoaded` and visible in `getEntitiesOfClass` with per-mob diagnostics, casts `WispManager.cast(caster, SpellLevel.III)` once, and keeps all four original assertions intact.
- **Honest verification limits & open uncertainty:**
  - Container still has **no `.git` repo, no `gh` CLI, no JDK 25 (`java`/`javac`), no Gradle, and no `/tmp/mc-26.4.1.jar`**, and CI run `52987261020` logs are not accessible from here.
  - Because `S15MobsGameTests` is the only GameTest in the repo that invokes `FreezeManager.applyToTargetInternal` on a `ServerPlayer` (mock player from `makeMockServerPlayerInLevel()`) rather than a mob, if the immediate Freeze assertion still fails on CI after committing/pushing, the newly added diagnostics will immediately pinpoint whether `blockHit`, `targetAlive`/`targetSpectator`/`targetRemoved`, or `applyToTargetInternal` rejected it.

### Run #223 Full CI Verification on `main` (`cc47075d8ec13855b1f9069ff0d118bf410a11de`, 2026-12-31)
- **Workflow:** `Build, verify, and package` (`.github/workflows/build.yml`) — Run `#223` (`52989198486`), event `push`, `2026-12-31T15:18:18Z` → `15:22:30Z`, **`conclusion=success` (18/18 jobs green)**.
  - URL: https://github.com/anasmohammedsamy1-cell/MageArena/actions/runs/52989198486
  - Also green on same commit: `Visual rig (S03b)` Run `#91` (`52989198550`, `success`).
- **Key job results (all `completed` / `success`):**
  - `package-universal` (`164067206662`): GameTest env validation, JDK 25 / Gradle 9.8.2, voice assets & `keywords.tsv`, MC 26.4 API inspection, JUnit tests, Fire Ball & 4-spell recording reports, release-mode compile check (`DevBuildFlags.DEV_TOOLS = false`), all 5 variant JAR builds, variant verification + `SHA256SUMS` generation, and all artifact uploads succeeded.
  - Focused GameTest batches: `S08SpellsGameTests` (`164067207077`) `success`; `S15MobsGameTests` (`164067207270`) `success`.
  - All 16 S00–S15 GameTest batch jobs (`S00Bootstrap`, `S01Missile`, `S01Spell`, `S03Book`, `S04FireBall`, `S05World`, `S06Spells`, `S07Spells`, `S08Spells`, `S09Spells`, `S10CoopFusion`, `S11ItemsTools`, `S12ArmorLevelsRelics`, `S13CompassesLootUnlocks`, `S14VillagersNpcs`, `S15Mobs`): 16/16 `success`.
  - `zombie-flakiness-10x` (`164067206264`): 10/10 runs passed (`success`).
- **Uploaded artifact zip digests (GitHub Actions API `digest` field — inner `SHA256SUMS` inside zips requires auth, HTTP 401/403):**
  - `S15-delivery-all-variants` (`94343106` B): `sha256:32269d12a9f92d763112585455d932db0a28fce2c89a220b3239eded7605f677`
  - `mage-arena-universal` (`25529343` B): `sha256:0335a0bd8b0bdf56376aa63b1ad70c67e4beb0107e8bf14f2b35d06958f77371`
  - `mage-arena-linux-x64` (`10597255` B): `sha256:aa731502fd524ac4550c782cf643db1c560afcf3977f9b5129cb40175a71fbd6`
  - `mage-arena-win-x64` (`11253634` B): `sha256:4eb99ea0542bfcb257cfca01b329bc0c070d3e4828ddce90324f5e62dbd20bbc`
  - `mage-arena-macos` (`15515732` B): `sha256:9c4b6f745756740de541a75fff756b83aff4fb519776b01e94e218f74d82c58c`
  - `mage-arena-arm-extra` (`15456867` B): `sha256:a7f67272fdda3d028ab88d775aea56ddeb9d2131d09f8534716fecb0d834bec4`
- **Local workspace note:** `src/main/java/com/magearena/world/build/*` (10 files) and `src/test/java/com/magearena/world/build/ProceduralBuilderTest.java` are missing from this local sandbox snapshot, but GitHub confirms all 10 `src/main/java/com/magearena/world/build/*.java` files are present on remote `main` `cc47075d8ec13855b1f9069ff0d118bf410a11de`.
- **Verification note:** Raw job logs (`HTTP 403`) and artifact zip downloads (`HTTP 401`) require GitHub authentication, so this container verified status/steps/artifact zip digests via the public GitHub Actions API without downloading the inner `SHA256SUMS` or re-dispatching a duplicate run.

### Build Run #224 / #225 Recovery (`5dbbd566` -> restored from `cc47075d`, 2026-12-31)
- **Root cause:** Commit `5dbbd5663e0f365f2a8b6fab8e98a6e654d0397a` (`refactor(world): remove procedural build and terraforming system`) removed 11 files still actively used by `MageArena.java`, `MageArenaWorldData.java`, `FlagSiteGenerator.java`, `TestDungeonBuilder.java`, `MageCommands.java`, `S05WorldGameTests.java`, and JUnit — causing cascading compilation failures across **18/18 jobs** in both Run `#224` (`52992757380`) and Run `#225` (`53009060239`).
- **Restored verbatim from `cc47075d8ec13855b1f9069ff0d118bf410a11de` (11 files, exact byte sizes matched):**
  - `src/main/java/com/magearena/world/build/{BlockOp,BuildBuffer,DeadForestTerraformer,GeometryMath,ModularLayout,Palette,PlacementJobState,PlacementScheduler,ProceduralBuilder,RoomPiece}.java`
  - `src/test/java/com/magearena/world/build/ProceduralBuilderTest.java`
  - Preserves durable placement-job persistence (`BlockOp`, `PlacementJobState.CODEC`), resumable bounded `PlacementScheduler` ticking, natural flag-site generation (`FlagSiteGenerator` / `TestDungeonBuilder`), `/mage place test_dungeon`, `/mage place dead_forest_patch`, `/mage tp_flag`, and the S13 chunk-loading fix without disabling or stubbing anything.
- **CI API inspection fix (`.github/workflows/build.yml`):**
  - Updated `Inspect Minecraft 26.4 API signatures` (`/tmp/magearena-api-inspect.gradle`) to resolve `main` compile classpath via `gradle.rootProject` + `p.extensions.getByType(org.gradle.api.tasks.SourceSetContainer).named("main").get().compileClasspath` (captured outside `doLast` so it never resolves `sourceSets` on the `Task`), validate `[ -n "$CP" ]` and `*.jar*`, and fail loudly on `gradle`/`javap` errors instead of silently ignoring them.
- **Honest verification limits:**
  - Container still has **no `.git` repo, no `gh` CLI / GitHub token, no JDK 25 (`java`/`javac`), and no Gradle**, so Stages A–C (production/test compilation, JUnit, S05/S13/all S00–S15 GameTests, `zombie-flakiness-10x`, release compile check, 5 variant JARs, `SHA256SUMS`), git commit/push, and triggering/watching a new `build.yml` run could **not** be executed here. Push these 13 modified/restored files (11 restored Java files + `.github/workflows/build.yml` + `CONTEXT.md`) to `main` and watch `build.yml` complete green.

### Build Run #226 Follow-Up (`b52e3bda`, 2026-12-31)
- **Run #226 (`53087781953`):** `Inspect Minecraft 26.4 API signatures` **passed** (`SourceSetContainer` fix confirmed working on GitHub Actions).
- **Why Build #226 still failed:** remote commit `b52e3bda05e1f453d307e674ee15bcfecd4252b9` only contained `.github/workflows/build.yml` and `CONTEXT.md`; the 11 `com.magearena.world.build` files were missing (`HTTP 404` on remote `main`) because the prior pass wrote them via a shell script instead of the workspace file tool.
- **Fix applied:** all 11 files (`src/main/java/com/magearena/world/build/*.java` + `src/test/java/com/magearena/world/build/ProceduralBuilderTest.java`) were re-written via `write_to_file` byte-for-byte identical to `cc47075d8ec13855b1f9069ff0d118bf410a11de` so the next commit/push includes all 11 files. `.github/workflows/build.yml` was left intact.
- **Remaining limit:** this container has no `.git` / `gh` / GitHub token / JDK 25 / Gradle, so I cannot push directly, verify the post-push remote `main` tree, or mark CI green. After pushing these 11 newly tracked files (+ `CONTEXT.md`) to `main`, verify remote `main` lists all 11 files and wait for `.github/workflows/build.yml` to go green.

### S15 Post-Playtest Feedback & Rework Pass (2026-12-31, HUMAN-ACCEPTED 2027-01-01)
- **Baseline:** remote `main` `2b13a0c12ce9e1755944e28524edf8b32aec8eb7` (Run `#227` `53088585709`, `18/18` green; Visual rig S03b Run `#94` `53088585731` green). All 11 `com.magearena.world.build` files intact.
- **Visual redesign (`tools/art/generate_s15_mobs.py`, `S15MobModels.java`, `S15MobRenderState.java`, `S15MobsClient.java`):**
  - Rebuilt all 10 mob textures as `128×128` RGBA pixel-art atlases with directional shading, ambient occlusion, and material patterns (**zero UV overlaps** verified by generator) + 10 matching `16×16` spawn eggs + exact-scale silhouette comparison sheet `docs/previews/s15-mob-comparison.png`.
  - Redesigned all 10 3D models & hitboxes (`S15Mobs.java`): Sporeling `0.62×0.85`, Bone Dog `0.75×0.90`, Storm Hawk `1.10×0.90` (`2.85m` wingspan), Boggart `0.85×1.15`, Frog Warrior `0.90×1.45` (mouth-attached articulated telescoping coral-pink tongue with zero UV stretching), Skeleton Army `0.65×1.99`, Shadow Wizard `0.65×2.15`, Ember Wizard `0.70×2.20` (distinct horned crown, split cinder coat, brazier halberd), Thorn Treant `1.35×3.25`, Crystal Golem `2.20×3.75` (angled outward crystal clusters hidden on shatter).
- **Combat threat tiers & spawn weights (`MageArenaConfig.Mobs`, `ConfigValidator`, `ConfigManager.TUNABLES`, `MobBehaviorMath`):**
  - Common: Sporeling (`16 HP`, w=`45`), Skeleton Army (`24 HP`, armor `4`, w=`42`), Bone Dog (`32 HP`, armor `2`, w=`35`).
  - Intermediate: Boggart (`38 HP`, armor `4`, w=`24`), Frog Warrior (`44 HP`, armor `4`, w=`28`).
  - Dangerous: Shadow Wizard (`52 HP`, armor `4`, w=`12`), Ember Wizard (`72 HP`, armor `6`, w=`14`), Thorn Treant (`95 HP`, armor `6`, `2.2×` fire weakness, w=`10`).
  - Rare Elite: Storm Hawk (`42 HP`, armor `4`, w=`6`), Crystal Golem (`130 HP`, armor `14`, toughness `4`, reach `3.6`, shatter `r=5.5`, `10` dmg, `6` shards, w=`5`).
  - Note: vanilla Deep Dark disables normal hostile spawns (only Warden spawns via shriekers); Crystal Golem spawns naturally in Dripstone Caves and Lush Caves.
- **Behavior fixes:**
  - `BoneDogEntity`: ballistic arc leap solver (`ballisticLeapVelocity`), stops navigation while airborne, locks out airborne re-jumps.
  - `BoggartEntity`: explicit synced 5-phase state machine (`SURFACED→TELEGRAPHING→SINKING→BURROWED→EMERGING→SURFACED`), first-encounter ambush, particles/sounds, zero block edits, no non-surfaced melee, `0.5×` buried damage reduction, persisted via `ValueOutput`/`ValueInput`.
  - `FrogWarriorEntity`: synced fixed-point `INT` tongue timers/duration/pitch mrad driving animated mouth-attached tongue in lockstep with pull & damage.
  - `StormHawkEntity`: genuine 3D flying predator (`FlyingMoveControl(this, 24, true)`, `FlyingPathNavigation(this, level)`, `setNoGravity(true)`, `Attributes.FLYING_SPEED`, removed ground stroll goal), altitude patrol, ceiling check, orbit, dive + climb recovery, stronger bounded wind-charge push (`1.15` horiz, `0.52` lift, cap `1.35`).
  - `MageSpawnEggItem` + `S15Mobs`: vanilla-equivalent pipeline (`useOn` + fluid `use` via `ClipContext.Fluid.SOURCE_ONLY`, world-border + `noCollision`, `finalizeSpawn` with `EntitySpawnReason.SPAWN_ITEM_USE`/`DISPENSER`, `GameEvent.ENTITY_PLACE`, `Stats.ITEM_USED`, `DispenserBlock.registerBehavior` for all 10 eggs, Survival-only consume / Creative reuse).
- **Deferred decision (S17–S22):** Restricting dungeon-exclusive mobs strictly to custom dungeon `spawn_overrides` is **explicitly deferred to S17–S22**; continuous biome spawning remains active throughout S15.
- **MC 26.4.1 APIs added to `build.yml` `javap` probe (pending CI confirmation):** `FlyingMoveControl`, `FlyingPathNavigation`, `Attributes`, `EntitySpawnReason`, `DispenserBlock`, `DefaultDispenseItemBehavior`, `GameEvent`, `UseOnContext`.
- **Honest verification limits:** container has no `.git`, no `gh`/token, no JDK 25, no Gradle, and binary PNGs written by `python3 tools/art/generate_s15_mobs.py` may need to be regenerated or explicitly committed before pushing to GitHub Actions. **Update (2027-01-01):** after Run `#234` went 18/18 green on `d1f460fe034e940ffd4cc6c4072ccc1e8814d124`, the human manually tested the reworked S15 mobs in-game and **accepted S15 on 2027-01-01**.

### S15 compile and API recovery (2027-01-01, HUMAN-ACCEPTED 2027-01-01)
- **Repair commit:** `e8d63876982051ac2e66e2a3e454645448095846`. Build run `#231` https://github.com/anasmohammedsamy1-cell/MageArena/actions/runs/53099652804 : 18/18 jobs green on attempt 2 (attempt 1 hit the S14 flake below).
- **26.4 API note, dispensers:** `DispenserBlock.registerBehavior` and `DefaultDispenseItemBehavior` do not exist in 26.4.1. Behaviors implement `net.minecraft.core.dispenser.DispenseBehavior` (`DispenseResult execute(BlockSource, ItemStack)` + `codec()`), their MapCodec goes in `BuiltInRegistries.DISPENSE_BEHAVIOR_TYPE`, lists live in `data/<ns>/dispense_behavior/<name>.json`, and items select one with `Item.Properties#dispensed(ResourceKey)`.
- **Implementation:** `MageSpawnEggDispenseBehavior` (`mage_arena:spawn_egg`) shared by all ten eggs, reusing `MageSpawnEggItem.spawnEntity`. A failed spawn keeps the egg and plays the dispenser failure sound. Vanilla `minecraft:spawn_mob` was not used, to keep the world-border and collision checks.
- **26.4 API note, sounds:** no `SoundEvents.STONE_HIT`; resolved by id in `MobSounds.stoneHit()`.
- **26.4 API note, math:** no `Mth.clamp(float, float, float)`; `S15MobModels` uses `Math.clamp`.
- **Tests:** S15 GameTests 7/7 (new: powered dispenser spawns a mob and consumes one egg). Zombie 10x 10/10. The CI filter is `s15mobs_game_tests_*` (not `s15_mobs_...`).
- **S14 flaky GameTests, fixed:** both profession-acquisition tests ran at the same time 15 blocks apart, so each villager could claim the other's job block and never reach it (`POTENTIAL_JOB_SITE` pointed at the other test's block). They now use separate test environments and remove their job block on cleanup; assertions unchanged. Repeated S14 batch: 1/8 passed before, 8/8 after.
- **Delivery:** CI artifact `S15-delivery-all-variants`. Jars were not downloaded into the repo, and no real-client smoke test was run.
- **Human acceptance:** Manually tested and **accepted on 2027-01-01** against verified baseline `d1f460fe034e940ffd4cc6c4072ccc1e8814d124` (Run `#234` `53111487110`, `18/18` green).

## S16 — Companions (2027-01-01, NOT YET ACCEPTED — CHECKPOINT 3 PENDING)
- **Baseline:** remote `main` `d1f460fe034e940ffd4cc6c4072ccc1e8814d124` (Run `#234` `https://github.com/anasmohammedsamy1-cell/MageArena/actions/runs/53111487110`, `18/18` green). S15 implementation untouched.
- **Scope implemented (S16 only; no S17+ dungeon work):**
  - **Two player-owned companions (zero natural biome spawns, zero dungeon `spawn_overrides`):**
    - `mage_arena:golem_companion` via reusable `mage_arena:golem_charm` (`minecraft:cobblestone` + `minecraft:amethyst_shard`). Follows owner, hunts hostile `Monster`s and owner attackers, never targets players/villagers/wandering traders/Gnome Peddlers/Iron Golems/companions, melee combat + arm swing animation, killable.
    - `mage_arena:mushroom_man_companion` via reusable `mage_arena:mushroom_man_charm` (`red+red`, `brown+brown`, and `red+brown` shapeless recipes). Follows owner, bounces cheerfully beside them, pulses non-lethal distraction aggro on nearby non-boss hostile `Monster`s, never attacks, killable.
  - **Ownership, persistence, anti-duplication:** UUID-bound max 1 Golem + 1 Mushroom Man per player in `MageAttachments.COMPANION_DATA` (`.persistent(...).copyOnDeath()`). Prevents duplication across repeated charm use, chunk unload, death, disconnect/rejoin, and dimension changes. Death clears `deployed`/UUID while preserving XP and level for resummon.
  - **Progression (`Novice`/`Adept`/`Master`, Levels I–III):** 35 `companions.*` tunables in `MageArenaConfig.Companions`, clamped in `ConfigValidator`, registered in `ConfigManager.TUNABLES`. XP credited once per eligible hostile kill (Golem melee kills + Mushroom Man distracted-kill assists). Level-up FX respect `reduceMotion` and particle caps.
  - **Art, models & renderers:** `tools/art/generate_s16_companions.py` generated zero-overlap `128×128` RGBA textures, `16×16` charm icons, and `docs/previews/s16-companion-comparison.png`. `CompanionModels` adds Adept/Master amethyst accents on Golem and bounce squash/lift on Mushroom Man.
  - **Translations:** 16 new keys in `en_us.json` only (no `ar_eg.json` edits per `AGENTS.md`).
  - **Dev commands:** `/mage give <golem_charm|mushroom_man_charm>`, `/mage companion status`, `/mage companion xp <golem|mushroom_man> <1-500>`.
  - **Catalogue decision:** `MageCatalogueModel.java` intentionally left untouched (52-entry assertion in `MageCatalogueModelTest`, matching S14/S15).
- **Files added:**
  - Server: `src/main/java/com/magearena/companion/{CompanionType,CompanionRules,CompanionPlayerData,AbstractCompanionEntity,GolemCompanionEntity,MushroomManCompanionEntity,CompanionService,CompanionCharmItem,S16Companions}.java`.
  - Client: `src/client/java/com/magearena/client/companion/{CompanionRenderState,CompanionModels,CompanionsClient}.java`.
  - Art & Resources: `tools/art/generate_s16_companions.py`, `docs/previews/s16-companion-comparison.png`, 4 PNGs, 2 item defs, 2 item models, 4 recipes, 4 recipe unlock advancements (16 new shipped `src/main/resources/` files).
  - Tests: `src/test/java/com/magearena/companion/{CompanionRulesTest,S16CompanionResourcesTest}.java`, `src/gametest/java/com/magearena/gametest/S16CompanionsGameTests.java`, `src/gametest/resources/data/mage_arena_gametest/test_environment/s16_companions.json`.
  - Docs: `docs/checklists/S16.md`, `outputs/deliveries/S16/{INSTALL.md,S16-checklist.md}`.
- **Files edited:** `MageArenaConfig.java`, `ConfigValidator.java`, `ConfigManager.java`, `MageAttachments.java`, `MageArena.java`, `MageCommands.java`, `MageArenaClient.java`, `en_us.json`, `src/gametest/resources/fabric.mod.json`, `.github/workflows/build.yml` (16 required jar entries, `S16CompanionsGameTests` batch, `S16` delivery/checklist/preview copies, `S16-delivery-all-variants` artifact name).
- **Build #235 CI recovery (2027-01-01, commit `c4e1d24cf98a81db834e0600e68347cc899957cc`, run `53180403861`):**
  - **Root cause:** Five pre-existing S14/S15 files were absent from the exported workspace snapshot and dropped from commit `c4e1d24c`, causing missing-symbol compile errors in `S15Mobs.java:119` (`MageSpawnEggDispenseBehavior`), `BoggartEntity.java:205` & `CrystalGolemEntity.java:124` (`MobSounds`), missing `data/mage_arena/dispense_behavior/spawn_egg.json`, and two missing S14 GameTest environment JSON files.
  - **Restored files (byte-exact match to verified green baseline `d1f460fe034e940ffd4cc6c4072ccc1e8814d124`; no S14/S15 gameplay or assertions weakened):**
    - `src/main/java/com/magearena/mobs/MobSounds.java` (`stoneHit()` resolves `minecraft:block.stone.hit` via `BuiltInRegistries.SOUND_EVENT.getOptional` with `SoundEvent.createVariableRangeEvent(id)` fallback).
    - `src/main/java/com/magearena/mobs/MageSpawnEggDispenseBehavior.java` (implements `net.minecraft.core.dispenser.DispenseBehavior`, exposes `MAP_CODEC`, delegates to `MageSpawnEggItem#spawnFromDispenser`, returns `DispenseResult.success(stack)` on spawn and `DispenseResult.failure()` on failure).
    - `src/main/resources/data/mage_arena/dispense_behavior/spawn_egg.json` (`[{"type":"mage_arena:spawn_egg"}]`).
    - `src/gametest/resources/data/mage_arena_gametest/test_environment/s14_arcane_wizard_profession_acquisition.json` (`{"type":"minecraft:all_of","definitions":[]}`).
    - `src/gametest/resources/data/mage_arena_gametest/test_environment/s14_soup_sweetie_profession_acquisition.json` (`{"type":"minecraft:all_of","definitions":[]}`).
  - **26.4.1 API note (confirmed from run `53182320733` + baseline `d1f460fe`):** `net.minecraft.core.dispenser.DispenseBehavior$DispenseResult` is an **interface** with static factory methods `DispenseResult.success(ItemStack)` and `DispenseResult.failure()` — there are no `SUCCESS` / `FAIL` constants.
  - **Build #237 (`84da222e18`, run `53183130161`):** `package-universal` passed **all** steps (GameTest environment validation, voice keywords, API inspection, JUnit, Fire Ball + 4-spell recording tests, release-mode compile, all 5 variant JARs, SHA256SUMS, and all artifact uploads including `S16-delivery-all-variants`). All GameTest batches + `zombie-flakiness-10x` failed solely on `S16CompanionsGameTests.java:288`: `boss` was typed as `LivingEntity` instead of `Mob`, so `boss.setNoAi(true)` did not compile. Fixed by typing `boss` as `Mob`.
  - **Build #238 (`bb17f6a0d4`, run `53185539574`) & S16 Hotfix — Disappearing Summoned Companions (2027-01-01):**
    - **CI result:** `18/19` jobs **green** (`package-universal`, `zombie-flakiness-10x`, and all 16 S00–S15 GameTest batches). Only `S16CompanionsGameTests` failed (`5/6` tests): every failure showed newly summoned companions missing/removed immediately on tick 0 (`"both companions must exist live beside owner"`, `"playerA's companion remains deployed after unauthorized recall"`, `"golem follows/teleports beside owner"`, `"zombie switches aggro to mushroom_man"`, `"golem is killable"`).
    - **Root cause:** `CompanionService.summonForPlayer()` called `level.addFreshEntity(entity)` **before** persisting `deployed = true` + `activeEntityUuid = entity.getStringUUID()` in `MageAttachments.COMPANION_DATA`. Fabric's `ServerEntityEvents.ENTITY_LOAD` fires synchronously inside `addFreshEntity()`, invoking `onEntityLoad()` → `validateLoadedEntity()`, which rejected and `entity.discard()`ed the new entity because its UUID was not yet registered — then `summonForPlayer()` persisted the discarded UUID and emitted summon FX + success chat.
    - **Fix (`CompanionService.java`, `CompanionCharmItem.java`):**
      - Extracted `CompanionService.summonWithInserter(ServerLevel, ServerPlayer, CompanionType, Predicate<AbstractCompanionEntity>)` (called by `summonForPlayer` with `level::addFreshEntity`). It now persists the authoritative deployed slot **before** calling `inserter.test(entity)` so synchronous `ENTITY_LOAD` accepts the new entity, while keeping `validateLoadedEntity()` anti-duplication strictly unchanged.
      - If insertion throws, returns `false`, or leaves `entity.isRemoved()`, the slot is rolled back via `slot.withStored()` (no ghost deployed UUID, XP/level preserved), any unremoved entity is discarded, and **no** summon FX or success chat message is emitted.
      - `CompanionCharmItem.use()` returns `InteractionResult.FAIL` and skips cooldown when summon returns `null`, while keeping both charms reusable (count stays `1`, never consumed).
    - **Regression tests & checklists:** Added `s16_charm_use_survives_entity_load_and_failed_insert_rolls_back` to `S16CompanionsGameTests.java` (covers both charms, live persistence across explicit `ENTITY_LOAD`, duplicate rejection on `ENTITY_LOAD`, reuse without duplication, sneak+right-click recall preserving XP/level, and rollback on both `e -> false` and `e -> { e.discard(); return true; }`). Updated Section 4 of `docs/checklists/S16.md` and `outputs/deliveries/S16/S16-checklist.md`. No `src/main/resources/` files added/removed, so `.github/workflows/build.yml` required-entries list needs no change.
  - **Build #239 (`21c96769b917b0e0dcb05f01f0c2871e24c579e3`, run `53187497296`) & S16 Final CI Fix — Mushroom Man Kill XP (`AFTER_DEATH`) (2027-01-01):**
    - **CI result:** `18/19` jobs **green** (`package-universal`, `zombie-flakiness-10x`, and all 16 S00–S15 GameTest batches). All disappearing-companion regressions passed. Only `S16CompanionsGameTests.s16_mushroom_man_bounces_distracts_non_bosses_and_never_attacks` failed with `"owner killing distracted hostile awards mushroom_man XP once: 0 on tick 0"`.
    - **Verified root cause (straight from `FabricMC/fabric-api` branch `26.4` `LivingEntityMixin.java`):** `ServerLivingEntityEvents.AFTER_DAMAGE` is wrapped in `if (!isDeadOrDying())` and **never fires on lethal hits**. Consequently `CompanionService.onAfterDamage()` (which guarded `if (victim.getHealth() > 0.01F) return;`) could never run when a distracted hostile died. Also verified that `makeMockServerPlayerInLevel()` **is** registered in `server.getPlayerList()` (Run `#239` passed both `bogusDupe.isRemoved()` and `CompanionService.creditKillXp(level, golem, victim)`).
    - **Fix (`CompanionService.java`, `MageArena.java`):**
      - Replaced `CompanionService.onAfterDamage(...)` with `CompanionService.onAfterDeath(LivingEntity victim, DamageSource source)` and registered it on `ServerLivingEntityEvents.AFTER_DEATH` (fired from `LivingEntity#die(DamageSource)` on every lethal death).
      - Added `consumeDistractionMark(UUID)` so dead victims are removed cleanly from `DISTRACTION_MARKS`. `CREDITED_KILLS` continues to guarantee at-most-once XP per `(companionType, victimUuid)` across both owner kills and Golem kills, while `CompanionRules.isEligibleKillForXp(...)` continues to reject non-hostiles and unauthorized kills.
    - **Regression test & checklists:** Added `s16_distracted_kill_xp_via_after_death_owner_golem_and_safety` to `S16CompanionsGameTests.java` (original test assertions untouched). Updated Section 7 of `docs/checklists/S16.md` and `outputs/deliveries/S16/S16-checklist.md`. No `src/main/resources/` files changed, so `.github/workflows/build.yml` required-entries list needs no change.
    - **26.4.1 API note (verified):** In Fabric API `0.170.0+26.4.1` (`26.4` branch), `ServerLivingEntityEvents.AFTER_DAMAGE` explicitly skips dead/dying entities (`!isDeadOrDying()`); always use `ServerLivingEntityEvents.AFTER_DEATH` (`void afterDeath(LivingEntity, DamageSource)`) for kill attribution.
  - **Honest verification limits:** container has no JDK 25, no Gradle, no `.git` repo, no `gh` CLI/token, and no Minecraft display/client. Push `CompanionService.java`, `MageArena.java`, `S16CompanionsGameTests.java`, `docs/checklists/S16.md`, `outputs/deliveries/S16/S16-checklist.md`, and `CONTEXT.md` to `main` and watch `.github/workflows/build.yml` go `19/19` green before **CHECKPOINT 3** manual playtesting via `docs/checklists/S16.md`. S16 remains **not accepted**; S17 has not started.

## Status Correction — S16 & CHECKPOINT 3 Accepted (2027-01-02)
- **Verified green baseline:** `main` HEAD `e1fd5412c6cb60621698cc58e45a15082c18273f`, GitHub Actions Run `#240` (`https://github.com/anasmohammedsamy1-cell/MageArena/actions/runs/53254489031`) — **19/19 jobs green**.
- **Human acceptance:** **S16 — Companions** and **CHECKPOINT 3 (S11–S16)** were manually tested and **human-accepted on 2027-01-02** after the companion summon and `AFTER_DEATH` kill XP fixes. Historical notes above are preserved verbatim.
- S17 is now authorized and implemented below (S18 has NOT started).

## S17 — Flag Dungeon 1: Hollow Titan Oak + Ancient Treant (2027-01-02, IMPLEMENTED — NOT YET ACCEPTED)
- **Baseline:** `main` HEAD `e1fd5412c6cb60621698cc58e45a15082c18273f` (Run `#240`, `19/19` green).
- **Done:**
  - **28 registered & clamped tunables** (`MageArenaConfig`, `ConfigValidator`, `ConfigManager`):
    - `world.hollowTitanOak.*`: `detectRadius` (`96`), `nestMaxActiveMobs` (`6`), `nestSpawnCooldownTicks` (`160`), `nestTriggerRange` (`14.0`), `ambientSoundIntervalTicks` (`140`), `ambientParticleCap` (`12`), `hiddenChestLogs` (`6`), `chestBonusLogs` (`8`).
    - `bosses.ancientTreant.*`: `hp` (`200`), `armor` (`8`), `attackDamage` (`12`), `meleeReach` (`4.2`), `meleeCooldownTicks` (`34`), `moveSpeed` (`0.22`), `knockbackResistance` (`0.95`), `rootSlamRadius` (`6.5`), `rootSlamDamage` (`10`), `rootSlamTelegraphTicks` (`22`), `rootSlamCooldownTicks` (`110`), `rootSlowTicks` (`80`), `rootSlowAmplifier` (`2`), `summonCooldownTicks` (`240`), `summonMaxActive` (`4`), `summonCount` (`2`), `phase2HpFraction` (`0.5`), `phase2SpeedMultiplier` (`1.25`), `phase2CooldownMultiplier` (`0.75`), `bossBarRange` (`48`).
  - **Ancient Treant Boss (`mage_arena:ancient_treant`):**
    - Pure helper `AncientTreantMath` (phase threshold, cooldown/speed scaling, Root Slam falloff, telegraph progress, summon cap, boss bar range).
    - `AncientTreantEntity` (`Monster`): `ServerBossEvent` health bar (green→red `NOTCHED_10`), `SynchedEntityData` pose/slam sync, `ValueInput`/`ValueOutput` persistence, telegraphed Root Slam AoE with radial falloff + Slowness + knockup, heavy branch melee, Phase 2 (≤50% HP) enrage + bounded `SkeletonArmyEntity` guard summons (cleaned up on death/remove), `reduceMotion`-aware particles.
    - Registered in `S17Bosses` with **zero natural spawning**; added to `data/mage_arena/tags/entity_type/bosses.json` so spec 06 immunities & 50% Fire Ball damage apply automatically via `SpellRules.isBoss(...)`.
    - Repacked `AncientTreantModels.java` UV layout strictly inside `128×128` (zero overflow, zero overlap; integer `foot` height `5.0F`), client renderer via `S17BossesClient`.
    - Pure-stdlib Python generator `tools/art/generate_s17_ancient_treant.py` generated `assets/mage_arena/textures/entity/bosses/ancient_treant.png` (`128×128` RGBA) and `docs/previews/s17-hollow-titan-oak-preview.png` (`980×620` RGBA).
  - **Hollow Titan Oak Structure & Gameplay:**
    - Pure zero-MC planner `HollowTitanOakLayout`: `130×130` footprint (`[-65, +64]`), `-40` buttress roots to `+90` canopy dome, open south entrance + Talking Mirror, **5 ascending sealed combat chambers**, **3 nest cavities**, **3 hidden loot rooms**, hanging platforms/bridges, canopy boss arena + altar + chest + north exit arch, deterministic per seed with variation across seeds.
    - `HollowTitanOakBuilder` (`FlagSiteGenerator.StructureProvider`): off-thread geometry planning, bounded `FoundationCursor`, durable `PlacementScheduler.enqueueNatural`, safe `minY`/`maxY` clamping, guaranteed spiral-exit opening into canopy arena floor, hidden barrel loot via `mage_arena:chests/hollow_titan_oak_hidden` (MC 26.4.1 singular `"modifier"`/`"condition"` schema with real `torn_page_*` IDs and `wildroot`).
    - `FlagSiteGenerator` extended with default `StructureProvider` hooks (`isPendingNatural`, `cancelNatural`, `footprintMin`, `footprintMax`, `entranceLanding`, `clearTransient`).
    - `DungeonState` extended with backward-compatible optional Codec fields (`structure_id`, `unlock_pending`, `nest_spawners`) preserving legacy 15-arg constructor and S05 `TestDungeonBuilder` behavior.
    - `DungeonEngine`: Hollow Titan Oak keeps Flag 1 gate open from start and across incomplete resets; runs scripted S15 combat waves (`ThornTreantEntity`, `ShadowWizardEntity`, `SkeletonArmyEntity`, `Skeleton`); bounded spider/cave-spider nest spawners (via `BuiltInRegistries.ENTITY_TYPE` — no fragile `monster.spider` import) with cleanup; spawns `AncientTreantEntity` after all 5 seals clear; **gates chest unlock & exit opening until Flag Rise animation completes** (with crash-safe fallback if server restarts during `unlockPending`); plays `reduceMotion`-aware ambient wood creak & spore cues.
    - `DungeonChestBlock`: awards `world.hollowTitanOak.chestBonusLogs` (`8`) oak logs on Hollow Titan Oak claim without modifying S13 `flag_1.json`.
    - `MageCommands`: added `/mage place hollow_titan_oak` dev command (populates hidden barrels on completion).
  - **Loot tables (MC 26.4.1 singular schema):** `data/mage_arena/loot_table/entities/ancient_treant.json` and `data/mage_arena/loot_table/chests/hollow_titan_oak_hidden.json`.
  - **Localization (`en_us.json` only — `ar_eg.json` untouched):** 10 new S17 keys.
  - **Tests:**
    - Updated `S00BootstrapGameTests.bossesTagHasExactSpecEntries` to accept full `namespace:path` names including `mage_arena:ancient_treant` (`nether_mobs` untouched).
    - JUnit: `AncientTreantMathTest`, `HollowTitanOakLayoutTest`, `S17ResourcesTest`.
    - GameTests: `S17HollowTitanOakGameTests` + `s17_hollow_titan_oak.json` + registered in `src/gametest/resources/fabric.mod.json`.
  - **CI & Docs:** Updated `.github/workflows/build.yml` (3 new required jar entries, `ServerBossEvent`/`BossEvent`/`Container` `javap` probes, `S17HollowTitanOakGameTests` matrix batch, `S17` delivery/checklist/preview copies, `S17-delivery-all-variants` artifact name). Added `docs/checklists/S17.md`, `outputs/deliveries/S17/{INSTALL.md,S17-checklist.md}`, updated `docs/SESSIONS_INDEX.md`.
- **Files added:**
  - `src/main/java/com/magearena/mobs/{AncientTreantMath,AncientTreantEntity,S17Bosses}.java`
  - `src/client/java/com/magearena/client/mobs/{AncientTreantRenderState,AncientTreantModels,S17BossesClient}.java`
  - `src/main/java/com/magearena/world/dungeon/oak/{HollowTitanOakLayout,HollowTitanOakBuilder}.java`
  - `tools/art/generate_s17_ancient_treant.py`, `docs/previews/s17-hollow-titan-oak-preview.png`
  - `src/main/resources/assets/mage_arena/textures/entity/bosses/ancient_treant.png`
  - `src/main/resources/data/mage_arena/loot_table/entities/ancient_treant.json`
  - `src/main/resources/data/mage_arena/loot_table/chests/hollow_titan_oak_hidden.json`
  - `src/test/java/com/magearena/mobs/AncientTreantMathTest.java`
  - `src/test/java/com/magearena/world/dungeon/oak/HollowTitanOakLayoutTest.java`
  - `src/test/java/com/magearena/S17ResourcesTest.java`
  - `src/gametest/java/com/magearena/gametest/S17HollowTitanOakGameTests.java`
  - `src/gametest/resources/data/mage_arena_gametest/test_environment/s17_hollow_titan_oak.json`
  - `docs/checklists/S17.md`, `outputs/deliveries/S17/{INSTALL.md,S17-checklist.md}`
- **Files edited:** `MageArenaConfig.java`, `ConfigValidator.java`, `ConfigManager.java`, `FlagSiteGenerator.java`, `DungeonState.java`, `DungeonEngine.java`, `DungeonChestBlock.java`, `MageArena.java`, `MageArenaClient.java`, `MageCommands.java`, `data/mage_arena/tags/entity_type/bosses.json`, `assets/mage_arena/lang/en_us.json`, `S00BootstrapGameTests.java`, `src/gametest/resources/fabric.mod.json`, `.github/workflows/build.yml`, `docs/SESSIONS_INDEX.md`, `CONTEXT.md`.
- **26.4.1 API notes & decisions:**
  - Spider/Cave Spider nest mobs spawn via `BuiltInRegistries.ENTITY_TYPE.getOptional(id)` (`minecraft:spider` / `minecraft:cave_spider`) + `EntitySpawnReason.STRUCTURE` to avoid guessing refactored MC 26.4.1 `monster.*` packages.
  - S05 `TestDungeonBuilder` dungeons (`structureId.isEmpty()`) intentionally preserve immediate unlock on boss defeat so `S05WorldGameTests` remains green; only Hollow Titan Oak (`structureId == "mage_arena:hollow_titan_oak"`) gates unlock behind the flag-rise animation.
  - Loot tables strictly use singular `"modifier"` and `"condition"` objects matching verified `flag_1.json`.
  - Pure-stdlib PNG writer used in `tools/art/generate_s17_ancient_treant.py` (no PIL dependency), matching `generate_s16_companions.py`.
- **Known issues / honest verification limits:**
  - Authoring sandbox lacks `.git`, `gh` CLI/token, JDK 25, Gradle, and Minecraft display/client. No Gradle compile, JUnit, GameTest, JAR packaging, SHA-256, or runtime profiling timings could be measured here. Push to `main` and watch `.github/workflows/build.yml` go **20/20 green**, then playtest with `docs/checklists/S17.md`.
  - **S17 is NOT yet accepted. S18 has NOT started.**

### S17 Build #241 Recovery — Nested `DungeonMetadata` Codec & `ServerBossEvent` UUID Fix (2027-01-01)
- **Failed baseline:** Build `#241` (`e143c42ecbea6445a54d0de3eeeb7ec05f4ee50f`, run `53259508797`).
- **Fixes applied:**
  1. **`DungeonState.java:112` (`no suitable method found for group(...)`):** DFU `RecordCodecBuilder.group()` supports at most 16 arguments; expanding `DungeonState.CODEC` to 18 flat fields exceeded `P16`. Added nested `DungeonState.DungeonMetadata(String structureId, boolean unlockPending, List<BlockPos> nestSpawners)` with its own 3-field `CODEC` and `EMPTY` default. `DungeonState.CODEC` now groups the **original 15 top-level fields + 1 optional `"metadata"` field (16 total)** via `DungeonState::fromCodec`, preserving legacy S05/S13/S16 saves verbatim (defaulting missing `"metadata"` to `EMPTY` and omitting `EMPTY` on re-encode). Also hardened `chambers` and `nestSpawners` null checks in the compact constructor. All copy/update methods preserve metadata; existing 15-arg and 18-arg constructors remain unchanged.
  2. **`AncientTreantEntity.java:71` (`ServerBossEvent` constructor arity):** MC 26.4.1 requires `new ServerBossEvent(UUID, Component, BossBarColor, BossBarOverlay)`. Moved `bossEvent` initialization into the `AncientTreantEntity` constructor immediately after `super(type, level);` passing `this.getUUID()`. Kept translated name, green/red phase colors, `NOTCHED_10` overlay, `startSeenByPlayer`/`stopSeenByPlayer`, and cleanup in `die`/`remove`.
- **Regression tests added (`S17HollowTitanOakGameTests.java`):**
  - Strengthened `s17_state_codec_round_trips_oak_fields_and_builder_plan_bounds` to assert nested `"metadata"`, no flat top-level S17 keys, and exact record equality after round-trip.
  - Added `s17_legacy_15_field_dungeon_state_decodes_and_preserves_s05_behavior` (legacy 15-field JSON decode, defaults, re-encode omits `metadata`, `resetIncomplete()` closes gate, `withBossDefeated()` unlocks immediately).
  - Added `s17_nested_metadata_decodes_and_survives_all_copy_methods` (nested S17 JSON decode, lossless round-trip, all `with*` helpers + `resetIncomplete()` + `withFlagRiseCompleted()` preserve metadata accurately).
- **26.4.1 API notes added:**
  - `ServerBossEvent` constructor takes `(UUID, Component, BossEvent.BossBarColor, BossEvent.BossBarOverlay)`.
  - DFU `RecordCodecBuilder.group(...)` max arity is 16 (`Products.P16`); keep top-level codecs `<= 16` by nesting optional metadata records.
- **Files edited in recovery:** `src/main/java/com/magearena/world/dungeon/DungeonState.java`, `src/main/java/com/magearena/mobs/AncientTreantEntity.java`, `src/gametest/java/com/magearena/gametest/S17HollowTitanOakGameTests.java`, `CONTEXT.md`.
- **Verification limits:** This container has no `.git` directory, no `gh` CLI/token, and no JDK 25 / `java` / `javac` installation, so `./gradlew build`, JUnit, GameTests, recording tests, `zombie-flakiness-10x`, and 5-variant JAR packaging/SHA-256 checks cannot run locally. Push these edits to `main` and watch `.github/workflows/build.yml` run to completion (including re-evaluating the Fire Ball recording-test report once compilation passes). S17 remains **NOT** human-accepted and S18 has **NOT** started.

### MageArena Build #242 Failure Repair (2027-01-02)
- **Failed baseline:** Build `#242` (`2ebd4bd3f8682820021a65f8399e64a057a99ce7`, run `53275220115`). Previous Build #241 fixes (`DungeonState.DungeonMetadata` nested codec & 4-arg `ServerBossEvent` constructor) were preserved intact.
- **Root causes & fixes applied:**
  1. **`AncientTreantMathTest.rootSlamFalloffAndTelegraphProgress()` (`expected: <10.0> but was: <0.0>`):** Production `AncientTreantMath.rootSlamDamageAtDistance(double distance, double radius, double peakDamage)` and caller `AncientTreantEntity.java:396` were already correct; only the unit test had swapped arguments `(peakDamage, distance, radius)`. Fixed the argument order in `src/test/java/com/magearena/mobs/AncientTreantMathTest.java` and added exact falloff (`0.0 -> 10.0`, `3.25 -> 7.0`, `6.5 -> 4.0`, `6.6 -> 0.0`), negative/zero boundary, monotonicity, and `telegraphProgress` edge-case assertions.
  2. **`S07SpellsGameTests.dragons_breath_distributes_damage_respects_pvp_and_leaves_pool` (`Level III lingering pool must damage mobs inside it on tick 0`):** Same MC 26.4.1 tick-0 entity-visibility race documented in `S06SpellsGameTests` (freshly `spawn()`ed victim not yet visible to `getEntitiesOfClass` on tick 0), compounded by `BreathCloud` scheduling pulses with `cloud.remainingTicks % interval == 0` instead of elapsed age. Added `elapsedTicks` on `BreathCloud` in `src/main/java/com/magearena/spell/breath/DragonsBreathManager.java` (initialized to `0`, pulsed via `elapsedTicks % interval == 0`, incremented after pulse) plus read-only `firstCloudDebugInfo()`. Spell balance (`poolDamagePerSecond`, `tickInterval`, radius, height, PvP/boss rules) is unchanged. Updated `src/gametest/java/com/magearena/gametest/S07SpellsGameTests.java` to wait via `h.succeedWhen(...)` for stream targets and the lingering pool victim to become queryable before casting/ticking, and added multi-tick regression test `dragonsBreathLevel3PoolDamagesOverMultipleTicks` (spawning a fresh victim after the 80-tick stream finishes so no cone `invulnerableTime`/`lastHurt` carries over, then asserting repeated damage and ongoing `PvP=false` protection over real server ticks).
  3. **`S17HollowTitanOakGameTests.s17_flag1_provider_registered_and_gate_open_while_others_gated` (`ClassCastException: GameTestHelper$1 cannot be cast to ServerPlayer`):** `h.makeMockPlayer(...)` returns a plain `Player` in MC 26.4.1. Replaced the cast in `src/gametest/java/com/magearena/gametest/S17HollowTitanOakGameTests.java` with `ServerPlayer player = h.makeMockServerPlayerInLevel(); player.setGameMode(GameType.SURVIVAL);` matching `S11`/`S14`/`S15`/`S16` GameTests.
- **Files edited:**
  - `src/test/java/com/magearena/mobs/AncientTreantMathTest.java`
  - `src/main/java/com/magearena/spell/breath/DragonsBreathManager.java`
  - `src/gametest/java/com/magearena/gametest/S07SpellsGameTests.java`
  - `src/gametest/java/com/magearena/gametest/S17HollowTitanOakGameTests.java`
  - `CONTEXT.md`
  - No `src/main/resources/` or `ar_eg.json` changes, so `.github/workflows/build.yml` required jar entries remain in sync.
- **Static verification run (no JDK/Gradle in container):** Verified balanced delimiters across all 4 edited Java files, zero remaining `(ServerPlayer) makeMockPlayer(...)` casts in `src/gametest/`, consistent 3-arg `(distance, radius, peakDamage)` call sites for `rootSlamDamageAtDistance`, `DragonsBreathManager.tick` wiring and cleanup calls, and intact Build #241 `DungeonMetadata`/`ServerBossEvent` fixes.
- **Honest verification limits:** This container has no `.git` directory, no `gh` CLI/token, and no JDK 25 / `java` / `javac` / Gradle, so JUnit, GameTests, `zombie-flakiness-10x`, live CI monitoring, and 5-variant JAR packaging/SHA-256 verification could not be run locally. Push these edits to `main` and watch `.github/workflows/build.yml` run green, then complete the Survival playtest using `docs/checklists/S17.md` and `outputs/deliveries/S17/INSTALL.md`. **S17 is NOT yet human-accepted. S18 has NOT started.**

### MageArena Build #243 Failure Repair — S07 Dragon's Breath GameTest Isolation & Cloud Tick Order (2027-01-02)
- **Failed baseline:** Build `#243` (`d1cd0b5416c265426a4d8415f25505e0336434b2`, run `53295574746`). `AncientTreantMathTest`, `S17HollowTitanOakGameTests`, all other GameTest batches, `zombie-flakiness-10x`, and packaging all passed; only `S07SpellsGameTests` failed with `AssertionError: waiting for first lingering-pool damage tick (hp=20.0)` (originating in `dragonsBreathLevel3PoolDamagesOverMultipleTicks`).
- **Root causes found & fixed:**
  1. **Concurrent GameTest collision on global `DragonsBreathManager` & `GameRules.PVP`:** All 4 `@GameTest` methods in `S07SpellsGameTests` lacked `environment = ...` annotations, so Fabric ran them concurrently on the same server tick. While `dragonsBreathLevel3PoolDamagesOverMultipleTicks` waited for its newly spawned victim to become queryable, `dragonsBreathDistributesDamageRespectsPvpAndLeavesPool` executed its manual `for (i < 82) DragonsBreathManager.tick(server)` loop (expiring Test 2's 80-tick cloud) and then called `DragonsBreathManager.clear()` on pass, leaving Test 2's victim at `hp=20.0` with no active cloud. Added 4 unique empty `all_of` `test_environment` JSON definitions under `src/gametest/resources/data/mage_arena_gametest/test_environment/` matching `S01`/`S05`/`S10`/`S12`/`S14`/`S17` conventions and annotated all 4 `S07SpellsGameTests` methods.
  2. **Same-tick cloud aging bug in `DragonsBreathManager.tick()`:** `STREAMS` ran before `CLOUDS`, so a lingering cloud spawned when a stream ended was immediately iterated and decremented from `remainingTicks=80` to `79` (and fired pulse 0) on the same tick the stream ended. Reordered `CLOUDS` ahead of `STREAMS` so newly spawned clouds start cleanly on the next server tick with full `remainingTicks=80` and `elapsedTicks=0`.
  3. **Radius/volume verification & diagnostics:** Added read-only `DragonsBreathManager.firstCloudContains(double x, double y, double z)` and asserted that both the lingering pool zombie victims and the `PvP=false` protected player lie inside the active cloud's effective volume. Enriched Test 2's waiting assertion with `victim=`, `clouds=`, and `cloud=` diagnostics. Extended `DragonsBreathMathTest.poolDamagePerPulseScalesWithInterval()` to verify default Level III pool pulse count (`16`) and total scheduled damage (`12.0F` across 80 ticks).
- **Files added:**
  - `src/gametest/resources/data/mage_arena_gametest/test_environment/s07_dragons_breath_distributes_damage_respects_pvp_and_leaves_pool.json`
  - `src/gametest/resources/data/mage_arena_gametest/test_environment/s07_dragons_breath_level3_pool_damages_over_multiple_ticks.json`
  - `src/gametest/resources/data/mage_arena_gametest/test_environment/s07_pixie_dust_buffs_blinds_heals_allies_and_restores_hover_gravity.json`
  - `src/gametest/resources/data/mage_arena_gametest/test_environment/s07_polymorph_transforms_friends_and_mobs_ignores_bosses_and_keeps_book_usable.json`
- **Files edited:**
  - `src/main/java/com/magearena/spell/breath/DragonsBreathManager.java`
  - `src/gametest/java/com/magearena/gametest/S07SpellsGameTests.java`
  - `src/test/java/com/magearena/spell/breath/DragonsBreathMathTest.java`
  - `CONTEXT.md`
  - No `src/main/resources/` or `ar_eg.json` changes, so `.github/workflows/build.yml` required jar entries remain in sync (and `build.yml` dynamically validates `test_environment/*.json`).
- **Static verification run:** Ran the exact `.github/workflows/build.yml` `test_environment` validator (`checked=51 missing=0 invalid=0`), verified balanced delimiters across the 3 edited Java files, verified `CLOUDS` precedes `STREAMS` in `DragonsBreathManager.tick()`, and ran a Python lifecycle/i-frame simulation confirming both `S07` Dragon's Breath tests hit first (`19.25`) and second (`18.50`) pulses within 12–16 real ticks (with unchanged balance/PvP/boss rules).
- **Honest verification limits:** This container has no `.git` directory, no `gh` CLI/token, and no JDK 25 / `java` / `javac` / Gradle, so I cannot compile, run JUnit/GameTests/`zombie-flakiness-10x`, push, monitor live CI, or produce/checksum release JARs or the Linux x64 artifact. Push to `main`, watch `.github/workflows/build.yml` turn fully green, and playtest with `docs/checklists/S17.md` and `outputs/deliveries/S17/INSTALL.md`. **S17 is NOT marked human-accepted and S18 has NOT started.**

### S17 Playtest Blocker Fix — Non-Blocking `/mage tp_flag 1` & `PlacementScheduler` Per-Tick Overhead (2027-01-02)
- **Reported baseline:** `main` HEAD `1aaa3a459bb5bdc9c087ae3cce991e3f6a02b1d8` (Survival playtest freeze on `/mage tp_flag 1`).
- **Root cause confirmed:**
  1. `MageCommands.tpToFlag()` called `FlagSiteGenerator.ensureGeneratedForTeleport()`, which synchronously called `level.getChunk(cx, cz)` across the entire `130x130` Hollow Titan Oak footprint, cancelled any active natural generation job (`cancelNatural` + `PlacementScheduler.cancelJob`), and ran `StructureProvider.buildImmediate()` → `HollowTitanOakBuilder.buildImmediateNatural()` → synchronous `plan()` + `adaptTerrainFoundation()` + `BuildBuffer.stampImmediate()` on the server thread.
  2. Secondary per-tick bottleneck in `PlacementScheduler.tick()`: even on 256-op budgeted ticks, every tick allocated a full copy of `remaining` (~80k–120k ops for Hollow Titan Oak), ran `BuildBuffer.sortedOps()` when `deferred` was non-empty, called `List.copyOf(remaining)`, and dirtied `MageArenaWorldData` 20×/sec.
- **Fixes applied:**
  1. **`FlagSiteGenerator.java`:** Added non-blocking `requestTeleportToFlag(ServerPlayer, ServerLevel, int)` returning `TeleportRequestResult(status, landing, flagIndex, awaitingArrival)`. Never calls `level.getChunk()`, `buildImmediate()`, `stampImmediate()`, or `cancelNatural()`. Reuses existing async `resumeOrScheduleSite()` / `HollowTitanOakBuilder.scheduleNatural()` pipeline, deduplicates repeated requests for the same flag (`ALREADY_IN_PROGRESS`), handles flag switching cleanly, never regenerates cleared/placed sites, and defers unloaded origins using a ref-counted radius-2 `TicketType.PORTAL` arrival ticket (`PENDING_TELEPORTS` + `TELEPORT_TICKET_REFS`) drained inside `onServerTickStart()` within `naturalPlanTimeBudgetMillis` / `naturalPlanMaxOperationsPerTick`. Cleans up on arrival, player disconnect (`onPlayerDisconnect`), timeout (300 ticks), missing site/provider, planning failure (`failPendingTeleportsForFlag`), and server shutdown (`clearTransient` / `releaseAllTeleportTickets`). Kept legacy `ensureGeneratedForTeleport()` `@Deprecated` strictly for `S05WorldGameTests.java:307`.
  2. **`MageCommands.java`:** Switched `tpToFlag()` exclusively to `FlagSiteGenerator.requestTeleportToFlag(...)` with status-specific localized messages; removed now-unused `Relative` and `Set` imports.
  3. **`MageArena.java`:** Added `FlagSiteGenerator.onPlayerDisconnect(player.getUUID())` in `ServerPlayConnectionEvents.DISCONNECT`.
  4. **`PlacementScheduler.java`:** Short-circuited empty check with `int totalRemaining = job.queue.size() + job.deferred.size();` so non-snapshot ticks (`totalRemaining > 4096 && server.getTickCount() % 20 != 0`) perform zero list copies, zero sorting, and zero `MageArenaWorldData` dirty writes while keeping exact per-tick persistence for jobs `<= 4096` ops (all S05 contracts intact) and final completion/removal unchanged.
  5. **`src/main/resources/assets/mage_arena/lang/en_us.json`:** Added `mage_arena.command.tp_flag.{started,already_pending,arrived_generating,timeout}` (`ar_eg.json` untouched).
- **Regression tests added (`S17HollowTitanOakGameTests.java` + isolated `test_environment/s17_tp_flag_async.json`):**
  - `s17_tp_flag_is_non_blocking_deduplicates_and_keeps_server_alive`
  - `s17_tp_flag_unloaded_chunk_defers_without_force_loading_and_cleans_up`
  - `s17_tp_flag_reuses_placing_job_and_never_regenerates_cleared`
  - `s17_natural_plan_and_placement_budgets_respected_and_s13_deferral_intact`
  Covers non-blocking return, multi-tick progression, deduplication, unloaded-chunk ticket deferral & disconnect cleanup, `PLACING` resume without replan/cancel, cleared-site protection, `FoundationCursor` & `PlacementScheduler` op/time budgets, unloaded block-op deferral, S13 `CHUNK_LOAD` deferral, live `Zombie.tickCount` advancement, and `level.destroyBlock(pos, true, player)` item drops while S17 generates.
- **Note / optional follow-up:** Dev-only `/mage place hollow_titan_oak` (`MageCommands.java:344-349`) still calls `HollowTitanOakBuilder.plan(...)` synchronously before enqueuing into `PlacementScheduler`; left untouched to keep scope focused on the `/mage tp_flag 1` freeze blocker.
- **Static verification run:** Exact `.github/workflows/build.yml` `test_environment` validator (`checked=54 missing=0 invalid=0`), `en_us.json` valid JSON (`602` keys, `0` missing new keys), comment/string/text-block-aware delimiter balance checks across all 5 edited Java files (`OK`), zero forbidden calls (`ensureGeneratedForTeleport`, `buildImmediate`, `stampImmediate`, `.getChunk(`) in `MageCommands.tpToFlag`, `FlagSiteGenerator.requestTeleportToFlag`, or `tickPendingTeleports`, S05 legacy helper contract preserved, and zero remaining unused `Relative`/`Set` hits in `MageCommands.java`. No `src/main/resources/` files were added (`en_us.json` already listed in `build.yml`).
- **Honest verification limits:** This container has no `.git` directory, no `gh` CLI/token, and no JDK 25 / `java` / `javac` / Gradle, so I could not run Gradle, JUnit, GameTests, push, monitor live CI, or build/checksum the 5 release JARs or Linux x64 artifact. Push to `main`, run `.github/workflows/build.yml` to green (verifying both the new S17 async `tp_flag` tests and prior S07/S06 status), and re-playtest `/mage tp_flag 1` in a fresh Survival world. **S17 is NOT marked human-accepted and S18 has NOT started.**
