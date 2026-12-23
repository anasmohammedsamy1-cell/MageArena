import com.magearena.voice.KeywordTable;
import com.magearena.voice.SpeechPipeline;
import com.magearena.voice.VoiceModelFiles;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Offline harness (not shipped). Feeds WAV files and synthetic silence/noise through the real SpeechPipeline
 * (Silero VAD gating an OnlineStream keyword spotter), 100 ms at a time, and prints every keyword heard.
 *
 * Args: <natives dir> <models dir> <keywords.tsv> <positive-control keyword id or -> <wav>...
 *   Positive control: when not "-", only that keyword is enabled (used to prove the pipeline fires on speech).
 *   Silence and noise always use the full table given in keywords.tsv.
 */
public class WavHarness {
	static final int CHUNK = 1600; // 100 ms at 16 kHz

	static float[] readWav(Path p) throws Exception {
		byte[] b = Files.readAllBytes(p);
		int pos = 12;
		while (pos + 8 <= b.length) {
			String id = new String(b, pos, 4, "US-ASCII");
			int sz = ByteBuffer.wrap(b, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
			if ("data".equals(id)) {
				int n = Math.min(sz, b.length - pos - 8) / 2;
				float[] s = new float[n];
				ByteBuffer bb = ByteBuffer.wrap(b, pos + 8, n * 2).order(ByteOrder.LITTLE_ENDIAN);
				for (int i = 0; i < n; i++) s[i] = bb.getShort() / 32768.0f;
				return s;
			}
			pos += 8 + sz;
		}
		throw new IllegalStateException("no data chunk in " + p);
	}

	/** Runs samples through a fresh pipeline; returns every keyword id heard. */
	static List<String> run(VoiceModelFiles m, String keywords, float[] samples) {
		List<String> hits = new ArrayList<>();
		try (SpeechPipeline p = SpeechPipeline.create(m, keywords, 0.25f, 600, Integer.getInteger("preroll", 500))) {
			long now = 0;
			for (int off = 0; off < samples.length; off += CHUNK) {
				int len = Math.min(CHUNK, samples.length - off);
				float[] chunk = new float[len];
				System.arraycopy(samples, off, chunk, 0, len);
				hits.addAll(p.accept(chunk, now));
				now += 100;
			}
			// Trailing silence so the last utterance is flushed.
			for (int i = 0; i < 20; i++) {
				hits.addAll(p.accept(new float[CHUNK], now));
				now += 100;
			}
		}
		return hits;
	}

	public static void main(String[] a) throws Exception {
		Path natives = Path.of(a[0]);
		Path models = Path.of(a[1]);
		Path tsv = Path.of(a[2]);
		String control = a[3];
		System.load(natives.resolve("libonnxruntime.so").toAbsolutePath().toString());
		System.load(natives.resolve("libsherpa-onnx-jni.so").toAbsolutePath().toString());
		com.k2fsa.sherpa.onnx.LibraryLoader.setAutoLoadEnabled(false);

		VoiceModelFiles m = new VoiceModelFiles(models.resolve("silero_vad.onnx"),
				models.resolve("encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
				models.resolve("decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
				models.resolve("joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
				models.resolve("tokens.txt"), models.resolve("empty-keywords.txt"));

		// Defaults match MageArenaConfig.VoiceSettings (boost 2.0). Override with -Dboost / -Dthresh / -Dpreroll in ms (sweep).
		double boost = Double.parseDouble(System.getProperty("boost", "2.0"));
		double thresh = Double.parseDouble(System.getProperty("thresh", "0.25"));
		KeywordTable table = KeywordTable.parse(Files.readAllLines(tsv));
		String full = table.keywordString(table.ids(), id -> boost, id -> thresh);
		System.out.println("full table: " + table.ids().size() + " phrases boost=" + boost + " thresh=" + thresh);

		for (int i = 4; i < a.length; i++) {
			Path wav = Path.of(a[i]);
			float[] s = readWav(wav);
			String kw = "-".equals(control) ? full
					: table.keywordString(List.of(control), id -> boost, id -> thresh);
			System.out.printf("WAV %s (%.2fs, control=%s) -> %s%n", wav.getFileName(), s.length / 16000.0, control, run(m, kw, s));
		}

		Random rnd = new Random(42);
		float[] silence = new float[16000 * 3];
		float[] noise = new float[16000 * 3];
		for (int i = 0; i < noise.length; i++) noise[i] = (float) (rnd.nextGaussian() * 0.05);
		System.out.println("SILENCE 3s (full table) -> " + run(m, full, silence));
		System.out.println("NOISE 3s gaussian 0.05 (full table) -> " + run(m, full, noise));
	}
}
