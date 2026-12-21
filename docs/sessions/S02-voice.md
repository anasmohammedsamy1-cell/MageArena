# S02 — Voice recognition module
**Read:** spec 01, 03 (all), 05 (phrase list only).

## Goal
Spells can be cast by voice, offline and private.

## Context
The user has GitHub Releases from the workflow "Build Minimal Natives (Mage Arena)": reduced-ops ONNX Runtime 1.28.2 + slim sherpa-onnx 2.0.4 JNI JARs per platform (`sherpa-onnx-native-lib-<platform>-2.0.4.jar`, `SHA256SUMS.txt`) for linux-x64, linux-aarch64, osx-x64, osx-aarch64, win-x64, win-arm64. The workflow's smoke test shows the exact loading order and the KWS keyword string format. Models: `sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01` (int8 encoder/decoder/joiner + tokens.txt) and `silero_vad.onnx`.

## Tasks
- Add the native JARs to the build (Gradle task that downloads a pinned release tag, verifies SHA-256, bundles them; ask the human for the tag/URL if not found). Add the sherpa-onnx-jvm 2.0.4 Java API jar (SHA in the workflow: `fcafcfc2f038d3b6837f6169fb1a1ff58fa67d75dc1461b0045a9f40669df899`) as a bundled dependency.
- Runtime loader: platform from `os.name`/`os.arch`, extract to a temp dir, `System.load` onnxruntime then JNI, `setAutoLoadEnabled(false)`. Graceful failure message if unsupported (win-arm64 untested): voice disabled, game still works.
- Audio capture (`javax.sound`) 16 kHz mono, ring buffer, Silero VAD gating, KeywordSpotter streaming, result -> spell id.
- Build-time keyword generation: script converting the phrase list in spec 03 to the KWS keywords file using sherpa-onnx text2token (needs `bpe.model`: download from the model tarball at generation time only), per-spell boost/threshold from config. Commit the generated file and the generator.
- Listening gate: only while the Spell Book is active and game focused. Worm/Hole two-stage state machine (5 s). Debounce duplicate detections.
- Client-to-server packet carrying spell id + timestamp only; server calls `CastService.tryCast`.
- UI: first-run microphone consent screen, mic-state HUD icon (idle/hearing/recognized), options screen: mute, input device, per-spell sensitivity sliders.
- Offline test harness: feed WAV files through the pipeline in tests (the model's test wav plus short synthetic clips) so detection can be tested without a mic.
- Document licenses of bundled models/natives in `THIRD_PARTY.md`.
- If the Spell Book item does not exist yet, use a minimal temporary "book active" flag (Placeholder: replaced in S03).

## Acceptance
Saying "magic missile" casts it in game; silence/noise does not; dedicated server runs without natives; build verifies hashes.

## Out of scope
Calibration screen UI (S24 builds the Training Grounds; here only expose the calibration service API).
