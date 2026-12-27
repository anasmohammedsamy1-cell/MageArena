package com.magearena.voice;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.LibraryLoader;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;
import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import com.magearena.config.MageArenaConfig;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipFile;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.Test;

/**
 * Runs the user's four 5-sample recordings ("doom", "polymorph", "rock", "worm hole") through the real
 * Silero VAD + sherpa-onnx KeywordSpotter + AudioPreprocessor + VoiceRouter with all 17 spells enabled.
 * Prints per-word hit rates, timestamped timelines, parameter sweeps (preprocessing, VAD, maxActivePaths,
 * numTrailingBlanks, boost, threshold), and free-form ASR transcripts via reflection so CI reveals exactly
 * what GigaSpeech 3.3M decodes on every missed utterance.
 *
 * <p>Requires the assets fetched by Gradle's {@code fetchVoiceAssets}; skipped without them.
 */
class VoiceFourSpellsRecordingTest {
	private static final String KWS_DIR = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01";
	private static final String KWS_FILE = "-epoch-12-avg-2-chunk-16-left-64.int8.onnx";
	private static final Path EMPTY_KEYWORDS =
			Path.of("src/main/resources/assets/mage_arena/voice/models/empty-keywords.txt");
	private static final int BLOCK_MS = 100;
	private static final int BLOCK = SpeechPipeline.SAMPLE_RATE * BLOCK_MS / 1000;
	private static final int MIN_REQUIRED_HITS = 3;

	private record ClipSpec(String resource, String targetSpellId, boolean isWormHolePair, double[][] burstsSec) {
	}

	private record RunStats(int targetHits, int wormHits, int holeHits, int totalCasts, List<String> others,
			List<String> timeline) {
	}

	private record SpotterCfg(int maxActivePaths, int numTrailingBlanks) {
		String label() {
			return "paths=" + maxActivePaths + ",blanks=" + numTrailingBlanks;
		}
	}

	private enum PrepMode {
		RAW,
		DC_SOFTCLIP,
		LOW_RMS,
		LIVE
	}

	private static final List<ClipSpec> CLIPS = List.of(
			new ClipSpec("/voice/doom_5x.wav", "doom", false,
					new double[][] {{0.70, 1.50}, {1.90, 2.85}, {3.30, 4.10}, {4.60, 5.45}, {5.95, 6.75}}),
			new ClipSpec("/voice/polymorph_5x.wav", "polymorph", false,
					new double[][] {{0.50, 1.25}, {1.65, 2.40}, {2.80, 3.55}, {4.00, 4.85}, {5.25, 6.10}}),
			new ClipSpec("/voice/rock_5x.wav", "rock", false,
					new double[][] {{0.35, 0.85}, {1.65, 2.15}, {2.90, 3.40}, {4.10, 4.55}, {5.35, 5.85}}),
			new ClipSpec("/voice/worm_hole_5x.wav", "worm_hole", true,
					new double[][] {
						{0.30, 1.05}, {1.60, 2.40},
						{2.70, 3.75}, {4.00, 4.90},
						{5.25, 6.15}, {6.45, 7.20},
						{7.70, 8.55}, {8.95, 9.85},
						{10.15, 10.85}, {11.35, 12.15}
					})
	);

