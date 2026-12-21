# Mage Arena: install guide (S02 v2, voice casting)

**Install exactly ONE Mage Arena jar.** Pick the row for your system in the table below, copy that one file into your `mods/` folder, and do not put any other `mage_arena-*.jar` there. Two Mage Arena jars together are a duplicate mod and will not start correctly.

The six jars are built from the same source, have the same mod id and version, and differ only in the native libraries they carry. Each jar says which platforms it carries in `assets/mage_arena/voice/variant.properties`.

## Step 1: choose the jar

| Your operating system | Your CPU | Install this jar | Natives inside it |
|---|---|---|---|
| Windows | 64-bit Intel or AMD | `mage_arena-0.1.0-dev.2+mc26.4.1-win-x64.jar` | win-x64 |
| Linux | 64-bit Intel or AMD | `mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` | linux-x64 |
| macOS | Apple Silicon (M1, M2, M3, M4) | `mage_arena-0.1.0-dev.2+mc26.4.1-macos-arm64.jar` | osx-aarch64 |
| macOS | Intel | `mage_arena-0.1.0-dev.2+mc26.4.1-macos-x64.jar` | osx-x64 |
| Linux or Windows | 64-bit ARM | `mage_arena-0.1.0-dev.2+mc26.4.1-arm-extra.jar` | linux-aarch64, win-arm64 |
| Any of the four main systems (one jar for all) | Intel/AMD on Windows or Linux, or Apple Silicon or Intel on macOS | `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` (about 24 MB) | win-x64, linux-x64, osx-aarch64, osx-x64 |

Not sure of your CPU? On Windows, check "System" in Settings. On Linux, run `uname -m` (`x86_64` is Intel/AMD, `aarch64` is ARM). On macOS, Apple menu > About This Mac shows "Chip" (Apple M-series) or "Processor" (Intel).

If the game says **"This Mage Arena jar does not include natives for <platform>; install the <variant> jar instead"**, replace your jar with the one named there. The same message is written to the log.

The `universal` jar works everywhere except ARM Linux and ARM Windows. Use `arm-extra` on those systems.

### Verify the download

Each jar's SHA-256 is listed in `SHA256SUMS.txt` in this folder:

```
cd /path/to/deliveries/S02
sha256sum -c SHA256SUMS.txt        # Linux and macOS (shasum -a 256 -c on macOS)
```

The game also checks every native library inside the jar against its pinned SHA-256 at start-up.

## Requirements

| Item | Required version |
|---|---|
| Minecraft Java Edition | **26.4.1** |
| Fabric Loader | **0.20.1** or newer for 26.4.1 |
| Fabric API | **0.170.0+26.4.1** |
| Java (to run the game) | **Java 25** |
| Microphone | Required for casting. Release builds have no keybind or chat fallback. |

Without a working microphone, the game still runs. Casting is unavailable, and chat tells you why (see the troubleshooting table).

## Tested status (be honest about this)

| Jar | What was checked |
|---|---|
| `linux-x64` | The natives were **loaded in a JVM** (ONNX Runtime and the sherpa-onnx JNI library, then a keyword spotter and the Silero VAD ran on WAV and synthetic audio). The jar structure and hashes were checked. Not yet run in the Minecraft client. |
| `win-x64`, `osx-aarch64`, `osx-x64`, `linux-aarch64`, `win-arm64` | Contents and the native SHA-256 pins were checked. **Not loaded in a JVM.** Please report what happens on your system. |

The other jars include the same code, so their behaviour on your system is unknown until you report it.

## NixOS

This section is for NixOS users. It is **untested on NixOS** in this build; it is based on the libraries the Linux natives need, which were read from the binaries.

### What the linux-x64 natives need

From `readelf -d` and `objdump -T` on the natives inside `linux-x64`:

| Library | Needed by | Version needed |
|---|---|---|
| `ld-linux-x86-64.so.2` (dynamic loader) | both | glibc |
| `libc.so.6`, `libm.so.6`, `libdl.so.2`, `libpthread.so.0`, `librt.so.1` | both | GLIBC_2.27 or newer (the highest symbol version is GLIBC_2.27) |
| `libstdc++.so.6` | both | GLIBCXX_3.4.22 and CXXABI_1.3.11 or newer (the JNI library needs GLIBCXX_3.4.22) |
| `libgcc_s.so.1` | both | GCC runtime |
| `libonnxruntime.so` | JNI library | bundled in the jar, not a system library |
| `libasound.so.2` (ALSA) | the JDK's own sound support (`libjsound.so`), for microphone capture | ALSA |

The bundled `libonnxruntime.so` is loaded first, by absolute path, so it does not need to be on the system path.

### Option A: nix-ld (recommended)

Add this to your NixOS configuration, then rebuild:

