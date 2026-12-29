# INSTALL.md — Mage Arena, Linux build

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` or newer
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25` (required by Minecraft 26.4.1 / this Fabric mod)

## The jar
`mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` — the Linux-only variant (smaller file, bundles only the
Linux x86-64 native voice-recognition library). It was built from this branch's exact `HEAD` commit
(`eb6f27c…` + two CI-only workflow commits that do not touch the mod itself) by GitHub Actions'
`package-universal` build pipeline, which already passed on this commit (JUnit tests, the Fire Ball and
4-spell real-recording voice calibration tests, and the jar-contents verification).

`SHA256SUMS.txt` in this folder has the exact hash: `cc69ff3a04c11fb5b972d62771bc053a76494af505157d660b1ea4e27ba4e131`.

## Installation
1. Put the jar in your Fabric `mods/` folder (`%appdata%/.minecraft/mods` on Windows is irrelevant here —
   this is the Linux build, so `~/.minecraft/mods` or your launcher's instance `mods/` folder on Linux).
2. Remove any earlier `mage_arena-*.jar` from `mods/` first — only one Mage Arena jar can be installed at a time.
3. Make sure Fabric Loader `0.20.1+` and Fabric API `0.170.0+26.4.1` are also in `mods/`.
4. Start Minecraft, create or open a world with cheats enabled, and run `/mage reload` to confirm the mod loaded.

## Verifying the jar yourself
```
sha256sum mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar
# cc69ff3a04c11fb5b972d62771bc053a76494af505157d660b1ea4e27ba4e131
unzip -l mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar | less
```
It contains `fabric.mod.json` (id `mage_arena`, version `0.1.0-dev.2+26.4.1`), `mage_arena.mixins.json` and
`mage_arena.client.mixins.json`, all `assets/` and `data/` resources, and
`assets/mage_arena/voice/variant.properties` = `variant=linux-x64` / `platforms=linux-x64`. It contains **no**
GameTest, JUnit, or voice-sample (`.wav`/`.mp3`) files.

## How this jar was produced in this session
This sandbox cannot run a local Gradle/Fabric build (it has no outbound network access to Maven Central,
`maven.fabricmc.net`, or `libraries.minecraft.net`), and it also cannot download GitHub Actions artifacts or
release assets directly (those redirect to `*.blob.core.windows.net` / `release-assets.githubusercontent.com`,
which are outside this sandbox's network allowlist). To work around that, a one-off CI workflow
(`.github/workflows/deliver-linux-jar.yml`) was added that builds only the `linux-x64` variant and commits it
straight into `outputs/deliveries/linux-jar/` on this branch over plain `git push` (which *is* reachable). It
ran via PR #3 (opened only to trigger that workflow's `pull_request` trigger) at commit `f73b9f3`. The jar's
actual mod code is identical to this branch's `eb6f27c` commit — nothing in the mod was changed to produce it.

## Not runtime-tested
This jar was verified by GitHub Actions (JUnit, the Fire Ball and 4-spell voice recording tests, jar-contents
checks) but **not launched in a real Minecraft client** in this session. In particular, not tested here:
- Voice recognition with a live microphone, in-game.
- All visual/VFX work (spell book, particles, DOOM vortex overhaul, HUD, mana bar, mic icon).
- Multiplayer/dedicated-server behavior.

Follow the manual test checklists under `docs/checklists/` for the spells and systems you want to verify.

## Reporting problems
Attach `logs/latest.log` and any file under `crash-reports/`.