	@Test
	void fourUserRecordingsHitAtLeastThreeOfFive() throws Exception {
		String cache = System.getProperty("magearena.voice.cache");
		VoicePlatform platform = VoicePlatform.current().orElse(null);
		assumeTrue(cache != null && platform != null && Files.exists(Path.of(cache, platform.jarName())),
				"voice assets not fetched");
		loadNatives(Path.of(cache, platform.jarName()), platform);

		Path kws = Path.of(cache, KWS_DIR);
		VoiceModelFiles models = new VoiceModelFiles(Path.of(cache, "silero_vad.onnx"),
				kws.resolve("encoder" + KWS_FILE), kws.resolve("decoder" + KWS_FILE), kws.resolve("joiner" + KWS_FILE),
				kws.resolve("tokens.txt"), EMPTY_KEYWORDS);

		MageArenaConfig.Voice voice = new MageArenaConfig().voice;
		KeywordTable table = KeywordTable.loadBundled();
		String defaultKeywords = table.keywordString(table.ids(),
				id -> voice.spells.get(id).boost, id -> voice.spells.get(id).threshold);

		// Log which KeywordSpotterConfig.Builder setters exist (reflection probe, never fails compilation).
		printBuilderMethods();

		List<String> failures = new ArrayList<>();
		for (ClipSpec clip : CLIPS) {
			float[] audio = readClip(clip.resource());
			RunStats live;
			RunStats raw;
			KeywordSpotter spotter = createSpotter(models, new SpotterCfg(4, 1));
			try {
				live = evaluate(spotter, models, defaultKeywords, voice, audio, clip, PrepMode.LIVE,
						(float) voice.vadThreshold);
				raw = evaluate(spotter, models, defaultKeywords, voice, audio, clip, PrepMode.RAW,
						(float) voice.vadThreshold);
			} finally {
				spotter.release();
			}

			String summary;
			if (clip.isWormHolePair()) {
				summary = String.format(Locale.ROOT,
						"VOICE-4SPELLS %s live=%d/5 (worm=%d, hole=%d, other=%s) raw=%d/5 (worm=%d, hole=%d, other=%s) timeline=%s",
						clip.targetSpellId(), live.totalCasts(), live.wormHits(), live.holeHits(), live.others(),
						raw.totalCasts(), raw.wormHits(), raw.holeHits(), raw.others(), live.timeline());
				if (live.totalCasts() < MIN_REQUIRED_HITS) {
					failures.add(clip.targetSpellId() + "=" + live.totalCasts() + "/5 (worm=" + live.wormHits()
							+ ", hole=" + live.holeHits() + ")");
				}
			} else {
				summary = String.format(Locale.ROOT,
						"VOICE-4SPELLS %s live=%d/5 (other=%s) raw=%d/5 (other=%s) timeline=%s",
						clip.targetSpellId(), live.totalCasts(), live.others(),
						raw.totalCasts(), raw.others(), live.timeline());
				if (live.totalCasts() < MIN_REQUIRED_HITS) {
					failures.add(clip.targetSpellId() + "=" + live.totalCasts() + "/5");
				}
			}
			System.out.println(summary);

			// Free-form greedy ASR diagnostic per burst (shows exact tokens GigaSpeech 3.3M actually hears).
			printAsrDiagnostic(models, audio, clip);

			// Full sweep when below 3/5 (plus worm_hole timeline at low threshold).
			if (live.totalCasts() < MIN_REQUIRED_HITS) {
				printDiagnosticSweep(models, table, voice, audio, clip);
			}
		}

		assertTrue(failures.isEmpty(),
				"Four-spell recording check expected >= 3/5 on every word, missed: " + failures);
	}

	private static void printBuilderMethods() {
		Object builder = KeywordSpotterConfig.builder();
		List<String> names = new ArrayList<>();
		for (Method m : builder.getClass().getMethods()) {
			String n = m.getName();
			if (n.startsWith("set")) {
				names.add(n + "(" + Arrays.toString(m.getParameterTypes()) + ")");
			}
		}
		names.sort(String::compareTo);
		System.out.println("VOICE-4SPELLS-DIAG kwsBuilderSetters=" + names);
	}

	private static KeywordSpotter createSpotter(VoiceModelFiles m, SpotterCfg cfg) {
		OnlineTransducerModelConfig trans = OnlineTransducerModelConfig.builder()
				.setEncoder(m.encoder().toString())
				.setDecoder(m.decoder().toString())
				.setJoiner(m.joiner().toString())
				.build();
		OnlineModelConfig mc = OnlineModelConfig.builder()
				.setTransducer(trans)
				.setTokens(m.tokens().toString())
				.setNumThreads(1)
				.build();
		var kb = KeywordSpotterConfig.builder()
				.setOnlineModelConfig(mc)
				.setKeywordsFile(m.emptyKeywords().toString());
		invokeIntSetter(kb, "setMaxActivePaths", cfg.maxActivePaths());
		invokeIntSetter(kb, "setNumTrailingBlanks", cfg.numTrailingBlanks());
		return new KeywordSpotter(kb.build());
	}

	private static void invokeIntSetter(Object target, String name, int value) {
		try {
			Method m = target.getClass().getMethod(name, int.class);
			m.invoke(target, value);
		} catch (Throwable t) {
			System.out.println("VOICE-4SPELLS-DIAG setter " + name + " unavailable: " + t.getMessage());
		}
	}