```nix
programs.nix-ld.enable = true;
programs.nix-ld.libraries = with pkgs; [
  stdenv.cc.cc.lib   # libstdc++, libgcc_s
  alsa-lib           # libasound.so.2
  glibc
];
```

`nix-ld` provides the standard dynamic loader path that the Java runtime and the natives use. Restart the game after the rebuild.

### Option B: LD_LIBRARY_PATH through the launcher

If you start Minecraft from a launcher or a shell script, add the library directories to `LD_LIBRARY_PATH` for that process only:

```sh
export LD_LIBRARY_PATH="$(nix eval --raw nixpkgs#stdenv.cc.cc.lib)/lib:$(nix eval --raw nixpkgs#alsa-lib)/lib:$LD_LIBRARY_PATH"
```

Put that line in your launcher's wrapper or environment settings. **Not tested in this build.**

### Microphone capture on NixOS (ALSA and PipeWire)

Java Sound reads the list of capture devices from ALSA. On a desktop with PipeWire, the ALSA plugin must be present, or Java sees no capture device.

1. In the game, type `/mage voice`. The voice options screen lists every capture mixer Java can see, and the game writes the same list to the log:
   `Voice: capture mixers seen by Java: [...]`
2. If the list is empty, the log says why:
   `Voice: no usable capture mixer: Java Sound lists N mixers, none with a capture line: [...]`
3. For PipeWire, enable its ALSA and PulseAudio bridges (**suggested fix, not tested in this build**):

```nix
services.pipewire = {
  enable = true;
  alsa.enable = true;
  pulse.enable = true;
};
```

Rebuild, log out and back in, then run `/mage voice` again. If your microphone still does not appear, note the exact list the game prints and report it.

## Troubleshooting

| What you see (chat or log) | Meaning | What to do |
|---|---|---|
| Chat: "This Mage Arena jar does not include natives for `<platform>`; install the `<variant>` jar instead" | You have the wrong jar for your system. | Replace it with the jar named in the message. Step 1 has the table. |
| Chat: "the voice libraries failed their checksum" / log: `Voice: native JAR <jar> hash mismatch (want ..., got ...)` | The jar was changed or damaged in transit. | Download the jar again and check it with `SHA256SUMS.txt`. |
| Chat: "Casting is unavailable: native library `<name>` could not be loaded." / log: `Voice: native load failed on linux-x64, first missing library: <name>. Details: ...` | A system library the natives need is missing (usually on NixOS). | Use the NixOS section above and install the library named in `<name>`. `libstdc++.so.6` is the usual one. |
| Chat: "no microphone was found" / log: `Voice: no usable microphone. ...` | Java Sound sees no capture device. | Plug in or enable the microphone. On NixOS, see the PipeWire step. |
| Chat: "the microphone is in use by another program" | Another app has the device open. | Close it (video calls, recorders), then run `/mage voice`. |
| Chat: "the system denied microphone access" | The OS blocks microphone access for Java or Minecraft. | Allow microphone access for the game or the launcher in the OS privacy settings, then rejoin. |
| Chat: "the microphone does not accept 16 kHz mono audio" | The selected device cannot record in the required format. | Choose another input with `/mage voice`. |
| Chat: "Casting is muted" | Mute is on. | Open `/mage voice` and turn mute off. |
| Chat: "the voice engine stopped" | The listening thread failed. | Rejoin the world to retry. Send the log if it repeats. |
| Chat: "this operating system or CPU is not supported for voice" | Not Windows, macOS or Linux on x64 or ARM 64-bit. | Voice casting is unavailable here. The game still runs. |

## Build from source (developers only)

You do not need this to play. It is listed for reproducibility. Source: `mage-arena.bundle` (`git clone mage-arena.bundle mage-arena`, branch `main`, head as printed by `git -C mage-arena log -1`).

```sh
export JAVA_HOME=/path/to/jdk-25
./gradlew variantJarUniversal variantJarWinX64 variantJarLinuxX64 \
          variantJarMacosArm64 variantJarMacosX64 variantJarArmExtra --no-daemon
```

The jars appear in `build/variants/`. Build one variant with a single task name if you only need that jar. `./gradlew test` runs the JUnit tests. The offline WAV harness is in `tools/voice/harness/` (not shipped).

## Files in this folder

| File | What it is |
|---|---|
| `mage_arena-0.1.0-dev.2+mc26.4.1-<variant>.jar` (6 files) | The mod jars. Install exactly one. |
| `SHA256SUMS.txt` | SHA-256 of the six jars. |
| `mage-arena.bundle` | Git bundle of the S02 source. |
| `INSTALL.md` | This guide. |
| `S02.md` | Manual test checklist for voice casting. Start with step 0 there. |
