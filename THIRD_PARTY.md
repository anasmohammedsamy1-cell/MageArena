# Third-party components

Status legend: **verified** = license checked in the upstream repository or in the jar during this project's work; **to verify** = must be checked before first release.

## Used in S00 (in the build now)

| Component | Version | Used for | License | Status |
|---|---|---|---|---|
| Minecraft (Mojang) | 26.4.1 | Game, bundled with Loom | Minecraft EULA (Mojang) | Not redistributed by this mod. The build and GameTests do not need the EULA. Only a real server start needs it, and only the repository owner can accept it (`eula=true` in the server run folder). |
| Fabric Loader | 0.20.1 | Mod loader | Apache-2.0 | to verify (check the loader jar's fabric.mod.json) |
| Fabric API | 0.170.0+26.4.1 | Hooks and APIs (commands, attachments, networking, gametest) | Apache-2.0 | verified (gametest module jar states Apache-2.0) |
| Fabric Loom | 1.19.7 | Build plugin only, not shipped | to verify | to verify |
| JUnit Jupiter | 6.1.3 | Unit tests in `src/test` only (test classpath, never shipped) | EPL-2.0 | verified (license in the upstream POM at repo1.maven.org) |
| Gson | bundled with Minecraft | Config JSON | Apache-2.0 | to verify (from Gson's own POM) |

## Planned for voice (spec 03), not in the build yet

| Component | Planned for | License | Status |
|---|---|---|---|
| sherpa-onnx 2.0.4 (slim JNI, from the user's CI release) | Keyword spotting | Apache-2.0 | verified (upstream LICENSE in github.com/k2-fsa/sherpa-onnx) |
| ONNX Runtime 1.28.2 (reduced-ops build, from the user's CI release) | Inference runtime for sherpa-onnx | MIT | verified (upstream LICENSE in github.com/microsoft/onnxruntime) |
| Silero VAD (`silero_vad.onnx`) | Voice activity gate | MIT | verified (upstream LICENSE in github.com/snakers4/silero-vad) |
| GigaSpeech zipformer 3.3M int8 KWS model | Keyword spotting model | to verify | Check the model's own license and the terms of the training data (GigaSpeech) before bundling. |

Apache-2.0 and MIT components are compatible with this project's MIT license. Apache-2.0 components need their NOTICE files kept if they ship any; check each release archive when bundling.
