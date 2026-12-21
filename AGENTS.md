# AGENTS.md — Rules for every agent session (Mage Arena mod)

This file is read automatically at the start of every session. It replaces the old "Global Rules" block.

## Project
Fabric mod **"Mage Arena"** for **Minecraft 26.4**. Adds the game *Mage Arena* as a side story (voice-cast spells, floating spell book, 5 flag dungeons, loot structures, mobs, items, quests) without interfering with beating the Ender Dragon.

## Where things live
- `docs/spec/` — the authoritative specification, split by topic (index in `docs/spec/00-overview.md`). **Spec always wins.**
- `docs/sessions/` — one file per work session. Each lists exactly which spec files to read.
- `docs/SESSIONS_INDEX.md` — order, dependencies, checkpoints, and the one-line launch prompt.
- `CONTEXT.md` — living progress log that YOU maintain (toolchain facts, API notes, decisions, open questions, placeholders, known issues).
- `docs/FEEDBACK_TEMPLATE.md` — how the human sends playtest feedback between sessions.

## How to start a session
1. Read this file, then `CONTEXT.md`, then the session file you were given, then **only** the spec files that session lists under "Read". (Read other spec files only if you hit an unclear dependency.)
2. Check `CONTEXT.md` for earlier sessions' open questions/placeholders that this session must resolve.

## Hard rules
1. **Spec is authoritative.** If something is unclear or conflicts, write it under "Open Questions" in `CONTEXT.md`, choose the most conservative option, and continue. Never silently change the design.
2. **Never guess APIs, versions or file formats** for Minecraft 26.4 / Fabric. Verify in official docs, the actual decompiled/mapped sources, or by compiling. Record any API that differs from your expectations in `CONTEXT.md` under "26.4 API notes".
3. **No stubs or fake implementations** unless the session file explicitly allows a placeholder. Every allowed placeholder must be listed in `CONTEXT.md` under "Placeholders to replace" with the session that will replace it. `package-info.java` files and empty package directories describing the architecture are not stubs; stubs are fake feature implementations.
4. **All numbers are tunables** (spec marks them with 🔧): they live in `config/mage_arena.json` or datapack JSON, registered in the tunables registry (created in S00). No magic numbers in code.
5. **All player-facing text uses translation keys.** `en_us` is required for every key. `ar_eg` is deferred (backlog item in S26): new strings need only `en_us`, existing `ar_eg` keys stay as they are, and no `ar_eg` keys are added for voice strings. Minecraft falls back to `en_us` for missing keys. Never hardcode strings.
6. **Server-authoritative.** Logical server does gameplay (validation, damage, blocks, mobs, loot). Client only does voice capture, VFX, SFX, UI, camera shake. Everything must work in singleplayer, LAN and dedicated server.
7. **Tests:** unit tests for pure logic, GameTests for gameplay rules. Build (`./gradlew build`) and tests must pass before you finish.
8. **Small commits**, meaningful messages, one concern per commit.
9. **Scope discipline:** do not build work that belongs to later sessions. If you need a hook, add a minimal interface plus a TODO entry in `CONTEXT.md`.
10. **No new dependency** (beyond Fabric API) without writing a proposal in `CONTEXT.md` and stopping on that part.
11. **Performance and robustness are part of "done":** respect particle budgets, cap temporary blocks, no per-tick world scans, survive world reload and server restart.
12. **Accessibility:** `reduceMotion` config disables screen shake and strong flashes.

## Definition of Done (every session)
The human does NOT build or run the source. Every session ends with a ready-to-play compiled jar.
- Feature works in-game (not just compiles) at every level/variant the session lists.
- Tunables registered, translations added, tests added, build green (`./gradlew build`).
- **Release jar delivered:** the remapped jar from `build/libs/` (not `-dev`, not `-sources`), copied to `/home/user/outputs/deliveries/<session-id>/` as `mage_arena-<modversion>+mc26.4.1.jar` (for example `mage_arena-0.1.0-dev+mc26.4.1.jar`).
- **`INSTALL.md`** in the same folder: required Minecraft version, Fabric Loader version, Fabric API version, Java requirement, where to put the jar (`mods` folder), that old Mage Arena jars must be removed, and how to report problems (attach `logs/latest.log` and any file in `crash-reports/`).
- **Jar verified itself:** list its contents (fabric.mod.json, mixin configs and refmaps if any, assets, lang files, data), confirm there are no dev-only or test classes (no `gametest`, no JUnit), confirm the version in fabric.mod.json, and print its SHA-256.
- **Runtime test if possible:** a client smoke test with the real jar in a clean Fabric instance (title screen, create a world with cheats on, `/mage reload`). If the sandbox cannot do it (RAM, no display), say so explicitly in the delivery.
- **`INSTALL.md` also contains a "Not runtime-tested" section** listing client-only features (renderers, HUD, screens, sounds, voice) so the human knows where to look first.
- **Manual test checklist** saved to `docs/checklists/<session-id>.md`. Step 1 is always "install the jar from `deliveries/<session-id>/INSTALL.md`" (no Gradle). OP commands need cheats enabled in the test world.
- `CONTEXT.md` updated: done / partial / decisions / open questions / placeholders / known issues / files added / delivery paths.
- Final message: short summary, the delivery folder path, what to look at first in-game, what you are unsure about.

## Visual work protocol
You cannot judge "looks good" yourself. For VFX/structures: implement to the spec's descriptions, expose dev commands to preview (e.g. `/mage fx`, `/mage place`), and list in the checklist the exact things the human must look at. If the human sends feedback (see `docs/FEEDBACK_TEMPLATE.md`), treat it as a task for the next session or a fix pass.
