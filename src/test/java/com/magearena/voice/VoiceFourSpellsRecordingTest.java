package com.magearena.voice;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.k2fsa.sherpa.onnx.LibraryLoader;
import com.magearena.config.MageArenaConfig;
import java.io.BufferedInputStream;
import java.io.InputStream;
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
 * Prints per-word hit rates (both live preprocessed and raw) plus a diagnostic sweep table so CI logs
 * show exact measured scores on the pinned GigaSpeech 3.3M model.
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

	private record ClipSpec(String resource, String targetSpellId, boolean isWormHolePair) {
	}

	private record RunStats(int targetHits, int wormHits, int holeHits, int totalCasts, List<String> others,
			List<String> timeline) {
	}

	private static final List<ClipSpec> CLIPS = List.of(
			new ClipSpec("/voice/doom_5x.wav", "doom", false),
			new ClipSpec("/voice/polymorph_5x.wav", "polymorph", false),
			new ClipSpec("/voice/rock_5x.wav", "rock", false),
			new ClipSpec("/voice/worm_hole_5x.wav", "worm_hole", true)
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

		List<String> failures = new ArrayList<>();
		for (ClipSpec clip : CLIPS) {
			float[] audio = readClip(clip.resource());
			RunStats live = evaluate(models, defaultKeywords, voice, audio, clip, true);
			RunStats raw = evaluate(models, defaultKeywords, voice, audio, clip, false);

			String summary;
			if (clip.isWormHolePair()) {
				summary = String.format(Locale.ROOT,
						"VOICE-4SPELLS %s live=%d/5 (worm=%d, hole=%d, other=%s) raw=%d/5 (worm=%d, hole=%d, other=%s) timeline=%s",
						clip.targetSpellId(), live.totalCasts(), live.wormHits(), live.holeHits(), live.others(),
						raw.totalCasts(), raw.wormHits(), raw.holeHits(), raw.others(), live.timeline());
				if (live.totalCasts() < MIN_REQUIRED_HITS) {
					failures.add(clip.targetSpellId() + "=" + live.totalCasts() + "/5 (worm=" + live.wormHits()
							+ ", hole=" + live.holeHits() + ")");
					printSweep(models, table, voice, audio, clip);
				}
			} else {
				summary = String.format(Locale.ROOT,
						"VOICE-4SPELLS %s live=%d/5 (other=%s) raw=%d/5 (other=%s) timeline=%s",
						clip.targetSpellId(), live.totalCasts(), live.others(),
						raw.totalCasts(), raw.others(), live.timeline());
				if (live.totalCasts() < MIN_REQUIRED_HITS) {
					failures.add(clip.targetSpellId() + "=" + live.totalCasts() + "/5");
					printSweep(models, table, voice, audio, clip);
				}
			}
			System.out.println(summary);
		}

		assertTrue(failures.isEmpty(),
				"Four-spell recording check expected >= 3/5 on every word, missed: " + failures);
	}

	private static RunStats evaluate(VoiceModelFiles models, String keywords, MageArenaConfig.Voice voice,
			float[] clip, ClipSpec spec, boolean preprocess) {
		float[] padded = padWithSilence(clip);
		AudioPreprocessor pp = preprocess ? new AudioPreprocessor() : null;
		AudioPreprocessor.Settings ppSettings = new AudioPreprocessor.Settings(
				voice.autoNormalize,
				voice.inputGain,
				voice.maxAutoGain,
				voice.noiseFloorRms,
				voice.normalizeTargetPeak,
				voice.normalizeTargetRms,
				voice.removeDcOffset);
		VoiceRouter router = new VoiceRouter(voice.holeWindowSeconds * 1000L, voice.debounceMillis);

		int targetHits = 0;
		int wormHits = 0;
		int holeHits = 0;
		int totalCasts = 0;
		List<String> others = new ArrayList<>();
		List<String> timeline = new ArrayList<>();

		try (SpeechPipeline pipeline = SpeechPipeline.create(models, keywords, (float) voice.vadThreshold,
				voice.vadHangoverMillis, voice.vadPreRollMillis)) {
			long now = 0;
			for (int at = 0; at < padded.length; at += BLOCK) {
				float[] chunk = Arrays.copyOfRange(padded, at, at + BLOCK);
				if (pp != null) {
					chunk = pp.process(chunk, ppSettings);
				}
				List<String> heard = pipeline.accept(chunk, now);
				for (String id : heard) {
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
				now += BLOCK_MS;
			}
		}
		return new RunStats(targetHits, wormHits, holeHits, totalCasts, others, timeline);
	}

	private static void printSweep(VoiceModelFiles models, KeywordTable table, MageArenaConfig.Voice voice,
			float[] clip, ClipSpec spec) {
		double[] boosts = {0.5, 1.0, 1.5};
		double[] thresholds = {0.06, 0.09, 0.12, 0.16, 0.20};
		System.out.println("VOICE-4SPELLS-SWEEP begin " + spec.targetSpellId());
		for (double boost : boosts) {
			StringBuilder row = new StringBuilder();
			row.append(String.format(Locale.ROOT, "VOICE-4SPELLS-SWEEP %s live boost=%.1f:", spec.targetSpellId(), boost));
			for (double thr : thresholds) {
				String kw = table.keywordString(table.ids(),
						id -> isSwept(id, spec) ? boost : voice.spells.get(id).boost,
						id -> isSwept(id, spec) ? thr : voice.spells.get(id).threshold);
				RunStats st = evaluate(models, kw, voice, clip, spec, true);
				if (spec.isWormHolePair()) {
					row.append(String.format(Locale.ROOT, " t=%.2f=>%d/5(w%d/h%d)",
							thr, st.totalCasts(), st.wormHits(), st.holeHits()));
				} else {
					row.append(String.format(Locale.ROOT, " t=%.2f=>%d/5", thr, st.totalCasts()));
				}
			}
			System.out.println(row);
		}
		StringBuilder rawRow = new StringBuilder();
		rawRow.append(String.format(Locale.ROOT, "VOICE-4SPELLS-SWEEP %s raw boost=1.0:", spec.targetSpellId()));
		for (double thr : thresholds) {
			String kw = table.keywordString(table.ids(),
					id -> isSwept(id, spec) ? 1.0 : voice.spells.get(id).boost,
					id -> isSwept(id, spec) ? thr : voice.spells.get(id).threshold);
			RunStats st = evaluate(models, kw, voice, clip, spec, false);
			if (spec.isWormHolePair()) {
				rawRow.append(String.format(Locale.ROOT, " t=%.2f=>%d/5(w%d/h%d)",
						thr, st.totalCasts(), st.wormHits(), st.holeHits()));
			} else {
				rawRow.append(String.format(Locale.ROOT, " t=%.2f=>%d/5", thr, st.totalCasts()));
			}
		}
		System.out.println(rawRow);
		System.out.println("VOICE-4SPELLS-SWEEP end " + spec.targetSpellId());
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
