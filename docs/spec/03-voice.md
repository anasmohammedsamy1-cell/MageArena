# 03 — Voice casting (client)

Casting is **voice only** (no keybind to cast). Natives are already built by the user's GitHub Actions workflow "Build Minimal Natives (Mage Arena)": reduced-ops ONNX Runtime 1.28.2 + slim sherpa-onnx 2.0.4 JNI for linux-x64, linux-aarch64, osx-x64, osx-aarch64, win-x64, win-arm64, published as `sherpa-onnx-native-lib-<platform>-2.0.4.jar` with `SHA256SUMS.txt` in a GitHub Release (tag like `v2.0.4-min.1`). The workflow's smoke test shows the exact load order and the KWS keyword string format.

## Pipeline
mic 16 kHz mono -> Silero VAD (gate) -> sherpa-onnx **KeywordSpotter** (English GigaSpeech zipformer 3.3M int8) -> spell id -> packet to server (spell id + timestamp only; **audio never leaves the machine**).

## Rules
- Load natives like the CI smoke test: extract the platform JAR's `sherpa-onnx/native/<platform>/` to a temp dir, `LibraryLoader.setAutoLoadEnabled(false)`, `System.load` onnxruntime first, then the JNI lib. Verify SHA-256. Pick platform from `os.name`/`os.arch`. win-arm64 is untested in CI: degrade gracefully (voice disabled, game still works).
- Models (KWS encoder/decoder/joiner int8 + tokens.txt + silero_vad.onnx) ship as mod resources. Check redistribution licenses and record them in `THIRD_PARTY.md`.
- The keywords file is **generated at build time** from a list of phrases using sherpa-onnx's text2token tool. It needs the model's `bpe.model`, which the CI does not copy, so fetch it from the model tarball for generation only. Format per entry: `▁L IGHT ▁UP :boost #threshold @name`.
- Per-spell `boost` and `threshold` in config. Short words (Rock, Doom, Blink, Wisp, Bubble) get stricter thresholds. Single-word aliases of two-word spells are off by default.
- Listening only while the Spell Book is active (in hand/floating) and the game window is focused. HUD mic indicator (idle / hearing / recognized). First-run consent screen. Master mute in options.
- **Training Grounds** structure + `Calibration` screen: dummy asks the player to say each spell, measures hit rate, proposes per-spell threshold changes (accent tolerance).
- Phrases: `fire ball`, `freeze`, `worm` then `hole` (second word within 5 s opens the exit portal), `magic missile`, `pixie dust`, `polymorph`, `sticky tongue`, `dragon's breath`, `thunderbolt`, `dark blast`, `wisp`, `rock`, `divine light`, `blink`, `doom`, `bubble`.
- Release casting is **voice only**, and a **microphone is mandatory**. No keybind and no chat fallback in release.
- Dev build only: `/mage cast <spell>` works for **any player** (no OP needed). It is controlled by a **build-time dev flag** (`DevBuildFlags.CHAT_CAST`, generated from the Gradle property `magearena.release`), not by a config entry. Release builds have **no chat-cast command**. It must run through the exact same server validation path as voice (`CastService`, source `DEV_CHAT`).

## 3.1 Chat feedback
All keys localized, throttled to 1 message/second per spell. Messages for: cast success (with level), cooldown remaining (seconds, 1 decimal), not enough mana (current/required), spell not learned, mic muted / no audio, level-up, spell has no effect on bosses, Worm Hole first portal placed (say "Hole"), fizzle, fusion success.

Example texts (ar): تم إطلاق Fire Ball (المستوى II) / Fire Ball محتاجة 3.2 ثانية كمان / مفيش mana كفاية (12/20) / لسه معرفتش Thunderbolt / الميكروفون متوقف / Freeze ملهوش تأثير على الـboss / البوابة الأولى اتفتحت، قول "Hole" خلال 5 ثواني. Also a small mana bar in the HUD besides chat.