	private static void printDiagnosticSweep(VoiceModelFiles models, KeywordTable table, MageArenaConfig.Voice voice,
			float[] clip, ClipSpec spec) {
		System.out.println("VOICE-4SPELLS-SWEEP begin " + spec.targetSpellId());

		// 1. Preprocessing + VAD comparison at current default boost/threshold (and low threshold for worm_hole).
		double cmpBoost = spec.isWormHolePair() ? 1.0 : 0.5;
		double cmpThr = spec.isWormHolePair() ? 0.06 : 0.10;
		String cmpKw = table.keywordString(table.ids(),
				id -> isSwept(id, spec) ? cmpBoost : voice.spells.get(id).boost,
				id -> isSwept(id, spec) ? cmpThr : voice.spells.get(id).threshold);
		KeywordSpotter cmpSpotter = createSpotter(models, new SpotterCfg(4, 1));
		try {
			for (PrepMode pm : PrepMode.values()) {
				for (float vadThr : new float[] {0.25f, 0.10f, -1.0f}) {
					RunStats st = evaluate(cmpSpotter, models, cmpKw, voice, clip, spec, pm, vadThr);
					String vadLabel = vadThr < 0 ? "novad" : String.format(Locale.ROOT, "vad=%.2f", vadThr);
					System.out.println(formatSweepStat(spec, pm.name().toLowerCase(Locale.ROOT) + " " + vadLabel
							+ String.format(Locale.ROOT, " b=%.1f t=%.2f", cmpBoost, cmpThr), st));
				}
			}
		} finally {
			cmpSpotter.release();
		}

		// 2. Spotter beam & trailing-blanks sweep (reuse one KeywordSpotter per cfg).
		double[] boosts = {0.0, 0.5, 1.0, 2.0, 3.0};
		double[] thrs = {0.03, 0.05, 0.06, 0.09, 0.12};
		SpotterCfg[] cfgs = {
			new SpotterCfg(4, 1),
			new SpotterCfg(8, 1),
			new SpotterCfg(12, 1),
			new SpotterCfg(8, 0)
		};
		PrepMode sweepPrep = spec.targetSpellId().equals("polymorph") ? PrepMode.RAW : PrepMode.LIVE;
		for (SpotterCfg cfg : cfgs) {
			KeywordSpotter sp = createSpotter(models, cfg);
			try {
				for (double boost : boosts) {
					StringBuilder row = new StringBuilder();
					row.append(String.format(Locale.ROOT, "VOICE-4SPELLS-SWEEP %s %s %s boost=%.1f:",
							spec.targetSpellId(), cfg.label(), sweepPrep.name().toLowerCase(Locale.ROOT), boost));
					for (double thr : thrs) {
						String kw = table.keywordString(table.ids(),
								id -> isSwept(id, spec) ? boost : voice.spells.get(id).boost,
								id -> isSwept(id, spec) ? thr : voice.spells.get(id).threshold);
						RunStats st = evaluate(sp, models, kw, voice, clip, spec, sweepPrep, (float) voice.vadThreshold);
						if (spec.isWormHolePair()) {
							row.append(String.format(Locale.ROOT, " t=%.2f=>%d/5(w%d/h%d)",
									thr, st.totalCasts(), st.wormHits(), st.holeHits()));
						} else {
							row.append(String.format(Locale.ROOT, " t=%.2f=>%d/5", thr, st.totalCasts()));
						}
					}
					System.out.println(row);
				}
			} finally {
				sp.release();
			}
		}

		// 3. Detailed timeline for worm_hole at low threshold so we see exact worm/hole pairing.
		if (spec.isWormHolePair()) {
			String whKw = table.keywordString(table.ids(),
					id -> isSwept(id, spec) ? 1.0 : voice.spells.get(id).boost,
					id -> isSwept(id, spec) ? 0.06 : voice.spells.get(id).threshold);
			KeywordSpotter sp = createSpotter(models, new SpotterCfg(8, 1));
			try {
				RunStats live = evaluate(sp, models, whKw, voice, clip, spec, PrepMode.LIVE, 0.25f);
				RunStats novad = evaluate(sp, models, whKw, voice, clip, spec, PrepMode.LIVE, -1.0f);
				System.out.println("VOICE-4SPELLS-TIMELINE worm_hole live(p8,b1,t0.06)=" + live.timeline()
						+ " casts=" + live.totalCasts());
				System.out.println("VOICE-4SPELLS-TIMELINE worm_hole novad(p8,b1,t0.06)=" + novad.timeline()
						+ " casts=" + novad.totalCasts());
			} finally {
				sp.release();
			}
		}

		System.out.println("VOICE-4SPELLS-SWEEP end " + spec.targetSpellId());
	}

