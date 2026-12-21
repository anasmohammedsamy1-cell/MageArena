# Mage Arena: install guide (S03a, Spell Book first person and dev tuning panel)

**Install exactly ONE Mage Arena jar.** For S03a that is the universal jar. Copy `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` into your `mods/` folder, and do not put any other `mage_arena-*.jar` there. Two Mage Arena jars together are a duplicate mod and will not start correctly.

This is a **dev build**: `/mage book` and `/mage book tune` are available to any player. Release builds do not have them.

## Step 1: install (no Gradle)

1. Check the jar with `SHA256SUMS.txt` in this folder (see below).
2. Copy the universal jar into your Minecraft `mods/` folder.
3. Start the game with the versions in the Requirements table below.

Only the **universal** jar is in this delivery. It works on Windows x64, Linux x64, macOS Apple Silicon and macOS Intel. It does not work on ARM Linux or ARM Windows (for those, the S02 `arm-extra` jar is needed; this delivery does not contain it).

### Verify the download

```
cd /path/to/deliveries/S03a
sha256sum -c SHA256SUMS.txt        # Linux and macOS (shasum -a 256 -c on macOS)
```

## Requirements

| Item | Required version |
|---|---|
| Minecraft Java Edition | **26.4.1** |
| Fabric Loader | **0.20.1** or newer for 26.4.1 |
| Fabric API | **0.170.0+26.4.1** |
| Java (to run the game) | **Java 25** |
| Microphone | Required for casting. Release builds have no keybind or chat fallback. |

Without a working microphone, the game still runs. Casting is unavailable, and chat tells you why (see the troubleshooting table in S02's INSTALL.md, which still applies to the voice parts).

## What is in S03a

- **Spell Book item** (`/mage book` gives one in dev builds). Holding it in either hand makes the book active. Voice listens only while the book is active and no screen is open. This replaces the S02 temporary "no screen open" rule. Listening code, recognition and thresholds are unchanged.
- **First-person floating book:** in front of the chest, tilted toward you, bobbing, drawn bright. The book is not drawn in the hand while it floats.
- **Dev tuning panel** (`/mage book tune`, dev builds only): change forward, right, down, hover height, tilt, bob amplitude, bob period and scale live. Every value is shown on screen. Changes last for the session and are not saved.
- Config keys `fx.book.*` in `config/mage_arena.json` (defaults match spec 04 where the spec gives a number).

## Tested status (be honest about this)

| Part | What was checked |
|---|---|
| Java code and JUnit | Compiles for main, client and test sources. JUnit: 67 tests pass (including the new book maths tests). |
| Universal jar | Built with the packaging task. The jar contains the book item, model, texture, client mixin, mixin config, and `DevBuildFlags.DEV_TOOLS = true`. No test classes. |
| Mixins | Target method names and parameter lists were checked against the 26.4 client class descriptors. A first build (crash report: "Invalid descriptor", game did not start) was fixed in this build: the handler `submitHandsWithItems` had too few parameters. Mixin rejects a mismatch even with `require = 0`, so the descriptors matter. |
| Renderer | **Not runtime-tested.** Nothing has been drawn on screen. |
| GameTests | **Not run to completion for S03a.** The build sandbox has 2 GB of RAM and the game server stalled under load. See the GameTest note in CONTEXT.md. |
| Third-person book | **Not in S03a.** The held book shows as the normal held item. |
| Voice | The gate input changed to "book held and no screen open". Recognition code is untouched. Not tested with a microphone in this build. |

Please report what you see with the checklist (`docs/checklists/S03a.md`, copied in this folder).

## NixOS

This section is for NixOS users. It is **untested on NixOS** in this build. The native libraries and their requirements are the same as in S02's INSTALL.md (section "NixOS"). Use that section unchanged for the voice parts.

- Option A (recommended): `programs.nix-ld.enable = true;` with `stdenv.cc.cc.lib`, `alsa-lib` and `glibc` in `programs.nix-ld.libraries`.
- Option B: `LD_LIBRARY_PATH` through your launcher (not tested in this build).
- Microphone on PipeWire: `services.pipewire.alsa.enable = true;` and `services.pipewire.pulse.enable = true;` (suggested, not tested in this build).

The book renderer and the tuning panel need no extra NixOS setup.

## Runtime test notes (what to send back)

1. Screenshot of the held book in first person (Step 3 of the checklist).
2. The values on the tuning panel (Step 4) that look right to you.
3. Screenshot of third person (Step 5).
4. The last 50 lines of `logs/latest.log` if anything crashed or logged an error (search for `mage_arena` and `Mixin`).
5. Whether voice listened with the book in hand and not without it (Step 6).

## Troubleshooting

| What you see | What to do |
|---|---|
| The game does not start, and the crash report names `mage_arena.client.mixins.json` or `FirstPersonHandsMixin` | Send the crash report from `crash-reports/`. Remove the jar to get back to a working game. |
| The book is missing in first person | Check the book is in a hand, F1 is off, and you are in first person. Send the log. |
| The book is drawn twice (once in the hand, once floating) | Note the held item and send a screenshot. |
| Voice does not listen | Check the book is in a hand and no screen is open. See the S02 table for mic messages. |

## Files in this folder

| File | What it is |
|---|---|
| `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` | The mod jar (dev build). Install this one. |
| `SHA256SUMS.txt` | SHA-256 of the jar. |
| `S03a-checklist.md` | What to look at, in first and third person. |
| `mage-arena.bundle` | Git bundle of the source (head as printed by `git bundle verify`). |
| `INSTALL.md` | This guide. |

## Build from source (developers only)

```sh
export JAVA_HOME=/path/to/jdk-25
./gradlew variantJarUniversal --no-daemon
```

The jar appears in `build/variants/`. `./gradlew test` runs the JUnit tests. The GameTests are run with `./gradlew runGameTest` in small batches (the full run needs more RAM than 2 GB).
