package com.magearena.voice;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.zip.ZipFile;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.Test;

/**
 * Plays the user's "fire ball" at normal mic distance (second take of Untitled.mp3) through the real speech detector,
 * keyword model and native library, with the default config and every spell enabled. Needs the assets that Gradle's
 * fetchVoiceAssets downloads, so it is skipped without them; CI fails if it was skipped.
 */
class FireBallRecordingTest {
	private static final String CLIP = "/voice/fire_ball_normal_mic.wav";
	private static final String KWS_DIR = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01";
	private static final String KWS_FILE = "-epoch-12-avg-2-chunk-16-left-64.int8.onnx";
	private static final Path EMPTY_KEYWORDS =
			Path.of("src/main/resources/assets/mage_arena/voice/models/empty-keywords.txt");
	private static final int BLOCK_MS = 100; // same read size as MicCapture
	private static final int BLOCK = SpeechPipeline.SAMPLE_RATE * BLOCK_MS / 1000;

	@Test
	void normalMicPositionCastsFireBall() throws Exception {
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
		String keywords = table.keywordString(table.ids(),
				id -> voice.spells.get(id).boost, id -> voice.spells.get(id).threshold);
		float[] clip = readClip();

		int runs = 0;
		int cast = 0;
		List<String> other = new ArrayList<>();
		try (SpeechPipeline pipeline = SpeechPipeline.create(models, keywords, (float) voice.vadThreshold,
				voice.vadHangoverMillis, voice.vadPreRollMillis)) {
			long now = 0;
			for (float gain : new float[] {1.0f, 0.5f, 0.25f}) { // recorded level, then 6 and 12 dB quieter
				for (int shift = 0; shift < BLOCK; shift += 100) { // where the word falls inside the 100 ms blocks
					List<String> heard = new ArrayList<>();
					float[] audio = withSilence(clip, gain, shift);
					for (int at = 0; at < audio.length; at += BLOCK) {
						heard.addAll(pipeline.accept(Arrays.copyOfRange(audio, at, at + BLOCK), now));
						now += BLOCK_MS;
					}
					runs++;
					cast += heard.contains("fire_ball") ? 1 : 0;
					heard.stream().filter(id -> !id.equals("fire_ball")).forEach(other::add);
				}
			}
		}
		// CI copies this line into the run summary.
		System.out.println("VOICE-RECORDING fire_ball heard in " + cast + " of " + runs + " runs, other spells: " + other);
		assertEquals(List.of(), other, "no other spell may be heard in the recording");
		assertTrue(cast >= 0.9 * runs, "fire_ball heard in only " + cast + " of " + runs + " runs");
	}

	/** The clip after {@code shift} samples of silence, followed by enough silence to end the utterance. */
	private static float[] withSilence(float[] clip, float gain, int shift) {
		int blocks = (shift + clip.length + 3 * SpeechPipeline.SAMPLE_RATE / 2) / BLOCK + 1;
		float[] out = new float[blocks * BLOCK];
		for (int i = 0; i < clip.length; i++) {
			out[shift + i] = clip[i] * gain;
		}
		return out;
	}

	private static float[] readClip() throws Exception {
		try (InputStream raw = FireBallRecordingTest.class.getResourceAsStream(CLIP);
				AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(raw))) {
			assertEquals(SpeechPipeline.SAMPLE_RATE, (int) in.getFormat().getSampleRate());
			byte[] b = in.readAllBytes();
			float[] out = new float[b.length / 2];
			for (int i = 0; i < out.length; i++) {
				out[i] = ((b[2 * i + 1] << 8) | (b[2 * i] & 0xFF)) / 32768f;
			}
			return out;
		}
	}

	/** Same steps as the client's VoiceNatives: no auto-load, ONNX Runtime first, then the JNI library. */
	private static void loadNatives(Path jar, VoicePlatform platform) throws Exception {
		Path dir = Files.createTempDirectory("mage-arena-voice-test-");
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