	private static String formatSweepStat(ClipSpec spec, String label, RunStats st) {
		if (spec.isWormHolePair()) {
			return String.format(Locale.ROOT,
					"VOICE-4SPELLS-SWEEP %s [%s] => %d/5 (w=%d, h=%d, other=%s) tl=%s",
					spec.targetSpellId(), label, st.totalCasts(), st.wormHits(), st.holeHits(),
					st.others(), st.timeline());
		}
		return String.format(Locale.ROOT,
				"VOICE-4SPELLS-SWEEP %s [%s] => %d/5 (hits=%d, other=%s) tl=%s",
				spec.targetSpellId(), label, st.totalCasts(), st.targetHits(), st.others(), st.timeline());
	}

	private static void printAsrDiagnostic(VoiceModelFiles m, float[] clip, ClipSpec spec) {
		Object recognizer = null;
		try {
			OnlineTransducerModelConfig trans = OnlineTransducerModelConfig.builder()
					.setEncoder(m.encoder().toString())
					.setDecoder(m.decoder().toString())
					.setJoiner(m.joiner().toString())
					.build();
			OnlineModelConfig mc = OnlineModelConfig.builder()
					.setTransducer(trans)
					.setTokens(m.tokens().toString())
					.setNumThreads(1)
					.build();

			Class<?> cfgCls = Class.forName("com.k2fsa.sherpa.onnx.OnlineRecognizerConfig");
			Object builder = cfgCls.getMethod("builder").invoke(null);
			builder.getClass().getMethod("setOnlineModelConfig", OnlineModelConfig.class).invoke(builder, mc);
			try {
				builder.getClass().getMethod("setDecodingMethod", String.class).invoke(builder, "greedy_search");
			} catch (NoSuchMethodException ignored) {
			}
			Object cfg = builder.getClass().getMethod("build").invoke(builder);

			Class<?> recCls = Class.forName("com.k2fsa.sherpa.onnx.OnlineRecognizer");
			recognizer = recCls.getConstructor(cfgCls).newInstance(cfg);

			for (PrepMode pm : new PrepMode[] {PrepMode.RAW, PrepMode.LIVE}) {
				float[] full = applyPreprocess(clip, pm, new MageArenaConfig().voice);
				String fullText = decodeAsr(recognizer, full);
				List<String> burstTexts = new ArrayList<>();
				int idx = 1;
				for (double[] range : spec.burstsSec()) {
					int s = Math.max(0, (int) (range[0] * SpeechPipeline.SAMPLE_RATE));
					int e = Math.min(full.length, (int) (range[1] * SpeechPipeline.SAMPLE_RATE));
					float[] seg = Arrays.copyOfRange(full, s, e);
					burstTexts.add(idx + ":'" + decodeAsr(recognizer, seg) + "'");
					idx++;
				}
				System.out.println("VOICE-4SPELLS-ASR " + spec.targetSpellId() + " "
						+ pm.name().toLowerCase(Locale.ROOT) + " full='" + fullText + "' bursts=" + burstTexts);
			}
		} catch (Throwable t) {
			System.out.println("VOICE-4SPELLS-ASR " + spec.targetSpellId() + " unavailable: "
					+ t.getClass().getSimpleName() + ": " + t.getMessage());
		} finally {
			if (recognizer != null) {
				try {
					recognizer.getClass().getMethod("release").invoke(recognizer);
				} catch (Throwable ignored) {
				}
			}
		}
	}

	private static String decodeAsr(Object recognizer, float[] audio) throws Exception {
		Method createStream = recognizer.getClass().getMethod("createStream");
		Method isReady = recognizer.getClass().getMethod("isReady", OnlineStream.class);
		Method decode = recognizer.getClass().getMethod("decode", OnlineStream.class);
		Method getResult = recognizer.getClass().getMethod("getResult", OnlineStream.class);

		float[] padded = padWithSilence(audio);
		OnlineStream stream = (OnlineStream) createStream.invoke(recognizer);
		try {
			stream.acceptWaveform(padded, SpeechPipeline.SAMPLE_RATE);
			try {
				stream.getClass().getMethod("inputFinished").invoke(stream);
			} catch (NoSuchMethodException ignored) {
			}
			while ((Boolean) isReady.invoke(recognizer, stream)) {
				decode.invoke(recognizer, stream);
			}
			Object res = getResult.invoke(recognizer, stream);
			String text = (String) res.getClass().getMethod("getText").invoke(res);
			String tokens = "";
			try {
				Object tokArr = res.getClass().getMethod("getTokens").invoke(res);
				if (tokArr instanceof String[] sa) {
					tokens = String.join(" ", sa);
				}
			} catch (NoSuchMethodException ignored) {
			}
			String out = text != null ? text.strip() : "";
			if (!tokens.isEmpty()) {
				return out + " [" + tokens + "]";
			}
			return out;
		} finally {
			stream.close();
		}
	}

	private static RunStats evaluate(KeywordSpotter spotter, VoiceModelFiles models, String keywords,
			MageArenaConfig.Voice voice, float[] clip, ClipSpec spec, PrepMode prepMode, float vadThreshold) {
		float[] padded = padWithSilence(clip);
		AudioPreprocessor pp = prepMode == PrepMode.RAW ? null : new AudioPreprocessor();
		AudioPreprocessor.Settings ppSettings = settingsFor(prepMode, voice);
		VoiceRouter router = new VoiceRouter(voice.holeWindowSeconds * 1000L, voice.debounceMillis);

		boolean useVad = vadThreshold >= 0.0f;
		Vad vad = useVad ? createVad(models, vadThreshold) : null;
		PreRollBuffer preRoll = new PreRollBuffer(SpeechPipeline.SAMPLE_RATE * voice.vadPreRollMillis / 1000);
		OnlineStream stream = null;
		long lastSpeechAt = Long.MIN_VALUE;

		int targetHits = 0;
		int wormHits = 0;
		int holeHits = 0;
		int totalCasts = 0;
		List<String> others = new ArrayList<>();
		List<String> timeline = new ArrayList<>();

		try {
			long now = 0;
			for (int at = 0; at < padded.length; at += BLOCK) {
				float[] chunk = Arrays.copyOfRange(padded, at, at + BLOCK);
				if (pp != null) {
					chunk = pp.process(chunk, ppSettings);
				}
				boolean active;
				if (useVad) {
					vad.acceptWaveform(chunk);
					while (!vad.empty()) {
						vad.pop();
					}
					if (vad.isSpeechDetected()) {
						lastSpeechAt = now;
					}
					active = lastSpeechAt != Long.MIN_VALUE && now - lastSpeechAt <= voice.vadHangoverMillis;
				} else {
					active = true;
				}

				if (active) {
					if (stream == null) {
						stream = spotter.createStream(keywords);
						if (useVad) {
							float[] before = preRoll.snapshot();
							if (before.length > 0) {
								stream.acceptWaveform(before, SpeechPipeline.SAMPLE_RATE);
							}
						}
					}
					stream.acceptWaveform(chunk, SpeechPipeline.SAMPLE_RATE);
					while (spotter.isReady(stream)) {
						spotter.decode(stream);
					}
					String id = spotter.getResult(stream).getKeyword();
					if (id != null && !id.isEmpty()) {
						spotter.reset(stream);
						timeline.add(String.format(Locale.ROOT, "%.1fs:%s", now / 1000.0, id));
						if (spec.isWormHolePair()) {
							if (VoiceRouter.WORM.equals(id)) {
								wormHits++;
							} else if (VoiceRouter.HOLE.equals(id)) {
								holeHits++;
							} else {
								others.add(id);
							}
							VoiceRouter.RouteResult r = router.route(id, now);
							if (r.spellId().isPresent() && VoiceRouter.WORM.equals(r.spellId().get())) {
								totalCasts++;
							}
						} else {
							if (spec.targetSpellId().equals(id)) {
								targetHits++;
								if (router.route(id, now).spellId().isPresent()) {
									totalCasts++;
								}
							} else {
								others.add(id);
							}
						}
					}
				} else if (stream != null) {
					stream.close();
					stream = null;
				}
				preRoll.write(chunk);
				now += BLOCK_MS;
			}
		} finally {
			if (stream != null) {
				stream.close();
			}
			if (vad != null) {
				vad.release();
			}
		}
		return new RunStats(targetHits, wormHits, holeHits, totalCasts, others, timeline);
	}

	private static Vad createVad(VoiceModelFiles m, float threshold) {
		SileroVadModelConfig silero = SileroVadModelConfig.builder()
				.setModel(m.silero().toString())
				.setThreshold(threshold)
				.setMinSilenceDuration(0.25f)
				.setMinSpeechDuration(0.1f)
				.setWindowSize(512)
				.build();
		VadModelConfig vc = VadModelConfig.builder()
				.setSileroVadModelConfig(silero)
				.setSampleRate(SpeechPipeline.SAMPLE_RATE)
				.setNumThreads(1)
				.build();
		return new Vad(vc);
	}

	private static AudioPreprocessor.Settings settingsFor(PrepMode mode, MageArenaConfig.Voice voice) {
		return switch (mode) {
			case RAW -> null;
			case DC_SOFTCLIP -> new AudioPreprocessor.Settings(
					false, 1.0, voice.maxAutoGain, voice.noiseFloorRms,
					voice.normalizeTargetPeak, voice.normalizeTargetRms, true);
			case LOW_RMS -> new AudioPreprocessor.Settings(
					true, voice.inputGain, voice.maxAutoGain, voice.noiseFloorRms,
					voice.normalizeTargetPeak, 0.08, voice.removeDcOffset);
			case LIVE -> new AudioPreprocessor.Settings(
					voice.autoNormalize, voice.inputGain, voice.maxAutoGain, voice.noiseFloorRms,
					voice.normalizeTargetPeak, voice.normalizeTargetRms, voice.removeDcOffset);
		};
	}

	private static float[] applyPreprocess(float[] clip, PrepMode mode, MageArenaConfig.Voice voice) {
		if (mode == PrepMode.RAW) {
			return clip.clone();
		}
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = settingsFor(mode, voice);
		float[] out = new float[clip.length];
		for (int at = 0; at < clip.length; at += BLOCK) {
			int end = Math.min(clip.length, at + BLOCK);
			float[] chunk = Arrays.copyOfRange(clip, at, end);
			float[] processed = pp.process(chunk, s);
			System.arraycopy(processed, 0, out, at, processed.length);
		}
		return out;
	}

	private static boolean isSwept(String id, ClipSpec spec) {
		if (spec.isWormHolePair()) {
			return VoiceRouter.WORM.equals(id) || VoiceRouter.HOLE.equals(id);
		}
		return spec.targetSpellId().equals(id);
	}

	private static float[] padWithSilence(float[] clip) {
		int lead = 3 * BLOCK; // 300 ms leading silence
		int tail = 15 * BLOCK; // 1.5 s trailing silence to flush last utterance
		int total = lead + clip.length + tail;
		int blocks = (total + BLOCK - 1) / BLOCK;
		float[] out = new float[blocks * BLOCK];
		System.arraycopy(clip, 0, out, lead, clip.length);
		return out;
	}

	private static float[] readClip(String resource) throws Exception {
		try (InputStream raw = VoiceFourSpellsRecordingTest.class.getResourceAsStream(resource);
				AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(raw))) {
			assertTrue(SpeechPipeline.SAMPLE_RATE == (int) in.getFormat().getSampleRate(),
					resource + " must be 16 kHz");
			byte[] b = in.readAllBytes();
			float[] out = new float[b.length / 2];
			for (int i = 0; i < out.length; i++) {
				out[i] = ((b[2 * i + 1] << 8) | (b[2 * i] & 0xFF)) / 32768f;
			}
			return out;
		}
	}

	private static void loadNatives(Path jar, VoicePlatform platform) throws Exception {
		Path dir = Files.createTempDirectory("mage-arena-voice-4spells-");
		dir.toFile().deleteOnExit();
		LibraryLoader.setAutoLoadEnabled(false);
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			for (String entry : List.of(platform.onnxEntry(), platform.jniEntry())) {
				Path lib = dir.resolve(entry.substring(entry.lastIndexOf('/') + 1));
				try (InputStream in = zip.getInputStream(zip.getEntry(entry))) {
					Files.copy(in, lib);
				}
				lib.toFile().deleteOnExit();
				System.load(lib.toAbsolutePath().toString());
			}
		}
	}
}
